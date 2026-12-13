package app.matthieu.ktlauncher.ui.home

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CardLogicTest {

    @Test
    fun `row moves left and right within bounds`() {
        assertEquals(1, rowMoveTarget(0, 3, MoveDirection.RIGHT))
        assertNull(rowMoveTarget(2, 3, MoveDirection.RIGHT))
        assertEquals(1, rowMoveTarget(2, 3, MoveDirection.LEFT))
        assertNull(rowMoveTarget(0, 3, MoveDirection.LEFT))
    }

    @Test
    fun `row ignores up and down`() {
        assertNull(rowMoveTarget(1, 3, MoveDirection.UP))
        assertNull(rowMoveTarget(1, 3, MoveDirection.DOWN))
    }

    @Test
    fun `grid moves up and down by a row`() {
        // 3 columns, 8 apps: rows [0 1 2] [3 4 5] [6 7]
        assertEquals(1, gridMoveTarget(4, 8, 3, MoveDirection.UP))
        assertNull(gridMoveTarget(1, 8, 3, MoveDirection.UP))
        assertEquals(4, gridMoveTarget(1, 8, 3, MoveDirection.DOWN))
        assertNull(gridMoveTarget(6, 8, 3, MoveDirection.DOWN))
    }

    @Test
    fun `grid moving down into a shorter last row lands on the last app`() {
        assertEquals(7, gridMoveTarget(5, 8, 3, MoveDirection.DOWN))
    }

    @Test
    fun `grid moves left and right across rows like a list`() {
        assertEquals(3, gridMoveTarget(2, 8, 3, MoveDirection.RIGHT))
        assertEquals(2, gridMoveTarget(3, 8, 3, MoveDirection.LEFT))
        assertNull(gridMoveTarget(7, 8, 3, MoveDirection.RIGHT))
    }

    @Test
    fun `arrow keys map to directions`() {
        assertEquals(MoveDirection.LEFT, moveDirectionOf(KeyEvent.KEYCODE_DPAD_LEFT))
        assertEquals(MoveDirection.UP, moveDirectionOf(KeyEvent.KEYCODE_DPAD_UP))
        assertEquals(MoveDirection.RIGHT, moveDirectionOf(KeyEvent.KEYCODE_DPAD_RIGHT))
        assertEquals(MoveDirection.DOWN, moveDirectionOf(KeyEvent.KEYCODE_DPAD_DOWN))
        assertNull(moveDirectionOf(KeyEvent.KEYCODE_DPAD_CENTER))
    }

    @Test
    fun `border colour goes from white through greys`() {
        assertEquals(0xFFFFFFFF, computeBorderColor(0f, 0))
        assertEquals(0xFFF5F5F5, computeBorderColor(0.1f, 0))
        assertEquals(0xFF9E9E9E, computeBorderColor(0.5f, 0))
        assertEquals(0xFF212121, computeBorderColor(0.9f, 0))
    }

    @Test
    fun `border colour keeps the default past the last grey`() {
        assertEquals(0xFF123456, computeBorderColor(1f, 0xFF123456))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `border colour rejects values out of range`() {
        computeBorderColor(1.5f, 0)
    }
}
