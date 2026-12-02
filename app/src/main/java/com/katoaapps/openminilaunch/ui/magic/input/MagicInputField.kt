package com.katoaapps.openminilaunch.ui.magic.input

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.PlatformTextInputInterceptor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.features.magic.MagicBoxRoute
import com.katoaapps.openminilaunch.ui.theme.MinkTransparent
import kotlinx.coroutines.awaitCancellation

private val SEND_IME_ROUTES = setOf(
    MagicBoxRoute.MESSAGE,
    MagicBoxRoute.CALL,
    MagicBoxRoute.TODO,
    MagicBoxRoute.EVENT,
    MagicBoxRoute.APP,
)
private val HARDWARE_SUBMIT_ROUTES = setOf(
    MagicBoxRoute.MESSAGE,
    MagicBoxRoute.CALL,
    MagicBoxRoute.TODO,
    MagicBoxRoute.APP,
)

internal data class MagicActionVisuals(
    val color: Color,
    val icon: ImageVector,
)

/** The single text-entry surface shared by expanded and note modes. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
internal fun MagicInputField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    route: MagicBoxRoute,
    contentColor: Color,
    enabled: Boolean,
    acceptPlatformTextInput: Boolean,
    focusRequester: FocusRequester,
    onFocusGained: () -> Unit,
    onPlaced: () -> Unit,
    onSubmit: () -> Unit,
    onHardwareKeyUp: (Int) -> Unit,
    modifier: Modifier = Modifier,
    minLines: Int = 1,
    maxLines: Int = 5,
) {
    var textLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var preferredVerticalX by remember { mutableStateOf<Float?>(null) }
    val interactionSource = remember { MutableInteractionSource() }
    val colors = TextFieldDefaults.colors(
        focusedContainerColor = MinkTransparent,
        unfocusedContainerColor = MinkTransparent,
        focusedIndicatorColor = MinkTransparent,
        unfocusedIndicatorColor = MinkTransparent,
    )
    val updateValue: (TextFieldValue) -> Unit = { updated ->
        preferredVerticalX = null
        onValueChange(updated)
    }
    val keyboardOptions = KeyboardOptions(
        showKeyboardOnFocus = false,
        keyboardType = KeyboardType.Text,
        imeAction = when {
            route == MagicBoxRoute.NOTE || route == MagicBoxRoute.ASSISTANT -> ImeAction.Default
            route in SEND_IME_ROUTES -> ImeAction.Send
            else -> ImeAction.Search
        },
    )
    val keyboardActions = KeyboardActions(
        onSearch = { onSubmit() },
        onSend = { onSubmit() },
    )
    val blockPlatformIme = remember {
        PlatformTextInputInterceptor { _, _ -> awaitCancellation() }
    }
    val placeholderRes = when (route) {
        MagicBoxRoute.SEARCH -> R.string.magic_box_hotkey_hint
        MagicBoxRoute.MESSAGE -> R.string.command_text
        MagicBoxRoute.CALL -> R.string.command_call
        MagicBoxRoute.TODO -> R.string.command_todo
        MagicBoxRoute.NOTE -> R.string.command_note
        MagicBoxRoute.EVENT -> R.string.command_event
        MagicBoxRoute.APP -> R.string.search_apps
        MagicBoxRoute.ASSISTANT -> R.string.ai
    }

    val textField = @Composable {
        BasicTextField(
            value = value,
            onValueChange = updateValue,
            enabled = enabled,
            modifier = modifier
                .focusRequester(focusRequester)
                .onFocusChanged { focusState ->
                    if (focusState.isFocused) onFocusGained()
                }
                .onGloballyPositioned { onPlaced() }
                .onPreviewKeyEvent { event ->
                    val nativeEvent = event.nativeKeyEvent
                    if (event.type == KeyEventType.KeyUp) {
                        onHardwareKeyUp(nativeEvent.keyCode)
                    }
                    if (route in HARDWARE_SUBMIT_ROUTES && event.key == Key.Enter) {
                        if (event.type == KeyEventType.KeyUp) onSubmit()
                        true
                    } else {
                        handleMagicHardwareEditing(
                            event = event,
                            value = value,
                            textLayout = textLayout,
                            preferredVerticalX = preferredVerticalX,
                            onPreferredVerticalXChange = { preferredVerticalX = it },
                            onValueChange = onValueChange,
                        )
                    }
                },
            textStyle = LocalTextStyle.current.merge(
                TextStyle(color = contentColor),
            ),
            minLines = minLines,
            maxLines = maxLines,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            interactionSource = interactionSource,
            cursorBrush = SolidColor(contentColor),
            onTextLayout = { textLayout = it },
            decorationBox = { innerTextField ->
                TextFieldDefaults.DecorationBox(
                    value = value.text,
                    innerTextField = innerTextField,
                    enabled = enabled,
                    singleLine = false,
                    visualTransformation = androidx.compose.ui.text.input.VisualTransformation.None,
                    interactionSource = interactionSource,
                    placeholder = {
                        Text(
                            stringResource(placeholderRes),
                            color = contentColor.copy(alpha = .68f),
                        )
                    },
                    colors = colors,
                )
            },
        )
    }
    val textFieldWithSelectionColors = @Composable {
        CompositionLocalProvider(
            LocalTextSelectionColors provides TextSelectionColors(
                handleColor = contentColor,
                backgroundColor = contentColor.copy(alpha = .28f),
            ),
            content = textField,
        )
    }
    if (acceptPlatformTextInput) {
        textFieldWithSelectionColors()
    } else {
        InterceptPlatformTextInput(
            interceptor = blockPlatformIme,
            content = textFieldWithSelectionColors,
        )
    }
}
