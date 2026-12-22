package com.katoaapps.openminilaunch.ui.keyboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.features.keyboard.LauncherKeyboardKey
import com.katoaapps.openminilaunch.features.keyboard.launcherKeyboardHotkeys
import com.katoaapps.openminilaunch.model.LauncherKeyboardPreferences
import com.katoaapps.openminilaunch.model.LauncherKeyboardStyle
import com.katoaapps.openminilaunch.ui.theme.MagicAppColor
import com.katoaapps.openminilaunch.ui.theme.MagicCallColor
import com.katoaapps.openminilaunch.ui.theme.MagicEventColor
import com.katoaapps.openminilaunch.ui.theme.MagicNoteColor
import com.katoaapps.openminilaunch.ui.theme.MagicTextColor
import com.katoaapps.openminilaunch.ui.theme.MagicTodoColor
import com.katoaapps.openminilaunch.ui.theme.MinkWhite

internal val LauncherKeyboardHotkeyBarHeight = 56.dp
internal val LauncherKeyboardHotkeyRailWidth = 56.dp
internal val LauncherKeyboardHotkeyRailHeight = 344.dp

/**
 * The keyboard's six colored Magic Box actions, reused by the keyboard and companion bar.
 * Keeping one row implementation prevents the companion bar from drifting from keyboard behavior.
 */
@Composable
internal fun ColumnScope.LauncherKeyboardHotkeyRow(
    colors: LauncherKeyboardColors,
    style: LauncherKeyboardStyle,
    haptic: Boolean,
    splitGeometry: SplitKeyboardGeometry? = null,
    onKey: (LauncherKeyboardKey) -> Unit,
) {
    val hotkeyKeys = launcherKeyboardHotkeys.map(::LauncherKeyboardKey)
    val hotkeyColors = launcherKeyboardHotkeyColors(colors)
    if (splitGeometry != null) {
        SplitKeyboardKeyRow(
            keys = hotkeyKeys,
            geometry = splitGeometry,
            uppercaseLabels = false,
            colors = colors,
            style = style,
            haptic = haptic,
            onKey = onKey,
            rowWeight = LauncherKeyboardGeometry.hotkeyRowWeight,
            keyColors = { key -> hotkeyColors[key.label] },
            solidKeysWhenFlat = true,
        )
    } else {
        KeyboardKeyRow(
            keys = hotkeyKeys,
            uppercaseLabels = false,
            colors = colors,
            style = style,
            haptic = haptic,
            onKey = onKey,
            rowWeight = LauncherKeyboardGeometry.hotkeyRowWeight,
            keyColors = { key -> hotkeyColors[key.label] },
            solidKeysWhenFlat = true,
        )
    }
}

/**
 * Magic Box's unsplit companion surface. The keyboard preference still owns its colors, style,
 * and haptics; only the geometry is intentionally kept as one continuous six-key row.
 */
@Composable
internal fun LauncherKeyboardHotkeyBar(
    preferences: LauncherKeyboardPreferences,
    themePrimaryArgb: Int,
    themeSecondaryArgb: Int,
    onHotkey: (Char) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = resolveLauncherKeyboardColors(
        preferences = preferences,
        themePrimaryArgb = themePrimaryArgb,
        themeSecondaryArgb = themeSecondaryArgb,
    )
    val style = preferences.style
    Surface(
        modifier = modifier.height(LauncherKeyboardHotkeyBarHeight),
        shape = RoundedCornerShape(18.dp),
        color = colors.board,
        contentColor = colors.content,
        shadowElevation = 6.dp,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val horizontalPadding = if (style.isFlatKeyboardStyle) {
                0.dp
            } else if (maxWidth < 400.dp) {
                LauncherKeyboardGeometry.compactHorizontalPadding
            } else {
                LauncherKeyboardGeometry.wideHorizontalPadding
            }
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(
                        horizontal = horizontalPadding,
                        vertical = if (style.isFlatKeyboardStyle) 0.dp else 4.dp,
                    ),
            ) {
                LauncherKeyboardHotkeyRow(
                    colors = colors,
                    style = style,
                    haptic = preferences.hapticFeedbackEnabled,
                    // The companion bar never inherits the keyboard's two-panel split.
                    splitGeometry = null,
                    onKey = { key -> key.label.singleOrNull()?.let(onHotkey) },
                )
            }
        }
    }
}

/**
 * Desktop presentation of the same six companion actions. This deliberately reuses the keyboard's
 * real key caps, palette, haptics, and action ordering; only the geometry changes from a row to an
 * edge rail.
 */
@Composable
internal fun LauncherKeyboardHotkeyRail(
    preferences: LauncherKeyboardPreferences,
    themePrimaryArgb: Int,
    themeSecondaryArgb: Int,
    maximumHeight: Dp,
    onHotkey: (Char) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = resolveLauncherKeyboardColors(
        preferences = preferences,
        themePrimaryArgb = themePrimaryArgb,
        themeSecondaryArgb = themeSecondaryArgb,
    )
    val style = preferences.style
    val hotkeyColors = launcherKeyboardHotkeyColors(colors)
    Surface(
        modifier = modifier
            .width(LauncherKeyboardHotkeyRailWidth)
            .heightIn(max = maximumHeight),
        shape = RoundedCornerShape(18.dp),
        color = colors.board,
        contentColor = colors.content,
        shadowElevation = 6.dp,
    ) {
        Column(
            modifier = Modifier
                .padding(vertical = 6.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Icon(
                imageVector = Icons.Default.DragHandle,
                contentDescription = stringResource(R.string.hot_keys),
                modifier = Modifier.size(32.dp).padding(4.dp),
                tint = colors.content.copy(alpha = .66f),
            )
            launcherKeyboardHotkeys.forEach { label ->
                Row(Modifier.size(48.dp)) {
                    KeyboardTextActionKey(
                        label = label,
                        colors = checkNotNull(hotkeyColors[label]),
                        style = style,
                        haptic = preferences.hapticFeedbackEnabled,
                        solidWhenFlat = true,
                        onClick = { label.singleOrNull()?.let(onHotkey) },
                    )
                }
            }
        }
    }
}

@Composable
private fun launcherKeyboardHotkeyColors(
    colors: LauncherKeyboardColors,
): Map<String, LauncherKeyboardColors> {
    @Composable
    fun actionColors(actionColor: Color, contentColor: Color? = null) =
        colors.forAction(actionColor, contentColor)
    return mapOf(
        "@" to actionColors(MagicTextColor),
        "#" to actionColors(MagicCallColor),
        "-" to actionColors(MagicTodoColor, contentColor = MinkWhite),
        "/" to actionColors(MagicNoteColor),
        "+" to actionColors(MagicEventColor),
        "?" to actionColors(MagicAppColor),
    )
}
