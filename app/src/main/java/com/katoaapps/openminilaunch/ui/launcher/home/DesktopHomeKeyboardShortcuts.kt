package com.katoaapps.openminilaunch.ui.launcher.home

import android.view.KeyEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.key.onPreviewKeyEvent

internal enum class DesktopHomeKeyboardCommand {
    OPEN_MAGIC_BOX,
    OPEN_CONVERSATIONS,
    OPEN_MINK_SPACE,
}

/**
 * Desktop Home owns only its documented shifted chords while its own canvas has focus.
 *
 * Ctrl, Alt, and Meta combinations are left to Android. Arrow keys are intentionally untouched so
 * Compose focus traversal remains the one navigation model, and no global service observes keys in
 * another app.
 */
internal fun Modifier.desktopHomeKeyboardShortcuts(
    enabled: Boolean,
    onCommand: (DesktopHomeKeyboardCommand) -> Unit,
): Modifier = composed {
    var consumingKeyCode by remember { mutableStateOf<Int?>(null) }
    val currentOnCommand by rememberUpdatedState(onCommand)

    onPreviewKeyEvent { event ->
        val nativeEvent = event.nativeKeyEvent
        val command = desktopHomeKeyboardCommand(nativeEvent)
        when {
            !enabled -> {
                consumingKeyCode = null
                false
            }
            command != null -> {
                if (consumingKeyCode == null) currentOnCommand(command)
                consumingKeyCode = nativeEvent.keyCode
                true
            }
            consumingKeyCode == nativeEvent.keyCode -> {
                if (nativeEvent.action == KeyEvent.ACTION_UP) consumingKeyCode = null
                true
            }
            else -> false
        }
    }
}

internal fun desktopHomeKeyboardCommand(event: KeyEvent): DesktopHomeKeyboardCommand? =
    desktopHomeKeyboardCommand(
        action = event.action,
        keyCode = event.keyCode,
        repeatCount = event.repeatCount,
        shiftPressed = event.isShiftPressed,
        ctrlPressed = event.isCtrlPressed,
        altPressed = event.isAltPressed,
        metaPressed = event.isMetaPressed,
    )

internal fun desktopHomeKeyboardCommand(
    action: Int,
    keyCode: Int,
    repeatCount: Int,
    shiftPressed: Boolean,
    ctrlPressed: Boolean,
    altPressed: Boolean,
    metaPressed: Boolean,
): DesktopHomeKeyboardCommand? {
    if (
        action != KeyEvent.ACTION_DOWN ||
        repeatCount != 0 ||
        !shiftPressed ||
        ctrlPressed ||
        altPressed ||
        metaPressed
    ) {
        return null
    }
    return when (keyCode) {
        KeyEvent.KEYCODE_SPACE -> DesktopHomeKeyboardCommand.OPEN_MAGIC_BOX
        KeyEvent.KEYCODE_ENTER,
        KeyEvent.KEYCODE_NUMPAD_ENTER,
        -> DesktopHomeKeyboardCommand.OPEN_CONVERSATIONS
        KeyEvent.KEYCODE_DEL,
        KeyEvent.KEYCODE_FORWARD_DEL,
        -> DesktopHomeKeyboardCommand.OPEN_MINK_SPACE
        else -> null
    }
}
