@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.katoaapps.openminilaunch.ui.minkspace.core

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.katoaapps.openminilaunch.data.LauncherStore
import com.katoaapps.openminilaunch.features.minkspace.MinkSpaceMiniApp
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.ui.launcher.home.HomeTodoTextMetrics

/** Hosts visible mini-apps, the settings shortcut, and MinkSpace's vertical switching axis. */
@Composable
internal fun MinkSpaceHost(
    store: LauncherStore,
    actions: DeviceActions,
    openTodos: () -> Unit,
    todoJumpToken: Int,
    todoItemsPerPage: Int,
    todoTextMetrics: HomeTodoTextMetrics,
    compact: Boolean,
    contentColor: Color,
    mutedContentColor: Color,
    insetColor: Color,
    openMediaLab: () -> Unit,
    openVCardSettings: () -> Unit,
    openMinkSpaceSettings: () -> Unit,
    presentationState: MinkSpacePresentationState,
    expandedPresentation: Boolean,
    active: Boolean,
    requestedMiniApp: MinkSpaceMiniApp? = null,
    miniAppRequestToken: Int = 0,
    includeSettingsPage: Boolean = true,
    onVisibleMiniAppChanged: (MinkSpaceMiniApp?) -> Unit = {},
    onPagePositionChanged: (MinkSpacePagePosition) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val currentOnPagePositionChanged = rememberUpdatedState(onPagePositionChanged)
    val currentOnVisibleMiniAppChanged = rememberUpdatedState(onVisibleMiniAppChanged)
    val dependencies = remember(
        store,
        actions,
        openTodos,
        todoJumpToken,
        todoItemsPerPage,
        todoTextMetrics,
        openMediaLab,
        openVCardSettings,
    ) {
        MinkSpaceHostDependencies(
            store = store,
            actions = actions,
            openTodos = openTodos,
            todoJumpToken = todoJumpToken,
            todoItemsPerPage = todoItemsPerPage,
            todoTextMetrics = todoTextMetrics,
            openMediaLab = openMediaLab,
            openVCardSettings = openVCardSettings,
        )
    }
    val registry = remember(dependencies) {
        MinkSpaceMiniAppCatalog.createRegistry(dependencies)
    }
    // A capture scene must not inherit a live widget, media grant, vCard, or media session.
    // Keep the real MinkSpace configuration untouched and substitute only safe built-in pages.
    val activeMiniApps = activeMinkSpaceMiniApps(store)
    val hasSettingsPage = includeSettingsPage || activeMiniApps.isEmpty()
    val settingsPage = activeMiniApps.size
    val pageCount = activeMiniApps.size + if (hasSettingsPage) 1 else 0
    val requestedInitialPage = activeMiniApps.indexOf(requestedMiniApp).takeIf { it >= 0 }
    val pagerState = rememberPagerState(
        initialPage = requestedInitialPage ?: initialMinkSpacePage(
            settingsPage = settingsPage,
            shouldStartOnManager = hasSettingsPage && store.shouldStartMinkSpaceOnManager,
            demoModeEnabled = store.demoModeEnabled,
        ),
        pageCount = { pageCount },
    )

    BackHandler(enabled = presentationState.isExpanded) {
        presentationState.collapse()
    }

    LaunchedEffect(activeMiniApps) {
        if (pagerState.currentPage >= pageCount) {
            pagerState.scrollToPage((pageCount - 1).coerceAtLeast(0))
        }
    }
    LaunchedEffect(active, store.shouldStartMinkSpaceOnManager) {
        if (
            active &&
            hasSettingsPage &&
            store.shouldStartMinkSpaceOnManager &&
            !store.demoModeEnabled
        ) {
            if (pagerState.currentPage != settingsPage) pagerState.scrollToPage(settingsPage)
            store.markInitialMinkSpaceManagerShown()
        }
    }
    LaunchedEffect(todoJumpToken, activeMiniApps) {
        // Desktop selects the sidecar before mounting this pager and uses its direct request.
        if (todoJumpToken > 0 && requestedMiniApp == null) {
            val todoPage = activeMiniApps.indexOf(MinkSpaceMiniApp.TODO)
            if (todoPage >= 0 && pagerState.currentPage != todoPage) {
                pagerState.animateScrollToPage(todoPage)
            }
        }
    }
    LaunchedEffect(miniAppRequestToken, requestedMiniApp, activeMiniApps) {
        val requestedPage = activeMiniApps.indexOf(requestedMiniApp)
        if (requestedPage >= 0 && pagerState.currentPage != requestedPage) {
            // Rail icons are direct destinations. Do not visibly traverse intermediate Mini-Apps:
            // an animated multi-page jump publishes those pages while settling and can restart the
            // request before it reaches the selected destination.
            pagerState.scrollToPage(requestedPage)
        }
    }
    LaunchedEffect(pagerState.currentPage, activeMiniApps, presentationState.expandedMiniApp) {
        val currentMiniApp = activeMiniApps.getOrNull(pagerState.currentPage)
        presentationState.retainOnly(currentMiniApp)
    }
    LaunchedEffect(pagerState.settledPage, activeMiniApps) {
        val currentMiniApp = activeMiniApps.getOrNull(pagerState.settledPage)
        currentOnVisibleMiniAppChanged.value(currentMiniApp)
    }
    LaunchedEffect(pagerState.currentPage, activeMiniApps) {
        currentOnPagePositionChanged.value(
            MinkSpacePagePosition(
                currentPage = pagerState.currentPage,
                pageCount = pageCount,
            ),
        )
    }

    VerticalPager(
        state = pagerState,
        modifier = modifier,
        userScrollEnabled = !presentationState.isExpanded,
        beyondViewportPageCount = 1,
    ) { page ->
        val miniApp = activeMiniApps.getOrNull(page)
        if (miniApp == null) {
            MinkSpaceSettingsShortcutPage(
                compact = compact,
                contentColor = contentColor,
                mutedContentColor = mutedContentColor,
                containerColor = insetColor,
                onOpenSettings = openMinkSpaceSettings,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            key(miniApp.stableId) {
                val app = registry.get(miniApp)
                val expansion = remember(presentationState, app.manifest) {
                    presentationState.expansionController(app.manifest)
                }
                MinkSpaceAppFrame(
                    app = app,
                    scope = MinkSpaceScope(
                        compact = compact,
                        contentColor = contentColor,
                        mutedContentColor = mutedContentColor,
                        containerColor = insetColor,
                        expandedPresentation = expandedPresentation,
                        expansion = expansion,
                    ),
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

/** One shared projection for the Mini-Apps currently available in every MinkSpace host. */
internal fun activeMinkSpaceMiniApps(store: LauncherStore): List<MinkSpaceMiniApp> =
    if (store.demoModeEnabled) {
        listOf(MinkSpaceMiniApp.TODO, MinkSpaceMiniApp.CALCULATOR)
    } else {
        store.minkSpaceMiniAppOrder.filter { miniApp ->
            miniApp.readyForHome && miniApp in store.enabledMinkSpaceMiniApps
        }
    }

/** Current vertical page within MinkSpace, including its trailing management page. */
internal data class MinkSpacePagePosition(
    val currentPage: Int = 0,
    val pageCount: Int = 0,
)

internal fun initialMinkSpacePage(
    settingsPage: Int,
    shouldStartOnManager: Boolean,
    demoModeEnabled: Boolean,
): Int = if (shouldStartOnManager && !demoModeEnabled) settingsPage else 0
