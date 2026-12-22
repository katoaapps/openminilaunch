package com.katoaapps.openminilaunch.ui.launcher.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeTransientUiStateTest {
    @Test fun `dismissing drawer child surfaces leaves the drawer open`() {
        val state = HomeTransientUiState()
        state.openDrawer()
        state.openQuickAppsEditor()
        assertTrue(state.drawerOpen)
        assertTrue(state.quickAppsEditorOpen)

        state.dismissQuickAppsEditor()
        state.showPausedApp("example.paused")
        assertFalse(state.quickAppsEditorOpen)
        assertEquals("example.paused", state.pausedAppPackage)

        state.dismissPausedApp()
        assertTrue(state.drawerOpen)
        assertNull(state.pausedAppPackage)
    }

    @Test fun `Classic can open the Quick Apps editor without mounting the drawer sheet`() {
        val state = HomeTransientUiState()
        state.openQuickAppsEditor()

        assertFalse(state.drawerOpen)
        assertTrue(state.quickAppsEditorOpen)
    }
}
