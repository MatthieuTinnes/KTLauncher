/*
 * KTLauncher, a Kotlin port of FLauncher
 * Copyright (C) 2021  Étienne Fesser
 * Copyright (C) 2026  KTLauncher contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.matthieu.ktlauncher.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle

/** FLauncher's dark blue swatch. */
object Swatch {
    val S50 = Color(0xFF36A0FA)
    val S100 = Color(0xFF067BDE)
    val S200 = Color(0xFF045CA7)
    val S300 = Color(0xFF033662)
    val S400 = Color(0xFF022544)
    val S500 = Color(0xFF011526)
}

private val colorScheme = darkColorScheme(
    primary = Swatch.S50,
    onPrimary = Color.White,
    primaryContainer = Swatch.S200,
    onPrimaryContainer = Color.White,
    secondary = Swatch.S100,
    onSecondary = Color.White,
    background = Swatch.S400,
    onBackground = Color.White,
    surface = Swatch.S400,
    onSurface = Color.White,
    surfaceVariant = Swatch.S300,
    onSurfaceVariant = Color(0xFFDDE6F0),
    surfaceContainer = Swatch.S300,
    surfaceContainerHigh = Swatch.S300,
    surfaceContainerHighest = Swatch.S300,
    surfaceContainerLow = Swatch.S400,
    error = Color(0xFFEF5350),
)

/** Shadow of the texts drawn over the wallpaper (clock, category names). */
val WallpaperTextShadow = Shadow(color = Color.Black.copy(alpha = 0.54f), offset = Offset(1f, 1f), blurRadius = 8f)

fun TextStyle.overWallpaper(): TextStyle = copy(shadow = WallpaperTextShadow, color = Color.White)

@Composable
fun KtLauncherTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colorScheme, content = content)
}
