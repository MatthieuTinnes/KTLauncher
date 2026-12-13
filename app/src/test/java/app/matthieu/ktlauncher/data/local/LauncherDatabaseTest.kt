package app.matthieu.ktlauncher.data.local

import androidx.test.core.app.ApplicationProvider
import app.matthieu.ktlauncher.data.model.App
import app.matthieu.ktlauncher.data.model.CategorySort
import app.matthieu.ktlauncher.data.model.CategoryType
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LauncherDatabaseTest {
    private lateinit var database: LauncherDatabase

    @Before
    fun setUp() {
        database = LauncherDatabase(ApplicationProvider.getApplicationContext(), name = null)
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun app(packageName: String, name: String = packageName, sideloaded: Boolean = false) =
        App(packageName, name, "1.0.0", banner = null, icon = null, sideloaded = sideloaded)

    @Test
    fun `open reports a freshly created database`() {
        assertTrue(database.open())
    }

    @Test
    fun `apps are listed by name, case insensitive`() {
        database.persistApps(listOf(app("b", "beta"), app("a", "Alpha"), app("c", "Gamma")))

        assertEquals(listOf("Alpha", "beta", "Gamma"), database.listApplications().map { it.name })
    }

    @Test
    fun `persistApps updates an app and keeps it hidden`() {
        database.persistApps(listOf(app("me.app", "App")))
        database.setAppHidden("me.app", true)

        database.persistApps(listOf(app("me.app", "App 2").copy(version = "1.1.0", icon = byteArrayOf(1, 2))))

        val stored = database.listApplications().single()
        assertEquals("App 2", stored.name)
        assertEquals("1.1.0", stored.version)
        assertArrayEquals(byteArrayOf(1, 2), stored.icon)
        assertTrue(stored.hidden)
    }

    @Test
    fun `persistApps keeps the categories of an updated app`() {
        database.persistApps(listOf(app("me.app")))
        val id = database.insertCategory("Favorites", 0)
        database.insertAppCategory(id, "me.app", 0)

        database.persistApps(listOf(app("me.app", "Renamed")))

        assertEquals(listOf("Renamed"), database.listCategoriesWithVisibleApps().single().applications.map { it.name })
    }

    @Test
    fun `deleting an app removes it from its categories`() {
        database.persistApps(listOf(app("a"), app("b")))
        val id = database.insertCategory("All", 0)
        database.insertAppCategory(id, "a", 0)
        database.insertAppCategory(id, "b", 1)

        database.deleteApps(listOf("a"))

        assertEquals(listOf("b"), database.listApplications().map { it.packageName })
        assertEquals(listOf("b"), database.listCategoriesWithVisibleApps().single().applications.map { it.packageName })
    }

    @Test
    fun `deleting a category keeps its apps`() {
        database.persistApps(listOf(app("a")))
        val id = database.insertCategory("All", 0)
        database.insertAppCategory(id, "a", 0)

        database.deleteCategory(id)

        assertTrue(database.listCategoriesWithVisibleApps().isEmpty())
        assertEquals(1, database.listApplications().size)
    }

    @Test
    fun `categories come in order, empty ones included`() {
        val second = database.insertCategory("Second", 1)
        val first = database.insertCategory("First", 0)

        val categories = database.listCategoriesWithVisibleApps()

        assertEquals(listOf(first, second), categories.map { it.category.id })
        assertTrue(categories.all { it.applications.isEmpty() })
    }

    @Test
    fun `manual categories sort by position, alphabetical ones by name`() {
        database.persistApps(listOf(app("a", "Alpha"), app("b", "Beta"), app("c", "Charlie")))
        val id = database.insertCategory("All", 0)
        database.insertAppCategory(id, "b", 0)
        database.insertAppCategory(id, "c", 1)
        database.insertAppCategory(id, "a", 2)

        assertEquals(
            listOf("b", "c", "a"),
            database.listCategoriesWithVisibleApps().single().applications.map { it.packageName },
        )

        database.setCategorySort(id, CategorySort.ALPHABETICAL)

        assertEquals(
            listOf("a", "b", "c"),
            database.listCategoriesWithVisibleApps().single().applications.map { it.packageName },
        )
    }

    @Test
    fun `hidden apps are left out of the categories`() {
        database.persistApps(listOf(app("a"), app("b")))
        val id = database.insertCategory("All", 0)
        database.insertAppCategory(id, "a", 0)
        database.insertAppCategory(id, "b", 1)

        database.setAppHidden("a", true)

        assertEquals(listOf("b"), database.listCategoriesWithVisibleApps().single().applications.map { it.packageName })
    }

    @Test
    fun `next order follows the last app of the category`() {
        database.persistApps(listOf(app("a"), app("b")))
        val id = database.insertCategory("All", 0)
        assertEquals(0, database.nextAppCategoryOrder(id))

        database.insertAppCategory(id, "a", 0)
        database.insertAppCategory(id, "b", 4)

        assertEquals(5, database.nextAppCategoryOrder(id))
    }

    @Test
    fun `adding an app twice to a category is ignored`() {
        database.persistApps(listOf(app("a")))
        val id = database.insertCategory("All", 0)

        database.insertAppCategory(id, "a", 0)
        database.insertAppCategory(id, "a", 1)

        assertEquals(1, database.listCategoriesWithVisibleApps().single().applications.size)
    }

    @Test
    fun `saveAppsOrder stores the new positions`() {
        database.persistApps(listOf(app("a"), app("b"), app("c")))
        val id = database.insertCategory("All", 0)
        listOf("a", "b", "c").forEachIndexed { index, pkg -> database.insertAppCategory(id, pkg, index) }

        database.saveAppsOrder(id, listOf("c", "a", "b"))

        assertEquals(
            listOf("c", "a", "b"),
            database.listCategoriesWithVisibleApps().single().applications.map { it.packageName },
        )
    }

    @Test
    fun `category settings are stored`() {
        val id = database.insertCategory("Games", 0)

        database.renameCategory(id, "Jeux")
        database.setCategoryType(id, CategoryType.GRID)
        database.setCategoryColumnsCount(id, 8)
        database.setCategoryRowHeight(id, 130)

        val category = database.listCategoriesWithVisibleApps().single().category
        assertEquals("Jeux", category.name)
        assertEquals(CategoryType.GRID, category.type)
        assertEquals(8, category.columnsCount)
        assertEquals(130, category.rowHeight)
        assertEquals(CategorySort.MANUAL, category.sort)
        assertFalse(category.name.isEmpty())
    }
}
