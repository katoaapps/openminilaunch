package com.katoaapps.openminilaunch.features.apps

import com.katoaapps.openminilaunch.model.DesktopWindowPlacement
import com.katoaapps.openminilaunch.model.DESKTOP_TASKBAR_RESERVED_HEIGHT_DP
import com.katoaapps.openminilaunch.model.LauncherWindowWidthClass
import com.katoaapps.openminilaunch.model.normalizeDesktopWindowPlacement
import kotlin.math.min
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
            standardDesktopWindowBounds(displayBounds, availableBounds)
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

/** Immutable Home geometry handed to a launcher-owned Desktop panel. */
internal data class DesktopLaunchCanvas(
    val displayBounds: DesktopWindowBounds,
    val widthClass: LauncherWindowWidthClass,
    val chromeInsets: DesktopWindowChromeInsets,
    val density: Float,
)

internal fun desktopWindowBounds(
    launchCanvas: DesktopLaunchCanvas,
    requestedPlacement: DesktopWindowPlacement,
): DesktopWindowBounds = desktopWindowBounds(
    displayBounds = launchCanvas.displayBounds,
    widthClass = launchCanvas.widthClass,
    requestedPlacement = requestedPlacement,
    reservedTopPixels = launchCanvas.chromeInsets.top,
    reservedBottomPixels = launchCanvas.chromeInsets.bottom,
)

internal enum class DesktopPanelBoundsKind {
    FOLDER,
    FOLDER_MANAGE,
    ALL_APPS,
    WIDGETS,
    MAGIC_BOX,
    CONVERSATIONS,
}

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

/** Compact launcher-owned panel aligned above Desktop's taskbar-safe canvas. */
internal fun desktopFolderPanelBounds(
    displayBounds: DesktopWindowBounds,
    reservedTopPixels: Int,
    reservedBottomPixels: Int,
    density: Float,
): DesktopWindowBounds = desktopPanelBounds(
    displayBounds = displayBounds,
    reservedTopPixels = reservedTopPixels,
    reservedBottomPixels = reservedBottomPixels,
    density = density,
    kind = DesktopPanelBoundsKind.FOLDER,
)

internal fun desktopPanelBounds(
    launchCanvas: DesktopLaunchCanvas,
    kind: DesktopPanelBoundsKind,
): DesktopWindowBounds = desktopPanelBounds(
    displayBounds = launchCanvas.displayBounds,
    reservedTopPixels = launchCanvas.chromeInsets.top,
    reservedBottomPixels = launchCanvas.chromeInsets.bottom,
    density = launchCanvas.density,
    kind = kind,
)

private fun desktopPanelBounds(
    displayBounds: DesktopWindowBounds,
    reservedTopPixels: Int,
    reservedBottomPixels: Int,
    density: Float,
    kind: DesktopPanelBoundsKind,
): DesktopWindowBounds {
    val margin = (DESKTOP_PANEL_MARGIN_DP * density).roundToInt().coerceAtLeast(0)
    val availableLeft = displayBounds.left + margin
    val availableRight = (displayBounds.right - margin).coerceAtLeast(availableLeft + 1)
    val availableTop = (displayBounds.top + reservedTopPixels.coerceAtLeast(0) + margin)
        .coerceAtMost(displayBounds.bottom - 1)
    val availableBottom = (
        displayBounds.bottom - reservedBottomPixels.coerceAtLeast(0) - margin
        ).coerceAtLeast(availableTop + 1)
    val availableWidth = availableRight - availableLeft
    val availableHeight = availableBottom - availableTop
    return when (kind) {
        DesktopPanelBoundsKind.FOLDER -> {
            val panelWidth = min(availableWidth, pixels(DESKTOP_FOLDER_PANEL_WIDTH_DP, density))
            val panelHeight = min(availableHeight, pixels(DESKTOP_FOLDER_PANEL_HEIGHT_DP, density))
            val left = availableLeft + (availableWidth - panelWidth) / 2
            DesktopWindowBounds(
                left = left,
                top = availableBottom - panelHeight,
                right = left + panelWidth,
                bottom = availableBottom,
            )
        }

        DesktopPanelBoundsKind.FOLDER_MANAGE -> {
            val standardTop = (displayBounds.top + reservedTopPixels.coerceAtLeast(0))
                .coerceAtMost(displayBounds.bottom - 1)
            standardDesktopWindowBounds(
                displayBounds = displayBounds,
                availableBounds = DesktopWindowBounds(
                    left = displayBounds.left,
                    top = standardTop,
                    right = displayBounds.right,
                    bottom = (displayBounds.bottom - reservedBottomPixels.coerceAtLeast(0))
                        .coerceAtLeast(standardTop + 1),
                ),
            )
        }

        DesktopPanelBoundsKind.ALL_APPS,
        DesktopPanelBoundsKind.MAGIC_BOX,
        -> {
            val side = min(
                min(availableWidth, availableHeight),
                pixels(DESKTOP_ALL_APPS_PANEL_SIDE_DP, density),
            )
            DesktopWindowBounds(
                left = availableLeft,
                top = availableBottom - side,
                right = availableLeft + side,
                bottom = availableBottom,
            )
        }

        DesktopPanelBoundsKind.WIDGETS -> {
            val panelWidth = min(availableWidth, pixels(DESKTOP_WIDGET_PANEL_WIDTH_DP, density))
            DesktopWindowBounds(
                left = availableRight - panelWidth,
                top = availableTop,
                right = availableRight,
                bottom = availableBottom,
            )
        }

        DesktopPanelBoundsKind.CONVERSATIONS -> {
            val panelWidth = min(
                availableWidth,
                pixels(DESKTOP_CONVERSATIONS_PANEL_WIDTH_DP, density),
            )
            val panelHeight = min(
                availableHeight,
                pixels(DESKTOP_CONVERSATIONS_PANEL_HEIGHT_DP, density),
            )
            DesktopWindowBounds(
                left = availableRight - panelWidth,
                top = availableTop,
                right = availableRight,
                bottom = availableTop + panelHeight,
            )
        }
    }
}

private fun standardDesktopWindowBounds(
    displayBounds: DesktopWindowBounds,
    availableBounds: DesktopWindowBounds,
): DesktopWindowBounds {
    val width = displayBounds.right - displayBounds.left
    val height = availableBounds.bottom - availableBounds.top
    val horizontalInset = width / STANDARD_WINDOW_INSET_FACTOR
    val verticalInset = height / STANDARD_WINDOW_INSET_FACTOR
    return DesktopWindowBounds(
        left = displayBounds.left + horizontalInset,
        top = availableBounds.top + verticalInset,
        right = displayBounds.right - horizontalInset,
        bottom = availableBounds.bottom - verticalInset,
    )
}

private fun pixels(dp: Int, density: Float): Int =
    (dp * density).roundToInt().coerceAtLeast(1)

private const val STANDARD_WINDOW_INSET_FACTOR = 8
private const val DESKTOP_PANEL_MARGIN_DP = 12
private const val DESKTOP_FOLDER_PANEL_WIDTH_DP = 420
private const val DESKTOP_FOLDER_PANEL_HEIGHT_DP = 500
private const val DESKTOP_ALL_APPS_PANEL_SIDE_DP = 520
private const val DESKTOP_WIDGET_PANEL_WIDTH_DP = 380
private const val DESKTOP_CONVERSATIONS_PANEL_WIDTH_DP = 420
private const val DESKTOP_CONVERSATIONS_PANEL_HEIGHT_DP = 720
