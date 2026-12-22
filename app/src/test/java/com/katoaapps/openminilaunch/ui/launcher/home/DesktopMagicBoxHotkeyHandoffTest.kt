package com.katoaapps.openminilaunch.ui.launcher.home

import com.katoaapps.openminilaunch.ui.magic.MagicBoxSessionState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopMagicBoxHotkeyHandoffTest {
    @Test fun `accepted panel consumes command without expanding Home`() {
        val events = mutableListOf<String>()
        var handoff = DesktopMagicBoxHotkeyHandoff.IDLE

        routeDesktopMinkBarHotkey(
            trigger = '@',
            panelAlreadyActive = false,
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
            panelAlreadyActive = false,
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

    @Test fun `a previous host cannot consume a newer fallback command`() {
        val session = MagicBoxSessionState.empty()
        var handoff = DesktopMagicBoxHotkeyHandoff.IDLE
        fun request(trigger: Char, panelAccepted: Boolean) {
            routeDesktopMinkBarHotkey(
                trigger = trigger,
                panelAlreadyActive = false,
                openPanel = { panelAccepted },
                onHandoffChanged = { handoff = it },
                expandHomeFallback = { session.expandedState.value = true },
                requestHotkey = session::requestCompanionHotkey,
            )
        }

        request('@', panelAccepted = true)
        val windowRequest = checkNotNull(session.companionHotkeyRequestState.value)
        assertFalse(handoff.homeConsumesPendingRequest)
        assertFalse(session.expanded)

        request('-', panelAccepted = false)
        val homeRequest = checkNotNull(session.companionHotkeyRequestState.value)
        session.consumeCompanionHotkeyRequest(windowRequest.serial)

        assertTrue(handoff.homeConsumesPendingRequest)
        assertTrue(session.expanded)
        assertEquals('-', homeRequest.trigger)
        assertEquals(homeRequest, session.companionHotkeyRequestState.value)
        session.consumeCompanionHotkeyRequest(homeRequest.serial)
        assertNull(session.companionHotkeyRequestState.value)
    }

    @Test fun `second shortcut in existing panel leaves Home bar visible after system close`() {
        var handoff = DesktopMagicBoxHotkeyHandoff.IDLE
        val requests = mutableListOf<Char>()
        fun press(trigger: Char, panelActive: Boolean) {
            routeDesktopMinkBarHotkey(
                trigger = trigger,
                panelAlreadyActive = panelActive,
                openPanel = { true },
                onHandoffChanged = { handoff = it },
                expandHomeFallback = { error("An accepted panel owns the command") },
                requestHotkey = { requests.add(it) },
            )
        }
        press('@', panelActive = false)
        assertEquals(DesktopMagicBoxHotkeyHandoff.PANEL_PENDING, handoff)
        handoff = reconcileDesktopMagicBoxHotkeyHandoff(
            current = handoff,
            desktopLayout = true,
            panelActive = true,
            sessionExpanded = true,
        )
        press('#', panelActive = true)
        assertEquals(listOf('@', '#'), requests)
        assertEquals(DesktopMagicBoxHotkeyHandoff.IDLE, handoff)
        val afterSystemClose = HomeMagicBoxPresentation(
            desktopLayout = true,
            panelActive = false,
            sessionExpanded = false,
            handoff = handoff,
        )
        assertTrue(afterSystemClose.showsCollapsedMinkBar)
        assertFalse(afterSystemClose.homeConsumesCompanionHotkey)
    }

    @Test fun `focus failure does not reroute a shortcut out of a registered panel`() {
        var handoff: DesktopMagicBoxHotkeyHandoff? = null
        val requests = mutableListOf<Char>()
        routeDesktopMinkBarHotkey(
            trigger = '#',
            panelAlreadyActive = true,
            openPanel = { false },
            onHandoffChanged = { handoff = it },
            expandHomeFallback = { error("The registered panel still owns the request") },
            requestHotkey = { requests.add(it) },
        )
        assertEquals(listOf('#'), requests)
        assertEquals(DesktopMagicBoxHotkeyHandoff.IDLE, handoff)
    }
}
