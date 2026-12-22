@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)

package com.katoaapps.openminilaunch.ui.launcher

import android.app.Activity
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.data.LauncherStore
import com.katoaapps.openminilaunch.todoFeatureRuntime
import com.katoaapps.openminilaunch.features.demo.DemoCaptureMoment
import com.katoaapps.openminilaunch.model.ContactAppRoute
import com.katoaapps.openminilaunch.model.Screen
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.ui.conversations.ConversationCenterScreen
import com.katoaapps.openminilaunch.ui.launcher.home.HomeEntranceTransition
import com.katoaapps.openminilaunch.ui.launcher.home.launcherBackgroundColor
import com.katoaapps.openminilaunch.ui.launcher.layout.HOME_PAGE
import com.katoaapps.openminilaunch.ui.launcher.layout.LauncherHomePager
import com.katoaapps.openminilaunch.ui.launcher.layout.launcherPagerIndex
import com.katoaapps.openminilaunch.ui.launcher.layout.pairForFocusedPage
import com.katoaapps.openminilaunch.ui.launcher.layout.visibleLauncherPages
import com.katoaapps.openminilaunch.ui.magic.rememberLauncherMagicBoxSessionState
import com.katoaapps.openminilaunch.ui.magic.AssistantActivity
import com.katoaapps.openminilaunch.ui.magic.communication.SelectedMessageRecipient
import com.katoaapps.minklauncher.todos.presentation.TodoBoardRoute
import com.katoaapps.openminilaunch.ui.minkspace.core.rememberMinkSpacePresentationState
import com.katoaapps.openminilaunch.ui.onboarding.FeatureUpdateDialog
import com.katoaapps.openminilaunch.ui.onboarding.GooglePlayBetaDialog
import com.katoaapps.openminilaunch.ui.onboarding.HomeFeatureTour
import com.katoaapps.openminilaunch.ui.onboarding.LocalHomeTourTargetRegistry
import com.katoaapps.openminilaunch.ui.onboarding.OnboardingScreen
import com.katoaapps.openminilaunch.ui.onboarding.shouldShowHomeFeatureTour
import com.katoaapps.openminilaunch.ui.onboarding.rememberHomeTourTargetRegistry
import com.katoaapps.openminilaunch.ui.settings.SettingsDestination
import com.katoaapps.openminilaunch.ui.settings.SettingsScreen
import com.katoaapps.openminilaunch.ui.theme.FontAppearanceTheme
import com.katoaapps.openminilaunch.ui.theme.MinkLauncherTheme
import com.katoaapps.openminilaunch.ui.theme.MinkTransparent
import com.katoaapps.openminilaunch.ui.theme.shouldUseDarkForeground
import com.katoaapps.openminilaunch.ui.profile.openVirtualContactCard
import com.katoaapps.openminilaunch.ui.wellbeing.MinkDayScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect

private const val FEATURE_UPDATE_ID = "v403_whats_new_v1"
private const val HOME_FEATURE_TOUR_ID = "home_spotlight_tour_v2"
private const val GOOGLE_PLAY_BETA_NOTICE_ID = "google_play_beta_v1"
private const val PACKAGE_REMOVAL_CONFIRMATION_MS = 750L

private enum class SettingsReturnTarget {
    CLOSE_WORKSPACE,
    TODOS,
}

@Composable
internal fun MiniLaunchApp(
    store: LauncherStore,
    actions: DeviceActions,
    requestHomeRole: () -> Unit,
    homeRequestToken: Int,
    homeRequest: MinkHomeRequest?,
    isWorkspaceHost: Boolean,
    workspaceRequest: MinkWorkspaceRequest?,
    openWorkspace: (Screen, SettingsDestination) -> Unit,
    openConversationFavorites: () -> Unit,
    openHome: (MinkHomeRequest) -> Unit,
    closeWorkspace: () -> Unit,
    onWorkspaceScreenChanged: (Screen) -> Unit,
) {
    val configuration = LocalConfiguration.current
    var screen by rememberSaveable {
        mutableStateOf(workspaceRequest?.screen ?: Screen.HOME)
    }
    var settingsDestination by rememberSaveable {
        mutableStateOf(
            workspaceRequest?.settingsDestination ?: SettingsDestination.OVERVIEW,
        )
    }
    var settingsReturnTarget by rememberSaveable {
        mutableStateOf(SettingsReturnTarget.CLOSE_WORKSPACE)
    }
    var showTutorial by rememberSaveable {
        mutableStateOf(!isWorkspaceHost && !store.onboardingComplete)
    }
    var showUpdateNotice by key(FEATURE_UPDATE_ID) {
        rememberSaveable {
            mutableStateOf(
                !isWorkspaceHost && store.onboardingComplete &&
                    !store.hasSeenUpdate(FEATURE_UPDATE_ID),
            )
        }
    }
    var showHomeFeatureTour by rememberSaveable {
        mutableStateOf(
            !isWorkspaceHost && shouldShowHomeFeatureTour(
                onboardingComplete = store.onboardingComplete,
                currentTourSeen = store.hasSeenUpdate(HOME_FEATURE_TOUR_ID),
            ),
        )
    }
    var showGooglePlayBetaNotice by rememberSaveable {
        mutableStateOf(
            !isWorkspaceHost && store.onboardingComplete &&
                !store.hasSeenUpdate(GOOGLE_PLAY_BETA_NOTICE_ID),
        )
    }
    var tutorialRun by rememberSaveable { mutableIntStateOf(0) }
    var repeatSetupOnly by rememberSaveable { mutableStateOf(false) }
    var quickDrawerTourRequestToken by rememberSaveable { mutableStateOf(0L) }
    var conversationTourRequestToken by rememberSaveable { mutableStateOf(0L) }
    var handledConversationSectionToken by rememberSaveable { mutableStateOf(0L) }
    val homeMagicBoxSessionState = rememberLauncherMagicBoxSessionState()
    val homeTourTargetRegistry = rememberHomeTourTargetRegistry()
    val minkSpacePresentation = rememberMinkSpacePresentationState()
    var animateHomeEntrance by remember { mutableStateOf(false) }
    var focusedLauncherPage by rememberSaveable { mutableIntStateOf(HOME_PAGE) }
    var homePageRequestToken by remember { mutableIntStateOf(0) }
    val launcherPagerState = rememberPagerState(
        initialPage = launcherPagerIndex(HOME_PAGE, store.showMinkDayTab),
        pageCount = { visibleLauncherPages(store.showMinkDayTab).size },
    )
    val twoPanelState = rememberLazyListState(
        initialFirstVisibleItemIndex = pairForFocusedPage(HOME_PAGE, store.showMinkDayTab),
    )
    LaunchedEffect(isWorkspaceHost, screen) {
        if (isWorkspaceHost) onWorkspaceScreenChanged(screen)
    }
    LaunchedEffect(workspaceRequest?.token) {
        workspaceRequest?.let { request ->
            screen = request.screen
            settingsDestination = request.settingsDestination
            settingsReturnTarget = SettingsReturnTarget.CLOSE_WORKSPACE
        }
    }
    LaunchedEffect(homeRequest?.token) {
        when (val request = homeRequest) {
            is MinkHomeRequest.Message -> {
                homeMagicBoxSessionState.prepareMessageRecipient(request.recipient)
                focusedLauncherPage = HOME_PAGE
                homePageRequestToken++
                screen = Screen.HOME
            }
            is MinkHomeRequest.FeatureTour -> {
                focusedLauncherPage = HOME_PAGE
                homePageRequestToken++
                screen = Screen.HOME
                showHomeFeatureTour = true
            }
            is MinkHomeRequest.MagicBoxTour -> {
                homeMagicBoxSessionState.prepareFeatureTour()
                focusedLauncherPage = HOME_PAGE
                homePageRequestToken++
                screen = Screen.HOME
            }
            is MinkHomeRequest.QuickDrawerTour -> {
                quickDrawerTourRequestToken = request.token
                focusedLauncherPage = HOME_PAGE
                homePageRequestToken++
                screen = Screen.HOME
            }
            is MinkHomeRequest.DemoHome -> {
                homeMagicBoxSessionState.resetForDemoHome()
                focusedLauncherPage = HOME_PAGE
                homePageRequestToken++
                screen = Screen.HOME
            }
            is MinkHomeRequest.DemoSearch -> {
                homeMagicBoxSessionState.prepareDemoSearch(request.query)
                focusedLauncherPage = HOME_PAGE
                homePageRequestToken++
                screen = Screen.HOME
            }
            null -> Unit
        }
    }
    LaunchedEffect(homeRequestToken) {
        if (!isWorkspaceHost && homeRequestToken > 0) {
            screen = Screen.HOME
            focusedLauncherPage = HOME_PAGE
            homePageRequestToken++
        }
    }
    LaunchedEffect(actions, store) {
        actions.launcherPackageRemovals.collect { removal ->
            // Package replacement can briefly resemble removal on some OEMs. Confirm the package
            // is truly gone before destroying a user's saved launcher placement.
            delay(PACKAGE_REMOVAL_CONFIRMATION_MS)
            if (!actions.isLauncherPackageInstalled(removal)) {
                val changed = store.pruneLauncherTargets { selectionKey ->
                    actions.resolveLauncherSelection(selectionKey).let { target ->
                        target.packageName == removal.packageName &&
                            target.userSerial == removal.userSerial
                    }
                }
                if (changed) {
                    actions.syncPinnedLauncherShortcuts(store.pinnedLauncherSelectionKeys)
                }
            }
        }
    }
    val context = LocalContext.current
    val todoFeatureRuntime = remember(context) { context.todoFeatureRuntime }
    var handledTodoRevealToken by remember { mutableStateOf<Long?>(null) }
    val todoNavigation by todoFeatureRuntime.navigationRequest.collectAsState()
    LaunchedEffect(todoNavigation?.token) {
        if (todoNavigation != null) {
            if (isWorkspaceHost) screen = Screen.TODOS
            else openWorkspace(Screen.TODOS, SettingsDestination.OVERVIEW)
        }
    }
    val view = LocalView.current

    val transparent = MinkTransparent
    val hideHomeStatusBar = store.hideStatusBar && screen == Screen.HOME && !showTutorial

    MinkLauncherTheme(store) {
        val homeVisible = screen == Screen.HOME && !showTutorial
        val statusBarBackground = if (homeVisible) {
            launcherBackgroundColor(store, header = true)
        } else {
            MaterialTheme.colorScheme.background
        }
        val navigationBarBackground = if (homeVisible) {
            launcherBackgroundColor(store)
        } else {
            MaterialTheme.colorScheme.background
        }
        SideEffect {
            val window = (context as Activity).window
            window.statusBarColor = transparent.toArgb()
            window.navigationBarColor = transparent.toArgb()
            WindowInsetsControllerCompat(window, view).apply {
                isAppearanceLightStatusBars = shouldUseDarkForeground(statusBarBackground)
                isAppearanceLightNavigationBars = shouldUseDarkForeground(navigationBarBackground)
                systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                if (hideHomeStatusBar) hide(WindowInsetsCompat.Type.statusBars())
                else show(WindowInsetsCompat.Type.statusBars())
            }
        }
        BackHandler(enabled = !showTutorial && screen != Screen.HOME) {
            if (isWorkspaceHost) closeWorkspace() else screen = Screen.HOME
        }
        BackHandler(
            enabled = !showTutorial && screen == Screen.HOME &&
                focusedLauncherPage != HOME_PAGE,
        ) {
            focusedLauncherPage = HOME_PAGE
            homePageRequestToken++
        }
        val imeVisible = WindowInsets.isImeVisible
        BackHandler(
            enabled = !showTutorial && screen == Screen.HOME &&
                focusedLauncherPage == HOME_PAGE && !imeVisible,
        ) { }

        val revealSystemWallpaper = !showTutorial && screen == Screen.HOME && store.useSystemHomeWallpaper
        Surface(
            Modifier.fillMaxSize(),
            color = if (revealSystemWallpaper) MinkTransparent else MaterialTheme.colorScheme.background,
        ) {
            if (showTutorial) {
                key(tutorialRun) {
                    OnboardingScreen(
                        store = store,
                        actions = actions,
                        requestHomeRole = requestHomeRole,
                        onFinish = {
                            val returnToTutorials = repeatSetupOnly
                            repeatSetupOnly = false
                            store.completeOnboarding()
                            store.markUpdateSeen(FEATURE_UPDATE_ID)
                            showTutorial = false
                            if (returnToTutorials) {
                                settingsDestination = SettingsDestination.TUTORIALS
                                screen = Screen.SETTINGS
                            } else {
                                screen = Screen.HOME
                                focusedLauncherPage = HOME_PAGE
                                homePageRequestToken++
                                showHomeFeatureTour = true
                            }
                        },
                    )
                }
            } else {
                when (screen) {
                    Screen.HOME -> HomeEntranceTransition(
                        animate = animateHomeEntrance,
                        onAnimationFinished = { animateHomeEntrance = false },
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        FontAppearanceTheme(store) {
                            CompositionLocalProvider(
                                LocalHomeTourTargetRegistry provides homeTourTargetRegistry,
                            ) {
                                LauncherHomePager(
                                    store = store,
                                    actions = actions,
                                    pagerState = launcherPagerState,
                                    twoPanelState = twoPanelState,
                                    focusedPage = focusedLauncherPage,
                                    onFocusedPageChange = { focusedLauncherPage = it },
                                    homePageRequestToken = homePageRequestToken,
                                    keyboardInputEnabled =
                                        focusedLauncherPage == HOME_PAGE &&
                                            !showTutorial && !showUpdateNotice &&
                                            !showHomeFeatureTour &&
                                            !showGooglePlayBetaNotice,
                                    homeRequestToken = homeRequestToken,
                                    quickDrawerTourRequestToken = quickDrawerTourRequestToken,
                                    onQuickDrawerTourRequestHandled = {
                                        quickDrawerTourRequestToken = 0L
                                    },
                                    magicBoxSessionState = homeMagicBoxSessionState,
                                    minkSpacePresentation = minkSpacePresentation,
                                    openSettings = { destination ->
                                        openWorkspace(Screen.SETTINGS, destination)
                                    },
                                    openTodos = {
                                        openWorkspace(Screen.TODOS, SettingsDestination.OVERVIEW)
                                    },
                                    openVCardSettings = {
                                        openVirtualContactCard(context)
                                    },
                                    openConversations = {
                                        openWorkspace(
                                            Screen.CONVERSATIONS,
                                            SettingsDestination.OVERVIEW,
                                        )
                                    },
                                    openWhatsNew = { showUpdateNotice = true },
                                    openMinkDay = {
                                        openWorkspace(Screen.MINK_DAY, SettingsDestination.OVERVIEW)
                                    },
                                    onComposeMessage = { recipient, route ->
                                        minkSpacePresentation.collapse()
                                        val providerPackage =
                                            (route as? ContactAppRoute.Package)?.packageName
                                        homeMagicBoxSessionState.prepareMessage(
                                            recipient = recipient,
                                            providerPackage = providerPackage,
                                            providerRouteOverridden =
                                                route != ContactAppRoute.Inherit,
                                        )
                                    },
                                    onComposeConversationMessage = { conversation ->
                                        minkSpacePresentation.collapse()
                                        homeMagicBoxSessionState
                                            .prepareConversationMessage(conversation)
                                    },
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }
                    Screen.SETTINGS -> FontAppearanceTheme(store, applyFontColor = true) {
                        SettingsScreen(
                            store = store,
                            actions = actions,
                            requestHomeRole = requestHomeRole,
                            onRepeatTutorial = {
                                repeatSetupOnly = true
                                tutorialRun++
                                showTutorial = true
                            },
                            onReplayHomeTour = {
                                settingsDestination = SettingsDestination.OVERVIEW
                                openHome(
                                    MinkHomeRequest.FeatureTour(
                                        android.os.SystemClock.elapsedRealtimeNanos(),
                                    ),
                                )
                            },
                            onReplayMagicBoxTour = {
                                settingsDestination = SettingsDestination.OVERVIEW
                                openHome(
                                    MinkHomeRequest.MagicBoxTour(
                                        android.os.SystemClock.elapsedRealtimeNanos(),
                                    ),
                                )
                            },
                            onReplayQuickDrawerTour = {
                                settingsDestination = SettingsDestination.OVERVIEW
                                openHome(
                                    MinkHomeRequest.QuickDrawerTour(
                                        android.os.SystemClock.elapsedRealtimeNanos(),
                                    ),
                                )
                            },
                            onReplayConversationCenterTour = {
                                settingsDestination = SettingsDestination.OVERVIEW
                                conversationTourRequestToken =
                                    android.os.SystemClock.elapsedRealtimeNanos()
                                screen = Screen.CONVERSATIONS
                            },
                            initialDestination = settingsDestination,
                            initialDestinationIsRoot =
                                settingsReturnTarget == SettingsReturnTarget.TODOS,
                            onIconStyleApplied = {
                                settingsDestination = SettingsDestination.OVERVIEW
                                animateHomeEntrance = true
                                if (isWorkspaceHost) closeWorkspace()
                                else screen = Screen.HOME
                            },
                            onHomeLayoutApplied = {
                                settingsDestination = SettingsDestination.OVERVIEW
                                focusedLauncherPage = HOME_PAGE
                                homePageRequestToken++
                                animateHomeEntrance = true
                                if (isWorkspaceHost) closeWorkspace()
                                else screen = Screen.HOME
                            },
                            onDemoCaptureMoment = { moment ->
                                settingsDestination = SettingsDestination.OVERVIEW
                                when (moment) {
                                    DemoCaptureMoment.HOME -> {
                                        openHome(
                                            MinkHomeRequest.DemoHome(
                                                android.os.SystemClock.elapsedRealtimeNanos(),
                                            ),
                                        )
                                    }
                                    DemoCaptureMoment.QUICK_APPS -> {
                                        context.startActivity(Intent(context, AssistantActivity::class.java))
                                    }
                                    DemoCaptureMoment.CONVERSATIONS -> {
                                        screen = Screen.CONVERSATIONS
                                    }
                                    DemoCaptureMoment.MAGIC_BOX_SEARCH -> {
                                        openHome(
                                            MinkHomeRequest.DemoSearch(
                                                token = android.os.SystemClock.elapsedRealtimeNanos(),
                                                query = "invoice",
                                            ),
                                        )
                                    }
                                }
                            },
                            goBack = {
                                settingsDestination = SettingsDestination.OVERVIEW
                                when (settingsReturnTarget) {
                                    SettingsReturnTarget.TODOS -> {
                                        settingsReturnTarget = SettingsReturnTarget.CLOSE_WORKSPACE
                                        screen = Screen.TODOS
                                    }
                                    SettingsReturnTarget.CLOSE_WORKSPACE -> {
                                        if (isWorkspaceHost) closeWorkspace()
                                        else screen = Screen.HOME
                                    }
                                }
                            },
                        )
                    }
                    Screen.TODOS -> TodoBoardRoute(
                        runtime = todoFeatureRuntime,
                        revealRequest = workspaceRequest?.todoReveal?.takeUnless {
                            it.token == handledTodoRevealToken
                        },
                        onRevealRequestHandled = { handledTodoRevealToken = it },
                        modifier = Modifier.fillMaxSize(),
                        onOpenSettings = {
                            settingsDestination = SettingsDestination.TODOS_HOME
                            settingsReturnTarget = SettingsReturnTarget.TODOS
                            screen = Screen.SETTINGS
                        },
                    )
                    Screen.CONVERSATIONS -> FontAppearanceTheme(store, applyFontColor = true) {
                        ConversationCenterScreen(
                            store = store,
                            actions = actions,
                            onComposeMessage = { recipient, route ->
                                minkSpacePresentation.collapse()
                                val providerPackage = (route as? ContactAppRoute.Package)?.packageName
                                openHome(
                                    MinkHomeRequest.Message(
                                        token = android.os.SystemClock.elapsedRealtimeNanos(),
                                        recipient = SelectedMessageRecipient.AddressRecipient(
                                            recipient = recipient,
                                            providerPackage = providerPackage,
                                            providerRouteOverridden =
                                                route != ContactAppRoute.Inherit,
                                        ),
                                    ),
                                )
                            },
                            onComposeConversationMessage = { conversation ->
                                minkSpacePresentation.collapse()
                                openHome(
                                    MinkHomeRequest.Message(
                                        token = android.os.SystemClock.elapsedRealtimeNanos(),
                                        recipient = SelectedMessageRecipient.ConversationRecipient(
                                            conversation,
                                        ),
                                    ),
                                )
                            },
                            featureTourRequestToken = conversationTourRequestToken,
                            sectionRequest = workspaceRequest?.conversationSectionRequest
                                ?.takeUnless { it.token == handledConversationSectionToken },
                            onSectionRequestHandled = { handledConversationSectionToken = it },
                            onFeatureTourRequestHandled = {
                                conversationTourRequestToken = 0L
                            },
                            goBack = {
                                if (isWorkspaceHost) closeWorkspace()
                                else screen = Screen.HOME
                            },
                        )
                    }
                    Screen.MINK_DAY -> FontAppearanceTheme(store) {
                        MinkDayScreen(
                            store = store,
                            isActive = true,
                            goHome = {
                                if (isWorkspaceHost) closeWorkspace()
                                else screen = Screen.HOME
                            },
                        )
                    }
                }
            }
        }

        if (showUpdateNotice && !showTutorial) {
            FeatureUpdateDialog(
                onManageFavorites = {
                    store.markUpdateSeen(FEATURE_UPDATE_ID)
                    showUpdateNotice = false
                    openConversationFavorites()
                },
                onNotNow = {
                    store.markUpdateSeen(FEATURE_UPDATE_ID)
                    showUpdateNotice = false
                },
            )
        }
        if (showHomeFeatureTour && !showTutorial && !showUpdateNotice) {
            HomeFeatureTour(
                registry = homeTourTargetRegistry,
                layoutStyle = store.homeLayoutStyleForWindow(
                    configuration.smallestScreenWidthDp,
                ),
                onComplete = {
                    store.markUpdateSeen(HOME_FEATURE_TOUR_ID)
                    showHomeFeatureTour = false
                    // The final lesson hands control directly to Magic Box. Return to Home while
                    // restoring keyboardInputEnabled rearms the collapsed editor for its first key.
                    homePageRequestToken++
                },
            )
        }
        if (
            showGooglePlayBetaNotice && !showTutorial && !showUpdateNotice &&
            !showHomeFeatureTour
        ) {
            GooglePlayBetaDialog(
                onOpenBeta = {
                    if (actions.openGooglePlayBetaPage()) {
                        store.markUpdateSeen(GOOGLE_PLAY_BETA_NOTICE_ID)
                        showGooglePlayBetaNotice = false
                    } else {
                        Toast.makeText(context, R.string.no_browser_available, Toast.LENGTH_SHORT).show()
                    }
                },
                onDismiss = {
                    store.markUpdateSeen(GOOGLE_PLAY_BETA_NOTICE_ID)
                    showGooglePlayBetaNotice = false
                },
            )
        }
    }
}
