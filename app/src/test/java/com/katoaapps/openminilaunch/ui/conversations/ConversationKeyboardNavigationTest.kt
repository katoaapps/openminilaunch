package com.katoaapps.openminilaunch.ui.conversations

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConversationKeyboardNavigationTest {
    @Test
    fun mapsPhysicalWasdAndEnter() {
        assertEquals(ConversationKeyboardCommand.MoveUp, command(KeyEvent.KEYCODE_Z, scanCode = 17))
        assertEquals(ConversationKeyboardCommand.MoveLeft, command(KeyEvent.KEYCODE_Q, scanCode = 30))
        assertEquals(ConversationKeyboardCommand.MoveDown, command(KeyEvent.KEYCODE_S, scanCode = 31))
        assertEquals(ConversationKeyboardCommand.MoveRight, command(KeyEvent.KEYCODE_D, scanCode = 32))
        assertEquals(ConversationKeyboardCommand.Open, command(KeyEvent.KEYCODE_ENTER))
        assertEquals(null, command(KeyEvent.KEYCODE_ENTER, repeatCount = 1))
    }

    @Test
    fun recognizesShiftEnterHomeShortcutOnlyOnce() {
        assertTrue(
            isOpenConversationCenterShortcut(
                action = KeyEvent.ACTION_DOWN,
                shiftPressed = true,
                keyCode = KeyEvent.KEYCODE_ENTER,
                repeatCount = 0,
            ),
        )
        assertFalse(
            isOpenConversationCenterShortcut(
                action = KeyEvent.ACTION_DOWN,
                shiftPressed = false,
                keyCode = KeyEvent.KEYCODE_ENTER,
                repeatCount = 0,
            ),
        )
        assertFalse(
            isOpenConversationCenterShortcut(
                action = KeyEvent.ACTION_DOWN,
                shiftPressed = true,
                keyCode = KeyEvent.KEYCODE_ENTER,
                repeatCount = 1,
            ),
        )
    }

    @Test
    fun movesAcrossUnevenRowsAndClampsColumn() {
        val selected = ConversationGridSelection(row = 0, column = 2)
        assertEquals(
            ConversationGridSelection(row = 1, column = 0),
            moveConversationGridSelection(
                rowSizes = listOf(3, 1, 2),
                current = selected,
                command = ConversationKeyboardCommand.MoveDown,
            ),
        )
        assertEquals(
            ConversationGridSelection(row = 2, column = 1),
            moveConversationGridSelection(
                rowSizes = listOf(3, 0, 2),
                current = selected,
                command = ConversationKeyboardCommand.MoveDown,
            ),
        )
    }

    @Test
    fun buildsFixedGridRowsAndStartsFromNavigationEdge() {
        assertEquals(listOf(3, 3, 1), fixedConversationGridRowSizes(7, 3))
        assertEquals(
            ConversationGridSelection(row = 0, column = 0),
            moveConversationGridSelection(
                rowSizes = listOf(3, 2),
                current = null,
                command = ConversationKeyboardCommand.MoveDown,
            ),
        )
        assertEquals(
            ConversationGridSelection(row = 1, column = 0),
            moveConversationGridSelection(
                rowSizes = listOf(3, 2),
                current = null,
                command = ConversationKeyboardCommand.MoveUp,
            ),
        )
    }

    private fun command(
        keyCode: Int,
        scanCode: Int = 0,
        repeatCount: Int = 0,
    ): ConversationKeyboardCommand? = conversationKeyboardCommand(
        action = KeyEvent.ACTION_DOWN,
        keyCode = keyCode,
        scanCode = scanCode,
        unicodeChar = 0,
        repeatCount = repeatCount,
    )
}
