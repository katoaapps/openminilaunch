package com.katoaapps.openminilaunch.ui.launcher.home

import com.katoaapps.openminilaunch.model.DesktopEdgeBarPlacement
import com.katoaapps.openminilaunch.model.DesktopEdgeBarSide
import com.katoaapps.openminilaunch.model.DesktopEdgeBarVerticalAnchor
import org.junit.Assert.assertEquals
import org.junit.Test

class DesktopEdgeBarPlacementTest {
    @Test
    fun `drag docks to the approached side and nearest vertical anchor`() {
        val placement = DesktopEdgeBarPlacement(
            side = DesktopEdgeBarSide.RIGHT,
            verticalAnchor = DesktopEdgeBarVerticalAnchor.CENTER,
        )

        val moved = placement.movedBy(
            horizontalPixels = -180f,
            verticalPixels = 420f,
            horizontalThresholdPixels = 72f,
            verticalTravelPixels = 500f,
        )

        assertEquals(DesktopEdgeBarSide.LEFT, moved.side)
        assertEquals(DesktopEdgeBarVerticalAnchor.BOTTOM, moved.verticalAnchor)
    }

    @Test
    fun `bars can share a side when separate anchors have room`() {
        val occupied = DesktopEdgeBarPlacement(
            side = DesktopEdgeBarSide.LEFT,
            verticalAnchor = DesktopEdgeBarVerticalAnchor.TOP,
        )

        val resolved = resolveDesktopEdgeBarPlacement(
            requested = DesktopEdgeBarPlacement(
                side = DesktopEdgeBarSide.LEFT,
                verticalAnchor = DesktopEdgeBarVerticalAnchor.BOTTOM,
            ),
            movingHeightPixels = 300f,
            occupiedPlacement = occupied,
            occupiedHeightPixels = 300f,
            availableHeightPixels = 800f,
            gapPixels = 8f,
        )

        assertEquals(DesktopEdgeBarSide.LEFT, resolved.side)
        assertEquals(DesktopEdgeBarVerticalAnchor.BOTTOM, resolved.verticalAnchor)
    }

    @Test
    fun `nearest open anchor is used instead of overlapping`() {
        val occupied = DesktopEdgeBarPlacement(
            side = DesktopEdgeBarSide.RIGHT,
            verticalAnchor = DesktopEdgeBarVerticalAnchor.TOP,
        )

        val resolved = resolveDesktopEdgeBarPlacement(
            requested = occupied,
            movingHeightPixels = 240f,
            occupiedPlacement = occupied,
            occupiedHeightPixels = 240f,
            availableHeightPixels = 800f,
            gapPixels = 8f,
        )

        assertEquals(DesktopEdgeBarSide.RIGHT, resolved.side)
        assertEquals(DesktopEdgeBarVerticalAnchor.CENTER, resolved.verticalAnchor)
    }

    @Test
    fun `bar changes sides when the window cannot hold both bars`() {
        val occupied = DesktopEdgeBarPlacement(
            side = DesktopEdgeBarSide.RIGHT,
            verticalAnchor = DesktopEdgeBarVerticalAnchor.CENTER,
        )

        val resolved = resolveDesktopEdgeBarPlacement(
            requested = occupied,
            movingHeightPixels = 344f,
            occupiedPlacement = occupied,
            occupiedHeightPixels = 380f,
            availableHeightPixels = 600f,
            gapPixels = 8f,
        )

        assertEquals(DesktopEdgeBarSide.LEFT, resolved.side)
        assertEquals(DesktopEdgeBarVerticalAnchor.CENTER, resolved.verticalAnchor)
    }
}
