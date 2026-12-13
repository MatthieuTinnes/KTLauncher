/*
 * KTLauncher, a Kotlin port of FLauncher
 * Copyright (C) 2021  Étienne Fesser
 * Copyright (C) 2026  KTLauncher contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.matthieu.ktlauncher.ui.dialogs

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.matthieu.ktlauncher.R
import app.matthieu.ktlauncher.data.model.App
import app.matthieu.ktlauncher.data.model.Category
import app.matthieu.ktlauncher.data.model.CategorySort
import app.matthieu.ktlauncher.ui.LocalLauncher
import app.matthieu.ktlauncher.ui.components.PanelButton
import app.matthieu.ktlauncher.ui.components.PanelDivider
import app.matthieu.ktlauncher.ui.components.RightPanelDialog
import app.matthieu.ktlauncher.ui.components.rememberInitialFocus
import app.matthieu.ktlauncher.ui.home.rememberImage

/**
 * The actions on an app: open, reorder, hide, remove from its category, app info, uninstall.
 * [category] is null when opened from the applications list of the settings.
 */
@Composable
fun ApplicationInfoPanel(
    app: App,
    category: Category?,
    onDismiss: () -> Unit,
    onReorder: () -> Unit = {},
) {
    val launcher = LocalLauncher.current
    RightPanelDialog(onDismissRequest = onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                rememberImage(app.icon)?.let { Image(it, contentDescription = null, modifier = Modifier.size(50.dp)) }
                Spacer(Modifier.width(8.dp))
                Text(
                    app.name,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(app.packageName, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("v${app.version}", style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            PanelDivider()
            PanelButton(
                Icons.AutoMirrored.Filled.OpenInNew,
                stringResource(R.string.open),
                onClick = {
                    launcher.launchApp(app)
                    onDismiss()
                },
                modifier = Modifier.focusRequester(rememberInitialFocus()),
            )
            if (category?.sort == CategorySort.MANUAL) {
                PanelButton(Icons.Default.OpenWith, stringResource(R.string.reorder), onClick = onReorder)
            }
            PanelButton(
                if (app.hidden) Icons.Default.Visibility else Icons.Outlined.VisibilityOff,
                stringResource(if (app.hidden) R.string.unhide else R.string.hide),
                onClick = {
                    if (app.hidden) launcher.unhideApplication(app) else launcher.hideApplication(app)
                    onDismiss()
                },
            )
            if (category != null) {
                PanelButton(
                    Icons.Outlined.DeleteSweep,
                    stringResource(R.string.remove_from, category.name),
                    onClick = {
                        launcher.removeFromCategory(app, category)
                        onDismiss()
                    },
                )
            }
            PanelDivider()
            PanelButton(Icons.Outlined.Info, stringResource(R.string.app_info), onClick = { launcher.openAppInfo(app) })
            PanelButton(
                Icons.Outlined.Delete,
                stringResource(R.string.uninstall),
                onClick = {
                    launcher.uninstallApp(app)
                    onDismiss()
                },
            )
        }
    }
}
