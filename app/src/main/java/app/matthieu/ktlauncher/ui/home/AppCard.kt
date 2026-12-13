/*
 * KTLauncher, a Kotlin port of FLauncher
 * Copyright (C) 2021  Étienne Fesser
 * Copyright (C) 2026  KTLauncher contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.matthieu.ktlauncher.ui.home

import android.graphics.BitmapFactory
import android.view.KeyEvent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.matthieu.ktlauncher.data.model.App
import app.matthieu.ktlauncher.data.model.Category
import app.matthieu.ktlauncher.ui.LocalLauncher
import app.matthieu.ktlauncher.ui.dialogs.ApplicationInfoPanel
import app.matthieu.ktlauncher.ui.theme.Swatch

private val CardShape = RoundedCornerShape(8.dp)

/**
 * An app on the home screen: its banner, or its icon and name. Enter opens it, holding Enter
 * opens its panel; in "reorder" mode the arrows move it and Enter (or Back) drops it.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppCard(
    app: App,
    category: Category,
    index: Int,
    onMove: (MoveDirection) -> Unit,
    onMoveEnd: () -> Unit,
    highlightAnimation: Boolean,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
) {
    val launcher = LocalLauncher.current
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    var moving by rememberSaveable { mutableStateOf(false) }
    var showPanel by remember { mutableStateOf(false) }
    // A validation key went down on this card: its release (or holding it) is ours.
    var keyDown by remember { mutableStateOf(false) }
    val bringIntoView = remember { BringIntoViewRequester() }
    val ownFocusRequester = remember { FocusRequester() }
    val requester = focusRequester ?: ownFocusRequester

    // Keep the moved card focused and visible while it travels through the list.
    LaunchedEffect(index, moving) {
        if (moving) {
            runCatching { requester.requestFocus() }
            bringIntoView.bringIntoView()
        }
    }

    val scale by animateFloatAsState(if (focused && !moving) 1.1f else 1f, tween(200), label = "scale")
    val dim by animateFloatAsState(if (focused) 0f else 0.10f, tween(200), label = "dim")

    fun endMove() {
        moving = false
        onMoveEnd()
    }

    Box(
        modifier
            .zIndex(if (focused) 1f else 0f)
            .bringIntoViewRequester(bringIntoView)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(if (focused) 16.dp else 0.dp, CardShape, clip = false)
            .background(Swatch.S300, CardShape)
            .focusRequester(requester)
            .onPreviewKeyEvent { event ->
                val native = event.nativeKeyEvent
                when {
                    native.keyCode in VALIDATION_KEYS -> {
                        when (native.action) {
                            KeyEvent.ACTION_DOWN -> {
                                if (native.repeatCount == 0) {
                                    keyDown = true
                                } else if (keyDown &&
                                    (native.isLongPress || native.eventTime - native.downTime >= LONG_PRESS_MILLIS)
                                ) {
                                    keyDown = false
                                    if (!moving) showPanel = true
                                }
                            }

                            KeyEvent.ACTION_UP -> if (keyDown) {
                                keyDown = false
                                if (moving) endMove() else launcher.launchApp(app)
                            }
                        }
                        true
                    }

                    moving -> {
                        if (native.action == KeyEvent.ACTION_DOWN) {
                            moveDirectionOf(native.keyCode)?.let(onMove)
                        } else if (native.action == KeyEvent.ACTION_UP && native.keyCode == KeyEvent.KEYCODE_BACK) {
                            endMove()
                        }
                        true
                    }

                    else -> false
                }
            }
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = { if (moving) endMove() else launcher.launchApp(app) },
                onLongClick = { if (!moving) showPanel = true },
            ),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .clipToCard(),
        ) {
            CardContent(app)
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = dim)),
            )
            if (moving) MoveArrows()
        }
        if (focused && highlightAnimation) HighlightBorder() else if (focused) StaticBorder()
    }

    if (showPanel) {
        ApplicationInfoPanel(
            app = app,
            category = category,
            onDismiss = { showPanel = false },
            onReorder = {
                showPanel = false
                moving = true
            },
        )
    }
}

private fun Modifier.clipToCard() = this.then(Modifier.graphicsLayer { shape = CardShape; clip = true })

@Composable
private fun CardContent(app: App) {
    val banner = rememberImage(app.banner)
    if (banner != null) {
        Image(banner, contentDescription = app.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        return
    }
    val icon = rememberImage(app.icon)
    Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Image(
                icon,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .weight(2f)
                    .fillMaxHeight(),
            )
        }
        Text(
            app.name,
            style = MaterialTheme.typography.bodySmall,
            color = Color.White,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(3f)
                .padding(start = 8.dp),
        )
    }
}

/** Decodes PNG bytes once per content. */
@Composable
fun rememberImage(bytes: ByteArray?): ImageBitmap? = remember(bytes?.contentHashCode(), bytes?.size) {
    bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }
}

/** White border fading through greys, FLauncher's highlight animation. */
@Composable
private fun BoxScope.HighlightBorder() {
    val transition = rememberInfiniteTransition(label = "highlight")
    val value by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "highlightValue",
    )
    val lastColor = remember { longArrayOf(0xFFFFFFFF) }
    Box(
        Modifier
            .matchParentSize()
            .drawWithContent {
                lastColor[0] = computeBorderColor(value.coerceIn(0f, 1f), lastColor[0])
                drawBorder(Color(lastColor[0]))
            },
    )
}

@Composable
private fun BoxScope.StaticBorder() {
    Box(Modifier.matchParentSize().drawWithContent { drawBorder(Color.White) })
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawBorder(color: Color) {
    val width = 3.dp.toPx()
    drawRoundRect(
        color = color,
        topLeft = androidx.compose.ui.geometry.Offset(width / 2, width / 2),
        size = androidx.compose.ui.geometry.Size(size.width - width, size.height - width),
        cornerRadius = CornerRadius(8.dp.toPx()),
        style = Stroke(width),
    )
}

@Composable
private fun BoxScope.MoveArrows() {
    Arrow(Alignment.CenterStart, Icons.AutoMirrored.Filled.KeyboardArrowLeft)
    Arrow(Alignment.TopCenter, Icons.Default.KeyboardArrowUp)
    Arrow(Alignment.BottomCenter, Icons.Default.KeyboardArrowDown)
    Arrow(Alignment.CenterEnd, Icons.AutoMirrored.Filled.KeyboardArrowRight)
}

@Composable
private fun BoxScope.Arrow(alignment: Alignment, icon: ImageVector) {
    Icon(
        icon,
        contentDescription = null,
        tint = Color.White,
        modifier = Modifier
            .align(alignment)
            .padding(4.dp)
            .background(Swatch.S500.copy(alpha = 0.8f), CircleShape)
            .size(16.dp),
    )
}
