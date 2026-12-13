package app.matthieu.ktlauncher.data

import androidx.test.core.app.ApplicationProvider
import app.matthieu.ktlauncher.data.local.LauncherDatabase
import app.matthieu.ktlauncher.data.model.App
import app.matthieu.ktlauncher.data.model.CategoryType
import app.matthieu.ktlauncher.data.system.AppsSource
import app.matthieu.ktlauncher.data.system.PackageEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppsRepositoryTest {
    private class FakeSource(var apps: List<App>, var installed: Set<String> = emptySet()) : AppsSource {
        override fun getApplications() = apps
        override fun applicationExists(packageName: String) = packageName in installed
        override fun packageEvents(): Flow<PackageEvent> = emptyFlow()
    }

    private lateinit var database: LauncherDatabase
    private lateinit var source: FakeSource
    private lateinit var repository: AppsRepository

    private fun app(packageName: String, sideloaded: Boolean = false) =
        App(packageName, packageName.uppercase(), "1", banner = null, icon = null, sideloaded = sideloaded)

    @Before
    fun setUp() {
        database = LauncherDatabase(ApplicationProvider.getApplicationContext(), name = null)
        source = FakeSource(listOf(app("tv.a"), app("tv.b"), app("phone.c", sideloaded = true)))
        repository = AppsRepository(database, source, DefaultCategoryNames("TV", "Non-TV"), Dispatchers.Unconfined)
    }

    @After
    fun tearDown() {
        database.close()
    }

    private val state get() = repository.state.value
    private fun categoryNames() = state.categoriesWithApps.map { it.category.name }
    private fun appsOf(name: String) =
        state.categoriesWithApps.first { it.category.name == name }.applications.map { it.packageName }

    @Test
    fun `first launch creates the TV grid on top and the non-TV row`() = runTest {
        repository.initialize()

        assertTrue(state.initialized)
        assertEquals(listOf("TV", "Non-TV"), categoryNames())
        assertEquals(CategoryType.GRID, state.categoriesWithApps[0].category.type)
        assertEquals(CategoryType.ROW, state.categoriesWithApps[1].category.type)
        assertEquals(listOf("tv.a", "tv.b"), appsOf("TV"))
        assertEquals(listOf("phone.c"), appsOf("Non-TV"))
    }

    @Test
    fun `refresh forgets uninstalled apps but keeps disabled ones`() = runTest {
        repository.initialize()
        source.apps = listOf(app("tv.a"))
        source.installed = setOf("tv.b")

        repository.refreshFromSystem()

        assertEquals(listOf("tv.a", "tv.b"), state.applications.map { it.packageName })
        assertEquals(emptyList<String>(), appsOf("Non-TV"))
    }

    @Test
    fun `package events add and remove apps`() = runTest {
        repository.initialize()

        repository.onPackageEvent(PackageEvent.Changed(listOf(app("tv.new"))))
        assertTrue(state.applications.any { it.packageName == "tv.new" })

        repository.onPackageEvent(PackageEvent.Removed("tv.a"))
        assertEquals(listOf("tv.b"), appsOf("TV"))
    }

    @Test
    fun `new categories go on top`() = runTest {
        repository.initialize()

        repository.addCategory("Favorites")

        assertEquals(listOf("Favorites", "TV", "Non-TV"), categoryNames())
    }

    @Test
    fun `categories can be moved`() = runTest {
        repository.initialize()

        repository.moveCategory(0, 1)

        assertEquals(listOf("Non-TV", "TV"), categoryNames())
    }

    @Test
    fun `reordering is kept in memory until saved`() = runTest {
        repository.initialize()
        val tv = state.categoriesWithApps.first { it.category.name == "TV" }.category

        repository.reorderApplication(tv, 0, 1)
        assertEquals(listOf("tv.b", "tv.a"), appsOf("TV"))
        assertEquals(listOf("tv.a", "tv.b"), database.listCategoriesWithVisibleApps()[0].applications.map { it.packageName })

        repository.saveOrderInCategory(tv)
        assertEquals(listOf("tv.b", "tv.a"), database.listCategoriesWithVisibleApps()[0].applications.map { it.packageName })
    }

    @Test
    fun `hidden apps leave their categories and come back when unhidden`() = runTest {
        repository.initialize()
        val appA = state.applications.first { it.packageName == "tv.a" }

        repository.hideApplication(appA)
        assertEquals(listOf("tv.b"), appsOf("TV"))
        assertTrue(state.applications.first { it.packageName == "tv.a" }.hidden)

        repository.unhideApplication(appA)
        assertEquals(listOf("tv.a", "tv.b"), appsOf("TV"))
    }

    @Test
    fun `apps are added at the end of a category and can be removed`() = runTest {
        repository.initialize()
        val nonTv = state.categoriesWithApps.first { it.category.name == "Non-TV" }.category
        val appA = state.applications.first { it.packageName == "tv.a" }

        repository.addToCategory(appA, nonTv)
        assertEquals(listOf("phone.c", "tv.a"), appsOf("Non-TV"))

        repository.removeFromCategory(appA, nonTv)
        assertEquals(listOf("phone.c"), appsOf("Non-TV"))
    }
}
