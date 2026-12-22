package com.katoaapps.openminilaunch.ui.launcher.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.katoaapps.openminilaunch.ui.magic.MagicBoxSessionState

internal class HomeMagicBoxPresentation(
    private val desktopLayout: Boolean,
    panelActive: Boolean,
    sessionExpanded: Boolean,
    handoff: DesktopMagicBoxHotkeyHandoff,
) {
    val desktopPanelActive = desktopLayout && panelActive
    val expandedOnHome = sessionExpanded && !desktopPanelActive &&
        !handoff.suppressesHomeExpandedPresentation
    val homeConsumesCompanionHotkey = !desktopLayout || handoff.homeConsumesPendingRequest
    val showsCollapsedMinkBar = desktopLayout && !expandedOnHome &&
        !handoff.suppressesHomeExpandedPresentation
}

internal class HomeMagicBoxBridge(
    val presentation: HomeMagicBoxPresentation,
    val openFromDesktopShortcut: () -> Unit,
    val onDesktopMinkBarHotkey: (Char) -> Unit,
)

/** Home-side routing only; the launcher session and the Desktop Activity still own the editor. */
@Composable
internal fun rememberHomeMagicBoxBridge(
    desktopLayout: Boolean,
    session: MagicBoxSessionState,
    openDesktopPanel: () -> Boolean,
    onHomeExpansionChanged: (Boolean) -> Unit,
    dismissDesktopLayer: () -> Unit,
): HomeMagicBoxBridge {
    var handoff by remember(desktopLayout) { mutableStateOf(DesktopMagicBoxHotkeyHandoff.IDLE) }
    val activePanels by DesktopPanelSession.activeSelections.collectAsState()
    val sessionExpanded = session.expanded
    val presentation = HomeMagicBoxPresentation(
        desktopLayout = desktopLayout,
        panelActive = desktopLayout &&
            activePanels.any { it.destination == DesktopPanelDestination.MAGIC_BOX },
        sessionExpanded = sessionExpanded,
        handoff = handoff,
    )
    val expandedOnHome = presentation.expandedOnHome
    val desktopPanelActive = presentation.desktopPanelActive

    LaunchedEffect(expandedOnHome) { onHomeExpansionChanged(expandedOnHome) }
    LaunchedEffect(desktopLayout, desktopPanelActive, sessionExpanded, handoff) {
        handoff = reconcileDesktopMagicBoxHotkeyHandoff(
            current = handoff,
            desktopLayout = desktopLayout,
            panelActive = desktopPanelActive,
            sessionExpanded = sessionExpanded,
        )
    }
    LaunchedEffect(expandedOnHome, desktopLayout) {
        if (desktopLayout && expandedOnHome) dismissDesktopLayer()
    }

    val expandHome = { session.expandedState.value = true }
    return HomeMagicBoxBridge(
        presentation = presentation,
        openFromDesktopShortcut = {
            openDesktopPanelOrFallback(openPanel = openDesktopPanel, openHomeSurface = expandHome)
        },
        onDesktopMinkBarHotkey = { trigger ->
            routeDesktopMinkBarHotkey(
                trigger = trigger,
                panelAlreadyActive = DesktopPanelSession.activeSelections.value.any {
                    it.destination == DesktopPanelDestination.MAGIC_BOX
                },
                openPanel = openDesktopPanel,
                onHandoffChanged = { handoff = it },
                expandHomeFallback = expandHome,
                requestHotkey = session::requestCompanionHotkey,
            )
        },
    )
}
