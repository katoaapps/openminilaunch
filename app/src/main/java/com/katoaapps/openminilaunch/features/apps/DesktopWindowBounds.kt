package com.katoaapps.openminilaunch.features.apps

import com.katoaapps.openminilaunch.model.DesktopWindowPlacement
import com.katoaapps.openminilaunch.model.DESKTOP_TASKBAR_RESERVED_HEIGHT_DP
import com.katoaapps.openminilaunch.model.LauncherWindowWidthClass
import com.katoaapps.openminilaunch.model.normalizeDesktopWindowPlacement
import kotlin.math.roundToInt

internal data class DesktopWindowBounds(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
)

/** Calculates only the initial bounds. Android remains responsible for the live freeform window. */
internal fun desktopWindowBounds(
    displayBounds: DesktopWindowBounds,
    widthClass: LauncherWindowWidthClass,
    requestedPlacement: DesktopWindowPlacement,
    reservedTopPixels: Int = 0,
    reservedBottomPixels: Int = 0,
): DesktopWindowBounds {
    val placement = normalizeDesktopWindowPlacement(requestedPlacement, widthClass)
    val availableTop = (displayBounds.top + reservedTopPixels.coerceAtLeast(0))
        .coerceAtMost(displayBounds.bottom - 1)
    val availableBounds = displayBounds.copy(
        top = availableTop,
        bottom = (displayBounds.bottom - reservedBottomPixels.coerceAtLeast(0))
            .coerceAtLeast(availableTop + 1),
    )
    val width = displayBounds.right - displayBounds.left
    val height = availableBounds.bottom - availableBounds.top
    val halfWidth = width / 2
    val halfHeight = height / 2
    val thirdWidth = width / 3
    val centerLeft = displayBounds.left + thirdWidth
    val centerRight = displayBounds.left + thirdWidth * 2
    val usesHalfWidthSides = widthClass == LauncherWindowWidthClass.COMPACT ||
        widthClass == LauncherWindowWidthClass.MEDIUM

    return when (placement) {
        DesktopWindowPlacement.STANDARD -> {
            val horizontalInset = width / STANDARD_WINDOW_INSET_FACTOR
            val verticalInset = height / STANDARD_WINDOW_INSET_FACTOR
            DesktopWindowBounds(
                left = displayBounds.left + horizontalInset,
                top = availableBounds.top + verticalInset,
                right = displayBounds.right - horizontalInset,
                bottom = availableBounds.bottom - verticalInset,
            )
        }
        DesktopWindowPlacement.LEFT -> DesktopWindowBounds(
            left = displayBounds.left,
            top = availableBounds.top,
            right = if (usesHalfWidthSides) {
                displayBounds.left + halfWidth
            } else {
                displayBounds.left + thirdWidth
            },
            bottom = availableBounds.bottom,
        )
        DesktopWindowPlacement.RIGHT -> DesktopWindowBounds(
            left = if (usesHalfWidthSides) {
                displayBounds.left + halfWidth
            } else {
                centerRight
            },
            top = availableBounds.top,
            right = displayBounds.right,
            bottom = availableBounds.bottom,
        )
        DesktopWindowPlacement.CENTER -> DesktopWindowBounds(
            left = centerLeft,
            top = availableBounds.top,
            right = centerRight,
            bottom = availableBounds.bottom,
        )
        DesktopWindowPlacement.UPPER_CENTER -> DesktopWindowBounds(
            left = centerLeft,
            top = availableBounds.top,
            right = centerRight,
            bottom = availableBounds.top + halfHeight,
        )
        DesktopWindowPlacement.BOTTOM_CENTER -> DesktopWindowBounds(
            left = centerLeft,
            top = availableBounds.top + halfHeight,
            right = centerRight,
            bottom = availableBounds.bottom,
        )
    }
}

internal data class DesktopWindowChromeInsets(
    val top: Int,
    val bottom: Int,
)

internal fun desktopWindowChromeInsets(
    displayHeightPixels: Int,
    contentTopInWindowPixels: Int?,
    taskbarTopInWindowPixels: Int?,
    density: Float,
    systemTopInsetPixels: Int,
    systemBottomInsetPixels: Int,
): DesktopWindowChromeInsets {
    val fallbackTop = systemTopInsetPixels.coerceIn(0, displayHeightPixels.coerceAtLeast(0))
    val resolvedTop = contentTopInWindowPixels
        ?.takeIf { contentTop -> contentTop in 0 until displayHeightPixels }
        ?: fallbackTop
    val fallbackBottom = systemBottomInsetPixels.coerceAtLeast(0) +
        (DESKTOP_TASKBAR_RESERVED_HEIGHT_DP * density).roundToInt()
    val resolvedBottom = taskbarTopInWindowPixels
        ?.takeIf { taskbarTop -> taskbarTop in (resolvedTop + 1)..displayHeightPixels }
        ?.let { taskbarTop -> displayHeightPixels - taskbarTop }
        ?: fallbackBottom

    return DesktopWindowChromeInsets(
        top = resolvedTop,
        bottom = resolvedBottom,
    )
}

private const val STANDARD_WINDOW_INSET_FACTOR = 8
