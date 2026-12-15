package com.katoaapps.openminilaunch.ui.appgrid

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.Dialog
import com.katoaapps.openminilaunch.model.AppFolderAnimationStyle
import com.katoaapps.openminilaunch.model.AppFolderColorMode
import com.katoaapps.openminilaunch.model.AppFolderConfig
import com.katoaapps.openminilaunch.model.LauncherTarget
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.ui.components.MinkDialogDefaults
import com.katoaapps.openminilaunch.ui.components.minkDialogWidth

/** Standard modal host for shared app-folder contents. */
@Composable
internal fun AppFolderContentsDialog(
    folder: AppFolderConfig,
    animationStyle: AppFolderAnimationStyle,
    actions: DeviceActions,
    isPaused: (LauncherTarget) -> Boolean,
    onTarget: (LauncherTarget) -> Unit,
    onAppearanceChange: (customName: String?, colorMode: AppFolderColorMode, colorArgb: Int?) -> Unit,
    onEdit: () -> Unit,
    onDismiss: () -> Unit,
    titleOverride: String? = null,
    targetsOverride: List<LauncherTarget>? = null,
    appearanceEditable: Boolean = true,
    showAddAction: Boolean = true,
) {
    val state = rememberAppFolderContentsState(folder)
    val commitAndDismiss = {
        state.commitAppearance(appearanceEditable, onAppearanceChange)
        onDismiss()
    }

    Dialog(
        onDismissRequest = commitAndDismiss,
        properties = MinkDialogDefaults.properties,
    ) {
        AppFolderContentsSurface(
            folder = folder,
            state = state,
            animationStyle = animationStyle,
            actions = actions,
            isPaused = isPaused,
            onTarget = onTarget,
            onAppearanceChange = onAppearanceChange,
            onEdit = onEdit,
            onDismiss = onDismiss,
            titleOverride = titleOverride,
            targetsOverride = targetsOverride,
            appearanceEditable = appearanceEditable,
            showAddAction = showAddAction,
            contentReady = true,
            modifier = Modifier.minkDialogWidth().fillMaxHeight(.72f),
        )
    }
}
