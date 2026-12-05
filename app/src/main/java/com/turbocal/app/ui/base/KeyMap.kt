package com.turbocal.app.ui.base

import android.view.KeyEvent

/**
 * What a key means in TurboCal (AGENTS.md §8). The only place that reads keycodes.
 *
 * Round 12 (owner, following the guide): one Options key. Normally it is the right soft key
 * (and MENU, and 9), and the left soft key (and 7) does nothing. With Advanced > Soft keys
 * set to Swapped, the left soft key is Options and the right soft key is Back. MENU is
 * Options either way. The BACK key itself is never remapped (guide, docs/keys.md).
 */
enum class Key { OPTIONS, BACK, NONE, VIEW, LEFT, RIGHT, PREV, NEXT, TODAY, SYNC, SETTINGS }

object KeyMap {

    fun map(keyCode: Int, swapped: Boolean = false): Key? = when (keyCode) {
        // 7 / 9 are the left / right soft keys' aliases for D-pad phones whose soft keys send odd codes.
        KeyEvent.KEYCODE_SOFT_LEFT, KeyEvent.KEYCODE_7 -> if (swapped) Key.OPTIONS else Key.NONE
        KeyEvent.KEYCODE_SOFT_RIGHT, KeyEvent.KEYCODE_9 -> if (swapped) Key.BACK else Key.OPTIONS
        KeyEvent.KEYCODE_MENU -> Key.OPTIONS
        KeyEvent.KEYCODE_POUND -> Key.VIEW
        KeyEvent.KEYCODE_DPAD_LEFT -> Key.LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT -> Key.RIGHT
        KeyEvent.KEYCODE_1 -> Key.PREV
        KeyEvent.KEYCODE_3 -> Key.NEXT
        KeyEvent.KEYCODE_5 -> Key.TODAY
        KeyEvent.KEYCODE_0 -> Key.SYNC
        KeyEvent.KEYCODE_STAR, KeyEvent.KEYCODE_NUMPAD_MULTIPLY -> Key.SETTINGS
        else -> null
    }

    /** Keys the system or the focused view handles; never reported as "unknown". */
    fun isKnownUnmapped(keyCode: Int): Boolean = when (keyCode) {
        KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_CALL, KeyEvent.KEYCODE_ENDCALL, KeyEvent.KEYCODE_HOME,
        KeyEvent.KEYCODE_POWER, KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_VOLUME_MUTE,
        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER,
        KeyEvent.KEYCODE_DEL, KeyEvent.KEYCODE_2, KeyEvent.KEYCODE_4, KeyEvent.KEYCODE_6, KeyEvent.KEYCODE_8,
        KeyEvent.KEYCODE_CAMERA, KeyEvent.KEYCODE_FOCUS, KeyEvent.KEYCODE_HEADSETHOOK, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
        -> true
        else -> false
    }

    /** One-shot keys fire on UP; movement keys act on DOWN and may repeat. */
    fun isMovement(key: Key): Boolean = key == Key.LEFT || key == Key.RIGHT
}
