@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.katoaapps.openminilaunch.ui.apps

import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.model.*
import com.katoaapps.openminilaunch.platform.*
import com.katoaapps.openminilaunch.features.apps.*
import com.katoaapps.openminilaunch.ui.components.*
import com.katoaapps.openminilaunch.ui.theme.*

import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Window
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog

@Composable
internal fun AppCarouselItem(
    app: LauncherTarget,
    displayLabel: String,
    actions: DeviceActions,
    iconSize: androidx.compose.ui.unit.Dp,
    scale: Float,
    focused: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val labelStyle = TextStyle(
        fontSize = if (focused) Dimens.sp18 else Dimens.sp14,
        fontWeight = if (focused) FontWeight.Black else FontWeight.SemiBold,
        textAlign = TextAlign.Center,
    )
    val horizontalLabelPadding = Dimens.dp14
    val maxFocusedLabelWidth = (LocalConfiguration.current.screenWidthDp.dp - Dimens.dp32)
        .coerceAtMost(320.dp)
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val focusedLabel = remember(displayLabel, labelStyle, maxFocusedLabelWidth, density, textMeasurer) {
        val maxTextWidthPx = with(density) {
            (maxFocusedLabelWidth - horizontalLabelPadding * 2).roundToPx()
        }
        val lines = wrapAppLabelAtWordBoundaries(displayLabel, maxTextWidthPx) { value ->
            textMeasurer.measure(value, labelStyle, softWrap = false).size.width
        }
        val textWidthPx = lines.maxOfOrNull { line ->
            textMeasurer.measure(line, labelStyle, softWrap = false).size.width
        } ?: 0
        val surfaceWidth = with(density) {
            (textWidthPx.toDp() + horizontalLabelPadding * 2).coerceAtMost(maxFocusedLabelWidth)
        }
        WrappedAppLabel(lines.joinToString("\n"), surfaceWidth)
    }

    Column(
        Modifier.fillMaxSize().graphicsLayer {
            scaleX = scale
            scaleY = scale
            alpha = .52f + .48f * scale
        }.combinedClickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onClick,
            onLongClick = onLongClick,
        ),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LauncherTargetIcon(
            target = app,
            actions = actions,
            size = iconSize,
            contentDescription = stringResource(R.string.open_app, displayLabel),
        )
        Surface(
            color = Color.Black.copy(alpha = if (focused) .52f else .34f),
            contentColor = Color.White,
            shape = RoundedCornerShape(Dimens.dp18),
            modifier = Modifier.padding(top = Dimens.dp14).then(
                if (focused) Modifier.requiredWidth(focusedLabel.width) else Modifier,
            ),
        ) {
            Text(
                if (focused) focusedLabel.text else displayLabel,
                modifier = Modifier.padding(horizontal = Dimens.dp14, vertical = Dimens.dp7),
                style = labelStyle,
                softWrap = false,
                maxLines = if (focused) 2 else 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private data class WrappedAppLabel(val text: String, val width: androidx.compose.ui.unit.Dp)

internal fun wrapAppLabelAtWordBoundaries(
    label: String,
    maxLineWidthPx: Int,
    measureWidthPx: (String) -> Int,
): List<String> {
    val words = label.trim().split(Regex("\\s+")).filter(String::isNotBlank)
    if (words.size <= 1) return listOf(label.trim())

    val lines = mutableListOf<String>()
    var currentLine = ""
    for (word in words) {
        val candidate = if (currentLine.isEmpty()) word else "$currentLine $word"
        if (
            currentLine.isNotEmpty() &&
            lines.isEmpty() &&
            measureWidthPx(candidate) > maxLineWidthPx
        ) {
            lines += currentLine
            currentLine = word
        } else {
            currentLine = candidate
        }
    }
    if (currentLine.isNotEmpty()) lines += currentLine
    return lines.take(2)
}

@Composable
internal fun AppManagementDialog(
    target: LauncherTarget,
    displayLabel: String,
    actions: DeviceActions,
    onDismiss: () -> Unit,
    onChooseIcon: () -> Unit,
    onAppInfo: () -> Unit,
    onWindowPosition: (() -> Unit)? = null,
    onEditDockItem: (() -> Unit)? = null,
) {
    Dialog(onDismissRequest = onDismiss, properties = MinkDialogDefaults.properties) {
        AppManagementSurface(
            target = target,
            displayLabel = displayLabel,
            actions = actions,
            onDismiss = onDismiss,
            onChooseIcon = onChooseIcon,
            onAppInfo = onAppInfo,
            onWindowPosition = onWindowPosition,
            onEditDockItem = onEditDockItem,
            modifier = Modifier.minkDialogWidth(),
        )
    }
}

/** Shared app-options content for modal and launcher-owned Desktop panel hosts. */
@Composable
internal fun AppManagementSurface(
    target: LauncherTarget,
    displayLabel: String,
    actions: DeviceActions,
    onDismiss: () -> Unit,
    onChooseIcon: () -> Unit,
    onAppInfo: () -> Unit,
    onWindowPosition: (() -> Unit)? = null,
    onEditDockItem: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(Dimens.dp24),
        tonalElevation = Dimens.dp6,
    ) {
        Column(
            modifier = Modifier.padding(Dimens.dp18),
            verticalArrangement = Arrangement.spacedBy(Dimens.dp10),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LauncherTargetIcon(
                    target = target,
                    actions = actions,
                    size = Dimens.dp42,
                    contentDescription = null,
                )
                Text(
                    text = displayLabel,
                    modifier = Modifier.weight(1f).padding(start = Dimens.dp12),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, stringResource(R.string.close))
                }
            }
            onWindowPosition?.let { onClick ->
                AppManagementActionRow(
                    label = stringResource(R.string.desktop_window_position),
                    icon = { Icon(Icons.Default.Window, contentDescription = null) },
                    onClick = onClick,
                )
            }
            AppManagementActionRow(
                label = stringResource(R.string.choose_icon),
                icon = { Icon(Icons.Default.Palette, contentDescription = null) },
                onClick = onChooseIcon,
            )
            AppManagementActionRow(
                label = stringResource(R.string.app_info),
                icon = { Icon(Icons.Default.Info, contentDescription = null) },
                onClick = onAppInfo,
            )
            onEditDockItem?.let { onClick ->
                AppManagementActionRow(
                    label = stringResource(R.string.edit_dock_item),
                    icon = { Icon(Icons.Default.Edit, contentDescription = null) },
                    onClick = onClick,
                )
            }
        }
    }
}

@Composable
internal fun AppManagementActionRow(
    label: String,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Dimens.dp16),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Dimens.dp16, vertical = Dimens.dp14),
            horizontalArrangement = Arrangement.spacedBy(Dimens.dp12),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            icon()
            Text(label, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
internal fun LetterArc(
    availableLetters: Set<Char>,
    selectedLetter: Char?,
    selectedContentColor: Color,
    compact: Boolean,
    onLetter: (Char) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val railHeight = if (compact) Dimens.dp116 else Dimens.dp200
    var lastTouchedLetter by remember { androidx.compose.runtime.mutableStateOf<Char?>(null) }

    BoxWithConstraints(
        Modifier.fillMaxWidth().height(railHeight)
            .pointerInput(availableLetters) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    fun selectAt(position: Offset) {
                        val index = nearestLetterIndex(
                            x = position.x,
                            y = position.y,
                            width = size.width.toFloat(),
                            height = size.height.toFloat(),
                        )
                        val letter = ALL_APP_LETTERS[index]
                        if (letter in availableLetters && letter != lastTouchedLetter) {
                            lastTouchedLetter = letter
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onLetter(letter)
                        }
                    }
                    selectAt(down.position)
                    down.consume()
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull() ?: break
                        selectAt(change.position)
                        change.consume()
                        if (!change.pressed) break
                    }
                    lastTouchedLetter = null
                }
            },
    ) {
        ALL_APP_LETTERS.forEachIndexed { index, letter ->
            val position = letterArcPosition(index, maxWidth.value, maxHeight.value)
            val available = letter in availableLetters
            val selected = letter == selectedLetter
            val center = index == ALL_APPS_CENTER_LETTER_INDEX
            Surface(
                modifier = Modifier.size(if (selected) Dimens.dp28 else Dimens.dp20)
                    .offset(
                        x = position.x.dp - if (selected) Dimens.dp14 else Dimens.dp10,
                        y = position.y.dp - if (selected) Dimens.dp14 else Dimens.dp10,
                    ).clickable(enabled = available) { onLetter(letter) },
                shape = CircleShape,
                color = if (selected) Color.White else Color.Transparent,
                contentColor = if (selected) selectedContentColor else Color.White,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        letter.toString(),
                        fontSize = when {
                            selected -> Dimens.sp17
                            center -> Dimens.sp15
                            else -> Dimens.sp12
                        },
                        fontWeight = if (selected || center) FontWeight.Black else FontWeight.SemiBold,
                        color = when {
                            selected -> selectedContentColor
                            available -> Color.White
                            else -> Color.White.copy(alpha = .28f)
                        },
                    )
                }
            }
        }
    }
}
