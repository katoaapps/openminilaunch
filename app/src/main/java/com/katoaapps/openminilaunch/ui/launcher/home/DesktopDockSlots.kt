@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.katoaapps.openminilaunch.ui.launcher.home

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.katoaapps.openminilaunch.data.LauncherStore
import com.katoaapps.openminilaunch.features.wellbeing.MinkAppAccessState
import com.katoaapps.openminilaunch.model.AppGridAssignment
import com.katoaapps.openminilaunch.model.AppGridSlot
import com.katoaapps.openminilaunch.model.LauncherTarget
import com.katoaapps.openminilaunch.model.configurableAppGridSlots
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.ui.appgrid.AppFolderContentsDialog
import com.katoaapps.openminilaunch.ui.appgrid.AppFolderIcon
import com.katoaapps.openminilaunch.ui.appgrid.AppGridSelectionDialog
import com.katoaapps.openminilaunch.ui.appgrid.UnavailableLauncherTargetDialog
import com.katoaapps.openminilaunch.ui.appgrid.backgroundColor
import com.katoaapps.openminilaunch.ui.appgrid.defaultIcon
import com.katoaapps.openminilaunch.ui.appgrid.displayLabel
import com.katoaapps.openminilaunch.ui.components.LauncherTargetIcon
import com.katoaapps.openminilaunch.ui.components.minkBuiltInIconTint
import com.katoaapps.openminilaunch.ui.theme.Dimens
import com.katoaapps.openminilaunch.ui.wellbeing.MinkPausedBadge

@Composable
internal fun DesktopDockSlots(
    store: LauncherStore,
    actions: DeviceActions,
    appAccessState: MinkAppAccessState,
    contentColor: Color,
    onOpenDrawer: () -> Unit,
    onPausedApp: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val launcherAppsRevision by actions.launcherAppsRevision.collectAsState()
    val launcherShortcutsRevision by actions.launcherShortcutsRevision.collectAsState()
    val builtInIconColor = store.iconAppearance.minkBuiltInIconTint(contentColor)
    var openFolderSlot by remember { mutableStateOf<AppGridSlot?>(null) }
    var editingSelectionSlot by remember { mutableStateOf<AppGridSlot?>(null) }
    var pendingUnavailableTarget by remember { mutableStateOf<LauncherTarget?>(null) }
    val dockListState = rememberLazyListState()
    val demoModeEnabled = store.demoModeEnabled

    LazyRow(
        modifier = modifier,
        state = dockListState,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.dp4),
    ) {
        items(store.effectiveAppGridOrder, key = AppGridSlot::name) { slot ->
            val assignment = if (demoModeEnabled) {
                AppGridAssignment.DefaultAction
            } else {
                store.appGridAssignment(slot)
            }
            val folder = (assignment as? AppGridAssignment.Folder)?.let {
                store.appFolder(it.folderId)
            }
            val assignedTargetKey = if (demoModeEnabled) null else store.appGridTargetKey(slot)
            val assignedTarget = remember(
                assignedTargetKey,
                launcherAppsRevision,
                launcherShortcutsRevision,
            ) {
                assignedTargetKey?.let(actions::resolveLauncherSelection)
            }
            val hasAssignedTarget = slot in configurableAppGridSlots && assignedTarget != null
            val defaultTargetPackage = actions.appGridSlotTargetPackage(slot, null)
            val pausedTargetPackage = assignedTarget?.packageName ?: defaultTargetPackage
            val appUnavailable = assignedTarget?.isAvailable == false
            val appPaused = !appUnavailable && (
                assignedTarget?.let(appAccessState::isPaused)
                    ?: (defaultTargetPackage?.let(appAccessState::isPaused) == true)
                )
            val label = assignedTarget?.label ?: slot.displayLabel()
            val itemBackground = folder?.backgroundColor(
                defaultColor = MaterialTheme.colorScheme.surfaceContainerLow,
                themeColor = MaterialTheme.colorScheme.primaryContainer,
            ) ?: MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = .72f)

            Box(
                Modifier.size(DesktopTaskbarButtonSize)
                    .clip(RoundedCornerShape(Dimens.dp14))
                    .background(itemBackground)
                    .semantics { contentDescription = label }
                    .combinedClickable(
                        onClick = {
                            when {
                                demoModeEnabled && slot == AppGridSlot.DRAWER -> onOpenDrawer()
                                demoModeEnabled -> Unit
                                folder != null -> openFolderSlot = slot
                                appUnavailable -> pendingUnavailableTarget = assignedTarget
                                appPaused -> onPausedApp(checkNotNull(pausedTargetPackage))
                                slot == AppGridSlot.EXTRA && assignedTargetKey == null -> {
                                    editingSelectionSlot = slot
                                }
                                else -> actions.launchAppGridSlot(
                                    slot = slot,
                                    assignedTarget = assignedTargetKey,
                                    openDrawer = onOpenDrawer,
                                )
                            }
                        },
                        onLongClick = {
                            if (!demoModeEnabled && slot != AppGridSlot.DRAWER) {
                                editingSelectionSlot = slot
                            }
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    folder != null -> AppFolderIcon(
                        targetKeys = folder.orderedTargetKeys,
                        actions = actions,
                        size = DesktopTaskbarButtonSize,
                        backgroundColor = itemBackground,
                        indicatorStyle = store.folderIndicatorStyle,
                    )
                    hasAssignedTarget -> LauncherTargetIcon(
                        target = checkNotNull(assignedTarget),
                        actions = actions,
                        size = Dimens.dp30,
                        themedTint = contentColor,
                        contentDescription = null,
                    )
                    else -> Icon(
                        slot.defaultIcon(),
                        contentDescription = null,
                        modifier = Modifier.size(Dimens.dp24),
                        tint = builtInIconColor,
                    )
                }
                if (appPaused) MinkPausedBadge(Modifier.align(Alignment.Center))
            }
        }
    }

    openFolderSlot?.let { slot ->
        val assignment = store.appGridAssignment(slot) as? AppGridAssignment.Folder
        val folder = assignment?.let { store.appFolder(it.folderId) }
        if (folder == null) {
            openFolderSlot = null
        } else {
            AppFolderContentsDialog(
                folder = folder,
                animationStyle = store.folderAnimationStyle,
                actions = actions,
                isPaused = appAccessState::isPaused,
                onTarget = { target ->
                    when {
                        !target.isAvailable -> pendingUnavailableTarget = target
                        appAccessState.isPaused(target) -> onPausedApp(target.packageName)
                        else -> actions.launchLauncherTarget(target)
                    }
                    openFolderSlot = null
                },
                onAppearanceChange = { customName, colorMode, colorArgb ->
                    store.updateAppFolderAppearance(folder.id, customName, colorMode, colorArgb)
                },
                onEdit = {
                    openFolderSlot = null
                    editingSelectionSlot = slot
                },
                onDismiss = { openFolderSlot = null },
            )
        }
    }

    editingSelectionSlot?.let { slot ->
        val apps = remember(slot, launcherAppsRevision) { actions.selectableApps() }
        val shortcuts = remember(slot, launcherShortcutsRevision) { actions.installedShortcuts() }
        AppGridSelectionDialog(
            slot = slot,
            initialSelectionKeys = store.appGridSelectionKeys(slot),
            actions = actions,
            apps = apps,
            shortcuts = shortcuts,
            onSave = { selection ->
                store.saveAppGridSelection(slot, selection)
                actions.syncPinnedLauncherShortcuts(store.pinnedLauncherSelectionKeys)
            },
            onDismiss = { editingSelectionSlot = null },
        )
    }

    pendingUnavailableTarget?.let { target ->
        UnavailableLauncherTargetDialog(
            target = target,
            actions = actions,
            preferredWebPackage = store.preferredWebPackage,
            onRemove = {
                if (store.pruneLauncherTargets { it == target.selectionKey }) {
                    actions.syncPinnedLauncherShortcuts(store.pinnedLauncherSelectionKeys)
                }
                pendingUnavailableTarget = null
            },
            onDismiss = { pendingUnavailableTarget = null },
        )
    }
}
