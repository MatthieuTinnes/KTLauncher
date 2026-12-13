/*
 * KTLauncher, a Kotlin port of FLauncher
 * Copyright (C) 2021  Étienne Fesser
 * Copyright (C) 2026  KTLauncher contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.matthieu.ktlauncher.ui.home

import android.view.KeyEvent
import kotlin.math.min
import kotlin.math.roundToInt

enum class MoveDirection { LEFT, UP, RIGHT, DOWN }

/** Keys that open an app, and open its panel when held. */
val VALIDATION_KEYS = setOf(
    KeyEvent.KEYCODE_DPAD_CENTER,
    KeyEvent.KEYCODE_ENTER,
    KeyEvent.KEYCODE_NUMPAD_ENTER,
    KeyEvent.KEYCODE_BUTTON_A,
)

/** How long a validation key must be held to open the app panel. */
const val LONG_PRESS_MILLIS = 500L

fun moveDirectionOf(keyCode: Int): MoveDirection? = when (keyCode) {
    KeyEvent.KEYCODE_DPAD_LEFT -> MoveDirection.LEFT
    KeyEvent.KEYCODE_DPAD_UP -> MoveDirection.UP
    KeyEvent.KEYCODE_DPAD_RIGHT -> MoveDirection.RIGHT
    KeyEvent.KEYCODE_DPAD_DOWN -> MoveDirection.DOWN
    else -> null
}

/** New index of the app at [index] of a row moved in [direction], or null if it cannot move. */
fun rowMoveTarget(index: Int, size: Int, direction: MoveDirection): Int? = when (direction) {
    MoveDirection.RIGHT -> if (index < size - 1) index + 1 else null
    MoveDirection.LEFT -> if (index > 0) index - 1 else null
    MoveDirection.UP, MoveDirection.DOWN -> null
}

/** New index of the app at [index] of a grid of [columns] columns moved in [direction]. */
fun gridMoveTarget(index: Int, size: Int, columns: Int, direction: MoveDirection): Int? {
    val currentRow = index / columns
    val lastRow = (size - 1) / columns
    return when (direction) {
        MoveDirection.UP -> if (currentRow > 0) index - columns else null
        MoveDirection.DOWN -> if (currentRow < lastRow) min(index + columns, size - 1) else null
        MoveDirection.LEFT, MoveDirection.RIGHT -> rowMoveTarget(index, size, direction)
    }
}

private val GREYS = mapOf(
    100 to 0xFFF5F5F5,
    200 to 0xFFEEEEEE,
    300 to 0xFFE0E0E0,
    400 to 0xFFBDBDBD,
    500 to 0xFF9E9E9E,
    600 to 0xFF757575,
    700 to 0xFF616161,
    800 to 0xFF424242,
    900 to 0xFF212121,
)

/**
 * Colour of the focused card's border for an animation [value] in [0, 1]: white, then steps of
 * Material grey; [default] when no grey matches (at the very end of the animation).
 */
fun computeBorderColor(value: Float, default: Long): Long {
    require(value in 0f..1f) { "value must be in [0, 1]: $value" }
    val step = (value * 10).roundToInt() * 100
    return if (step == 0) 0xFFFFFFFF else GREYS[step] ?: default
}
