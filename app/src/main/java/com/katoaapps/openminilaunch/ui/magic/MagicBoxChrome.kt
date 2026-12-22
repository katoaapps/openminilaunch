package com.katoaapps.openminilaunch.ui.magic

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.TextFieldValue
import com.katoaapps.openminilaunch.ui.onboarding.HomeTourTarget
import com.katoaapps.openminilaunch.ui.onboarding.homeTourTarget
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.features.magic.MagicBoxRoute
import com.katoaapps.openminilaunch.features.magic.printableHardwareText
import com.katoaapps.openminilaunch.ui.magic.input.MagicActionVisuals
import com.katoaapps.openminilaunch.ui.magic.input.MagicInputField
import com.katoaapps.openminilaunch.ui.magic.results.CommandChip
import com.katoaapps.openminilaunch.ui.theme.Dimens
import com.katoaapps.openminilaunch.ui.theme.DestructiveColor
import com.katoaapps.openminilaunch.ui.theme.Muted

@Composable
internal fun MagicEditorSurface(
    noteMode: Boolean,
    text: TextFieldValue,
    selectedRecipientLabel: String?,
    selectedRecipientDetail: String? = null,
    selectedRecipientLeadingIcon: (@Composable () -> Unit)? = null,
    route: MagicBoxRoute,
    submissionPending: Boolean,
    acceptPlatformTextInput: Boolean,
    actionVisuals: MagicActionVisuals,
    actionContentColor: Color,
    focusRequester: FocusRequester,
    interactionSource: MutableInteractionSource,
    onRefocus: () -> Unit,
    onInputFocusGained: () -> Unit,
    onTextChange: (TextFieldValue) -> Unit,
    onPlaced: () -> Unit,
    onSubmit: () -> Unit,
    onHardwareKeyUp: (Int) -> Unit,
    onClearMessage: () -> Unit,
    onDeleteNote: () -> Unit,
    onOpenSettings: () -> Unit,
    settingsEnabled: Boolean,
    settingsVisible: Boolean,
    visible: Boolean,
    modifier: Modifier = Modifier,
) {
    val activeTrigger = route.trigger
    val editorColor by animateColorAsState(
        targetValue = actionVisuals.color,
        animationSpec = tween(180),
        label = "magic-editor-color",
    )
    val editorContentColor by animateColorAsState(
        targetValue = actionContentColor,
        animationSpec = tween(180),
        label = "magic-editor-content-color",
    )
    Surface(
        modifier = modifier
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = !submissionPending,
                onClick = onRefocus,
            )
            .graphicsLayer { alpha = if (visible) 1f else 0f },
        shape = RoundedCornerShape(Dimens.dp24),
        color = editorColor,
        contentColor = editorContentColor,
        shadowElevation = Dimens.dp12,
    ) {
        Box(if (noteMode) Modifier.fillMaxSize() else Modifier.fillMaxWidth()) {
            Row(
                modifier = if (noteMode) {
                    Modifier.fillMaxSize()
                } else {
                    Modifier.fillMaxWidth().padding(start = Dimens.dp12, end = Dimens.dp6)
                },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!noteMode) {
                    activeTrigger?.let { trigger ->
                        MagicHotkeyIndicator(
                            trigger = trigger,
                            contentColor = editorContentColor,
                        )
                    }
                    selectedRecipientLabel?.let { recipientLabel ->
                        CommandChip(
                            stringResource(
                                R.string.two_part_label,
                                recipientLabel,
                                selectedRecipientDetail.orEmpty(),
                            ),
                            editorContentColor.copy(alpha = .14f),
                            editorContentColor,
                            leadingContent = selectedRecipientLeadingIcon,
                            onClear = onClearMessage,
                        )
                    }
                }
                MagicInputField(
                    value = text,
                    onValueChange = onTextChange,
                    route = route,
                    contentColor = editorContentColor,
                    enabled = !submissionPending,
                    acceptPlatformTextInput = acceptPlatformTextInput,
                    focusRequester = focusRequester,
                    onFocusGained = onInputFocusGained,
                    onPlaced = onPlaced,
                    onSubmit = onSubmit,
                    onHardwareKeyUp = onHardwareKeyUp,
                    modifier = Modifier.weight(1f).then(
                        if (noteMode) {
                            Modifier.fillMaxHeight().padding(
                                start = if (activeTrigger != null) Dimens.dp52 else Dimens.dp0,
                                end = Dimens.dp48,
                                bottom = Dimens.dp54,
                            )
                        } else {
                            Modifier
                        },
                    ),
                    maxLines = if (
                        noteMode || route == MagicBoxRoute.ASSISTANT
                    ) Int.MAX_VALUE else 5,
                )
                if (!noteMode) {
                    if (settingsVisible) {
                        FilledIconButton(
                            onClick = onOpenSettings,
                            enabled = settingsEnabled,
                            modifier = Modifier.padding(end = Dimens.dp4),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = editorContentColor.copy(alpha = .14f),
                                contentColor = editorContentColor,
                            ),
                        ) {
                            Icon(Icons.Default.Settings, stringResource(R.string.open_settings))
                        }
                    }
                    FilledIconButton(
                        onClick = onSubmit,
                        enabled = !submissionPending,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = editorContentColor.copy(alpha = .14f),
                            contentColor = editorContentColor,
                        ),
                    ) {
                        if (submissionPending) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(Dimens.dp22),
                                color = editorContentColor,
                                strokeWidth = Dimens.dp2,
                            )
                        } else {
                            Icon(actionVisuals.icon, stringResource(R.string.run_command))
                        }
                    }
                }
            }
            if (noteMode) {
                activeTrigger?.let { trigger ->
                    MagicHotkeyIndicator(
                        trigger = trigger,
                        contentColor = editorContentColor,
                        modifier = Modifier.align(Alignment.TopStart).padding(Dimens.dp8),
                    )
                }
                IconButton(
                    onClick = onDeleteNote,
                    modifier = Modifier.align(Alignment.TopEnd).padding(Dimens.dp6),
                ) {
                    Icon(
                        Icons.Default.DeleteOutline,
                        stringResource(R.string.delete_note_draft),
                        tint = DestructiveColor,
                    )
                }
                FilledIconButton(
                    onClick = onSubmit,
                    enabled = !submissionPending,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(Dimens.dp10),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = editorContentColor.copy(alpha = .14f),
                        contentColor = editorContentColor,
                    ),
                ) {
                    if (submissionPending) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(Dimens.dp22),
                            color = editorContentColor,
                            strokeWidth = Dimens.dp2,
                        )
                    } else {
                        Icon(actionVisuals.icon, stringResource(R.string.run_command))
                    }
                }
            }
        }
    }
}
@Composable
private fun MagicHotkeyIndicator(
    trigger: Char,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.size(Dimens.dp38),
        shape = CircleShape,
        color = contentColor.copy(alpha = .14f),
        contentColor = contentColor,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = trigger.toString(),
                fontWeight = FontWeight.Black,
                fontSize = Dimens.sp20,
            )
        }
    }
}
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun CollapsedMagicBar(
    modifier: Modifier,
    minimumHeight: androidx.compose.ui.unit.Dp,
    armedFocusRequester: FocusRequester,
    onArmedPlaced: () -> Unit,
    onPrintableKeyDown: (String, Int) -> Unit,
    onOpen: () -> Unit,
    onOpenSettings: () -> Unit,
    settingsEnabled: Boolean,
    onOpenTotalScreen: (() -> Unit)?,
) {
    val hapticFeedback = LocalHapticFeedback.current
    Row(
        modifier
            .homeTourTarget(HomeTourTarget.MAGIC_BOX)
            .focusRequester(armedFocusRequester)
            .onGloballyPositioned { onArmedPlaced() }
            .onPreviewKeyEvent { event ->
                val typedText = printableHardwareText(event.nativeKeyEvent.unicodeChar)
                if (typedText == null) {
                    false
                } else {
                    if (event.type == KeyEventType.KeyDown) {
                        onPrintableKeyDown(typedText, event.nativeKeyEvent.keyCode)
                    }
                    true
                }
            }
            .focusable()
            .clip(RoundedCornerShape(Dimens.dp22))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(onClick = onOpen)
            .heightIn(min = minimumHeight)
            .padding(start = Dimens.dp18, end = Dimens.dp6),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.magic_box_collapsed_hint),
            Modifier.weight(1f),
            color = Muted,
            fontSize = Dimens.sp14,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
        FilledIconButton(
            onClick = onOpenSettings,
            enabled = settingsEnabled,
            modifier = Modifier.padding(end = Dimens.dp4).size(Dimens.dp40),
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
        ) {
            Icon(Icons.Default.Settings, stringResource(R.string.open_settings))
        }
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
        ) {
            Box(
                Modifier
                    .size(Dimens.dp40)
                    .homeTourTarget(HomeTourTarget.KEYBOARD_ACTION)
                    .combinedClickable(
                        onClick = onOpen,
                        onLongClick = onOpenTotalScreen?.let { openTotalScreen ->
                            {
                                hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                                openTotalScreen()
                            }
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Default.Keyboard,
                    stringResource(R.string.open_magic_box),
                    tint = MaterialTheme.colorScheme.onPrimary,
                )
            }
        }
    }
}
