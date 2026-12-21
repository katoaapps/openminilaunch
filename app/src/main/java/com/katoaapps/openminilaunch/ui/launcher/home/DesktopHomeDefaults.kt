package com.katoaapps.openminilaunch.ui.launcher.home

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.katoaapps.openminilaunch.model.DESKTOP_TASKBAR_BOTTOM_PADDING_DP
import com.katoaapps.openminilaunch.model.DESKTOP_TASKBAR_HEIGHT_DP

internal val DesktopTaskbarHorizontalPadding = 12.dp
internal val DesktopTaskbarBottomPadding = DESKTOP_TASKBAR_BOTTOM_PADDING_DP.dp
internal val DesktopTaskbarButtonSize = 48.dp
internal val DesktopTaskbarGap = 6.dp
internal val DesktopTaskbarHeight = DESKTOP_TASKBAR_HEIGHT_DP.dp
internal val DesktopTaskbarContentPadding = 8.dp
internal val DesktopTaskbarContentHeight = 56.dp
internal val DesktopPopoverMargin = 12.dp
internal val DesktopCompactPopoverMaxSize = 520.dp
internal val DesktopMiniAppRailWidth = 56.dp

internal const val DesktopActiveRotationDegrees = 90f
internal const val DesktopActionRotationDurationMillis = 220
internal const val DesktopActionScaleDurationMillis = 180
internal const val DesktopPopoverEnterDurationMillis = 220

internal fun desktopMagicBoxWidth(availableWidth: Dp): Dp {
    val desiredWidth = (availableWidth * .42f).coerceIn(320.dp, 440.dp)
    val maximumWidth = (availableWidth - DesktopTaskbarNonMagicMinimumWidth)
        .coerceAtLeast(220.dp)
    return minOf(desiredWidth, maximumWidth)
}

private val DesktopTaskbarNonMagicMinimumWidth = 256.dp

/** Shared square footprint for compact Desktop surfaces such as All Apps and Mini-Apps. */
internal fun desktopCompactPopoverSide(
    availableWidth: Dp,
    availableHeight: Dp,
    reservedWidth: Dp = 0.dp,
): Dp = minOf(
    (availableWidth - DesktopPopoverMargin * 2 - reservedWidth).coerceAtLeast(0.dp),
    (availableHeight - DesktopPopoverMargin * 2).coerceAtLeast(0.dp),
    DesktopCompactPopoverMaxSize,
)

/** Keeps the complete Desktop shelf above whichever software keyboard currently owns the bottom. */
internal fun desktopTaskbarKeyboardLift(
    desktopLayout: Boolean,
    imeBottom: Dp,
    navigationBottom: Dp,
    dockedMinkKeyboardHeight: Dp,
): Dp {
    if (!desktopLayout) return 0.dp
    val systemKeyboardHeight = (imeBottom - navigationBottom).coerceAtLeast(0.dp)
    return maxOf(dockedMinkKeyboardHeight, systemKeyboardHeight)
}
