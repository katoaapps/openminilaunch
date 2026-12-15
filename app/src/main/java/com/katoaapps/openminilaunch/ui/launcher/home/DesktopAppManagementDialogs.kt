package com.katoaapps.openminilaunch.ui.launcher.home

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.data.LauncherStore
import com.katoaapps.openminilaunch.model.DesktopWindowPlacement
import com.katoaapps.openminilaunch.model.LauncherAppTarget
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.ui.apps.AppIconOverrideDialog
import com.katoaapps.openminilaunch.ui.apps.AppManagementDialog
import com.katoaapps.openminilaunch.ui.apps.DesktopWindowPlacementDialog

/** Desktop-only app actions shared by direct dock assignments and compact dock folders. */
@Composable
internal fun DesktopAppManagementDialogHost(
    store: LauncherStore,
    actions: DeviceActions,
    interactionState: AppGridSlotInteractionState,
    launchWindowTarget: ((LauncherAppTarget, DesktopWindowPlacement) -> Boolean)?,
) {
    val context = LocalContext.current

    interactionState.managingTarget?.let { target ->
        AppManagementDialog(
            target = target,
            displayLabel = target.label,
            actions = actions,
            onDismiss = {
                interactionState.managingTarget = null
                interactionState.managingSlot = null
            },
            onChooseIcon = {
                interactionState.managingTarget = null
                interactionState.iconPickerTarget = target
            },
            onAppInfo = {
                interactionState.managingTarget = null
                interactionState.managingSlot = null
                if (!actions.openLauncherTargetAppInfo(target)) {
                    Toast.makeText(context, R.string.app_info_unavailable, Toast.LENGTH_LONG).show()
                }
            },
            onWindowPosition = (target as? LauncherAppTarget)
                ?.takeIf {
                    launchWindowTarget != null && actions.supportsDesktopFreeformWindows()
                }
                ?.let { app ->
                    {
                        interactionState.managingTarget = null
                        interactionState.windowPlacementTarget = app
                    }
                },
            onEditDockItem = interactionState.managingSlot?.let { slot ->
                {
                    interactionState.managingTarget = null
                    interactionState.managingSlot = null
                    interactionState.editingSelectionSlot = slot
                }
            },
        )
    }

    interactionState.iconPickerTarget?.let { target ->
        AppIconOverrideDialog(
            appLabel = target.label,
            current = store.appIconOverrides[target.selectionKey],
            onSelect = { override ->
                store.setAppIconOverride(target.selectionKey, override)
                interactionState.iconPickerTarget = null
                interactionState.managingSlot = null
            },
            onDismiss = {
                interactionState.iconPickerTarget = null
                interactionState.managingSlot = null
            },
        )
    }

    interactionState.windowPlacementTarget?.let { target ->
        DesktopWindowPlacementDialog(
            target = target,
            displayLabel = target.label,
            actions = actions,
            currentPlacement = store.desktopWindowPlacement(target.selectionKey),
            onSelect = { placement ->
                store.updateDesktopWindowPlacement(target.selectionKey, placement)
                if (launchWindowTarget?.invoke(target, placement) == true) {
                    interactionState.windowPlacementTarget = null
                    interactionState.managingSlot = null
                } else {
                    Toast.makeText(
                        context,
                        context.getString(R.string.launcher_app_unavailable, target.label),
                        Toast.LENGTH_LONG,
                    ).show()
                }
            },
            onDismiss = {
                interactionState.windowPlacementTarget = null
                interactionState.managingSlot = null
            },
        )
    }
}
