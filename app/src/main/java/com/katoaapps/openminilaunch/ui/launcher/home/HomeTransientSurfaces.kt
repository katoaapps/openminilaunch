package com.katoaapps.openminilaunch.ui.launcher.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.katoaapps.openminilaunch.data.LauncherStore
import com.katoaapps.openminilaunch.features.wellbeing.MinkAppAccessState
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.ui.apps.DesktopFreeformGuidanceDialog
import com.katoaapps.openminilaunch.ui.quickdrawer.QuickAppsEditorDialog
import com.katoaapps.openminilaunch.ui.wellbeing.MinkPausedAppDialog

/** The drawer can remain underneath its editor or a paused-app prompt. */
@Stable
internal class HomeTransientUiState {
    var drawerOpen by mutableStateOf(false)
        private set
    var quickAppsEditorOpen by mutableStateOf(false)
        private set
    var pausedAppPackage by mutableStateOf<String?>(null)
        private set

    fun openDrawer() { drawerOpen = true }
    fun dismissDrawer() { drawerOpen = false }
    fun openQuickAppsEditor() { quickAppsEditorOpen = true }
    fun dismissQuickAppsEditor() { quickAppsEditorOpen = false }
    fun showPausedApp(packageName: String) { pausedAppPackage = packageName }
    fun dismissPausedApp() { pausedAppPackage = null }
}

@Composable
internal fun HomeTransientSurfaces(
    state: HomeTransientUiState,
    store: LauncherStore,
    actions: DeviceActions,
    appAccessState: MinkAppAccessState,
    desktopLayout: Boolean,
    openLauncherSettings: () -> Unit,
    openWhatsNew: () -> Unit,
    tourRequestToken: Long,
    onTourComplete: () -> Unit,
) {
    if (state.drawerOpen) {
        HomeDrawerSheet(
            store = store,
            actions = actions,
            appAccessState = appAccessState,
            onDismiss = state::dismissDrawer,
            onManageQuickApps = state::openQuickAppsEditor,
            onOpenWhatsNew = openWhatsNew,
            onPausedApp = state::showPausedApp,
            tourRequestToken = tourRequestToken,
            onTourComplete = onTourComplete,
        )
    }

    if (state.quickAppsEditorOpen) {
        QuickAppsEditorDialog(
            store = store,
            actions = actions,
            onDismiss = state::dismissQuickAppsEditor,
        )
    }

    state.pausedAppPackage?.let { packageName ->
        MinkPausedAppDialog(actions.appLabel(packageName), onDismiss = state::dismissPausedApp)
    }

    if (desktopLayout) {
        DesktopFreeformGuidanceDialog(
            actions = actions,
            openLauncherSettings = openLauncherSettings,
        )
    }
}
