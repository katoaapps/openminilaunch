package com.katoaapps.openminilaunch.ui.launcher.home

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DesktopHomeKeyboardShortcutsTest {
    @Test fun `documented shifted keys map to desktop Home commands`() {
        assertEquals(
            DesktopHomeKeyboardCommand.OPEN_MAGIC_BOX,
            command(KeyEvent.KEYCODE_SPACE),
        )
        assertEquals(
            DesktopHomeKeyboardCommand.OPEN_CONVERSATIONS,
            command(KeyEvent.KEYCODE_ENTER),
        )
        assertEquals(
            DesktopHomeKeyboardCommand.OPEN_CONVERSATIONS,
            command(KeyEvent.KEYCODE_NUMPAD_ENTER),
        )
        assertEquals(
            DesktopHomeKeyboardCommand.OPEN_MINK_SPACE,
            command(KeyEvent.KEYCODE_DEL),
        )
        assertEquals(
            DesktopHomeKeyboardCommand.OPEN_MINK_SPACE,
            command(KeyEvent.KEYCODE_FORWARD_DEL),
        )
    }

    @Test fun `desktop Home commands do not steal system modifiers repeats or key up`() {
        assertNull(command(KeyEvent.KEYCODE_SPACE, ctrl = true))
        assertNull(command(KeyEvent.KEYCODE_ENTER, alt = true))
        assertNull(command(KeyEvent.KEYCODE_DEL, meta = true))
        assertNull(command(KeyEvent.KEYCODE_SPACE, shift = false))
        assertNull(command(KeyEvent.KEYCODE_SPACE, repeat = 1))
        assertNull(command(KeyEvent.KEYCODE_SPACE, action = KeyEvent.ACTION_UP))
    }

    @Test fun `arrow keys remain available to normal focus traversal`() {
        assertNull(command(KeyEvent.KEYCODE_DPAD_UP))
        assertNull(command(KeyEvent.KEYCODE_DPAD_DOWN))
        assertNull(command(KeyEvent.KEYCODE_DPAD_LEFT))
        assertNull(command(KeyEvent.KEYCODE_DPAD_RIGHT))
    }

    private fun command(
        keyCode: Int,
        action: Int = KeyEvent.ACTION_DOWN,
        repeat: Int = 0,
        shift: Boolean = true,
        ctrl: Boolean = false,
        alt: Boolean = false,
        meta: Boolean = false,
    ): DesktopHomeKeyboardCommand? = desktopHomeKeyboardCommand(
        action = action,
        keyCode = keyCode,
        repeatCount = repeat,
        shiftPressed = shift,
        ctrlPressed = ctrl,
        altPressed = alt,
        metaPressed = meta,
    )
}
