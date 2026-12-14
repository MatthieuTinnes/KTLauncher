/*
 * KTLauncher, a Kotlin port of FLauncher
 * Copyright (C) 2021  Étienne Fesser
 * Copyright (C) 2026  KTLauncher contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.matthieu.ktlauncher.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.matthieu.ktlauncher.R
import app.matthieu.ktlauncher.data.model.App
import app.matthieu.ktlauncher.ui.LocalLauncher
import app.matthieu.ktlauncher.ui.components.PanelDivider
import app.matthieu.ktlauncher.ui.components.PanelIconButton
import app.matthieu.ktlauncher.ui.components.RestoreFocusWith
import app.matthieu.ktlauncher.ui.components.rememberListFocusMemory
import app.matthieu.ktlauncher.ui.components.rememberInitialFocus
import app.matthieu.ktlauncher.ui.dialogs.AddToCategoryDialog
import app.matthieu.ktlauncher.ui.dialogs.ApplicationInfoPanel
import app.matthieu.ktlauncher.ui.home.rememberImage
import app.matthieu.ktlauncher.ui.theme.Swatch

private enum class AppsTab(val title: Int) {
    TV(R.string.tv_applications),
    NON_TV(R.string.non_tv_applications),
    HIDDEN(R.string.hidden_applications),
}

/** Every app, in three tabs: TV apps, non-TV apps and hidden apps. */
@Composable
fun ApplicationsPage() {
    val launcher = LocalLauncher.current
    val appsState by launcher.appsState.collectAsStateWithLifecycle()
    var tabIndex by rememberSaveable { mutableIntStateOf(0) }
    val tab = AppsTab.entries[tabIndex]
    val apps = appsState.applications.filter {
        when (tab) {
            AppsTab.TV -> !it.sideloaded && !it.hidden
            AppsTab.NON_TV -> it.sideloaded && !it.hidden
            AppsTab.HIDDEN -> it.hidden
        }
    }
    var infoApp by remember { mutableStateOf<App?>(null) }
    var addApp by remember { mutableStateOf<App?>(null) }
    // Hiding (or unhiding) an app removes its entry, which had the focus: give it to the next one.
    val focusMemory = rememberListFocusMemory { group -> if (group == tab) apps.map { it.packageName } else null }
    RestoreFocusWith(focusMemory)

    Column {
        Text(
            stringResource(tab.title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        PanelDivider()
        SecondaryTabRow(selectedTabIndex = tabIndex, containerColor = Color.Transparent, contentColor = Color.White) {
            val icons = listOf(Icons.Default.Tv, Icons.Default.Android, Icons.Outlined.VisibilityOff)
            AppsTab.entries.forEachIndexed { index, entry ->
                Tab(
                    selected = index == tabIndex,
                    onClick = { tabIndex = index },
                    icon = { Icon(icons[index], contentDescription = stringResource(entry.title)) },
                    modifier = if (index == 0) Modifier.focusRequester(rememberInitialFocus()) else Modifier,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            itemsIndexed(apps, key = { _, app -> app.packageName }) { index, app ->
                AppListEntry(
                    app,
                    onAdd = { addApp = app },
                    onInfo = { infoApp = app },
                    modifier = focusMemory.track(tab, index),
                    infoModifier = Modifier.focusRequester(focusMemory.requester(app.packageName)),
                )
            }
        }
    }

    infoApp?.let { ApplicationInfoPanel(app = it, category = null, onDismiss = { infoApp = null }) }
    addApp?.let { AddToCategoryDialog(app = it, onDismiss = { addApp = null }) }
}

@Composable
private fun AppListEntry(
    app: App,
    onAdd: () -> Unit,
    onInfo: () -> Unit,
    modifier: Modifier = Modifier,
    infoModifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .background(Swatch.S300, RoundedCornerShape(4.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        rememberImage(app.icon)?.let { Image(it, contentDescription = null, modifier = Modifier.size(48.dp)) }
        Spacer(Modifier.width(8.dp))
        Text(
            app.name,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (!app.hidden) {
            PanelIconButton(Icons.Outlined.AddBox, stringResource(R.string.add_to_category), onClick = onAdd)
        }
        PanelIconButton(Icons.Outlined.Info, stringResource(R.string.app_info), onClick = onInfo, modifier = infoModifier)
    }
}
