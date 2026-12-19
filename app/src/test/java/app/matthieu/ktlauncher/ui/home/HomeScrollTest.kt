/*
 * KTLauncher, a Kotlin port of FLauncher
 * Copyright (C) 2026  KTLauncher contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.matthieu.ktlauncher.ui.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import app.matthieu.ktlauncher.KtLauncherApp
import app.matthieu.ktlauncher.data.model.App
import app.matthieu.ktlauncher.data.model.Category
import app.matthieu.ktlauncher.data.model.CategoryType
import app.matthieu.ktlauncher.data.model.CategoryWithApps
import app.matthieu.ktlauncher.ui.LauncherViewModel
import app.matthieu.ktlauncher.ui.LocalLauncher
import app.matthieu.ktlauncher.ui.theme.KtLauncherTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The home taller than the screen: moving along a row of cards must not scroll it up and down. */
@OptIn(ExperimentalFoundationApi::class, ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w960dp-h540dp-land-notnight-xhdpi")
class HomeScrollTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `moving along a grid row keeps the list still`() = assertStill(CategoryType.GRID)

    @Test
    fun `moving along a row keeps the list still`() = assertStill(CategoryType.ROW)

    private fun assertStill(type: CategoryType) {
        showHome(type)
        val atRest = titleTop()
        compose.mainClock.autoAdvance = false
        for (key in listOf(Key.DirectionRight, Key.DirectionRight, Key.DirectionRight, Key.DirectionLeft, Key.DirectionLeft)) {
            val before = focusedId()
            compose.onNode(isFocused()).performKeyInput { pressKey(key) }
            // Every frame counts, and the next key comes before the end of the zoom: the list
            // shook while the cards were growing and shrinking.
            repeat(FRAMES_PER_KEY) {
                compose.mainClock.advanceTimeByFrame()
                assertEquals("Title moved at frame $it after $key", atRest, titleTop(), 0.01f)
            }
            assertNotEquals("The focus did not move", before, focusedId())
        }
    }

    private fun showHome(type: CategoryType) {
        // Out of touch mode, as with a remote: the cards take the focus.
        InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
        val viewModel = LauncherViewModel(ApplicationProvider.getApplicationContext<KtLauncherApp>().container)
        val firstFocus = FocusRequester()
        val categories = List(4) { id ->
            CategoryWithApps(
                Category(id = id.toLong(), name = "Category $id", type = type, order = id),
                List(10) { App(packageName = "app.$id.$it", name = "App $id $it", version = "1", banner = null, icon = null) },
            )
        }
        compose.setContent {
            KtLauncherTheme {
                CompositionLocalProvider(
                    LocalLauncher provides viewModel,
                    LocalBringIntoViewSpec provides PivotBringIntoViewSpec,
                ) {
                    // With the padding of the home: the first cards are below the place the list scrolls
                    // them to, so that it is free to move both ways.
                    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp)) {
                        items(categories, key = { it.category.id }) { item ->
                            val focus = if (item.category.id == 0L) firstFocus else null
                            // No highlight animation: it never ends, the clock would never be idle.
                            when (type) {
                                CategoryType.ROW -> CategoryRow(item, false, {}, focus)
                                CategoryType.GRID -> CategoryGrid(item, false, {}, focus)
                            }
                        }
                    }
                }
            }
        }
        compose.runOnIdle { firstFocus.requestFocus() }
        compose.waitForIdle()
    }

    private fun titleTop() = compose.onNodeWithText("Category 0").getUnclippedBoundsInRoot().top.value

    private fun focusedId() = compose.onNode(isFocused()).fetchSemanticsNode().id

    private companion object {
        /** About 100 ms, half the zoom of a card: a fast press, or a held key. */
        const val FRAMES_PER_KEY = 6
    }
}
