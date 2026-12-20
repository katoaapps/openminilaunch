@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.katoaapps.openminilaunch.ui.launcher.home

import com.katoaapps.openminilaunch.BuildConfig
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.data.LauncherStore
import com.katoaapps.openminilaunch.features.minkspace.MinkSpaceMiniApp
import com.katoaapps.openminilaunch.model.CommunicationRecipient
import com.katoaapps.openminilaunch.model.ContactAppRoute
import com.katoaapps.openminilaunch.model.HomeLayoutStyle
import com.katoaapps.openminilaunch.model.LauncherShortcutTarget
import com.katoaapps.openminilaunch.model.resolveLauncherKeyboardHeightDp
import com.katoaapps.openminilaunch.features.updates.GitHubReleaseChecker
import com.katoaapps.openminilaunch.features.updates.isNewerRelease
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.ui.apps.DesktopFreeformGuidanceDialog
import com.katoaapps.openminilaunch.ui.conversations.openConversationCenterOnShiftEnter
import com.katoaapps.openminilaunch.ui.magic.HomeMagicBox
import com.katoaapps.openminilaunch.ui.magic.MagicBoxSessionState
import com.katoaapps.openminilaunch.ui.magic.CollapsedMagicBar
import com.katoaapps.openminilaunch.ui.keyboard.LauncherKeyboardHotkeyBarHeight
import com.katoaapps.openminilaunch.ui.minkspace.core.MinkSpaceMiniAppCatalog
import com.katoaapps.openminilaunch.ui.minkspace.core.MinkSpacePresentationState
import com.katoaapps.openminilaunch.ui.minkspace.todo.TodoFlightChip
import com.katoaapps.openminilaunch.ui.minkspace.todo.todoFlightAnimationSpec
import com.katoaapps.openminilaunch.ui.onboarding.HomeTourTarget
import com.katoaapps.openminilaunch.ui.onboarding.homeTourTarget
import com.katoaapps.openminilaunch.ui.quickdrawer.QuickAppsEditorDialog
import com.katoaapps.openminilaunch.ui.settings.LockAccessibilityDisclosureDialog
import com.katoaapps.openminilaunch.ui.settings.SettingsDestination
import com.katoaapps.openminilaunch.ui.theme.Dimens
import com.katoaapps.openminilaunch.ui.updates.GitHubUpdateDialog
import com.katoaapps.openminilaunch.ui.wellbeing.MinkPausedAppDialog
import com.katoaapps.openminilaunch.ui.wellbeing.rememberMinkAppAccessState

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    collapsedBarMaxWidth: androidx.compose.ui.unit.Dp = Dimens.dp620,
    collapsedBarOffsetX: androidx.compose.ui.unit.Dp = Dimens.dp0,
    twoPanelLayout: Boolean = false,
    desktopLayout: Boolean = false,
    onPaneInteracted: () -> Unit = {},
    onHorizontalDrag: ((Float) -> Unit)? = null,
    onHorizontalDragFinished: ((Float, Long) -> Unit)? = null,
) {
    val context = LocalContext.current
    val desktopMagicWidth = desktopMagicBoxWidth(
        LocalConfiguration.current.screenWidthDp.dp,
    )
    val desktopSystemKeyboardLift = desktopTaskbarKeyboardLift(
        desktopLayout = desktopLayout,
        imeBottom = WindowInsets.ime.asPaddingValues().calculateBottomPadding(),
        navigationBottom = WindowInsets.navigationBars.asPaddingValues()
            .calculateBottomPadding(),
        dockedMinkKeyboardHeight = 0.dp,
    )
    var drawerOpen by remember { mutableStateOf(false) }
    var quickAppsEditorOpen by remember { mutableStateOf(false) }
    var todoJumpToken by remember { mutableIntStateOf(0) }
    var minkSpaceOpenRequestToken by remember { mutableIntStateOf(0) }
    var flyingTodo by remember { mutableStateOf<String?>(null) }
    var flightActive by remember { mutableStateOf(false) }
    var widgetCenter by remember { mutableStateOf(Offset.Zero) }
    var magicCenter by remember { mutableStateOf(Offset.Zero) }
    var desktopMagicBoxHotkeyHandoff by remember(desktopLayout) {
        mutableStateOf(DesktopMagicBoxHotkeyHandoff.IDLE)
    }
    val magicExpanded = magicBoxSessionState.expanded
    val activeDesktopPanels by DesktopPanelSession.activeSelections.collectAsState()
    val desktopMagicBoxPanelActive = desktopLayout && activeDesktopPanels.any { selection ->
        selection.destination == DesktopPanelDestination.MAGIC_BOX
    }
    val homeMagicExpanded = magicExpanded &&
        !desktopMagicBoxPanelActive &&
        !desktopMagicBoxHotkeyHandoff.suppressesHomeExpandedPresentation
    val classicLayout = store.homeLayoutStyle == HomeLayoutStyle.CLASSIC
    var classicUiState by remember(classicLayout) {
        mutableStateOf(ClassicLauncherUiState())
    }
    var launcherKeyboardVisible by remember { mutableStateOf(false) }
    var magicBoxFocusRearmToken by remember { mutableIntStateOf(0) }
    var keyboardDismissRequestToken by remember { mutableIntStateOf(0) }
    val desktopHomeState = rememberDesktopHomeState(desktopLayout)
    var showLockDisclosure by remember { mutableStateOf(false) }
    var showUpdateConfirmation by remember { mutableStateOf(false) }
    var pausedAppPackage by remember { mutableStateOf<String?>(null) }
    val homeKeyboardInputEnabled = keyboardInputEnabled &&
        (!classicLayout || classicUiState.homeKeyboardInputAllowed)
    val autoOpenSoftwareKeyboardOnHome = if (desktopLayout) {
        store.openSoftwareKeyboardOnDesktopHome
    } else {
        store.openSoftwareKeyboardOnHome
    }
    val desktopCollapsedMagicBox = desktopLayout && !homeMagicExpanded
    val desktopConstrainedMagicHost = desktopCollapsedMagicBox && !launcherKeyboardVisible
    val showHomeMagicBox = !classicLayout ||
        classicUiState.shouldShowHomeMagicBox(
            magicExpanded = homeMagicExpanded,
            messageHandoffConfirmationVisible =
                magicBoxSessionState.messageHandoffConfirmationVisible,
        )
    val appAccessState by rememberMinkAppAccessState(store, minkStatusActive)
    val todoSnackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val releaseChecker = remember { GitHubReleaseChecker() }
    val updateAvailable = store.githubUpdateChecksEnabled &&
        store.latestGitHubReleaseTag?.let { isNewerRelease(BuildConfig.VERSION_NAME, it) } == true
    val flightProgress = remember { Animatable(0f) }
    val lockServiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (actions.isLockServiceEnabled()) actions.lockDevice()
    }
    LaunchedEffect(homeMagicExpanded) { onMagicExpandedChange(homeMagicExpanded) }
    LaunchedEffect(desktopLayout, desktopMagicBoxPanelActive, magicExpanded) {
        desktopMagicBoxHotkeyHandoff = reconcileDesktopMagicBoxHotkeyHandoff(
            current = desktopMagicBoxHotkeyHandoff,
            desktopLayout = desktopLayout,
            panelActive = desktopMagicBoxPanelActive,
            sessionExpanded = magicExpanded,
        )
    }
    LaunchedEffect(homeMagicExpanded, desktopLayout) {
        if (desktopLayout && homeMagicExpanded) desktopHomeState.dismissLayer()
    }
    LaunchedEffect(quickDrawerTourRequestToken, classicLayout) {
        if (quickDrawerTourRequestToken > 0L && !classicLayout) {
            keyboardDismissRequestToken++
            drawerOpen = true
        }
    }
    LaunchedEffect(minkSpacePresentation.isExpanded) {
        onMinkSpaceExpandedChange(minkSpacePresentation.isExpanded)
    }

    fun lockFromHome() {
        if (!actions.supportsLockScreenAction()) {
            Toast.makeText(context, context.getString(R.string.double_tap_lock_requires_android_9), Toast.LENGTH_SHORT).show()
        } else if (!actions.lockDevice()) {
            showLockDisclosure = true
        }
    }

    LaunchedEffect(flyingTodo) {
        if (flyingTodo == null) return@LaunchedEffect
        snapshotFlow { widgetCenter to magicCenter }
            .first { (destination, source) ->
                destination != Offset.Zero && source != Offset.Zero
            }
        flightProgress.snapTo(0f)
        flightActive = true
        flightProgress.animateTo(1f, todoFlightAnimationSpec())
        flightActive = false
        flyingTodo = null
    }

    LaunchedEffect(homeRequestToken, store.onboardingComplete, store.githubUpdateChecksEnabled) {
        if (store.onboardingComplete && store.shouldCheckGitHubRelease()) {
            store.markGitHubReleaseCheckStarted()
            withContext(Dispatchers.IO) { releaseChecker.latestReleaseTag() }
                ?.let(store::cacheLatestGitHubReleaseTag)
        }
    }

    LaunchedEffect(updateAvailable, store.latestGitHubReleaseTag, homeRequestToken) {
        val releaseTag = store.latestGitHubReleaseTag
        if (
            updateAvailable && releaseTag != null &&
            store.shouldShowGitHubUpdateReminder(releaseTag)
        ) {
            showUpdateConfirmation = true
        }
    }

    Box(
        Modifier.fillMaxSize()
            .desktopTalkBackTraversalRoot(enabled = desktopLayout)
            .desktopHomeKeyboardShortcuts(
            enabled = desktopLayout && homeKeyboardInputEnabled &&
                !desktopHomeState.layerActive && !homeMagicExpanded,
            onCommand = { command ->
                when (command) {
                    DesktopHomeKeyboardCommand.OPEN_MAGIC_BOX -> {
                        if (!actions.openDesktopMagicBoxPanel()) {
                            magicBoxSessionState.expandedState.value = true
                        }
                    }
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
                    onDoubleTap = ::lockFromHome,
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
                        updateAvailable = updateAvailable,
                        canvasHeight = desktopCanvasHeight,
                        keyboardLift = desktopKeyboardLift,
                        magicBoxWidth = desktopMagicWidth,
                        todoJumpToken = todoJumpToken,
                        minkSpaceOpenRequestToken = minkSpaceOpenRequestToken,
                        minkSpacePresentation = minkSpacePresentation,
                        onMinkDay = openMinkDay,
                        onUpdate = { showUpdateConfirmation = true },
                        onConversations = openConversations,
                        openTodos = openTodos,
                        openVCardSettings = openVCardSettings,
                        openMinkSpaceSettings = {
                            openSettings(SettingsDestination.MINK_SPACE)
                        },
                        onTodoCenterChanged = { widgetCenter = it },
                        onPausedApp = { pausedAppPackage = it },
                        onOpenDrawer = {
                            drawerOpen = true
                        },
                        onDismissKeyboard = {
                            keyboardDismissRequestToken++
                        },
                        showMinkBar = desktopCollapsedMagicBox &&
                            !desktopMagicBoxHotkeyHandoff.suppressesHomeExpandedPresentation &&
                            !launcherKeyboardVisible &&
                            homeKeyboardInputEnabled,
                        onMinkBarHotkey = { trigger ->
                            routeDesktopMinkBarHotkey(
                                trigger = trigger,
                                openPanel = actions::openDesktopMagicBoxPanel,
                                onHandoffChanged = { handoff ->
                                    desktopMagicBoxHotkeyHandoff = handoff
                                },
                                expandHomeFallback = {
                                    magicBoxSessionState.expandedState.value = true
                                },
                                requestHotkey = magicBoxSessionState::requestCompanionHotkey,
                            )
                        },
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
                            updateAvailable = updateAvailable,
                            onMinkDay = openMinkDay,
                            onUpdate = { showUpdateConfirmation = true },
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
                                    todoJumpToken = todoJumpToken,
                                    minkSpacePresentation = minkSpacePresentation,
                                    onComposeMessage = onComposeMessage,
                                    onComposeConversationMessage = onComposeConversationMessage,
                                    openTodos = openTodos,
                                    openVCardSettings = openVCardSettings,
                                    openMinkSpaceSettings = {
                                        openSettings(SettingsDestination.MINK_SPACE)
                                    },
                                    onEditQuickApps = { quickAppsEditorOpen = true },
                                    onOpenWhatsNew = openWhatsNew,
                                    onPausedApp = { pausedAppPackage = it },
                                    onUiStateChange = { state ->
                                        classicUiState = state
                                        if (state.conversationsActive || state.widgetsActive) {
                                            launcherKeyboardVisible = false
                                        }
                                    },
                                    onTodoCenterChanged = { widgetCenter = it },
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
                                    todoJumpToken = todoJumpToken,
                                    minkSpacePresentation = minkSpacePresentation,
                                    openTodos = openTodos,
                                    openVCardSettings = openVCardSettings,
                                    openMinkSpaceSettings = {
                                        openSettings(SettingsDestination.MINK_SPACE)
                                    },
                                    onTodoCenterChanged = { widgetCenter = it },
                                    onPausedApp = { pausedAppPackage = it },
                                    onOpenDrawer = {
                                        keyboardDismissRequestToken++
                                        drawerOpen = true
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
        flyingTodo?.takeIf { flightActive }?.let { text ->
            TodoFlightChip(
                text = text,
                progress = flightProgress,
                start = magicCenter,
                destination = widgetCenter,
            )
        }
        if (showHomeMagicBox && !desktopMagicBoxPanelActive) {
            HomeMagicBox(
                store = store,
                actions = actions,
                sessionState = magicBoxSessionState,
                modifier = if (desktopConstrainedMagicHost) {
                    Modifier.align(Alignment.BottomStart)
                        .offset(
                            x = DesktopTaskbarHorizontalPadding + DesktopTaskbarContentPadding +
                                DesktopTaskbarButtonSize + DesktopTaskbarGap,
                        )
                        .windowInsetsPadding(
                            WindowInsets.navigationBars.only(WindowInsetsSides.Bottom),
                        )
                        .padding(
                            bottom = DesktopTaskbarBottomPadding +
                                desktopSystemKeyboardLift,
                        )
                        .width(desktopMagicWidth)
                        .height(DesktopTaskbarHeight)
                        .zIndex(1f)
                        .desktopTalkBackTraversalGroup(DesktopTalkBackRegion.MAGIC_BOX)
                } else {
                    Modifier.fillMaxSize()
                        .zIndex(if (homeMagicExpanded) 20f else 0f)
                        .then(
                            if (desktopLayout) {
                                Modifier.desktopTalkBackTraversalGroup(
                                    DesktopTalkBackRegion.MAGIC_BOX,
                                )
                            } else {
                                Modifier
                            },
                        )
                },
                collapsedModifier = if (desktopCollapsedMagicBox) {
                    if (desktopConstrainedMagicHost) {
                        Modifier.fillMaxWidth()
                            .padding(bottom = DesktopTaskbarContentPadding)
                    } else {
                        Modifier.width(desktopMagicWidth)
                            .offset(
                                x = DesktopTaskbarHorizontalPadding + DesktopTaskbarContentPadding +
                                    DesktopTaskbarButtonSize + DesktopTaskbarGap,
                            )
                            .navigationBarsPadding()
                            .padding(
                                bottom = DesktopTaskbarBottomPadding +
                                    DesktopTaskbarContentPadding,
                            )
                    }
                } else {
                    Modifier.widthIn(max = collapsedBarMaxWidth).fillMaxWidth()
                        .offset(x = collapsedBarOffsetX).navigationBarsPadding().imePadding()
                        .padding(horizontal = Dimens.dp22, vertical = Dimens.dp12)
                },
                collapsedAlignment = if (desktopLayout) {
                    Alignment.BottomStart
                } else {
                    Alignment.BottomCenter
                },
                collapsedMinimumHeight = if (desktopLayout) {
                    DesktopTaskbarContentHeight
                } else {
                    Dimens.dp64
                },
                collapsedSystemInsetsHandledByHost = desktopConstrainedMagicHost,
                collapsedCompanionHotkeyBarEnabled = !desktopLayout,
                companionHotkeyRequestConsumerEnabled = !desktopLayout ||
                    desktopMagicBoxHotkeyHandoff.homeConsumesPendingRequest,
                keyboardInputEnabled = homeKeyboardInputEnabled,
                autoOpenSoftwareKeyboardOnHome = autoOpenSoftwareKeyboardOnHome,
                homeRequestToken = homeRequestToken,
                focusRearmToken = magicBoxFocusRearmToken,
                keyboardDismissRequestToken = keyboardDismissRequestToken,
                onTodoAdded = { text ->
                    if (MinkSpaceMiniApp.TODO in store.enabledMinkSpaceMiniApps) {
                        flyingTodo = text
                        todoJumpToken++
                    } else {
                        coroutineScope.launch {
                            todoSnackbarHostState.currentSnackbarData?.dismiss()
                            val result = todoSnackbarHostState.showSnackbar(
                                message = context.getString(R.string.todo_added),
                                actionLabel = context.getString(R.string.open_todos),
                                duration = SnackbarDuration.Long,
                            )
                            if (result == SnackbarResult.ActionPerformed) openTodos()
                        }
                    }
                },
                onOpenMagicBoxSettings = { openSettings(SettingsDestination.MAGIC_BOX) },
                onOpenKeyboardSettings = { openSettings(SettingsDestination.KEYBOARD) },
                onOpenTotalScreen = store.minkSpaceTotalScreenShortcut
                    ?.takeIf { MinkSpaceMiniAppCatalog.get(it).supportsTotalScreen }
                    ?.let { miniApp ->
                        {
                            MinkSpaceMiniAppCatalog.get(miniApp)
                                .let(minkSpacePresentation::showTotalScreen)
                        }
                    },
                onOpenTodos = openTodos,
                appAccessState = appAccessState,
                onCollapsedMagicCenterChanged = { magicCenter = it },
                onLauncherKeyboardVisibilityChanged = { launcherKeyboardVisible = it },
                launchAppTarget = if (desktopLayout) {
                    { target ->
                        actions.launchDesktopTarget(
                            target,
                            store.desktopAppLaunchMode,
                            store.desktopWindowPlacement(target.selectionKey),
                        )
                    }
                } else {
                    null
                },
                onCollapsedOpenRequest = if (desktopLayout) {
                    actions::openDesktopMagicBoxPanel
                } else {
                    null
                },
                onExpandedFromCollapsed = if (desktopLayout) {
                    { actions.openDesktopMagicBoxPanel() }
                } else {
                    null
                },
            )
        } else if (desktopMagicBoxPanelActive) {
            DesktopActiveMagicBoxBar(
                onOpen = { actions.openDesktopMagicBoxPanel() },
                onOpenSettings = { openSettings(SettingsDestination.MAGIC_BOX) },
                onOpenTotalScreen = store.minkSpaceTotalScreenShortcut
                    ?.takeIf { MinkSpaceMiniAppCatalog.get(it).supportsTotalScreen }
                    ?.let { miniApp ->
                        {
                            MinkSpaceMiniAppCatalog.get(miniApp)
                                .let(minkSpacePresentation::showTotalScreen)
                        }
                    },
                modifier = Modifier.align(Alignment.BottomStart)
                    .offset(
                        x = DesktopTaskbarHorizontalPadding + DesktopTaskbarContentPadding +
                            DesktopTaskbarButtonSize + DesktopTaskbarGap,
                    )
                    .windowInsetsPadding(
                        WindowInsets.navigationBars.only(WindowInsetsSides.Bottom),
                    )
                    .padding(
                        bottom = DesktopTaskbarBottomPadding + desktopSystemKeyboardLift,
                    )
                    .width(desktopMagicWidth)
                    .height(DesktopTaskbarHeight)
                    .zIndex(1f)
                    .desktopTalkBackTraversalGroup(DesktopTalkBackRegion.MAGIC_BOX),
            )
        }
        SnackbarHost(
            hostState = todoSnackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = Dimens.dp16)
                .padding(bottom = Dimens.dp88)
                .zIndex(30f),
        )
    }

    if (showLockDisclosure) {
        LockAccessibilityDisclosureDialog(
            onContinue = {
                showLockDisclosure = false
                lockServiceLauncher.launch(actions.lockAccessibilitySettingsIntent())
            },
            onDismiss = { showLockDisclosure = false },
        )
    }

    if (showUpdateConfirmation) {
        GitHubUpdateDialog(
            currentVersion = BuildConfig.VERSION_NAME,
            availableVersion = store.latestGitHubReleaseTag.orEmpty().removePrefix("v"),
            onOpenGitHub = {
                if (actions.openLatestGitHubReleaseDownload()) {
                    store.latestGitHubReleaseTag?.let(store::snoozeGitHubUpdateReminder)
                    showUpdateConfirmation = false
                } else {
                    Toast.makeText(context, R.string.no_browser_available, Toast.LENGTH_SHORT).show()
                }
            },
            onOpenFdroid = {
                if (actions.openFdroidPackagePage()) {
                    store.latestGitHubReleaseTag?.let(store::snoozeGitHubUpdateReminder)
                    showUpdateConfirmation = false
                } else {
                    Toast.makeText(context, R.string.no_browser_available, Toast.LENGTH_SHORT).show()
                }
            },
            onDismiss = {
                store.latestGitHubReleaseTag?.let(store::snoozeGitHubUpdateReminder)
                showUpdateConfirmation = false
            },
        )
    }

    if (drawerOpen) {
        HomeDrawerSheet(
            store = store,
            actions = actions,
            appAccessState = appAccessState,
            onDismiss = { drawerOpen = false },
            onManageQuickApps = { quickAppsEditorOpen = true },
            onOpenWhatsNew = openWhatsNew,
            onPausedApp = { pausedAppPackage = it },
            tourRequestToken = quickDrawerTourRequestToken,
            onTourComplete = onQuickDrawerTourRequestHandled,
        )
    }

    if (quickAppsEditorOpen) {
        QuickAppsEditorDialog(
            store = store,
            actions = actions,
            onDismiss = { quickAppsEditorOpen = false },
        )
    }

    pausedAppPackage?.let { packageName ->
        MinkPausedAppDialog(actions.appLabel(packageName)) { pausedAppPackage = null }
    }

    if (desktopLayout) {
        DesktopFreeformGuidanceDialog(
            actions = actions,
            openLauncherSettings = { openSettings(SettingsDestination.LAUNCHER) },
        )
    }
}

/** Passive taskbar representation while the canonical Magic Box editor lives in its own window. */
@Composable
private fun DesktopActiveMagicBoxBar(
    onOpen: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTotalScreen: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val focusRequester = remember { FocusRequester() }
    Box(modifier, contentAlignment = Alignment.BottomStart) {
        CollapsedMagicBar(
            modifier = Modifier.fillMaxWidth()
                .focusProperties { canFocus = false }
                .padding(bottom = DesktopTaskbarContentPadding),
            minimumHeight = DesktopTaskbarContentHeight,
            armedFocusRequester = focusRequester,
            onArmedPlaced = {},
            onPrintableKeyDown = { _, _ -> onOpen() },
            onOpen = onOpen,
            onOpenSettings = onOpenSettings,
            settingsEnabled = true,
            onOpenTotalScreen = onOpenTotalScreen,
        )
    }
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
