package com.katoaapps.openminilaunch.ui.launcher.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.katoaapps.openminilaunch.model.AppFolderAnimationStyle
import com.katoaapps.openminilaunch.model.AppFolderColorMode
import com.katoaapps.openminilaunch.model.AppFolderConfig
import com.katoaapps.openminilaunch.model.LauncherTarget
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.ui.appgrid.AppFolderContentsSurface
import com.katoaapps.openminilaunch.ui.appgrid.AppFolderContentsState
import com.katoaapps.openminilaunch.ui.appgrid.rememberAppFolderContentsState
import com.katoaapps.openminilaunch.ui.components.MinkDialogDefaults
import com.katoaapps.openminilaunch.ui.theme.Dimens
import kotlinx.coroutines.flow.first

/** Desktop-owned compact host for the shared folder contents. */
@Composable
internal fun DesktopAppFolderContentsDialog(
    folder: AppFolderConfig,
    animationStyle: AppFolderAnimationStyle,
    actions: DeviceActions,
    isPaused: (LauncherTarget) -> Boolean,
    onTarget: (LauncherTarget) -> Unit,
    onTargetLongClick: (LauncherTarget) -> Unit,
    onAppearanceChange: (customName: String?, colorMode: AppFolderColorMode, colorArgb: Int?) -> Unit,
    onEdit: () -> Unit,
    onDismiss: () -> Unit,
) {
    val state = rememberAppFolderContentsState(folder)
    val commitAndDismiss = {
        state.commitAppearance(appearanceEditable = true, onAppearanceChange)
        onDismiss()
    }

    Dialog(
        onDismissRequest = commitAndDismiss,
        properties = MinkDialogDefaults.properties,
    ) {
        DesktopAppFolderContentsPanel(
            folder = folder,
            state = state,
            animationStyle = animationStyle,
            actions = actions,
            isPaused = isPaused,
            onTarget = onTarget,
            onTargetLongClick = onTargetLongClick,
            onAppearanceChange = onAppearanceChange,
            onEdit = onEdit,
            onDismiss = onDismiss,
            modifier = Modifier.fillMaxWidth(.84f)
                .widthIn(max = 380.dp)
                .heightIn(min = Dimens.dp280, max = 440.dp),
        )
    }
}

/** Shared animated compact surface used by the in-Home dialog and the Desktop Superfolder panel. */
@Composable
internal fun DesktopAppFolderContentsPanel(
    folder: AppFolderConfig,
    state: AppFolderContentsState,
    animationStyle: AppFolderAnimationStyle,
    actions: DeviceActions,
    isPaused: (LauncherTarget) -> Boolean,
    onTarget: (LauncherTarget) -> Unit,
    onTargetLongClick: (LauncherTarget) -> Unit,
    onAppearanceChange: (customName: String?, colorMode: AppFolderColorMode, colorArgb: Int?) -> Unit,
    onEdit: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var entered by remember(folder.id) { mutableStateOf(false) }
    var contentReady by remember(folder.id) { mutableStateOf(false) }
    LaunchedEffect(folder.id) { entered = true }
    val scale by animateFloatAsState(
        targetValue = if (entered) 1f else .94f,
        animationSpec = tween(durationMillis = DesktopPopoverEnterDurationMillis),
        label = "desktop folder scale",
    )
    val alpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = 150),
        label = "desktop folder alpha",
    )
    LaunchedEffect(folder.id) {
        snapshotFlow { scale to alpha }
            .first { (currentScale, currentAlpha) ->
                currentScale == 1f && currentAlpha == 1f
            }
        contentReady = true
    }
    AppFolderContentsSurface(
        folder = folder,
        state = state,
        animationStyle = animationStyle,
        actions = actions,
        isPaused = isPaused,
        onTarget = onTarget,
        onTargetLongClick = onTargetLongClick,
        onAppearanceChange = onAppearanceChange,
        onEdit = onEdit,
        onDismiss = onDismiss,
        contentReady = contentReady,
        modifier = modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
            this.alpha = alpha
            transformOrigin = TransformOrigin(.5f, 1f)
        },
    )
}
