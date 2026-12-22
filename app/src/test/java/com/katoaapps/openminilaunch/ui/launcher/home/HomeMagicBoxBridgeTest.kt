package com.katoaapps.openminilaunch.ui.launcher.home

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeMagicBoxBridgeTest {
    @Test fun `pending Desktop launch hides expanded Home and does not give it the command`() {
        val presentation = HomeMagicBoxPresentation(
            desktopLayout = true,
            panelActive = false,
            sessionExpanded = true,
            handoff = DesktopMagicBoxHotkeyHandoff.PANEL_PENDING,
        )

        assertFalse(presentation.expandedOnHome)
        assertFalse(presentation.showsCollapsedMinkBar)
        assertFalse(presentation.homeConsumesCompanionHotkey)
    }

    @Test fun `active window keeps Home collapsed until ownership returns`() {
        val window = HomeMagicBoxPresentation(
            desktopLayout = true,
            panelActive = true,
            sessionExpanded = true,
            handoff = DesktopMagicBoxHotkeyHandoff.IDLE,
        )
        val compact = HomeMagicBoxPresentation(
            desktopLayout = false,
            panelActive = true,
            sessionExpanded = true,
            handoff = DesktopMagicBoxHotkeyHandoff.IDLE,
        )

        assertTrue(window.desktopPanelActive)
        assertFalse(window.expandedOnHome)
        assertTrue(window.showsCollapsedMinkBar)
        assertFalse(window.homeConsumesCompanionHotkey)
        assertFalse(compact.desktopPanelActive)
        assertTrue(compact.expandedOnHome)
        assertFalse(compact.showsCollapsedMinkBar)
        assertTrue(compact.homeConsumesCompanionHotkey)
    }

    @Test fun `rejected window expansion remains an in-Home command`() {
        val presentation = HomeMagicBoxPresentation(
            desktopLayout = true,
            panelActive = false,
            sessionExpanded = true,
            handoff = DesktopMagicBoxHotkeyHandoff.HOME_FALLBACK,
        )

        assertTrue(presentation.expandedOnHome)
        assertTrue(presentation.homeConsumesCompanionHotkey)
        assertFalse(presentation.showsCollapsedMinkBar)
    }
}
