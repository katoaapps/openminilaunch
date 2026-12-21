package com.katoaapps.openminilaunch.ui.launcher.home

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import com.katoaapps.openminilaunch.data.LauncherStore
import com.katoaapps.openminilaunch.features.wellbeing.MinkAppAccessState
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.ui.minkspace.core.MinkSpacePresentationState
import com.katoaapps.openminilaunch.ui.minkspace.core.activeMinkSpaceMiniApps
import com.katoaapps.openminilaunch.ui.theme.Dimens
import kotlin.math.roundToInt

@Stable
internal class DesktopHomeState {
    var overlay by mutableStateOf<DesktopHomeOverlay?>(null)
        private set
    private var transitionActive by mutableStateOf(false)

    val layerActive: Boolean
        get() = overlay != null || transitionActive

    val backgroundActive: Boolean
        get() = !layerActive

    fun toggle(requestedOverlay: DesktopHomeOverlay) {
        overlay = requestedOverlay.takeUnless { it == overlay }
    }

    fun dismissLayer() {
        overlay = null
    }

    fun updateTransitionActive(active: Boolean) {
        transitionActive = active
    }
}

@Composable
internal fun rememberDesktopHomeState(desktopLayout: Boolean): DesktopHomeState =
    remember(desktopLayout) { DesktopHomeState() }

@Composable
internal fun DesktopHomeScaffold(
    store: LauncherStore,
    actions: DeviceActions,
    state: DesktopHomeState,
    appAccessState: MinkAppAccessState,
    minkStatusActive: Boolean,
    updateAvailable: Boolean,
    canvasHeight: Dp,
    keyboardLift: Dp,
    magicBoxWidth: Dp,
    todoJumpToken: Int,
    minkSpaceOpenRequestToken: Int,
    minkSpacePresentation: MinkSpacePresentationState,
    onMinkDay: () -> Unit,
    onUpdate: () -> Unit,
    onConversations: () -> Unit,
    openTodos: () -> Unit,
    openVCardSettings: () -> Unit,
    openMinkSpaceSettings: () -> Unit,
    onTodoCenterChanged: (androidx.compose.ui.geometry.Offset) -> Unit,
    onPausedApp: (String) -> Unit,
    onOpenDrawer: () -> Unit,
    onDismissKeyboard: () -> Unit,
    showMinkBar: Boolean,
    onMinkBarHotkey: (Char) -> Unit,
    modifier: Modifier = Modifier,
) {
    val activePanelSelections by DesktopPanelSession.activeSelections.collectAsState()
    val allAppsActive = state.overlay == DesktopHomeOverlay.ALL_APPS ||
        activePanelSelections.any { it.destination == DesktopPanelDestination.ALL_APPS }
    val widgetsActive = state.overlay == DesktopHomeOverlay.WIDGETS ||
        activePanelSelections.any { it.destination == DesktopPanelDestination.WIDGETS }
    var contentTopInWindowPixels by remember { mutableStateOf<Int?>(null) }
    var taskbarTopInWindowPixels by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(contentTopInWindowPixels, taskbarTopInWindowPixels) {
        actions.updateDesktopUsableVerticalBounds(
            contentTopPixels = contentTopInWindowPixels,
            taskbarTopPixels = taskbarTopInWindowPixels,
        )
    }
    DisposableEffect(actions) {
        onDispose {
            actions.updateDesktopUsableVerticalBounds(
                contentTopPixels = null,
                taskbarTopPixels = null,
            )
        }
    }
    val miniAppPlacement = store.desktopMiniAppBarPlacement
    val minkBarPlacement = store.desktopMinkBarPlacement
    val edgeAvailableHeight = (canvasHeight - DesktopPopoverMargin * 2).coerceAtLeast(Dimens.dp0)
    val miniAppRailHeight = desktopMiniAppRailHeight(
        miniAppCount = activeMinkSpaceMiniApps(store).size,
        maximumHeight = edgeAvailableHeight,
    )
    val minkBarHeight = desktopMinkBarHeight(edgeAvailableHeight)
    val edgeBarGap = Dimens.dp8

    LaunchedEffect(
        showMinkBar,
        canvasHeight,
        miniAppPlacement,
        miniAppRailHeight,
    ) {
        if (showMinkBar) {
            store.updateDesktopMinkBarPlacement(
                resolveDesktopEdgeBarPlacement(
                    requested = minkBarPlacement,
                    movingHeightPixels = minkBarHeight.value,
                    occupiedPlacement = miniAppPlacement,
                    occupiedHeightPixels = miniAppRailHeight.value,
                    availableHeightPixels = edgeAvailableHeight.value,
                    gapPixels = edgeBarGap.value,
                ),
            )
        }
    }

    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            DesktopStatusBar(
                store = store,
                actions = actions,
                minkStatusActive = minkStatusActive,
                updateAvailable = updateAvailable,
                onMinkDay = onMinkDay,
                onUpdate = onUpdate,
                onNotifications = actions::expandNotificationShade,
                onConversations = {
                    onDismissKeyboard()
                    if (!DesktopPanelSession.closeIfActive(
                            DesktopPanelDestination.CONVERSATIONS,
                        )
                    ) {
                        state.dismissLayer()
                        openDesktopPanelOrFallback(
                            openPanel = actions::openDesktopConversationsPanel,
                            openHomeSurface = onConversations,
                        )
                    }
                },
                modifier = Modifier.desktopTalkBackTraversalGroup(
                    DesktopTalkBackRegion.STATUS_BAR,
                ),
            )
            Box(
                Modifier.fillMaxWidth().weight(1f)
                    .onGloballyPositioned { coordinates ->
                        contentTopInWindowPixels = coordinates.positionInWindow().y.roundToInt()
                    }
                    .navigationBarsPadding()
                    .padding(
                        bottom = DesktopTaskbarHeight +
                            DesktopTaskbarBottomPadding + keyboardLift,
                    )
                    .desktopTalkBackTraversalGroup(DesktopTalkBackRegion.WORKSPACE),
            ) {
                Box(
                    Modifier.fillMaxSize().then(
                        if (state.backgroundActive) {
                            Modifier
                        } else {
                            Modifier.focusProperties { canFocus = false }
                                .clearAndSetSemantics { }
                        },
                    ),
                ) {
                    DesktopMiniAppSidecar(
                        store = store,
                        actions = actions,
                        appAccessState = appAccessState,
                        maximumHeight = canvasHeight,
                        todoJumpToken = todoJumpToken,
                        openRequestToken = minkSpaceOpenRequestToken,
                        minkSpacePresentation = minkSpacePresentation,
                        openTodos = openTodos,
                        openVCardSettings = openVCardSettings,
                        openMinkSpaceSettings = openMinkSpaceSettings,
                        onTodoCenterChanged = onTodoCenterChanged,
                        onPausedApp = onPausedApp,
                        onOpenDrawer = {
                            onDismissKeyboard()
                            onOpenDrawer()
                        },
                        placement = miniAppPlacement,
                        occupiedPlacement = minkBarPlacement.takeIf { showMinkBar },
                        occupiedBarHeight = minkBarHeight,
                        onPlacementRequest = store::updateDesktopMiniAppBarPlacement,
                        active = state.backgroundActive,
                    )
                    if (showMinkBar) {
                        DesktopMinkBar(
                            store = store,
                            maximumHeight = canvasHeight,
                            placement = minkBarPlacement,
                            occupiedPlacement = miniAppPlacement,
                            occupiedBarHeight = miniAppRailHeight,
                            onPlacementRequest = store::updateDesktopMinkBarPlacement,
                            onHotkey = onMinkBarHotkey,
                        )
                    }
                }
                DesktopHomeOverlayLayer(
                    overlay = state.overlay,
                    store = store,
                    actions = actions,
                    onDismiss = state::dismissLayer,
                    onTransitionActiveChange = state::updateTransitionActive,
                )
            }
        }
        DesktopTaskbar(
            store = store,
            actions = actions,
            appAccessState = appAccessState,
            magicBoxWidth = magicBoxWidth,
            keyboardLift = keyboardLift,
            allAppsActive = allAppsActive,
            widgetsActive = widgetsActive,
            onOpenAllApps = {
                onDismissKeyboard()
                if (!DesktopPanelSession.closeIfActive(DesktopPanelDestination.ALL_APPS)) {
                    state.dismissLayer()
                    openDesktopPanelOrFallback(
                        openPanel = actions::openDesktopAllAppsPanel,
                        openHomeSurface = { state.toggle(DesktopHomeOverlay.ALL_APPS) },
                    )
                }
            },
            onOpenDrawer = {
                onDismissKeyboard()
                onOpenDrawer()
            },
            onOpenWidgets = {
                onDismissKeyboard()
                if (!DesktopPanelSession.closeIfActive(DesktopPanelDestination.WIDGETS)) {
                    state.dismissLayer()
                    openDesktopPanelOrFallback(
                        openPanel = actions::openDesktopWidgetsPanel,
                        openHomeSurface = { state.toggle(DesktopHomeOverlay.WIDGETS) },
                    )
                }
            },
            onTaskbarTopChanged = { taskbarTop ->
                taskbarTopInWindowPixels = taskbarTop
            },
            onPausedApp = onPausedApp,
            modifier = Modifier.align(Alignment.BottomCenter)
                .desktopTalkBackTraversalGroup(DesktopTalkBackRegion.TASKBAR),
        )
    }
}
