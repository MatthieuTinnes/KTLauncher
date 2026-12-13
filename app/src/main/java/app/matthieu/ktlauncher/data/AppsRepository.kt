/*
 * KTLauncher, a Kotlin port of FLauncher
 * Copyright (C) 2021  Étienne Fesser
 * Copyright (C) 2026  KTLauncher contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.matthieu.ktlauncher.data

import app.matthieu.ktlauncher.data.local.LauncherDatabase
import app.matthieu.ktlauncher.data.model.App
import app.matthieu.ktlauncher.data.model.Category
import app.matthieu.ktlauncher.data.model.CategorySort
import app.matthieu.ktlauncher.data.model.CategoryType
import app.matthieu.ktlauncher.data.model.CategoryWithApps
import app.matthieu.ktlauncher.data.system.AppsSource
import app.matthieu.ktlauncher.data.system.PackageEvent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class AppsState(
    /** False until the installed apps have been read for the first time. */
    val initialized: Boolean = false,
    /** Every known app, hidden ones included, sorted by name. */
    val applications: List<App> = emptyList(),
    /** The categories in display order, with their visible apps. */
    val categoriesWithApps: List<CategoryWithApps> = emptyList(),
)

/** Names of the categories created on the first launch, in the user's language. */
data class DefaultCategoryNames(val tvApplications: String, val nonTvApplications: String)

/**
 * Keeps the database in sync with the installed apps and exposes the apps and categories to the
 * UI. Port of FLauncher's AppsService.
 */
class AppsRepository(
    private val database: LauncherDatabase,
    private val source: AppsSource,
    private val defaultCategoryNames: DefaultCategoryNames,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val _state = MutableStateFlow(AppsState())
    val state: StateFlow<AppsState> = _state.asStateFlow()

    /** Serializes the writes, so that a reload never interleaves with another change. */
    private val mutex = Mutex()

    /** Reads the installed apps, then follows the package changes for as long as [scope] lives. */
    fun start(scope: CoroutineScope): Job = scope.launch {
        initialize()
        source.packageEvents().collect { onPackageEvent(it) }
    }

    suspend fun initialize() {
        val created = io { database.open() }
        if (!created) {
            // Show what the database knows right away: reading every app's icon takes a while.
            write { reloadAll() }
            _state.update { it.copy(initialized = true) }
        }
        refreshFromSystem()
        if (created) initDefaultCategories()
        _state.update { it.copy(initialized = true) }
    }

    suspend fun onPackageEvent(event: PackageEvent) = write {
        when (event) {
            is PackageEvent.Changed -> database.persistApps(event.apps)
            is PackageEvent.Removed -> database.deleteApps(listOf(event.packageName))
        }
        reloadAll()
    }

    /** Stores the installed apps and forgets the uninstalled ones. */
    suspend fun refreshFromSystem() = write {
        database.transaction {
            val appsFromSystem = source.getApplications()
            val systemPackages = appsFromSystem.mapTo(HashSet()) { it.packageName }
            // An app missing from the launchable ones may only be disabled: keep it (and its
            // categories) unless it is really uninstalled.
            val uninstalled = database.listApplications()
                .map { it.packageName }
                .filter { it !in systemPackages && !source.applicationExists(it) }
            database.persistApps(appsFromSystem)
            database.deleteApps(uninstalled)
        }
        reloadAll()
    }

    private suspend fun initDefaultCategories() = write {
        database.transaction {
            val applications = database.listApplications()
            val tvApps = applications.filter { !it.sideloaded }
            val nonTvApps = applications.filter { it.sideloaded }
            // New categories go on top: add the non-TV one first so that TV apps come first.
            if (nonTvApps.isNotEmpty()) {
                val id = insertCategoryOnTop(defaultCategoryNames.nonTvApplications)
                nonTvApps.forEachIndexed { index, app -> database.insertAppCategory(id, app.packageName, index) }
            }
            if (tvApps.isNotEmpty()) {
                val id = insertCategoryOnTop(defaultCategoryNames.tvApplications)
                database.setCategoryType(id, CategoryType.GRID)
                tvApps.forEachIndexed { index, app -> database.insertAppCategory(id, app.packageName, index) }
            }
        }
        reloadAll()
    }

    // region Apps

    suspend fun hideApplication(app: App) = write {
        database.setAppHidden(app.packageName, true)
        reloadAll()
    }

    suspend fun unhideApplication(app: App) = write {
        database.setAppHidden(app.packageName, false)
        reloadAll()
    }

    suspend fun addToCategory(app: App, category: Category) = write {
        database.insertAppCategory(category.id, app.packageName, database.nextAppCategoryOrder(category.id))
        reloadCategories()
    }

    suspend fun removeFromCategory(app: App, category: Category) = write {
        database.deleteAppCategory(category.id, app.packageName)
        reloadCategories()
    }

    /** Moves an app inside its category, in memory only: [saveOrderInCategory] stores the result. */
    fun reorderApplication(category: Category, oldIndex: Int, newIndex: Int) {
        _state.update { state ->
            state.copy(
                categoriesWithApps = state.categoriesWithApps.map { item ->
                    if (item.category.id != category.id) return@map item
                    val apps = item.applications.toMutableList()
                    if (oldIndex !in apps.indices || newIndex !in apps.indices) return@map item
                    apps.add(newIndex, apps.removeAt(oldIndex))
                    item.copy(applications = apps)
                },
            )
        }
    }

    suspend fun saveOrderInCategory(category: Category) = write {
        val apps = _state.value.categoriesWithApps.firstOrNull { it.category.id == category.id }?.applications
            ?: return@write
        database.saveAppsOrder(category.id, apps.map { it.packageName })
        reloadCategories()
    }

    // endregion

    // region Categories

    suspend fun addCategory(name: String) = write {
        database.transaction { insertCategoryOnTop(name) }
        reloadCategories()
    }

    suspend fun renameCategory(category: Category, name: String) = write {
        database.renameCategory(category.id, name)
        reloadCategories()
    }

    suspend fun deleteCategory(category: Category) = write {
        database.deleteCategory(category.id)
        reloadCategories()
    }

    suspend fun moveCategory(oldIndex: Int, newIndex: Int) = write {
        val categories = _state.value.categoriesWithApps.map { it.category }.toMutableList()
        if (oldIndex !in categories.indices || newIndex !in categories.indices) return@write
        categories.add(newIndex, categories.removeAt(oldIndex))
        database.updateCategoryOrders(categories.withIndex().associate { (index, category) -> category.id to index })
        reloadCategories()
    }

    suspend fun setCategoryType(category: Category, type: CategoryType) = write {
        database.setCategoryType(category.id, type)
        reloadCategories()
    }

    suspend fun setCategorySort(category: Category, sort: CategorySort) = write {
        database.setCategorySort(category.id, sort)
        reloadCategories()
    }

    suspend fun setCategoryColumnsCount(category: Category, columnsCount: Int) = write {
        database.setCategoryColumnsCount(category.id, columnsCount)
        reloadCategories()
    }

    suspend fun setCategoryRowHeight(category: Category, rowHeight: Int) = write {
        database.setCategoryRowHeight(category.id, rowHeight)
        reloadCategories()
    }

    /** Inserts a category at the top and shifts the others down. Must run in a transaction. */
    private fun insertCategoryOnTop(name: String): Long {
        val existing = database.listCategoriesWithVisibleApps().map { it.category }
        val id = database.insertCategory(name, order = 0)
        database.updateCategoryOrders(existing.withIndex().associate { (index, category) -> category.id to index + 1 })
        return id
    }

    // endregion

    private fun reloadCategories() {
        val categories = database.listCategoriesWithVisibleApps()
        _state.update { it.copy(categoriesWithApps = categories) }
    }

    private fun reloadAll() {
        val categories = database.listCategoriesWithVisibleApps()
        val applications = database.listApplications()
        _state.update { it.copy(applications = applications, categoriesWithApps = categories) }
    }

    private suspend fun <T> write(block: () -> T): T = mutex.withLock { io(block) }

    private suspend fun <T> io(block: () -> T): T = withContext(ioDispatcher) { block() }
}
