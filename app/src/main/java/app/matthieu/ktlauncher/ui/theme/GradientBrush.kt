/*
 * KTLauncher, a Kotlin port of FLauncher
 * Copyright (C) 2021  Étienne Fesser
 * Copyright (C) 2026  KTLauncher contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.matthieu.ktlauncher.ui.theme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.RadialGradientShader
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import app.matthieu.ktlauncher.data.LauncherGradient
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Draws the gradient like Flutter did: a linear gradient runs from the left to the right edge,
 * turned by `rotation` around the centre; a radial one fills a circle of half the shortest side.
 */
fun LauncherGradient.brush(): ShaderBrush = object : ShaderBrush() {
    private val colorList = colors.map { Color(it) }

    override fun createShader(size: Size): Shader {
        val center = Offset(size.width / 2, size.height / 2)
        if (radial) {
            return RadialGradientShader(center, min(size.width, size.height) / 2, colorList, stops)
        }
        val half = Offset((size.width / 2 * cos(rotation)).toFloat(), (size.width / 2 * sin(rotation)).toFloat())
        return LinearGradientShader(center - half, center + half, colorList, stops)
    }
}
