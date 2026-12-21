package com.katoaapps.openminilaunch.ui.launcher.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopMagicBoxHotkeyHandoffTest {
    @Test fun `accepted panel consumes command without expanding Home`() {
        val events = mutableListOf<String>()
        var handoff = DesktopMagicBoxHotkeyHandoff.IDLE

        routeDesktopMinkBarHotkey(
            trigger = '@',
            openPanel = {
                events += "open-panel"
                true
            },
            onHandoffChanged = {
                handoff = it
                events += "handoff-${it.name}"
            },
            expandHomeFallback = { events += "expand-home" },
            requestHotkey = { events += "request-$it" },
        )

        assertEquals(DesktopMagicBoxHotkeyHandoff.PANEL_PENDING, handoff)
        assertTrue(handoff.suppressesHomeExpandedPresentation)
        assertFalse(handoff.homeConsumesPendingRequest)
        assertEquals(
            listOf("open-panel", "handoff-PANEL_PENDING", "request-@"),
            events,
        )
        assertEquals(
            DesktopMagicBoxHotkeyHandoff.IDLE,
            reconcileDesktopMagicBoxHotkeyHandoff(
                current = handoff,
                desktopLayout = true,
                panelActive = true,
                sessionExpanded = true,
            ),
        )
    }

    @Test fun `rejected panel sends the same command through Home fallback`() {
        val events = mutableListOf<String>()
        var handoff = DesktopMagicBoxHotkeyHandoff.IDLE

        routeDesktopMinkBarHotkey(
            trigger = '@',
            openPanel = {
                events += "open-panel"
                false
            },
            onHandoffChanged = {
                handoff = it
                events += "handoff-${it.name}"
            },
            expandHomeFallback = { events += "expand-home" },
            requestHotkey = { events += "request-$it" },
        )

        assertEquals(DesktopMagicBoxHotkeyHandoff.HOME_FALLBACK, handoff)
        assertFalse(handoff.suppressesHomeExpandedPresentation)
        assertTrue(handoff.homeConsumesPendingRequest)
        assertEquals(
            listOf("open-panel", "handoff-HOME_FALLBACK", "expand-home", "request-@"),
            events,
        )
        assertEquals(
            DesktopMagicBoxHotkeyHandoff.HOME_FALLBACK,
            reconcileDesktopMagicBoxHotkeyHandoff(
                current = handoff,
                desktopLayout = true,
                panelActive = false,
                sessionExpanded = true,
            ),
        )
        assertEquals(
            DesktopMagicBoxHotkeyHandoff.IDLE,
            reconcileDesktopMagicBoxHotkeyHandoff(
                current = handoff,
                desktopLayout = true,
                panelActive = false,
                sessionExpanded = false,
            ),
        )
    }

    @Test fun `leaving Desktop clears any pending handoff`() {
        assertEquals(
            DesktopMagicBoxHotkeyHandoff.IDLE,
            reconcileDesktopMagicBoxHotkeyHandoff(
                current = DesktopMagicBoxHotkeyHandoff.PANEL_PENDING,
                desktopLayout = false,
                panelActive = false,
                sessionExpanded = true,
            ),
        )
    }
}
