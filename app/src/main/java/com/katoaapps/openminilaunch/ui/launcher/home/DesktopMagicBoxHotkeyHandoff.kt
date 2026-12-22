package com.katoaapps.openminilaunch.ui.launcher.home

/**
 * Keeps a Desktop MinkBar command out of Home while its dedicated Magic Box panel is starting.
 * The established in-Home surface consumes the same pending request only when window launch fails.
 */
internal enum class DesktopMagicBoxHotkeyHandoff {
    IDLE,
    PANEL_PENDING,
    HOME_FALLBACK;

    val suppressesHomeExpandedPresentation: Boolean
        get() = this == PANEL_PENDING

    val homeConsumesPendingRequest: Boolean
        get() = this == HOME_FALLBACK
}

/** Destination state is published before the shared request so only the intended host can consume it. */
internal fun routeDesktopMinkBarHotkey(
    trigger: Char,
    panelAlreadyActive: Boolean,
    openPanel: () -> Boolean,
    onHandoffChanged: (DesktopMagicBoxHotkeyHandoff) -> Unit,
    expandHomeFallback: () -> Unit,
    requestHotkey: (Char) -> Unit,
) {
    val panelAccepted = openPanel()
    val handoff = when {
        // A registered panel can still consume the request if bringing it forward fails.
        panelAlreadyActive -> DesktopMagicBoxHotkeyHandoff.IDLE
        panelAccepted -> DesktopMagicBoxHotkeyHandoff.PANEL_PENDING
        else -> DesktopMagicBoxHotkeyHandoff.HOME_FALLBACK
    }
    onHandoffChanged(handoff)
    if (handoff == DesktopMagicBoxHotkeyHandoff.HOME_FALLBACK) {
        expandHomeFallback()
    }
    requestHotkey(trigger)
}

internal fun reconcileDesktopMagicBoxHotkeyHandoff(
    current: DesktopMagicBoxHotkeyHandoff,
    desktopLayout: Boolean,
    panelActive: Boolean,
    sessionExpanded: Boolean,
): DesktopMagicBoxHotkeyHandoff = when {
    !desktopLayout || panelActive -> DesktopMagicBoxHotkeyHandoff.IDLE
    current == DesktopMagicBoxHotkeyHandoff.HOME_FALLBACK && !sessionExpanded ->
        DesktopMagicBoxHotkeyHandoff.IDLE
    else -> current
}
