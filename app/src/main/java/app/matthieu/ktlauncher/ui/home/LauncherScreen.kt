/*
 * KTLauncher, a Kotlin port of FLauncher
 * Copyright (C) 2021  Étienne Fesser
 * Copyright (C) 2026  KTLauncher contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.matthieu.ktlauncher.ui.home

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.matthieu.ktlauncher.R
import app.matthieu.ktlauncher.data.Gradients
import app.matthieu.ktlauncher.data.model.CategoryType
import app.matthieu.ktlauncher.ui.LocalLauncher
import app.matthieu.ktlauncher.ui.components.FocusableSurface
import app.matthieu.ktlauncher.ui.components.keepFocus
import app.matthieu.ktlauncher.ui.components.rememberListFocusMemory
import app.matthieu.ktlauncher.ui.settings.SettingsPanel
import app.matthieu.ktlauncher.ui.settings.SettingsRoute
import app.matthieu.ktlauncher.ui.theme.brush
import app.matthieu.ktlauncher.ui.theme.overWallpaper
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The home screen: wallpaper, clock, settings button and the categories. Port of FLauncher. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LauncherScreen() {
    val launcher = LocalLauncher.current
    val appsState by launcher.appsState.collectAsStateWithLifecycle()
    val settings by launcher.settings.collectAsStateWithLifecycle()
    val wallpaper by launcher.wallpaper.collectAsStateWithLifecycle()
    var settingsRoute by remember { mutableStateOf<SettingsRoute?>(null) }
    val activity = LocalContext.current as? Activity

    // Back on the home screen: start the screensaver when we are the home app, else leave.
    BackHandler {
        if (launcher.isDefaultLauncher()) launcher.startAmbientMode() else activity?.finish()
    }

    Box(Modifier.fillMaxSize()) {
        val bitmap = wallpaper
        if (bitmap != null) {
            val image = remember(bitmap) { bitmap.asImageBitmap() }
            Image(image, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            val gradient = Gradients.byUuid(settings.gradientUuid)
            val brush = remember(gradient) { gradient.brush() }
            Box(
                Modifier
                    .fillMaxSize()
                    .background(brush),
            )
        }

        // Hiding an app, or removing it from its category, removes its card, which had the focus:
        // give the focus to the card that takes its place, else to the first one.
        val firstFocus = remember { FocusRequester() }
        val focusMemory = rememberListFocusMemory { group ->
            appsState.categoriesWithApps.firstOrNull { it.category.id == group }
                ?.let { item -> item.applications.map { cardKey(item.category.id, it.packageName) } }
        }
        Column(
            Modifier
                .fillMaxSize()
                .keepFocus(focusMemory, fallback = { firstFocus.requestFocus() }),
        ) {
            TopBar(
                use24HourTimeFormat = settings.use24HourTimeFormat,
                onOpenQuickSettings = { launcher.openQuickSettings() },
                onOpenSettings = { settingsRoute = SettingsRoute.Main },
            )
            if (!appsState.initialized) {
                Loading()
            } else {
                LaunchedEffect(Unit) {
                    withFrameNanos { }
                    runCatching { firstFocus.requestFocus() }
                }
                CompositionLocalProvider(LocalBringIntoViewSpec provides PivotBringIntoViewSpec) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 32.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        itemsIndexed(appsState.categoriesWithApps, key = { _, item -> item.category.id }) { index, item ->
                            val focus = if (index == 0) firstFocus else null
                            val openCategories = { settingsRoute = SettingsRoute.Categories }
                            when (item.category.type) {
                                CategoryType.ROW ->
                                    CategoryRow(item, settings.appHighlightAnimationEnabled, openCategories, focus, focusMemory)

                                CategoryType.GRID ->
                                    CategoryGrid(item, settings.appHighlightAnimationEnabled, openCategories, focus, focusMemory)
                            }
                        }
                    }
                }
            }
        }
    }

    settingsRoute?.let { route ->
        SettingsPanel(initialRoute = route, onDismiss = { settingsRoute = null })
    }
}

/**
 * Scrolls so that the focused card sits near the top (or the left) of the list, as FLauncher's
 * `EnsureVisible(alignment: 0.1)` did, instead of the minimal scroll of Compose.
 */
@OptIn(ExperimentalFoundationApi::class)
internal val PivotBringIntoViewSpec = object : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        val target = containerSize * 0.1f
        // Too big to fit after the pivot: show its start.
        return if (size > containerSize - target) offset else offset - target
    }
}

@Composable
private fun TopBar(use24HourTimeFormat: Boolean, onOpenQuickSettings: () -> Unit, onOpenSettings: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 16.dp, end = 32.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(Modifier.weight(1f))
        TopBarButton(Icons.Outlined.Tune, stringResource(R.string.quick_settings), onOpenQuickSettings)
        Spacer(Modifier.width(8.dp))
        TopBarButton(Icons.Outlined.Settings, stringResource(R.string.settings), onOpenSettings)
        Spacer(Modifier.width(16.dp))
        Clock(use24HourTimeFormat)
    }
}

@Composable
private fun TopBarButton(icon: ImageVector, contentDescription: String, onClick: () -> Unit) {
    FocusableSurface(onClick = onClick, shape = CircleShape) {
        Icon(
            icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier
                .padding(4.dp)
                .shadow(0.dp)
                .size(24.dp),
        )
    }
}

@Composable
private fun Clock(use24HourTimeFormat: Boolean) {
    val now by produceState(LocalTime.now()) {
        while (true) {
            value = LocalTime.now()
            delay(1_000L - System.currentTimeMillis() % 1_000L)
        }
    }
    val formatter = remember(use24HourTimeFormat) {
        DateTimeFormatter.ofPattern(if (use24HourTimeFormat) "HH:mm" else "h:mm a", Locale.getDefault())
    }
    Text(now.format(formatter), style = MaterialTheme.typography.titleLarge.overWallpaper())
}

@Composable
private fun Loading() {
    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator(color = Color.White)
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.loading), style = MaterialTheme.typography.titleLarge.overWallpaper())
    }
}
