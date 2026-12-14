/*
 * KTLauncher, a Kotlin port of FLauncher
 * Copyright (C) 2021  Étienne Fesser
 * Copyright (C) 2026  KTLauncher contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.matthieu.ktlauncher.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import app.matthieu.ktlauncher.R
import app.matthieu.ktlauncher.data.model.CategoryWithApps
import app.matthieu.ktlauncher.ui.LocalLauncher
import app.matthieu.ktlauncher.ui.components.FocusableSurface
import app.matthieu.ktlauncher.ui.components.ListFocusMemory
import app.matthieu.ktlauncher.ui.theme.Swatch
import app.matthieu.ktlauncher.ui.theme.overWallpaper

private val CardSpacing = 16.dp

@Composable
fun CategoryTitle(name: String) {
    Text(
        name,
        style = MaterialTheme.typography.titleLarge.overWallpaper(),
        modifier = Modifier.padding(start = 16.dp, bottom = 8.dp),
    )
}

/** A category shown as a horizontal row of cards. Port of FLauncher's CategoryRow. */
@Composable
fun CategoryRow(
    categoryWithApps: CategoryWithApps,
    highlightAnimation: Boolean,
    onOpenCategories: () -> Unit,
    firstFocus: FocusRequester?,
    focusMemory: ListFocusMemory? = null,
) {
    val launcher = LocalLauncher.current
    val (category, apps) = categoryWithApps
    Column {
        CategoryTitle(category.name)
        if (apps.isEmpty()) {
            EmptyCategory(onOpenCategories, firstFocus)
            return@Column
        }
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .height(category.rowHeight.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(CardSpacing),
        ) {
            itemsIndexed(apps, key = { _, app -> app.packageName }) { index, app ->
                AppCard(
                    app = app,
                    category = category,
                    index = index,
                    highlightAnimation = highlightAnimation,
                    onMove = { direction ->
                        rowMoveTarget(index, apps.size, direction)
                            ?.let { launcher.reorderApplication(category, index, it) }
                    },
                    onMoveEnd = { launcher.saveOrderInCategory(category) },
                    focusRequester = if (index == 0) firstFocus else null,
                    modifier = Modifier
                        .fillMaxHeight()
                        .aspectRatio(16f / 9f, matchHeightConstraintsFirst = true)
                        .keepInRow(isFirst = index == 0, isLast = index == apps.lastIndex)
                        .rememberFocus(focusMemory, category.id, index, app.packageName),
                )
            }
        }
    }
}

/** A category shown as a grid of cards. Port of FLauncher's AppsGrid. */
@Composable
fun CategoryGrid(
    categoryWithApps: CategoryWithApps,
    highlightAnimation: Boolean,
    onOpenCategories: () -> Unit,
    firstFocus: FocusRequester?,
    focusMemory: ListFocusMemory? = null,
) {
    val launcher = LocalLauncher.current
    val (category, apps) = categoryWithApps
    Column {
        CategoryTitle(category.name)
        if (apps.isEmpty()) {
            EmptyCategory(onOpenCategories, firstFocus)
            return@Column
        }
        val columns = category.columnsCount.coerceAtLeast(1)
        // A single layout parent: a moved card keeps its state (and the focus) across rows.
        Layout(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            content = {
                apps.forEachIndexed { index, app ->
                    key(app.packageName) {
                        AppCard(
                            app = app,
                            category = category,
                            index = index,
                            highlightAnimation = highlightAnimation,
                            onMove = { direction ->
                                gridMoveTarget(index, apps.size, columns, direction)
                                    ?.let { launcher.reorderApplication(category, index, it) }
                            },
                            onMoveEnd = { launcher.saveOrderInCategory(category) },
                            focusRequester = if (index == 0) firstFocus else null,
                            modifier = Modifier
                                .keepInRow(
                                    isFirst = index % columns == 0,
                                    isLast = index % columns == columns - 1 || index == apps.lastIndex,
                                )
                                .rememberFocus(focusMemory, category.id, index, app.packageName),
                        )
                    }
                }
            },
        ) { measurables, constraints ->
            val spacing = CardSpacing.roundToPx()
            val cellWidth = ((constraints.maxWidth - spacing * (columns - 1)) / columns).coerceAtLeast(0)
            val cellHeight = cellWidth * 9 / 16
            val placeables = measurables.map { it.measure(Constraints.fixed(cellWidth, cellHeight)) }
            val rows = (placeables.size + columns - 1) / columns
            val height = (rows * cellHeight + (rows - 1).coerceAtLeast(0) * spacing)
            layout(constraints.maxWidth, height) {
                placeables.forEachIndexed { index, placeable ->
                    placeable.place(
                        x = (index % columns) * (cellWidth + spacing),
                        y = (index / columns) * (cellHeight + spacing),
                    )
                }
            }
        }
    }
}

/**
 * Left and right never leave the row: at its ends they do nothing instead of jumping to a card
 * of another category (FLauncher's row-by-row traversal policy).
 */
private fun Modifier.keepInRow(isFirst: Boolean, isLast: Boolean) = focusProperties {
    if (isFirst) left = FocusRequester.Cancel
    if (isLast) right = FocusRequester.Cancel
}

/** Key of the card of an app in a category, for the [ListFocusMemory] of the home. */
fun cardKey(categoryId: Long, packageName: String): String = "$categoryId/$packageName"

private fun Modifier.rememberFocus(memory: ListFocusMemory?, categoryId: Long, index: Int, packageName: String) =
    if (memory == null) {
        this
    } else {
        this
            .then(memory.track(categoryId, index))
            .focusRequester(memory.requester(cardKey(categoryId, packageName)))
    }

@Composable
private fun EmptyCategory(onOpenCategories: () -> Unit, firstFocus: FocusRequester?) {
    Box(
        Modifier
            .height(110.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        FocusableSurface(
            onClick = onOpenCategories,
            color = Swatch.S300,
            focusedBorder = true,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .fillMaxHeight()
                .aspectRatio(16f / 9f, matchHeightConstraintsFirst = true)
                .then(if (firstFocus != null) Modifier.focusRequester(firstFocus) else Modifier),
        ) {
            Text(
                stringResource(R.string.category_empty),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(8.dp),
            )
        }
    }
}
