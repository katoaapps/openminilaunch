package com.katoaapps.openminilaunch.ui.launcher.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.katoaapps.openminilaunch.data.LauncherStore
import com.katoaapps.openminilaunch.model.CommunicationRecipient
import com.katoaapps.openminilaunch.model.ContactAppRoute
import com.katoaapps.openminilaunch.model.LauncherShortcutTarget
import com.katoaapps.openminilaunch.model.resolveLauncherKeyboardHeightDp
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.ui.conversations.openConversationCenterOnShiftEnter
import com.katoaapps.openminilaunch.ui.keyboard.LauncherKeyboardHotkeyBarHeight
import com.katoaapps.openminilaunch.ui.magic.MagicBoxSessionState
import com.katoaapps.openminilaunch.ui.minkspace.core.MinkSpacePresentationState
import com.katoaapps.openminilaunch.ui.onboarding.HomeTourTarget
import com.katoaapps.openminilaunch.ui.onboarding.homeTourTarget
import com.katoaapps.openminilaunch.ui.settings.SettingsDestination
import com.katoaapps.openminilaunch.ui.theme.Dimens
import com.katoaapps.openminilaunch.ui.wellbeing.rememberMinkAppAccessState

@Composable
internal fun HomeScreen(
    store: LauncherStore,
    actions: DeviceActions,
    openSettings: (SettingsDestination) -> Unit,
    openTodos: () -> Unit,
    openVCardSettings: () -> Unit,
    openConversations: () -> Unit,
    openWhatsNew: () -> Unit,
    openMinkDay: () -> Unit,
    onComposeMessage: (CommunicationRecipient, ContactAppRoute) -> Unit = { _, _ -> },
    onComposeConversationMessage: (LauncherShortcutTarget) -> Unit = {},
    minkStatusActive: Boolean,
    onMagicExpandedChange: (Boolean) -> Unit,
    onMinkSpaceExpandedChange: (Boolean) -> Unit = {},
    keyboardInputEnabled: Boolean,
    homeRequestToken: Int,
    quickDrawerTourRequestToken: Long = 0L,
    onQuickDrawerTourRequestHandled: () -> Unit = {},
    magicBoxSessionState: MagicBoxSessionState,
    minkSpacePresentation: MinkSpacePresentationState,
    paneModifier: Modifier = Modifier.fillMaxSize(),
    collapsedBarMaxWidth: Dp = Dimens.dp620,
    collapsedBarOffsetX: Dp = Dimens.dp0,
    twoPanelLayout: Boolean = false,
    desktopLayout: Boolean = false,
    classicLayout: Boolean = false,
    onPaneInteracted: () -> Unit = {},
    onHorizontalDrag: ((Float) -> Unit)? = null,
    onHorizontalDragFinished: ((Float, Long) -> Unit)? = null,
) {
    val desktopMagicWidth = desktopMagicBoxWidth(
        LocalConfiguration.current.screenWidthDp.dp,
    )
    val transientUi = remember { HomeTransientUiState() }
    var minkSpaceOpenRequestToken by remember { mutableIntStateOf(0) }
    val desktopHomeState = rememberDesktopHomeState(desktopLayout)
    val magicBoxBridge = rememberHomeMagicBoxBridge(
        desktopLayout = desktopLayout,
        session = magicBoxSessionState,
        openDesktopPanel = actions::openDesktopMagicBoxPanel,
        onHomeExpansionChanged = onMagicExpandedChange,
        dismissDesktopLayer = desktopHomeState::dismissLayer,
    )
    val magicBoxPresentation = magicBoxBridge.presentation
    val homeMagicExpanded = magicBoxPresentation.expandedOnHome
    var classicUiState by remember(classicLayout) {
        mutableStateOf(ClassicLauncherUiState())
    }
    var launcherKeyboardVisible by remember { mutableStateOf(false) }
    var magicBoxFocusRearmToken by remember { mutableIntStateOf(0) }
    var keyboardDismissRequestToken by remember { mutableIntStateOf(0) }
    val homeKeyboardInputEnabled = keyboardInputEnabled &&
        (!classicLayout || classicUiState.homeKeyboardInputAllowed)
    val autoOpenSoftwareKeyboardOnHome = if (desktopLayout) {
        store.openSoftwareKeyboardOnDesktopHome
    } else {
        store.openSoftwareKeyboardOnHome
    }
    val showHomeMagicBox = !classicLayout ||
        classicUiState.shouldShowHomeMagicBox(
            magicExpanded = homeMagicExpanded,
            messageHandoffConfirmationVisible =
                magicBoxSessionState.messageHandoffConfirmationVisible,
        )
    val appAccessState by rememberMinkAppAccessState(store, minkStatusActive)
    val lockAction = rememberHomeDoubleTapToLock(actions)
    LaunchedEffect(quickDrawerTourRequestToken, classicLayout) {
        if (quickDrawerTourRequestToken > 0L && !classicLayout) {
            keyboardDismissRequestToken++
            transientUi.openDrawer()
        }
    }
    LaunchedEffect(minkSpacePresentation.isExpanded) {
        onMinkSpaceExpandedChange(minkSpacePresentation.isExpanded)
    }

    val todoFeedback = rememberHomeTodoFeedback(store)
    val releaseUpdates = rememberHomeAppUpdateReminder(store, homeRequestToken)

    Box(
        Modifier.fillMaxSize()
            .desktopTalkBackTraversalRoot(enabled = desktopLayout)
            .desktopHomeKeyboardShortcuts(
            enabled = desktopLayout && homeKeyboardInputEnabled &&
                !desktopHomeState.layerActive && !homeMagicExpanded,
            onCommand = { command ->
                when (command) {
                    DesktopHomeKeyboardCommand.OPEN_MAGIC_BOX -> magicBoxBridge.openFromDesktopShortcut()
                    DesktopHomeKeyboardCommand.OPEN_CONVERSATIONS -> {
                        openDesktopPanelOrFallback(
                            openPanel = actions::openDesktopConversationsPanel,
                            openHomeSurface = openConversations,
                        )
                    }
                    DesktopHomeKeyboardCommand.OPEN_MINK_SPACE -> {
                        minkSpaceOpenRequestToken++
                    }
                }
            },
        ).openConversationCenterOnShiftEnter(
            enabled = !desktopLayout && homeKeyboardInputEnabled &&
                !classicUiState.conversationsActive &&
                !desktopHomeState.layerActive,
            onOpen = openConversations,
        ),
    ) {
        BoxWithConstraints(
            paneModifier
                .homeTourTarget(HomeTourTarget.GESTURES)
                .homePaneGestures(
                    magicExpanded = homeMagicExpanded,
                    verticalGesturesEnabled = !minkSpacePresentation.isExpanded &&
                        (!classicLayout || classicUiState.verticalGesturesEnabled) &&
                        !desktopHomeState.layerActive,
                    // Classic folder grids own scrolling and route their reached-edge gestures
                    // locally. Quick Apps still uses this Home-level detector.
                    observeVerticalGesturesBeforeChildren = false,
                    horizontalGesturesEnabled = !minkSpacePresentation.isExpanded &&
                        !desktopHomeState.layerActive,
                    onPaneInteracted = onPaneInteracted,
                    onHorizontalDrag = onHorizontalDrag,
                    onHorizontalDragFinished = onHorizontalDragFinished,
                    onSwipeUp = actions::openAllApps,
                    onSwipeDown = actions::expandNotificationShade,
                    onDoubleTap = lockAction.request,
                ),
        ) {
            val desktopCanvasHeight = maxHeight
            val qwertyHome = maxHeight <= maxWidth * 1.55f
            val homeHorizontalPadding = if (qwertyHome) Dimens.dp14 else Dimens.dp22
            val headerActionSize = if (qwertyHome) Dimens.dp40 else Dimens.dp48
            val headerIconSize = if (qwertyHome) Dimens.dp21 else Dimens.dp24
            val focusPanelHeight = if (twoPanelLayout) {
                (maxHeight * .7f).coerceIn(Dimens.dp350, Dimens.dp420)
            } else {
                (maxWidth * .78f).coerceIn(Dimens.dp310, Dimens.dp350)
            }
            val imeBottom = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
            val navigationBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val visibleMinkKeyboardHeight = if (
                launcherKeyboardVisible &&
                homeKeyboardInputEnabled &&
                store.launcherKeyboardPreferences.useMinkKeyboard
            ) {
                resolveLauncherKeyboardHeightDp(
                    preferences = store.launcherKeyboardPreferences,
                    screenWidthDp = maxWidth.value.toInt(),
                    screenHeightDp = maxHeight.value.toInt(),
                ).dp + Dimens.dp8
            } else {
                Dimens.dp0
            }
            val dockedMinkKeyboardHeight = if (shouldReserveDockedMinkKeyboard(
                layoutReservesKeyboardSpace = classicLayout || twoPanelLayout || desktopLayout,
                magicExpanded = homeMagicExpanded,
                launcherKeyboardVisible = launcherKeyboardVisible,
                keyboardInputEnabled = homeKeyboardInputEnabled,
                autoOpenKeyboardOnHome = autoOpenSoftwareKeyboardOnHome,
                useMinkKeyboard = store.launcherKeyboardPreferences.useMinkKeyboard,
            )) {
                visibleMinkKeyboardHeight
            } else {
                Dimens.dp0
            }
            val desktopKeyboardLift = desktopTaskbarKeyboardLift(
                desktopLayout = desktopLayout,
                imeBottom = imeBottom,
                navigationBottom = navigationBottom,
                dockedMinkKeyboardHeight = dockedMinkKeyboardHeight,
            )
            val softInputRowHeight = homeSoftInputReservationHeight(
                magicExpanded = homeMagicExpanded,
                bottomAlignedMinkPanel = !classicLayout && store.alignHomePanelBottom,
                systemKeyboardHeight = (imeBottom - navigationBottom)
                    .coerceAtLeast(Dimens.dp0),
                dockedMinkKeyboardHeight = dockedMinkKeyboardHeight,
                visibleMinkKeyboardHeight = visibleMinkKeyboardHeight,
            )
            val homeHotkeyBarHeight = if (
                !homeMagicExpanded &&
                !launcherKeyboardVisible &&
                homeKeyboardInputEnabled
            ) {
                LauncherKeyboardHotkeyBarHeight + Dimens.dp8
            } else {
                Dimens.dp0
            }
            Box(
                Modifier.fillMaxSize()
                    .blur(if (homeMagicExpanded) Dimens.dp10 else Dimens.dp0)
                    .then(
                        if (homeMagicExpanded) Modifier.focusProperties { canFocus = false }
                        else Modifier,
                    ),
            ) {
                if (desktopLayout) {
                    DesktopHomeScaffold(
                        store = store,
                        actions = actions,
                        state = desktopHomeState,
                        appAccessState = appAccessState,
                        minkStatusActive = minkStatusActive,
                        updateAvailable = releaseUpdates.available,
                        canvasHeight = desktopCanvasHeight,
                        keyboardLift = desktopKeyboardLift,
                        magicBoxWidth = desktopMagicWidth,
                        todoJumpToken = todoFeedback.state.jumpToken,
                        minkSpaceOpenRequestToken = minkSpaceOpenRequestToken,
                        minkSpacePresentation = minkSpacePresentation,
                        onMinkDay = openMinkDay,
                        onUpdate = releaseUpdates.prompt::show,
                        onConversations = openConversations,
                        openTodos = openTodos,
                        openVCardSettings = openVCardSettings,
                        openMinkSpaceSettings = {
                            openSettings(SettingsDestination.MINK_SPACE)
                        },
                        onTodoCenterChanged = todoFeedback.state::updateDestination,
                        onPausedApp = transientUi::showPausedApp,
                        onOpenDrawer = transientUi::openDrawer,
                        onDismissKeyboard = {
                            keyboardDismissRequestToken++
                        },
                        showMinkBar = magicBoxPresentation.showsCollapsedMinkBar &&
                            !launcherKeyboardVisible &&
                            homeKeyboardInputEnabled,
                        onMinkBarHotkey = magicBoxBridge.onDesktopMinkBarHotkey,
                    )
                } else {
                    Column(Modifier.fillMaxSize()) {
                        HomeHeader(
                            store = store,
                            actions = actions,
                            minkStatusActive = minkStatusActive,
                            qwertyHome = qwertyHome,
                            horizontalPadding = homeHorizontalPadding,
                            actionSize = headerActionSize,
                            iconSize = headerIconSize,
                            followHorizontalWindowOffset = twoPanelLayout,
                            updateAvailable = releaseUpdates.available,
                            onMinkDay = openMinkDay,
                            onUpdate = releaseUpdates.prompt::show,
                            onConversations = openConversations,
                            classicLayout = classicLayout,
                            openSettings = openSettings,
                        )
                        BoxWithConstraints(
                            Modifier.fillMaxWidth().weight(1f).padding(
                                horizontal = if (classicLayout) Dimens.dp0 else homeHorizontalPadding,
                                vertical = if (qwertyHome) Dimens.dp2 else Dimens.dp10,
                            ),
                        ) {
                            if (classicLayout) {
                                ClassicLauncherHome(
                                    store = store,
                                    actions = actions,
                                    appAccessState = appAccessState,
                                    homeRequestToken = homeRequestToken,
                                    todoJumpToken = todoFeedback.state.jumpToken,
                                    minkSpacePresentation = minkSpacePresentation,
                                    onComposeMessage = onComposeMessage,
                                    onComposeConversationMessage = onComposeConversationMessage,
                                    openTodos = openTodos,
                                    openVCardSettings = openVCardSettings,
                                    openMinkSpaceSettings = {
                                        openSettings(SettingsDestination.MINK_SPACE)
                                    },
                                    onEditQuickApps = transientUi::openQuickAppsEditor,
                                    onOpenWhatsNew = openWhatsNew,
                                    onPausedApp = transientUi::showPausedApp,
                                    onUiStateChange = { state ->
                                        classicUiState = state
                                        if (state.conversationsActive || state.widgetsActive) {
                                            launcherKeyboardVisible = false
                                        }
                                    },
                                    onTodoCenterChanged = todoFeedback.state::updateDestination,
                                    onMagicBoxReadinessRequested = {
                                        magicBoxFocusRearmToken++
                                    },
                                    onQuickDrawerEntered = {
                                        keyboardDismissRequestToken++
                                    },
                                    launcherKeyboardVisible = launcherKeyboardVisible,
                                    quickDrawerTourRequestToken = quickDrawerTourRequestToken,
                                    onQuickDrawerTourComplete = onQuickDrawerTourRequestHandled,
                                )
                            } else {
                                HomeFocusPanel(
                                    store = store,
                                    actions = actions,
                                    appAccessState = appAccessState,
                                    qwertyHome = qwertyHome,
                                    expandToAvailableHeight = qwertyHome && !twoPanelLayout,
                                    availableHeight = maxHeight,
                                    focusPanelHeight = focusPanelHeight,
                                    todoJumpToken = todoFeedback.state.jumpToken,
                                    minkSpacePresentation = minkSpacePresentation,
                                    openTodos = openTodos,
                                    openVCardSettings = openVCardSettings,
                                    openMinkSpaceSettings = {
                                        openSettings(SettingsDestination.MINK_SPACE)
                                    },
                                    onTodoCenterChanged = todoFeedback.state::updateDestination,
                                    onPausedApp = transientUi::showPausedApp,
                                    onOpenDrawer = {
                                        keyboardDismissRequestToken++
                                        transientUi.openDrawer()
                                    },
                                    active = minkStatusActive,
                                )
                            }
                        }
                        if (showHomeMagicBox) {
                            Spacer(
                                Modifier.navigationBarsPadding()
                                    .height(Dimens.dp88 + softInputRowHeight + homeHotkeyBarHeight),
                            )
                        } else {
                            Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
                        }
                    }
                }
            }
        }
        HomeTodoFlight(todoFeedback.state)
        HomeMagicBoxSurface(
            store = store,
            actions = actions,
            sessionState = magicBoxSessionState,
            appAccessState = appAccessState,
            desktopLayout = desktopLayout,
            desktopMagicBoxPanelActive = magicBoxPresentation.desktopPanelActive,
            showHomeMagicBox = showHomeMagicBox,
            homeMagicExpanded = homeMagicExpanded,
            desktopMagicWidth = desktopMagicWidth,
            collapsedBarMaxWidth = collapsedBarMaxWidth,
            collapsedBarOffsetX = collapsedBarOffsetX,
            launcherKeyboardVisible = launcherKeyboardVisible,
            homeKeyboardInputEnabled = homeKeyboardInputEnabled,
            autoOpenSoftwareKeyboardOnHome = autoOpenSoftwareKeyboardOnHome,
            homeRequestToken = homeRequestToken,
            magicBoxFocusRearmToken = magicBoxFocusRearmToken,
            keyboardDismissRequestToken = keyboardDismissRequestToken,
            companionHotkeyRequestConsumerEnabled = magicBoxPresentation.homeConsumesCompanionHotkey,
            minkSpacePresentation = minkSpacePresentation,
            openSettings = openSettings,
            openTodos = openTodos,
            onTodoAdded = todoFeedback.onAdded,
            onMagicCenterChanged = todoFeedback.state::updateSource,
            onLauncherKeyboardVisibilityChanged = { launcherKeyboardVisible = it },
        )
        HomeTodoSnackbar(todoFeedback.state)
    }

    HomeLockDisclosure(lockAction)
    HomeAppUpdateReminderDialog(store, actions, releaseUpdates.prompt)
    HomeTransientSurfaces(
        state = transientUi,
        store = store,
        actions = actions,
        appAccessState = appAccessState,
        desktopLayout = desktopLayout,
        openLauncherSettings = { openSettings(SettingsDestination.LAUNCHER) },
        openWhatsNew = openWhatsNew,
        tourRequestToken = quickDrawerTourRequestToken,
        onTourComplete = onQuickDrawerTourRequestHandled,
    )
}

/** Classic and two-panel layouts must shrink their content when the docked keyboard raises Magic Box. */
internal fun shouldReserveDockedMinkKeyboard(
    layoutReservesKeyboardSpace: Boolean,
    magicExpanded: Boolean,
    launcherKeyboardVisible: Boolean,
    keyboardInputEnabled: Boolean,
    autoOpenKeyboardOnHome: Boolean,
    useMinkKeyboard: Boolean,
): Boolean = layoutReservesKeyboardSpace &&
    !magicExpanded &&
    launcherKeyboardVisible &&
    keyboardInputEnabled &&
    autoOpenKeyboardOnHome &&
    useMinkKeyboard

/** A bottom-aligned Mink panel stays above whichever keyboard owns the lower screen. */
internal fun homeSoftInputReservationHeight(
    magicExpanded: Boolean,
    bottomAlignedMinkPanel: Boolean,
    systemKeyboardHeight: Dp,
    dockedMinkKeyboardHeight: Dp,
    visibleMinkKeyboardHeight: Dp,
): Dp {
    if (magicExpanded && !bottomAlignedMinkPanel) return 0.dp
    return maxOf(
        systemKeyboardHeight,
        dockedMinkKeyboardHeight,
        visibleMinkKeyboardHeight.takeIf { bottomAlignedMinkPanel } ?: 0.dp,
    )
}
