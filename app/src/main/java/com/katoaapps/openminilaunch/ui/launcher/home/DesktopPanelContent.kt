package com.katoaapps.openminilaunch.ui.launcher.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.data.LauncherStore
import com.katoaapps.openminilaunch.model.AppFolderColorMode
import com.katoaapps.openminilaunch.model.AppGridAssignment
import com.katoaapps.openminilaunch.model.AppGridSlot
import com.katoaapps.openminilaunch.model.DesktopAppLaunchMode
import com.katoaapps.openminilaunch.model.LauncherTarget
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.ui.appgrid.rememberAppFolderContentsState
import com.katoaapps.openminilaunch.ui.apps.AllAppsScreen
import com.katoaapps.openminilaunch.ui.theme.Dimens
import com.katoaapps.openminilaunch.ui.wellbeing.MinkPausedAppDialog
import com.katoaapps.openminilaunch.ui.wellbeing.rememberMinkAppAccessState
import com.katoaapps.openminilaunch.ui.widgets.WidgetPage

@Composable
internal fun DesktopPanelContent(
    request: DesktopPanelRequest,
    store: LauncherStore,
    actions: DeviceActions,
    onClose: () -> Unit,
) {
    when (request.destination) {
        DesktopPanelDestination.FOLDER -> DesktopFolderPanel(
            slot = requireNotNull(request.slot),
            store = store,
            actions = actions,
            onClose = onClose,
        )

        DesktopPanelDestination.ALL_APPS -> DesktopAllAppsPanel(
            store = store,
            actions = actions,
            onClose = onClose,
        )

        DesktopPanelDestination.WIDGETS -> DesktopWidgetsPanel(
            store = store,
            actions = actions,
            onClose = onClose,
        )
    }
}

@Composable
private fun DesktopAllAppsPanel(
    store: LauncherStore,
    actions: DeviceActions,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    val contentReady = rememberDesktopPanelContentReady(DesktopPanelDestination.ALL_APPS)
    DesktopPopoverSurface(
        paneTitle = stringResource(R.string.all_apps),
        modifier = Modifier.fillMaxSize(),
    ) {
        if (contentReady) {
            AllAppsScreen(
                store = store,
                actions = actions,
                onClose = onClose,
                onSwipeDown = onClose,
                embedded = true,
                onAppLaunched = onClose,
                launchTarget = { target ->
                    actions.launchDesktopTarget(
                        target,
                        store.desktopAppLaunchMode,
                        store.desktopWindowPlacement(target.selectionKey),
                    )
                },
                launchWindowTarget = { target, placement ->
                    actions.launchDesktopTarget(
                        target,
                        DesktopAppLaunchMode.WINDOW,
                        placement,
                    )
                },
            )
        } else {
            DesktopPopoverLoadingIndicator()
        }
    }
}

@Composable
private fun DesktopWidgetsPanel(
    store: LauncherStore,
    actions: DeviceActions,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    val contentReady = rememberDesktopPanelContentReady(DesktopPanelDestination.WIDGETS)
    DesktopPopoverSurface(
        paneTitle = stringResource(R.string.widgets),
        modifier = Modifier.fillMaxSize(),
    ) {
        if (contentReady) {
            WidgetPage(
                store = store,
                actions = actions,
                goHome = onClose,
                embedded = true,
                showCloseAction = true,
            )
        } else {
            DesktopPopoverLoadingIndicator()
        }
    }
}

@Composable
private fun rememberDesktopPanelContentReady(key: Any): Boolean {
    var contentReady by remember(key) { mutableStateOf(false) }
    LaunchedEffect(key) {
        withFrameNanos { }
        contentReady = true
    }
    return contentReady
}

@Composable
private fun DesktopFolderPanel(
    slot: AppGridSlot,
    store: LauncherStore,
    actions: DeviceActions,
    onClose: () -> Unit,
) {
    val assignment = store.appGridAssignment(slot) as? AppGridAssignment.Folder
    val folder = assignment?.let { store.appFolder(it.folderId) }
    if (folder == null) {
        LaunchedEffect(slot) { onClose() }
        return
    }

    val appAccessState by rememberMinkAppAccessState(store)
    val launcherAppsRevision by actions.launcherAppsRevision.collectAsState()
    val launcherShortcutsRevision by actions.launcherShortcutsRevision.collectAsState()
    val interactionState = rememberAppGridSlotInteractionState()
    val folderState = rememberAppFolderContentsState(folder)
    var pausedAppPackage by remember { mutableStateOf<String?>(null) }
    var appearanceCommitted by remember(folder.id) { mutableStateOf(false) }
    val onAppearanceChange: (String?, AppFolderColorMode, Int?) -> Unit =
        { customName, colorMode, colorArgb ->
            store.updateAppFolderAppearance(folder.id, customName, colorMode, colorArgb)
        }
    val commitAppearance = {
        if (!appearanceCommitted) {
            folderState.commitAppearance(
                appearanceEditable = true,
                onAppearanceChange = onAppearanceChange,
            )
            appearanceCommitted = true
        }
    }
    val commitAndClose = {
        commitAppearance()
        onClose()
    }

    DisposableEffect(folder.id) {
        onDispose { commitAppearance() }
    }

    BackHandler(onBack = commitAndClose)

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        DesktopAppFolderContentsPanel(
            folder = folder,
            state = folderState,
            animationStyle = store.folderAnimationStyle,
            actions = actions,
            isPaused = appAccessState::isPaused,
            onTarget = { target ->
                when {
                    !target.isAvailable -> interactionState.pendingUnavailableTarget = target
                    appAccessState.isPaused(target) -> pausedAppPackage = target.packageName
                    actions.launchDesktopTarget(
                        target,
                        store.desktopAppLaunchMode,
                        store.desktopWindowPlacement(target.selectionKey),
                    ) -> commitAndClose()
                }
            },
            onTargetLongClick = { target ->
                interactionState.managingTarget = target
                interactionState.managingSlot = null
            },
            onAppearanceChange = onAppearanceChange,
            onEdit = { interactionState.editingSelectionSlot = slot },
            onDismiss = commitAndClose,
            modifier = Modifier.fillMaxSize().padding(Dimens.dp8),
        )
    }

    AppGridSlotDialogHost(
        store = store,
        actions = actions,
        appAccessState = appAccessState,
        interactionState = interactionState,
        launcherAppsRevision = launcherAppsRevision,
        launcherShortcutsRevision = launcherShortcutsRevision,
        onPausedApp = { pausedAppPackage = it },
        launchWindowTarget = { target, placement ->
            actions.launchDesktopTarget(target, DesktopAppLaunchMode.WINDOW, placement).also {
                if (it) commitAndClose()
            }
        },
    )

    pausedAppPackage?.let { packageName ->
        MinkPausedAppDialog(actions.appLabel(packageName)) { pausedAppPackage = null }
    }
}
