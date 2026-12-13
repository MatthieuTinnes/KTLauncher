/*
 * KTLauncher, a Kotlin port of FLauncher
 * Copyright (C) 2021  Étienne Fesser
 * Copyright (C) 2026  KTLauncher contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.matthieu.ktlauncher.data

import kotlin.math.PI

/**
 * A background gradient. [rotation] (radians, clockwise) turns a linear gradient that otherwise
 * runs from the left edge to the right edge; radial gradients start from the centre.
 */
data class LauncherGradient(
    val uuid: String,
    val name: String,
    val colors: List<Long>,
    val radial: Boolean = false,
    val rotation: Double = 0.0,
    val stops: List<Float>? = null,
)

/** The gradients of FLauncher, with the same identifiers. */
object Gradients {
    val greatWhale = LauncherGradient(
        "8bbdc190-ff6c-496e-8033-3c217e78da36", "Great Whale", listOf(0xFF6991C7, 0xFFA3BDED), rotation = 5.6,
    )
    val viciousStance = LauncherGradient(
        "e89f29f3-a0a3-4ee6-a363-5e9df2a124fd", "Vicious Stance", listOf(0xFF29323C, 0xFF485563), rotation = 1.6,
    )
    val teenNotebook = LauncherGradient(
        "027e7848-104c-42eb-94ce-d25762d426c1", "Teen Notebook", listOf(0xFF9795F0, 0xFFFBC8D4), rotation = PI / 2,
    )
    val oldHat = LauncherGradient(
        "8458ae14-7a5a-461d-bb14-154a04a9f6d2", "Old Hat", listOf(0xFFFCB69F, 0xFFFFECD2), radial = true,
    )
    val burningSpring = LauncherGradient(
        "57801094-a300-4626-8512-ec366d7d9c59", "Burning Spring", listOf(0xFF71DDA6, 0xFF70B2BC), radial = true,
    )
    val desertHump = LauncherGradient(
        "34acee0a-788f-41ea-8d3c-3b7c02ea7b52", "Desert Hump", listOf(0xFFC79081, 0xFFDFA579), rotation = PI / 2,
    )
    val farawayRiver = LauncherGradient(
        "7d34faa2-104a-49b7-bea5-ad48f4ccbd9c", "Faraway River", listOf(0xFF6E45E2, 0xFF88D3CE), rotation = 7.5,
    )
    val saintPetersburg = LauncherGradient(
        "1312c885-af8a-4904-a2cb-f3afa05cdd20", "Saint Petersburg", listOf(0xFFF5F7FA, 0xFFC3CFE2), rotation = 7.0,
    )
    val africanField = LauncherGradient(
        "7e1c12aa-3769-4474-957a-e08ef98a93c2", "African Field", listOf(0xFFFF6B95, 0xFFFFC796), rotation = 2.3,
    )
    val grassShampoo = LauncherGradient(
        "b9041b0b-22e3-43a1-a323-3d851f20464d",
        "Grass Shampoo",
        listOf(0xFF39F3BB, 0xFF90F9C4, 0xFFDFFFCD),
        rotation = 5.5,
        stops = listOf(0f, 0.47f, 1f),
    )

    val all = listOf(
        greatWhale, viciousStance, teenNotebook, oldHat, burningSpring,
        desertHump, farawayRiver, saintPetersburg, africanField, grassShampoo,
    )

    val default = greatWhale

    fun byUuid(uuid: String?): LauncherGradient = all.firstOrNull { it.uuid == uuid } ?: default
}
