package com.katoaapps.openminilaunch.ui.widgets

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetScrollRailTest {
    private val geometry = widgetScrollRailGeometry(
        viewHeight = 1_000f,
        range = 1_000,
        extent = 250,
        offset = 375,
        minimumThumbHeight = 32f,
    )

    @Test
    fun geometryUsesActualThumbTravel() {
        assertEquals(160f, geometry.trackTop, 0.001f)
        assertEquals(840f, geometry.trackBottom, 0.001f)
        assertEquals(170f, geometry.thumbHeight, 0.001f)
        assertEquals(415f, geometry.thumbTop, 0.001f)
    }

    @Test
    fun thumbHitAreaIncludesTouchPadding() {
        assertTrue(geometry.isThumbHit(geometry.thumbTop - 8f, padding = 8f))
        assertTrue(geometry.isThumbHit(geometry.thumbBottom + 8f, padding = 8f))
        assertFalse(geometry.isThumbHit(geometry.thumbBottom + 9f, padding = 8f))
    }

    @Test
    fun grabbingAnyPartOfThumbDoesNotJump() {
        val grabOffset = geometry.thumbHeight * .8f
        val fingerY = geometry.thumbTop + grabOffset

        assertEquals(
            375,
            widgetScrollOffsetForThumbDrag(
                fingerY = fingerY,
                grabOffsetY = grabOffset,
                geometry = geometry,
                maxScrollOffset = 750,
            ),
        )
    }

    @Test
    fun grabbingPaddedThumbHitAreaDoesNotJump() {
        val fingerY = geometry.thumbBottom + 8f
        val grabOffset = fingerY - geometry.thumbTop

        assertEquals(
            375,
            widgetScrollOffsetForThumbDrag(
                fingerY = fingerY,
                grabOffsetY = grabOffset,
                geometry = geometry,
                maxScrollOffset = 750,
            ),
        )
    }

    @Test
    fun draggingThumbUsesTravelAndClampsAtTrackEnds() {
        val grabOffset = geometry.thumbHeight / 2f

        assertEquals(
            0,
            widgetScrollOffsetForThumbDrag(
                fingerY = geometry.trackTop - 100f,
                grabOffsetY = grabOffset,
                geometry = geometry,
                maxScrollOffset = 750,
            ),
        )
        assertEquals(
            750,
            widgetScrollOffsetForThumbDrag(
                fingerY = geometry.trackBottom + 100f,
                grabOffsetY = grabOffset,
                geometry = geometry,
                maxScrollOffset = 750,
            ),
        )
    }
}
