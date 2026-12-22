package com.katoaapps.openminilaunch.ui.launcher.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import com.katoaapps.openminilaunch.data.LauncherStore
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.ui.appgrid.AppFolderIcon
import com.katoaapps.openminilaunch.ui.appgrid.defaultIcon
import com.katoaapps.openminilaunch.ui.components.LauncherTargetIcon
import com.katoaapps.openminilaunch.ui.wellbeing.MinkPausedBadge

/** Shared app-grid visual; Home and Desktop choose only their layout and dimensions. */
@Composable
internal fun AppGridSlotContent(
    resolved: ResolvedAppGridSlot,
    store: LauncherStore,
    actions: DeviceActions,
    folderSize: Dp,
    targetIconSize: Dp,
    defaultIconSize: Dp,
    folderBackgroundColor: Color,
    contentColor: Color,
    builtInIconColor: Color,
    describeContent: Boolean,
) {
    val folderToOpen = resolved.contents.folderToOpen
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        when {
            folderToOpen != null -> AppFolderIcon(
                targetKeys = folderToOpen.orderedTargetKeys,
                actions = actions,
                size = folderSize,
                backgroundColor = folderBackgroundColor,
                indicatorStyle = store.folderIndicatorStyle,
            )
            resolved.hasAssignedTarget -> {
                val target = checkNotNull(resolved.assignedTarget)
                LauncherTargetIcon(
                    target = target,
                    actions = actions,
                    size = targetIconSize,
                    themedTint = contentColor,
                    contentDescription = target.label.takeIf { describeContent },
                )
            }
            else -> Icon(
                resolved.slot.defaultIcon(),
                contentDescription = resolved.label.takeIf { describeContent },
                modifier = Modifier.size(defaultIconSize),
                tint = builtInIconColor,
            )
        }
        if (resolved.appPaused) MinkPausedBadge(Modifier.align(Alignment.Center))
    }
}
