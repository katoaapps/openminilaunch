package com.katoaapps.openminilaunch.ui.launcher.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopOverlayTransitionTest {
    @Test
    fun `opening mounts content only after the entrance settles`() {
        val entering = DesktopOverlayTransitionState()
            .requestOverlay(DesktopHomeOverlay.ALL_APPS)

        assertEquals(DesktopOverlayPhase.ENTERING, entering.phase)
        assertEquals(DesktopHomeOverlay.ALL_APPS, entering.displayedOverlay)
        assertTrue(entering.targetVisible)
        assertFalse(entering.contentMounted)

        val visible = entering.animationSettled(visible = true)

        assertEquals(DesktopOverlayPhase.VISIBLE, visible.phase)
        assertTrue(visible.contentMounted)
    }

    @Test
    fun `dismiss before entrance completion cannot mount stale content`() {
        val exiting = DesktopOverlayTransitionState()
            .requestOverlay(DesktopHomeOverlay.WIDGETS)
            .requestOverlay(null)

        assertEquals(DesktopOverlayPhase.EXITING, exiting.phase)
        assertFalse(exiting.contentMounted)

        val closed = exiting.animationSettled(visible = false)

        assertEquals(DesktopOverlayPhase.CLOSED, closed.phase)
        assertNull(closed.displayedOverlay)
        assertFalse(closed.contentMounted)
    }

    @Test
    fun `switching overlays closes the current content before entering the next shell`() {
        val allAppsVisible = DesktopOverlayTransitionState()
            .requestOverlay(DesktopHomeOverlay.ALL_APPS)
            .animationSettled(visible = true)

        val exiting = allAppsVisible.requestOverlay(DesktopHomeOverlay.WIDGETS)

        assertEquals(DesktopOverlayPhase.EXITING, exiting.phase)
        assertEquals(DesktopHomeOverlay.ALL_APPS, exiting.displayedOverlay)
        assertEquals(DesktopHomeOverlay.WIDGETS, exiting.pendingOverlay)
        assertTrue(exiting.contentMounted)

        val widgetsEntering = exiting.animationSettled(visible = false)

        assertEquals(DesktopOverlayPhase.ENTERING, widgetsEntering.phase)
        assertEquals(DesktopHomeOverlay.WIDGETS, widgetsEntering.displayedOverlay)
        assertFalse(widgetsEntering.contentMounted)

        val widgetsVisible = widgetsEntering.animationSettled(visible = true)
        assertEquals(DesktopOverlayPhase.VISIBLE, widgetsVisible.phase)
        assertTrue(widgetsVisible.contentMounted)
    }

    @Test
    fun `closing a visible overlay retains its content throughout the exit`() {
        val visible = DesktopOverlayTransitionState()
            .requestOverlay(DesktopHomeOverlay.ALL_APPS)
            .animationSettled(visible = true)

        val exiting = visible.requestOverlay(null)

        assertEquals(DesktopOverlayPhase.EXITING, exiting.phase)
        assertTrue(exiting.contentMounted)
        assertFalse(exiting.targetVisible)
    }

    @Test
    fun `a new request replaces the pending overlay during exit`() {
        val exiting = visible(DesktopHomeOverlay.ALL_APPS)
            .requestOverlay(DesktopHomeOverlay.WIDGETS)
            .requestOverlay(DesktopHomeOverlay.ALL_APPS)

        assertEquals(DesktopOverlayPhase.EXITING, exiting.phase)
        assertEquals(DesktopHomeOverlay.ALL_APPS, exiting.pendingOverlay)

        val reopening = exiting.animationSettled(visible = false)
        assertEquals(DesktopOverlayPhase.ENTERING, reopening.phase)
        assertEquals(DesktopHomeOverlay.ALL_APPS, reopening.displayedOverlay)
    }

    @Test
    fun `clearing a pending switch finishes as closed`() {
        val exiting = visible(DesktopHomeOverlay.ALL_APPS)
            .requestOverlay(DesktopHomeOverlay.WIDGETS)
            .requestOverlay(null)

        val closed = exiting.animationSettled(visible = false)

        assertEquals(DesktopOverlayPhase.CLOSED, closed.phase)
        assertNull(closed.displayedOverlay)
        assertNull(closed.pendingOverlay)
        assertFalse(closed.contentMounted)
    }

    @Test
    fun `irrelevant animation callbacks do not advance the state`() {
        val entering = DesktopOverlayTransitionState()
            .requestOverlay(DesktopHomeOverlay.WIDGETS)

        assertEquals(entering, entering.animationSettled(visible = false))

        val visible = entering.animationSettled(visible = true)
        assertEquals(visible, visible.animationSettled(visible = true))
    }

    private fun visible(overlay: DesktopHomeOverlay): DesktopOverlayTransitionState =
        DesktopOverlayTransitionState()
            .requestOverlay(overlay)
            .animationSettled(visible = true)
}
