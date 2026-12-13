/*
 * KTLauncher, a Kotlin port of FLauncher
 * Copyright (C) 2021  Étienne Fesser
 * Copyright (C) 2026  KTLauncher contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.matthieu.ktlauncher.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.matthieu.ktlauncher.R
import app.matthieu.ktlauncher.ui.LocalLauncher
import app.matthieu.ktlauncher.ui.components.PanelButton
import app.matthieu.ktlauncher.ui.components.PanelDivider
import app.matthieu.ktlauncher.ui.components.PanelTitle
import app.matthieu.ktlauncher.ui.components.RightPanelDialog
import app.matthieu.ktlauncher.ui.components.SwitchRow
import app.matthieu.ktlauncher.ui.components.rememberInitialFocus
import app.matthieu.ktlauncher.ui.dialogs.AboutDialog

/** The pages of the settings panel. */
sealed interface SettingsRoute {
    data object Main : SettingsRoute
    data object Applications : SettingsRoute
    data object Categories : SettingsRoute
    data class Category(val id: Long) : SettingsRoute
    data object Wallpaper : SettingsRoute
    data object Gradient : SettingsRoute
    data object OnlinePhotos : SettingsRoute
}

/** Navigation inside the panel: pages are pushed, Back pops them, then closes the panel. */
class SettingsNavigator(initialRoute: SettingsRoute, private val onClose: () -> Unit) {
    val stack = mutableStateListOf(initialRoute)
    val current: SettingsRoute get() = stack.last()

    fun push(route: SettingsRoute) {
        stack.add(route)
    }

    fun pop() {
        if (stack.size > 1) stack.removeAt(stack.lastIndex) else onClose()
    }
}

/** Settings, docked on the right like FLauncher's SettingsPanel. */
@Composable
fun SettingsPanel(initialRoute: SettingsRoute, onDismiss: () -> Unit) {
    val navigator = remember { SettingsNavigator(initialRoute, onDismiss) }
    RightPanelDialog(onDismissRequest = navigator::pop, width = 350.dp) {
        BackHandler(enabled = navigator.stack.size > 1) { navigator.pop() }
        // One composition per page, so that each page requests its own initial focus.
        key(navigator.stack.size, navigator.current) {
            when (val route = navigator.current) {
                SettingsRoute.Main -> SettingsMainPage(navigator)
                SettingsRoute.Applications -> ApplicationsPage()
                SettingsRoute.Categories -> CategoriesPage(navigator)
                is SettingsRoute.Category -> CategoryPage(route.id, navigator)
                SettingsRoute.Wallpaper -> WallpaperPage(navigator)
                SettingsRoute.Gradient -> GradientPage()
                SettingsRoute.OnlinePhotos -> OnlinePhotosPage()
            }
        }
    }
}

@Composable
private fun SettingsMainPage(navigator: SettingsNavigator) {
    val launcher = LocalLauncher.current
    val settings by launcher.settings.collectAsStateWithLifecycle()
    var showAbout by remember { mutableStateOf(false) }
    Column(Modifier.verticalScroll(rememberScrollState())) {
        PanelTitle(stringResource(R.string.settings))
        PanelButton(
            Icons.Default.Apps,
            stringResource(R.string.applications),
            onClick = { navigator.push(SettingsRoute.Applications) },
            modifier = Modifier.focusRequester(rememberInitialFocus()),
        )
        PanelButton(
            Icons.Default.Category,
            stringResource(R.string.categories),
            onClick = { navigator.push(SettingsRoute.Categories) },
        )
        PanelButton(
            Icons.Outlined.Wallpaper,
            stringResource(R.string.wallpaper),
            onClick = { navigator.push(SettingsRoute.Wallpaper) },
        )
        PanelDivider()
        PanelButton(
            Icons.Outlined.Settings,
            stringResource(R.string.android_settings),
            onClick = { launcher.openAndroidSettings() },
        )
        PanelDivider()
        SwitchRow(
            title = stringResource(R.string.use_24_hour_format),
            checked = settings.use24HourTimeFormat,
            onCheckedChange = launcher::setUse24HourTimeFormat,
        )
        SwitchRow(
            title = stringResource(R.string.highlight_animation),
            checked = settings.appHighlightAnimationEnabled,
            onCheckedChange = launcher::setAppHighlightAnimationEnabled,
        )
        PanelDivider()
        PanelButton(Icons.Outlined.Info, stringResource(R.string.about), onClick = { showAbout = true })
    }
    if (showAbout) AboutDialog(onDismiss = { showAbout = false })
}
