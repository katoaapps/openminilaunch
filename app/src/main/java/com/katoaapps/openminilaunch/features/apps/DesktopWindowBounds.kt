package com.katoaapps.openminilaunch.features.apps

import com.katoaapps.openminilaunch.model.DesktopWindowPlacement
import com.katoaapps.openminilaunch.model.LauncherWindowWidthClass
import com.katoaapps.openminilaunch.model.normalizeDesktopWindowPlacement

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
): DesktopWindowBounds {
    val placement = normalizeDesktopWindowPlacement(requestedPlacement, widthClass)
    val width = displayBounds.right - displayBounds.left
    val height = displayBounds.bottom - displayBounds.top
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
                top = displayBounds.top + verticalInset,
                right = displayBounds.right - horizontalInset,
                bottom = displayBounds.bottom - verticalInset,
            )
        }
        DesktopWindowPlacement.LEFT -> DesktopWindowBounds(
            left = displayBounds.left,
            top = displayBounds.top,
            right = if (usesHalfWidthSides) {
                displayBounds.left + halfWidth
            } else {
                displayBounds.left + thirdWidth
            },
            bottom = displayBounds.bottom,
        )
        DesktopWindowPlacement.RIGHT -> DesktopWindowBounds(
            left = if (usesHalfWidthSides) {
                displayBounds.left + halfWidth
            } else {
                centerRight
            },
            top = displayBounds.top,
            right = displayBounds.right,
            bottom = displayBounds.bottom,
        )
        DesktopWindowPlacement.CENTER -> DesktopWindowBounds(
            left = centerLeft,
            top = displayBounds.top,
            right = centerRight,
            bottom = displayBounds.bottom,
        )
        DesktopWindowPlacement.UPPER_CENTER -> DesktopWindowBounds(
            left = centerLeft,
            top = displayBounds.top,
            right = centerRight,
            bottom = displayBounds.top + halfHeight,
        )
        DesktopWindowPlacement.BOTTOM_CENTER -> DesktopWindowBounds(
            left = centerLeft,
            top = displayBounds.top + halfHeight,
            right = centerRight,
            bottom = displayBounds.bottom,
        )
    }
}

private const val STANDARD_WINDOW_INSET_FACTOR = 8
