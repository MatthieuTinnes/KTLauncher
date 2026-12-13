/*
 * KTLauncher, a Kotlin port of FLauncher
 * Copyright (C) 2026  KTLauncher contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.matthieu.ktlauncher.storescreenshots

import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import app.matthieu.ktlauncher.AppContainer
import app.matthieu.ktlauncher.KtLauncherApp
import app.matthieu.ktlauncher.R
import app.matthieu.ktlauncher.data.AppsRepository
import app.matthieu.ktlauncher.data.DefaultCategoryNames
import app.matthieu.ktlauncher.data.Gradients
import app.matthieu.ktlauncher.data.LauncherGradient
import app.matthieu.ktlauncher.data.local.LauncherDatabase
import app.matthieu.ktlauncher.ui.LauncherViewModel
import app.matthieu.ktlauncher.ui.LocalLauncher
import app.matthieu.ktlauncher.ui.dialogs.ApplicationInfoPanel
import app.matthieu.ktlauncher.ui.home.LauncherScreen
import app.matthieu.ktlauncher.ui.settings.SettingsPanel
import app.matthieu.ktlauncher.ui.settings.SettingsRoute
import app.matthieu.ktlauncher.ui.theme.KtLauncherTheme
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Duration
import java.util.Locale

/**
 * Writes the Play Store / F-Droid TV screenshots and feature graphic straight into
 * `fastlane/metadata/android`. Excluded from `test`; run it with
 * `./gradlew :app:testDebugUnitTest -PstoreScreenshots` (see docs/store-screenshots.md).
 *
 * It works in two passes, per language:
 * 1. the launcher's real home screen, with a settings panel open or not, fed by [FakeAppsSource],
 *    is captured full screen at the TV's 1920 x 1080 into `build/store-screens/`. The panels are
 *    dialogs, in their own windows: only a capture of the whole screen gets them;
 * 2. those captures are drawn in a TV, inside branded frames, and captured again into fastlane.
 *
 * One single test on purpose: the app container and its DataStore are process-wide singletons.
 */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StoreScreenshotsTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val app: KtLauncherApp = ApplicationProvider.getApplicationContext()

    private val record = RoborazziOptions(taskType = RoborazziTaskType.Record)
    private val metadataDir = File("../fastlane/metadata/android").canonicalFile
    private val screensDir = File("build/store-screens").canonicalFile

    @Test
    fun generate() {
        check(metadataDir.isDirectory) { "fastlane metadata not found at $metadataDir" }
        val sansRegular = extractFont("manrope_regular")
        val sansSemiBold = extractFont("manrope_semibold")
        val fonts = StoreFonts(
            sans = FontFamily(Font(sansRegular, FontWeight.Normal), Font(sansSemiBold, FontWeight.SemiBold)),
            mono = FontFamily.Monospace,
        )
        val icon = BitmapFactory.decodeFile(File(metadataDir, "en-US/images/icon.png").path).asImageBitmap()
        val repository = installFakeApps(Typeface.createFromFile(sansSemiBold))
        // A TV is driven with a remote, not touched: out of touch mode, the cards take the focus
        // and show it, as on the device.
        InstrumentationRegistry.getInstrumentation().setInTouchMode(false)

        var names: CategoryNames? = null
        for (locale in StoreLocale.entries) {
            val copy = locale.copy
            runBlocking {
                val previous = names
                if (previous == null) {
                    arrangeDemoCategories(repository, copy.categoryNames)
                } else {
                    renameDemoCategories(repository, previous, copy.categoryNames)
                }
            }
            names = copy.categoryNames

            val screens = Shot.entries.associateWith { shot -> captureScreen(locale, shot, repository) }

            render(locale, TV_QUALIFIERS) { set ->
                storeFrames(copy, screens).forEachIndexed { index, frame ->
                    set { frame(fonts, icon) }
                    settle(400)
                    capture(File(metadataDir, "${locale.folder}/images/tvScreenshots/${index + 1}.png"))
                }
            }
            render(locale, BANNER_QUALIFIERS) { set ->
                set {
                    BannerFrame(
                        copy = copy.banner,
                        appName = app.getString(R.string.app_name),
                        fonts = fonts,
                        icon = icon,
                        screen = screens.getValue(Shot.HOME),
                    )
                }
                settle(400)
                capture(File(metadataDir, "${locale.folder}/images/featureGraphic.png"))
            }
        }
    }

    /**
     * Swaps the container's apps repository for one reading [FakeAppsSource] into an in-memory
     * database: the screens then show the made-up apps instead of the (empty) Robolectric device.
     */
    private fun installFakeApps(bannerTypeface: Typeface): AppsRepository {
        val repository = AppsRepository(
            database = LauncherDatabase(app, name = null),
            source = FakeAppsSource(bannerTypeface),
            defaultCategoryNames = DefaultCategoryNames(tvApplications = "TV", nonTvApplications = "Non-TV"),
        )
        AppContainer::class.java.getDeclaredField("appsRepository").apply { isAccessible = true }
            .set(app.container, repository)
        runBlocking { repository.initialize() }
        return repository
    }

    /** One full screen of the launcher, as the TV shows it. */
    private enum class Shot(val gradient: LauncherGradient) {
        HOME(Gradients.farawayRiver),
        CATEGORY(Gradients.greatWhale),
        APP_PANEL(Gradients.africanField),
        APPLICATIONS(Gradients.burningSpring),
        GRADIENT(Gradients.teenNotebook),
        ONLINE_PHOTOS(Gradients.viciousStance),
    }

    /** What [shot] shows over the home screen: a panel, opened straight at its page. */
    @Composable
    private fun Overlay(shot: Shot, repository: AppsRepository, names: CategoryNames) {
        val state = repository.state.value
        fun category(demo: DemoCategory) = state.categoriesWithApps.first { it.category.name == demo.name(names) }.category
        when (shot) {
            Shot.HOME -> Unit
            Shot.CATEGORY -> SettingsPanel(SettingsRoute.Category(category(DemoCategory.GAMES).id), onDismiss = {})
            Shot.APP_PANEL -> ApplicationInfoPanel(
                app = state.applications.first { it.packageName == FakeApp.LUMEN.packageName },
                category = category(DemoCategory.FAVORITES),
                onDismiss = {},
            )
            Shot.APPLICATIONS -> SettingsPanel(SettingsRoute.Applications, onDismiss = {})
            Shot.GRADIENT -> SettingsPanel(SettingsRoute.Gradient, onDismiss = {})
            Shot.ONLINE_PHOTOS -> SettingsPanel(SettingsRoute.OnlinePhotos, onDismiss = {})
        }
    }

    private fun captureScreen(locale: StoreLocale, shot: Shot, repository: AppsRepository): ImageBitmap {
        runBlocking { app.container.wallpaperRepository.setGradient(shot.gradient) }
        RuntimeEnvironment.setQualifiers("${locale.qualifier}-$TV_QUALIFIERS")
        Locale.setDefault(locale.locale)
        val file = File(screensDir, "${locale.folder}/${shot.name.lowercase(Locale.ROOT)}.png")
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            var nonTvTab = ""
            scenario.onActivity { activity ->
                nonTvTab = activity.getString(R.string.non_tv_applications)
                val viewModel = ViewModelProvider(activity, LauncherViewModel.factory(app.container))[LauncherViewModel::class.java]
                activity.setContent {
                    KtLauncherTheme {
                        CompositionLocalProvider(LocalLauncher provides viewModel) {
                            LauncherScreen()
                            Overlay(shot, repository, locale.copy.categoryNames)
                        }
                    }
                }
            }
            settle(1_500)
            if (shot == Shot.APPLICATIONS) {
                // The apps without a TV version: the second tab of the page.
                compose.onNodeWithContentDescription(nonTvTab).performClick()
                settle(800)
            }
            file.parentFile?.mkdirs()
            captureScreenRoboImage(file.path, record)
        }
        return BitmapFactory.decodeFile(file.path).asImageBitmap()
    }

    private fun storeFrames(
        copy: StoreCopy,
        screens: Map<Shot, ImageBitmap>,
    ): List<@Composable (StoreFonts, ImageBitmap) -> Unit> {
        fun feature(feature: FeatureCopy, backdrop: Backdrop, shot: Shot): @Composable (StoreFonts, ImageBitmap) -> Unit =
            { fonts, _ -> FeatureFrame(feature, backdrop, fonts, screens.getValue(shot)) }
        return listOf(
            feature(copy.home, Backdrop.INK, Shot.HOME),
            feature(copy.categories, Backdrop.LIGHT, Shot.CATEGORY),
            feature(copy.appPanel, Backdrop.INK, Shot.APP_PANEL),
            feature(copy.applications, Backdrop.LIGHT, Shot.APPLICATIONS),
            feature(copy.gradients, Backdrop.INK, Shot.GRADIENT),
            feature(copy.onlinePhotos, Backdrop.LIGHT, Shot.ONLINE_PHOTOS),
            { fonts, icon -> ClosingFrame(copy.closing, fonts, icon) },
        )
    }

    /**
     * Launches a fresh activity under [qualifiers] (locale, size, density) and hands [block] a
     * setter that swaps the whole content, so every frame starts from a new composition.
     */
    private fun render(locale: StoreLocale, qualifiers: String, block: ((@Composable () -> Unit) -> Unit) -> Unit) {
        RuntimeEnvironment.setQualifiers("${locale.qualifier}-$qualifiers")
        Locale.setDefault(locale.locale)
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            var current by mutableStateOf<Pair<Int, @Composable () -> Unit>?>(null)
            scenario.onActivity { activity ->
                activity.setContent { current?.let { (id, content) -> key(id) { content() } } }
            }
            var counter = 0
            block { content ->
                scenario.onActivity { current = ++counter to content }
            }
        }
    }

    private fun capture(file: File) {
        file.parentFile?.mkdirs()
        compose.onRoot().captureRoboImage(file.path, record)
    }

    /**
     * Lets real time pass for the database writes (IO threads) while advancing the main looper
     * and Compose clock for everything else.
     */
    private fun settle(ms: Long) {
        val end = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < end) {
            Thread.sleep(STEP_MS)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(STEP_MS))
            compose.waitForIdle()
        }
    }

    private fun extractFont(name: String): File {
        val file = File.createTempFile(name, ".ttf").apply { deleteOnExit() }
        checkNotNull(javaClass.getResourceAsStream("/store-fonts/$name.ttf")) { "Missing font $name" }
            .use { input -> file.outputStream().use(input::copyTo) }
        return file
    }

    private enum class StoreLocale(val qualifier: String, val locale: Locale, val folder: String, val copy: StoreCopy) {
        FRENCH("fr-rFR", Locale.FRANCE, "fr-FR", FrenchCopy),
        ENGLISH("en-rUS", Locale.US, "en-US", EnglishCopy),
    }

    private companion object {
        /** A 1080p TV: 960 x 540 dp at xhdpi, the usual Android TV configuration. */
        const val TV_QUALIFIERS = "w960dp-h540dp-land-notnight-xhdpi"

        /** The 1024 x 500 feature graphic. */
        const val BANNER_QUALIFIERS = "w512dp-h250dp-land-notnight-xhdpi"
        const val STEP_MS = 50L
    }
}
