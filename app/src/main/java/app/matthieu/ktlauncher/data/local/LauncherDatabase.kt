/*
 * KTLauncher, a Kotlin port of FLauncher
 * Copyright (C) 2021  Étienne Fesser
 * Copyright (C) 2026  KTLauncher contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.matthieu.ktlauncher.data.local

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import app.matthieu.ktlauncher.data.model.App
import app.matthieu.ktlauncher.data.model.Category
import app.matthieu.ktlauncher.data.model.CategorySort
import app.matthieu.ktlauncher.data.model.CategoryType
import app.matthieu.ktlauncher.data.model.CategoryWithApps

/**
 * SQLite storage of the applications, the categories and which apps belong to which category,
 * with the same schema as FLauncher's drift database.
 *
 * Every call blocks: callers run them off the main thread.
 *
 * @param name file name of the database, or null for an in-memory database (tests).
 */
class LauncherDatabase(context: Context, name: String? = DATABASE_NAME) :
    SQLiteOpenHelper(context, name, null, VERSION) {

    /** True when the database file was created by this process, i.e. on the first launch. */
    var wasCreated = false
        private set

    init {
        if (name != null) setWriteAheadLoggingEnabled(true)
    }

    override fun onConfigure(db: SQLiteDatabase) {
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE apps (
                package_name TEXT NOT NULL PRIMARY KEY,
                name TEXT NOT NULL,
                version TEXT NOT NULL,
                banner BLOB,
                icon BLOB,
                hidden INTEGER NOT NULL DEFAULT 0,
                sideloaded INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE categories (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                sort INTEGER NOT NULL DEFAULT 0,
                type INTEGER NOT NULL DEFAULT 0,
                row_height INTEGER NOT NULL DEFAULT ${Category.DEFAULT_ROW_HEIGHT},
                columns_count INTEGER NOT NULL DEFAULT ${Category.DEFAULT_COLUMNS_COUNT},
                "order" INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE apps_categories (
                category_id INTEGER NOT NULL REFERENCES categories(id) ON DELETE CASCADE,
                app_package_name TEXT NOT NULL REFERENCES apps(package_name) ON DELETE CASCADE,
                "order" INTEGER NOT NULL,
                PRIMARY KEY (category_id, app_package_name)
            )
            """.trimIndent()
        )
        wasCreated = true
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Version 1 is the first schema of KTLauncher: nothing to migrate yet.
    }

    /** Opens the database (creating it if needed) and tells whether it was just created. */
    fun open(): Boolean {
        writableDatabase
        return wasCreated
    }

    fun <T> transaction(block: () -> T): T {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val result = block()
            db.setTransactionSuccessful()
            return result
        } finally {
            db.endTransaction()
        }
    }

    // region Apps

    fun listApplications(): List<App> =
        readableDatabase.rawQuery("SELECT * FROM apps ORDER BY lower(name) ASC", null).use { cursor ->
            buildList { while (cursor.moveToNext()) add(cursor.readApp(prefix = "")) }
        }

    /**
     * Inserts or updates the given apps, keeping their `hidden` flag. An update is tried first:
     * `INSERT OR REPLACE` would delete the row and, through the foreign keys, its categories.
     */
    fun persistApps(apps: List<App>) = transaction {
        val db = writableDatabase
        for (app in apps) {
            val values = ContentValues().apply {
                put("name", app.name)
                put("version", app.version)
                put("banner", app.banner)
                put("icon", app.icon)
                put("sideloaded", app.sideloaded)
            }
            val updated = db.update("apps", values, "package_name = ?", arrayOf(app.packageName))
            if (updated == 0) {
                values.put("package_name", app.packageName)
                db.insertOrThrow("apps", null, values)
            }
        }
    }

    fun setAppHidden(packageName: String, hidden: Boolean) {
        writableDatabase.update(
            "apps",
            ContentValues().apply { put("hidden", hidden) },
            "package_name = ?",
            arrayOf(packageName),
        )
    }

    fun deleteApps(packageNames: List<String>) {
        if (packageNames.isEmpty()) return
        transaction {
            packageNames.forEach { writableDatabase.delete("apps", "package_name = ?", arrayOf(it)) }
        }
    }

    // endregion

    // region Categories

    fun insertCategory(name: String, order: Int): Long =
        writableDatabase.insertOrThrow(
            "categories",
            null,
            ContentValues().apply {
                put("name", name)
                put("\"order\"", order)
            },
        )

    fun deleteCategory(id: Long) {
        writableDatabase.delete("categories", "id = ?", arrayOf(id.toString()))
    }

    /** Sets the position of each category, given as id → order. */
    fun updateCategoryOrders(orders: Map<Long, Int>) = transaction {
        orders.forEach { (id, order) -> updateCategory(id) { put("\"order\"", order) } }
    }

    fun renameCategory(id: Long, name: String) = updateCategory(id) { put("name", name) }

    fun setCategorySort(id: Long, sort: CategorySort) = updateCategory(id) { put("sort", sort.ordinal) }

    fun setCategoryType(id: Long, type: CategoryType) = updateCategory(id) { put("type", type.ordinal) }

    fun setCategoryRowHeight(id: Long, rowHeight: Int) = updateCategory(id) { put("row_height", rowHeight) }

    fun setCategoryColumnsCount(id: Long, columnsCount: Int) =
        updateCategory(id) { put("columns_count", columnsCount) }

    private fun updateCategory(id: Long, values: ContentValues.() -> Unit) {
        writableDatabase.update("categories", ContentValues().apply(values), "id = ?", arrayOf(id.toString()))
    }

    // endregion

    // region Apps in categories

    /** Adds the app at the given position of the category; does nothing if it is already there. */
    fun insertAppCategory(categoryId: Long, packageName: String, order: Int) {
        writableDatabase.insertWithOnConflict(
            "apps_categories",
            null,
            ContentValues().apply {
                put("category_id", categoryId)
                put("app_package_name", packageName)
                put("\"order\"", order)
            },
            SQLiteDatabase.CONFLICT_IGNORE,
        )
    }

    fun deleteAppCategory(categoryId: Long, packageName: String) {
        writableDatabase.delete(
            "apps_categories",
            "category_id = ? AND app_package_name = ?",
            arrayOf(categoryId.toString(), packageName),
        )
    }

    /** Stores the manual order of a category: each package gets its index in [packageNames]. */
    fun saveAppsOrder(categoryId: Long, packageNames: List<String>) = transaction {
        packageNames.forEachIndexed { index, packageName ->
            writableDatabase.update(
                "apps_categories",
                ContentValues().apply { put("\"order\"", index) },
                "category_id = ? AND app_package_name = ?",
                arrayOf(categoryId.toString(), packageName),
            )
        }
    }

    /** Position for an app added at the end of the category. */
    fun nextAppCategoryOrder(categoryId: Long): Int =
        readableDatabase.rawQuery(
            "SELECT COALESCE(MAX(\"order\"), -1) + 1 FROM apps_categories WHERE category_id = ?",
            arrayOf(categoryId.toString()),
        ).use { cursor -> if (cursor.moveToFirst()) cursor.getInt(0) else 0 }

    /**
     * Every category in display order, with its visible (not hidden) apps sorted the way the
     * category asks for: by their manual position or alphabetically.
     */
    fun listCategoriesWithVisibleApps(): List<CategoryWithApps> {
        val sql = """
            SELECT c.id AS c_id, c.name AS c_name, c.sort AS c_sort, c.type AS c_type,
                   c.row_height AS c_row_height, c.columns_count AS c_columns_count, c."order" AS c_order,
                   a.package_name AS a_package_name, a.name AS a_name, a.version AS a_version,
                   a.banner AS a_banner, a.icon AS a_icon, a.hidden AS a_hidden, a.sideloaded AS a_sideloaded
            FROM categories c
            LEFT OUTER JOIN apps_categories ac ON ac.category_id = c.id
            LEFT OUTER JOIN apps a ON a.package_name = ac.app_package_name AND a.hidden = 0
            ORDER BY c."order" ASC,
                     CASE c.sort WHEN 0 THEN ac."order" WHEN 1 THEN lower(a.name) END ASC
        """.trimIndent()
        val categories = LinkedHashMap<Long, Pair<Category, MutableList<App>>>()
        readableDatabase.rawQuery(sql, null).use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getLong(cursor.getColumnIndexOrThrow("c_id"))
                val entry = categories.getOrPut(id) { cursor.readCategory() to mutableListOf() }
                if (!cursor.isNull(cursor.getColumnIndexOrThrow("a_package_name"))) {
                    entry.second += cursor.readApp(prefix = "a_")
                }
            }
        }
        return categories.values.map { (category, apps) -> CategoryWithApps(category, apps) }
    }

    // endregion

    private fun Cursor.readApp(prefix: String) = App(
        packageName = getString(getColumnIndexOrThrow("${prefix}package_name")),
        name = getString(getColumnIndexOrThrow("${prefix}name")),
        version = getString(getColumnIndexOrThrow("${prefix}version")),
        banner = getBlobOrNull("${prefix}banner"),
        icon = getBlobOrNull("${prefix}icon"),
        hidden = getInt(getColumnIndexOrThrow("${prefix}hidden")) != 0,
        sideloaded = getInt(getColumnIndexOrThrow("${prefix}sideloaded")) != 0,
    )

    private fun Cursor.readCategory() = Category(
        id = getLong(getColumnIndexOrThrow("c_id")),
        name = getString(getColumnIndexOrThrow("c_name")),
        sort = CategorySort.entries.getOrElse(getInt(getColumnIndexOrThrow("c_sort"))) { CategorySort.MANUAL },
        type = CategoryType.entries.getOrElse(getInt(getColumnIndexOrThrow("c_type"))) { CategoryType.ROW },
        rowHeight = getInt(getColumnIndexOrThrow("c_row_height")),
        columnsCount = getInt(getColumnIndexOrThrow("c_columns_count")),
        order = getInt(getColumnIndexOrThrow("c_order")),
    )

    private fun Cursor.getBlobOrNull(column: String): ByteArray? {
        val index = getColumnIndexOrThrow(column)
        return if (isNull(index)) null else getBlob(index)
    }

    companion object {
        const val DATABASE_NAME = "ktlauncher.db"
        private const val VERSION = 1
    }
}
