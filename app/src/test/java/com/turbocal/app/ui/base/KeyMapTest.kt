package com.turbocal.app.ui.base

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The README key map and AGENTS.md §8 must match this. */
class KeyMapTest {
    @Test fun `one Options key on the right, the left soft key does nothing, 7 and 9 alias them`() {
        assertEquals(Key.NONE, KeyMap.map(KeyEvent.KEYCODE_SOFT_LEFT))
        assertEquals(Key.NONE, KeyMap.map(KeyEvent.KEYCODE_7))
        assertEquals(Key.OPTIONS, KeyMap.map(KeyEvent.KEYCODE_SOFT_RIGHT))
        assertEquals(Key.OPTIONS, KeyMap.map(KeyEvent.KEYCODE_MENU))
        assertEquals(Key.OPTIONS, KeyMap.map(KeyEvent.KEYCODE_9))
    }

    @Test fun `swapped soft keys put Options on the left and Back on the right`() {
        assertEquals(Key.OPTIONS, KeyMap.map(KeyEvent.KEYCODE_SOFT_LEFT, swapped = true))
        assertEquals(Key.OPTIONS, KeyMap.map(KeyEvent.KEYCODE_7, swapped = true))
        assertEquals(Key.BACK, KeyMap.map(KeyEvent.KEYCODE_SOFT_RIGHT, swapped = true))
        assertEquals(Key.BACK, KeyMap.map(KeyEvent.KEYCODE_9, swapped = true))
        assertEquals(Key.OPTIONS, KeyMap.map(KeyEvent.KEYCODE_MENU, swapped = true)) // MENU is Options either way
        assertNull(KeyMap.map(KeyEvent.KEYCODE_BACK, swapped = true)) // the BACK key is never remapped (guide)
    }

    @Test fun `number shortcuts`() {
        assertEquals(Key.PREV, KeyMap.map(KeyEvent.KEYCODE_1))
        assertEquals(Key.NEXT, KeyMap.map(KeyEvent.KEYCODE_3))
        assertEquals(Key.TODAY, KeyMap.map(KeyEvent.KEYCODE_5))
        assertEquals(Key.SYNC, KeyMap.map(KeyEvent.KEYCODE_0))
        assertEquals(Key.SETTINGS, KeyMap.map(KeyEvent.KEYCODE_STAR))
        assertEquals(Key.SETTINGS, KeyMap.map(KeyEvent.KEYCODE_NUMPAD_MULTIPLY))
        assertEquals(Key.VIEW, KeyMap.map(KeyEvent.KEYCODE_POUND)) // #: next view (round 12)
    }

    @Test fun `OK, Back and vertical D-pad stay with the system and focused view`() {
        for (k in listOf(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN)) {
            assertNull(KeyMap.map(k))
            assertTrue(KeyMap.isKnownUnmapped(k))
        }
        assertFalse(KeyMap.isKnownUnmapped(287)) // the Kyocera mic key: reported as unknown
        assertTrue(KeyMap.isMovement(Key.LEFT))
        assertFalse(KeyMap.isMovement(Key.SYNC))
    }
}
