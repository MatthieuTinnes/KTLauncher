/*
 * KTLauncher, a Kotlin port of FLauncher
 * Copyright (C) 2021  Étienne Fesser
 * Copyright (C) 2026  KTLauncher contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.matthieu.ktlauncher.data.model

/** An installed application, as stored in the launcher database. */
data class App(
    val packageName: String,
    val name: String,
    val version: String,
    /** PNG bytes of the TV banner, when the app provides one. */
    val banner: ByteArray?,
    /** PNG bytes of the launcher icon. */
    val icon: ByteArray?,
    val hidden: Boolean = false,
    /** True for apps launchable from a phone launcher only (no Leanback activity). */
    val sideloaded: Boolean = false,
) {
    // ByteArray uses identity equality: compare the content so that state updates with the
    // same images do not look like changes.
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is App) return false
        return packageName == other.packageName && name == other.name && version == other.version &&
            hidden == other.hidden && sideloaded == other.sideloaded &&
            banner.contentEqualsNullable(other.banner) && icon.contentEqualsNullable(other.icon)
    }

    override fun hashCode(): Int {
        var result = packageName.hashCode()
        result = 31 * result + name.hashCode()
        result = 31 * result + version.hashCode()
        result = 31 * result + hidden.hashCode()
        result = 31 * result + sideloaded.hashCode()
        result = 31 * result + (banner?.contentHashCode() ?: 0)
        result = 31 * result + (icon?.contentHashCode() ?: 0)
        return result
    }
}

private fun ByteArray?.contentEqualsNullable(other: ByteArray?): Boolean =
    if (this == null) other == null else other != null && contentEquals(other)

enum class CategorySort { MANUAL, ALPHABETICAL }

enum class CategoryType { ROW, GRID }

data class Category(
    val id: Long,
    val name: String,
    val sort: CategorySort = CategorySort.MANUAL,
    val type: CategoryType = CategoryType.ROW,
    val rowHeight: Int = DEFAULT_ROW_HEIGHT,
    val columnsCount: Int = DEFAULT_COLUMNS_COUNT,
    val order: Int,
) {
    companion object {
        const val DEFAULT_ROW_HEIGHT = 110
        const val DEFAULT_COLUMNS_COUNT = 6
        val ROW_HEIGHTS = (80..150 step 10).toList()
        val COLUMNS_COUNTS = (5..10).toList()
    }
}

data class CategoryWithApps(val category: Category, val applications: List<App>)
