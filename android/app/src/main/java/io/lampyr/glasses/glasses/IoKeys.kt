package io.lampyr.glasses.glasses

import android.view.KeyEvent

/**
 * The iO HUD's one key-mapping layer (BYT-778 section 6/8). Every input device, pad or keyboard, resolves to the
 * same events here, so no screen string ever names a device. OK commits or opens, BACK defers or leaves; LEFT and
 * RIGHT only move along the apps strip. No crown, no gesture.
 */
enum class IoKey { OK, BACK, LEFT, RIGHT }

object IoKeys {
    /** Raw Android key codes: a Bluetooth keyboard, or a pad in keyboard or gamepad mode. */
    private val CODES: Map<Int, IoKey> = mapOf(
        KeyEvent.KEYCODE_ENTER to IoKey.OK, KeyEvent.KEYCODE_NUMPAD_ENTER to IoKey.OK,
        KeyEvent.KEYCODE_DPAD_CENTER to IoKey.OK, KeyEvent.KEYCODE_BUTTON_A to IoKey.OK,
        KeyEvent.KEYCODE_ESCAPE to IoKey.BACK, KeyEvent.KEYCODE_DEL to IoKey.BACK,
        KeyEvent.KEYCODE_BACK to IoKey.BACK, KeyEvent.KEYCODE_BUTTON_B to IoKey.BACK,
        KeyEvent.KEYCODE_DPAD_LEFT to IoKey.LEFT, KeyEvent.KEYCODE_DPAD_RIGHT to IoKey.RIGHT,
    )

    /** The companion's learned controller letters (`InputEngine.BIND` keys): y is the select button, b the back button. */
    private val LETTERS: Map<String, IoKey> = mapOf("y" to IoKey.OK, "b" to IoKey.BACK, "left" to IoKey.LEFT, "right" to IoKey.RIGHT)

    fun fromKeyCode(keyCode: Int): IoKey? = CODES[keyCode]
    fun fromLetter(letter: String): IoKey? = LETTERS[letter]
}
