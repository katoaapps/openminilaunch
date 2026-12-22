package com.katoaapps.openminilaunch.ui.launcher.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopHomeStateTest {
    @Test
    fun `tapping the active overlay trigger closes it`() {
        val state = DesktopHomeState()

        state.toggle(DesktopHomeOverlay.ALL_APPS)
        assertEquals(DesktopHomeOverlay.ALL_APPS, state.overlay)

        state.toggle(DesktopHomeOverlay.ALL_APPS)
        assertNull(state.overlay)
    }

    @Test
    fun `tapping another overlay trigger requests the new overlay`() {
        val state = DesktopHomeState()

        state.toggle(DesktopHomeOverlay.ALL_APPS)
        state.toggle(DesktopHomeOverlay.WIDGETS)

        assertEquals(DesktopHomeOverlay.WIDGETS, state.overlay)
    }

    @Test
    fun `input remains blocked while a dismissed layer is exiting`() {
        val state = DesktopHomeState()
        assertTrue(state.backgroundActive)

        state.toggle(DesktopHomeOverlay.WIDGETS)
        assertFalse(state.backgroundActive)

        state.updateTransitionActive(true)

        state.dismissLayer()

        assertNull(state.overlay)
        assertTrue(state.layerActive)
        assertFalse(state.backgroundActive)

        state.updateTransitionActive(false)
        assertFalse(state.layerActive)
        assertTrue(state.backgroundActive)
    }
}
