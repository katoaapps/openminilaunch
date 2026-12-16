package com.katoaapps.openminilaunch.ui.launcher.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.katoaapps.openminilaunch.data.LauncherStore
import com.katoaapps.openminilaunch.model.DesktopEdgeBarPlacement
import com.katoaapps.openminilaunch.ui.keyboard.LauncherKeyboardHotkeyRail
import com.katoaapps.openminilaunch.ui.keyboard.LauncherKeyboardHotkeyRailHeight
import com.katoaapps.openminilaunch.ui.theme.Dimens
import kotlin.math.roundToInt

@Composable
internal fun BoxScope.DesktopMinkBar(
    store: LauncherStore,
    maximumHeight: Dp,
    placement: DesktopEdgeBarPlacement,
    occupiedPlacement: DesktopEdgeBarPlacement?,
    occupiedBarHeight: Dp,
    onPlacementRequest: (DesktopEdgeBarPlacement) -> Unit,
    onHotkey: (Char) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val boundedHeight = minOf(maxHeight, maximumHeight)
        val railHeight = desktopMinkBarHeight(boundedHeight)
        val density = LocalDensity.current
        val availableHeight = (boundedHeight - DesktopPopoverMargin * 2).coerceAtLeast(0.dp)
        val verticalTravelPixels = with(density) {
            (availableHeight - railHeight).coerceAtLeast(0.dp).toPx()
        }
        val horizontalThresholdPixels = with(density) { Dimens.dp72.toPx() }
        val collisionGapPixels = with(density) { Dimens.dp8.toPx() }
        val railHeightPixels = with(density) { railHeight.toPx() }
        val occupiedBarHeightPixels = with(density) { occupiedBarHeight.toPx() }
        val availableHeightPixels = with(density) { availableHeight.toPx() }
        var dragOffset by remember { mutableStateOf(Offset.Zero) }

        Box(Modifier.fillMaxSize().padding(DesktopPopoverMargin)) {
            LauncherKeyboardHotkeyRail(
                preferences = store.launcherKeyboardPreferences,
                themePrimaryArgb = store.effectiveHomePanelColorArgb,
                themeSecondaryArgb = store.effectiveThemeSecondaryColorArgb,
                maximumHeight = railHeight,
                onHotkey = onHotkey,
                modifier = Modifier
                    .align(placement.alignment())
                    .offset {
                        IntOffset(
                            x = dragOffset.x.roundToInt(),
                            y = dragOffset.y.roundToInt(),
                        )
                    }
                    .desktopEdgeBarDrag(
                        placement = placement,
                        movingHeightPixels = railHeightPixels,
                        occupiedPlacement = occupiedPlacement,
                        occupiedHeightPixels = occupiedBarHeightPixels,
                        availableHeightPixels = availableHeightPixels,
                        verticalTravelPixels = verticalTravelPixels,
                        horizontalThresholdPixels = horizontalThresholdPixels,
                        gapPixels = collisionGapPixels,
                        onDragOffsetChanged = { dragOffset = it },
                        onPlacementRequest = onPlacementRequest,
                    ),
            )
        }
    }
}

internal fun desktopMinkBarHeight(maximumHeight: Dp): Dp =
    minOf(maximumHeight, LauncherKeyboardHotkeyRailHeight)
