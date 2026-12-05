package com.katoaapps.openminilaunch.ui.conversations

import android.view.KeyEvent
import androidx.compose.foundation.focusable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.onPreviewKeyEvent

internal enum class ConversationKeyboardCommand {
    MoveUp,
    MoveLeft,
    MoveDown,
    MoveRight,
    Open,
}

internal data class ConversationGridSelection(
    val row: Int,
    val column: Int,
)

/** Shared command policies keep key mappings centralized while each surface opts into its actions. */
internal object ConversationKeyboardCommands {
    val verticalList = setOf(
        ConversationKeyboardCommand.MoveUp,
        ConversationKeyboardCommand.MoveDown,
        ConversationKeyboardCommand.Open,
    )

    val grid = setOf(
        ConversationKeyboardCommand.MoveUp,
        ConversationKeyboardCommand.MoveLeft,
        ConversationKeyboardCommand.MoveDown,
        ConversationKeyboardCommand.MoveRight,
        ConversationKeyboardCommand.Open,
    )
}

/** Owns hardware navigation while a Conversation Center collection is active. */
@Composable
internal fun Modifier.conversationKeyboardNavigation(
    enabled: Boolean,
    allowedCommands: Set<ConversationKeyboardCommand>,
    onCommand: (ConversationKeyboardCommand) -> Unit,
): Modifier {
    val focusRequester = remember { FocusRequester() }
    val currentOnCommand by rememberUpdatedState(onCommand)

    LaunchedEffect(enabled) {
        if (enabled) focusRequester.requestFocus()
    }

    return focusRequester(focusRequester)
        .onPreviewKeyEvent { event ->
            val command = conversationKeyboardCommand(event.nativeKeyEvent)
            if (!enabled || command == null || command !in allowedCommands) {
                false
            } else {
                currentOnCommand(command)
                true
            }
        }
        .focusable(enabled = enabled)
}

/** Opens Conversation Center before Magic Box handles shifted Enter as a normal submission. */
internal fun Modifier.openConversationCenterOnShiftEnter(
    enabled: Boolean,
    onOpen: () -> Unit,
): Modifier = composed {
    var consumingEnter by remember { mutableStateOf(false) }
    val currentOnOpen by rememberUpdatedState(onOpen)

    onPreviewKeyEvent { event ->
        val nativeEvent = event.nativeKeyEvent
        val enterKey = isEnterKey(nativeEvent.keyCode)
        when {
            !enabled -> {
                consumingEnter = false
                false
            }
            isOpenConversationCenterShortcut(
                action = nativeEvent.action,
                shiftPressed = nativeEvent.isShiftPressed,
                keyCode = nativeEvent.keyCode,
                repeatCount = nativeEvent.repeatCount,
            ) -> {
                if (!consumingEnter) currentOnOpen()
                consumingEnter = true
                true
            }
            consumingEnter && enterKey -> {
                if (nativeEvent.action == KeyEvent.ACTION_UP) consumingEnter = false
                true
            }
            else -> false
        }
    }
}

internal fun conversationKeyboardCommand(event: KeyEvent): ConversationKeyboardCommand? =
    conversationKeyboardCommand(
        action = event.action,
        keyCode = event.keyCode,
        scanCode = event.scanCode,
        unicodeChar = event.unicodeChar,
        repeatCount = event.repeatCount,
    )

/** Maps the physical WASD cluster without assuming the keyboard prints US-QWERTY letters. */
internal fun conversationKeyboardCommand(
    action: Int,
    keyCode: Int,
    scanCode: Int,
    unicodeChar: Int,
    repeatCount: Int,
): ConversationKeyboardCommand? {
    if (action != KeyEvent.ACTION_DOWN) return null
    if (isEnterKey(keyCode)) {
        return ConversationKeyboardCommand.Open.takeIf { repeatCount == 0 }
    }
    return when {
        keyCode == KeyEvent.KEYCODE_DPAD_UP || scanCode == SCAN_CODE_W_POSITION ->
            ConversationKeyboardCommand.MoveUp
        keyCode == KeyEvent.KEYCODE_DPAD_LEFT || scanCode == SCAN_CODE_A_POSITION ->
            ConversationKeyboardCommand.MoveLeft
        keyCode == KeyEvent.KEYCODE_DPAD_DOWN || scanCode == SCAN_CODE_S_POSITION ->
            ConversationKeyboardCommand.MoveDown
        keyCode == KeyEvent.KEYCODE_DPAD_RIGHT || scanCode == SCAN_CODE_D_POSITION ->
            ConversationKeyboardCommand.MoveRight
        keyCode == KeyEvent.KEYCODE_W -> ConversationKeyboardCommand.MoveUp
        keyCode == KeyEvent.KEYCODE_A -> ConversationKeyboardCommand.MoveLeft
        keyCode == KeyEvent.KEYCODE_S -> ConversationKeyboardCommand.MoveDown
        keyCode == KeyEvent.KEYCODE_D -> ConversationKeyboardCommand.MoveRight
        scanCode == 0 && unicodeChar.toKeyboardChar() == 'z' ->
            ConversationKeyboardCommand.MoveUp
        scanCode == 0 && unicodeChar.toKeyboardChar() == 'q' ->
            ConversationKeyboardCommand.MoveLeft
        else -> null
    }
}

internal fun isOpenConversationCenterShortcut(
    action: Int,
    shiftPressed: Boolean,
    keyCode: Int,
    repeatCount: Int,
): Boolean = action == KeyEvent.ACTION_DOWN &&
    shiftPressed &&
    isEnterKey(keyCode) &&
    repeatCount == 0

/** Moves through fixed or uneven rows while keeping the current column where possible. */
internal fun moveConversationGridSelection(
    rowSizes: List<Int>,
    current: ConversationGridSelection?,
    command: ConversationKeyboardCommand,
): ConversationGridSelection? {
    val nonEmptyRows = rowSizes.indices.filter { rowSizes[it] > 0 }
    if (nonEmptyRows.isEmpty()) return null

    val validCurrent = current?.takeIf { selection ->
        selection.row in rowSizes.indices && selection.column in 0 until rowSizes[selection.row]
    }
    if (validCurrent == null) {
        val initialRow = if (command == ConversationKeyboardCommand.MoveUp) {
            nonEmptyRows.last()
        } else {
            nonEmptyRows.first()
        }
        return ConversationGridSelection(initialRow, 0)
    }

    return when (command) {
        ConversationKeyboardCommand.MoveLeft -> validCurrent.copy(
            column = (validCurrent.column - 1).coerceAtLeast(0),
        )
        ConversationKeyboardCommand.MoveRight -> validCurrent.copy(
            column = (validCurrent.column + 1).coerceAtMost(rowSizes[validCurrent.row] - 1),
        )
        ConversationKeyboardCommand.MoveUp,
        ConversationKeyboardCommand.MoveDown,
        -> {
            val rowOffset = if (command == ConversationKeyboardCommand.MoveUp) -1 else 1
            val destinationRow = generateSequence(validCurrent.row + rowOffset) { it + rowOffset }
                .takeWhile { it in rowSizes.indices }
                .firstOrNull { rowSizes[it] > 0 }
                ?: return validCurrent
            ConversationGridSelection(
                row = destinationRow,
                column = validCurrent.column.coerceAtMost(rowSizes[destinationRow] - 1),
            )
        }
        ConversationKeyboardCommand.Open -> validCurrent
    }
}

internal fun fixedConversationGridRowSizes(itemCount: Int, columns: Int): List<Int> {
    if (itemCount <= 0 || columns <= 0) return emptyList()
    return buildList {
        var remaining = itemCount
        while (remaining > 0) {
            val rowSize = remaining.coerceAtMost(columns)
            add(rowSize)
            remaining -= rowSize
        }
    }
}

private fun isEnterKey(keyCode: Int): Boolean = keyCode == KeyEvent.KEYCODE_ENTER ||
    keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER ||
    keyCode == KeyEvent.KEYCODE_DPAD_CENTER

private fun Int.toKeyboardChar(): Char? = takeIf { it != 0 }?.toChar()?.lowercaseChar()

private const val SCAN_CODE_W_POSITION = 17
private const val SCAN_CODE_A_POSITION = 30
private const val SCAN_CODE_S_POSITION = 31
private const val SCAN_CODE_D_POSITION = 32
