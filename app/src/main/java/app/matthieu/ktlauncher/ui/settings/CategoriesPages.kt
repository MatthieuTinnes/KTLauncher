/*
 * KTLauncher, a Kotlin port of FLauncher
 * Copyright (C) 2021  Étienne Fesser
 * Copyright (C) 2026  KTLauncher contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.matthieu.ktlauncher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import app.matthieu.ktlauncher.data.model.Category
import app.matthieu.ktlauncher.data.model.CategorySort
import app.matthieu.ktlauncher.data.model.CategoryType
import app.matthieu.ktlauncher.ui.LocalLauncher
import app.matthieu.ktlauncher.ui.components.ChoiceRow
import app.matthieu.ktlauncher.ui.components.FocusableSurface
import app.matthieu.ktlauncher.ui.components.PanelButton
import app.matthieu.ktlauncher.ui.components.PanelDivider
import app.matthieu.ktlauncher.ui.components.PanelIconButton
import app.matthieu.ktlauncher.ui.components.PanelTitle
import app.matthieu.ktlauncher.ui.components.rememberInitialFocus
import app.matthieu.ktlauncher.ui.dialogs.CategoryNameDialog
import app.matthieu.ktlauncher.ui.theme.Swatch

/** The categories, to reorder them, open their settings or add one. */
@Composable
fun CategoriesPage(navigator: SettingsNavigator) {
    val launcher = LocalLauncher.current
    val appsState by launcher.appsState.collectAsStateWithLifecycle()
    val categories = appsState.categoriesWithApps.map { it.category }
    var adding by remember { mutableStateOf(false) }
    // Requested once for the page: a requester remembered by "the first entry" would take the focus
    // back each time another category is moved to the top.
    val initialFocus = rememberInitialFocus()

    Column {
        PanelTitle(stringResource(R.string.categories))
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(categories, key = { _, category -> category.id }) { index, category ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(Swatch.S300, RoundedCornerShape(4.dp))
                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        category.name,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    PanelIconButton(
                        Icons.Default.ArrowUpward,
                        stringResource(R.string.move_up),
                        enabled = index > 0,
                        onClick = { launcher.moveCategory(index, index - 1) },
                    )
                    PanelIconButton(
                        Icons.Default.ArrowDownward,
                        stringResource(R.string.move_down),
                        enabled = index < categories.lastIndex,
                        onClick = { launcher.moveCategory(index, index + 1) },
                    )
                    PanelIconButton(
                        Icons.Default.Settings,
                        category.name,
                        onClick = { navigator.push(SettingsRoute.Category(category.id)) },
                        modifier = if (index == 0) Modifier.focusRequester(initialFocus) else Modifier,
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        PanelButton(
            Icons.Default.Add,
            stringResource(R.string.add_category),
            onClick = { adding = true },
            modifier = if (categories.isEmpty()) Modifier.focusRequester(initialFocus) else Modifier,
        )
    }

    if (adding) {
        CategoryNameDialog(
            initialValue = null,
            onDismiss = { adding = false },
            onSubmit = {
                launcher.addCategory(it)
                adding = false
            },
        )
    }
}

/** Settings of one category: name, sort, type, size, deletion. */
@Composable
fun CategoryPage(categoryId: Long, navigator: SettingsNavigator) {
    val launcher = LocalLauncher.current
    val appsState by launcher.appsState.collectAsStateWithLifecycle()
    val category = appsState.categoriesWithApps.firstOrNull { it.category.id == categoryId }?.category ?: return
    var renaming by remember { mutableStateOf(false) }

    Column(Modifier.verticalScroll(rememberScrollState())) {
        PanelTitle(category.name)
        FocusableSurface(
            onClick = { renaming = true },
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(rememberInitialFocus()),
        ) {
            Row(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.name), style = MaterialTheme.typography.bodyMedium)
                    Text(category.name, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.7f))
                }
                androidx.compose.material3.Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.edit))
            }
        }
        ChoiceRow(
            title = stringResource(R.string.sort),
            value = category.sort,
            options = listOf(CategorySort.ALPHABETICAL, CategorySort.MANUAL),
            label = { stringResource(if (it == CategorySort.MANUAL) R.string.sort_manual else R.string.sort_alphabetical) },
            onSelect = { launcher.setCategorySort(category, it) },
        )
        ChoiceRow(
            title = stringResource(R.string.type),
            value = category.type,
            options = listOf(CategoryType.ROW, CategoryType.GRID),
            label = { stringResource(if (it == CategoryType.ROW) R.string.type_row else R.string.type_grid) },
            onSelect = { launcher.setCategoryType(category, it) },
        )
        when (category.type) {
            CategoryType.GRID -> ChoiceRow(
                title = stringResource(R.string.columns_count),
                value = category.columnsCount,
                options = Category.COLUMNS_COUNTS,
                label = { it.toString() },
                onSelect = { launcher.setCategoryColumnsCount(category, it) },
            )

            CategoryType.ROW -> ChoiceRow(
                title = stringResource(R.string.row_height),
                value = category.rowHeight,
                options = Category.ROW_HEIGHTS,
                label = { it.toString() },
                onSelect = { launcher.setCategoryRowHeight(category, it) },
            )
        }
        PanelDivider()
        PanelButton(
            Icons.Outlined.Delete,
            stringResource(R.string.delete),
            color = MaterialTheme.colorScheme.error,
            onClick = {
                launcher.deleteCategory(category)
                navigator.pop()
            },
        )
    }

    if (renaming) {
        CategoryNameDialog(
            initialValue = category.name,
            onDismiss = { renaming = false },
            onSubmit = {
                launcher.renameCategory(category, it)
                renaming = false
            },
        )
    }
}
