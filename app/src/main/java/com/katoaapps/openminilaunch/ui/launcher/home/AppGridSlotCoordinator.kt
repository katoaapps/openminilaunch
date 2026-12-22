package com.katoaapps.openminilaunch.ui.launcher.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.katoaapps.openminilaunch.data.LauncherStore
import com.katoaapps.openminilaunch.features.wellbeing.MinkAppAccessState
import com.katoaapps.openminilaunch.model.AppFolderColorMode
import com.katoaapps.openminilaunch.model.AppFolderConfig
import com.katoaapps.openminilaunch.model.AppGridAssignment
import com.katoaapps.openminilaunch.model.AppGridSlot
import com.katoaapps.openminilaunch.model.DesktopWindowPlacement
import com.katoaapps.openminilaunch.model.LauncherAppTarget
import com.katoaapps.openminilaunch.model.LauncherTarget
import com.katoaapps.openminilaunch.model.configurableAppGridSlots
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.ui.appgrid.AppFolderContentsDialog
import com.katoaapps.openminilaunch.ui.appgrid.AppGridSelectionDialog
import com.katoaapps.openminilaunch.ui.appgrid.UnavailableLauncherTargetDialog
import com.katoaapps.openminilaunch.ui.appgrid.displayLabel

/** Tap presentation is separate from the saved folder used by editors and Classic pages. */
internal data class AppGridSlotContents(
    val targetKey: String? = null,
    val savedFolder: AppFolderConfig? = null,
) {
    val folderToOpen: AppFolderConfig?
        get() = savedFolder?.takeIf { targetKey == null }
}

internal fun AppGridAssignment.resolveSlotContents(
    folderById: (String) -> AppFolderConfig?,
): AppGridSlotContents = when (this) {
    AppGridAssignment.DefaultAction -> AppGridSlotContents()
    is AppGridAssignment.Target -> AppGridSlotContents(targetKey = selectionKey)
    is AppGridAssignment.Folder -> {
        val folder = folderById(folderId)
        AppGridSlotContents(
            targetKey = folder?.orderedTargetKeys?.singleOrNull(),
            savedFolder = folder,
        )
    }
}

internal data class ResolvedAppGridSlot(
    val slot: AppGridSlot,
    val contents: AppGridSlotContents,
    val assignedTarget: LauncherTarget?,
    val hasAssignedTarget: Boolean,
    val pausedTargetPackage: String?,
    val appUnavailable: Boolean,
    val appPaused: Boolean,
    val label: String,
)

internal data class AppGridSlotAvailability(
    val pausedTargetPackage: String?,
    val appUnavailable: Boolean,
    val appPaused: Boolean,
)

internal fun resolveAppGridSlotAvailability(
    demoModeEnabled: Boolean,
    opensFolder: Boolean,
    assignedTargetPackage: String?,
    assignedTargetAvailable: Boolean?,
    assignedTargetPaused: Boolean?,
    defaultTargetPackage: String?,
    defaultTargetPaused: Boolean,
): AppGridSlotAvailability {
    if (demoModeEnabled || opensFolder) {
        return AppGridSlotAvailability(
            pausedTargetPackage = null,
            appUnavailable = false,
            appPaused = false,
        )
    }
    val appUnavailable = assignedTargetAvailable == false
    return AppGridSlotAvailability(
        pausedTargetPackage = assignedTargetPackage ?: defaultTargetPackage,
        appUnavailable = appUnavailable,
        appPaused = !appUnavailable && (assignedTargetPaused ?: defaultTargetPaused),
    )
}

@Composable
internal fun rememberResolvedAppGridSlot(
    slot: AppGridSlot,
    store: LauncherStore,
    actions: DeviceActions,
    appAccessState: MinkAppAccessState,
    launcherAppsRevision: Long,
    launcherShortcutsRevision: Long,
    demoModeEnabled: Boolean,
): ResolvedAppGridSlot {
    val assignment = if (demoModeEnabled) {
        AppGridAssignment.DefaultAction
    } else {
        store.appGridAssignment(slot)
    }
    val contents = assignment.resolveSlotContents(store::appFolder)
    val assignedTarget = remember(
        contents.targetKey,
        launcherAppsRevision,
        launcherShortcutsRevision,
    ) {
        contents.targetKey?.let(actions::resolveLauncherSelection)
    }
    val defaultTargetPackage = actions.appGridSlotTargetPackage(slot, null)
    val availability = resolveAppGridSlotAvailability(
        demoModeEnabled = demoModeEnabled,
        opensFolder = contents.folderToOpen != null,
        assignedTargetPackage = assignedTarget?.packageName,
        assignedTargetAvailable = assignedTarget?.isAvailable,
        assignedTargetPaused = assignedTarget?.let(appAccessState::isPaused),
        defaultTargetPackage = defaultTargetPackage,
        defaultTargetPaused = defaultTargetPackage?.let(appAccessState::isPaused) == true,
    )

    return ResolvedAppGridSlot(
        slot = slot,
        contents = contents,
        assignedTarget = assignedTarget,
        hasAssignedTarget = slot in configurableAppGridSlots && assignedTarget != null,
        pausedTargetPackage = availability.pausedTargetPackage,
        appUnavailable = availability.appUnavailable,
        appPaused = availability.appPaused,
        label = assignedTarget?.label ?: slot.displayLabel(),
    )
}

internal sealed interface AppGridSlotActivation {
    data object None : AppGridSlotActivation
    data object OpenDrawer : AppGridSlotActivation
    data object OpenFolder : AppGridSlotActivation
    data object EditSelection : AppGridSlotActivation
    data object LaunchDefault : AppGridSlotActivation
    data class LaunchTarget(val target: LauncherTarget) : AppGridSlotActivation
    data class ShowUnavailable(val target: LauncherTarget) : AppGridSlotActivation
    data class ShowPaused(val packageName: String) : AppGridSlotActivation
}

internal fun ResolvedAppGridSlot.activation(
    demoModeEnabled: Boolean,
): AppGridSlotActivation = when {
    demoModeEnabled && slot == AppGridSlot.DRAWER -> AppGridSlotActivation.OpenDrawer
    demoModeEnabled -> AppGridSlotActivation.None
    contents.folderToOpen != null -> AppGridSlotActivation.OpenFolder
    appUnavailable && assignedTarget != null -> {
        AppGridSlotActivation.ShowUnavailable(assignedTarget)
    }
    appPaused && pausedTargetPackage != null -> {
        AppGridSlotActivation.ShowPaused(pausedTargetPackage)
    }
    assignedTarget != null && slot != AppGridSlot.DRAWER -> {
        AppGridSlotActivation.LaunchTarget(assignedTarget)
    }
    slot == AppGridSlot.EXTRA && contents.targetKey == null -> {
        AppGridSlotActivation.EditSelection
    }
    else -> AppGridSlotActivation.LaunchDefault
}

internal fun ResolvedAppGridSlot.longPressActivation(
    demoModeEnabled: Boolean,
): AppGridSlotActivation = if (!demoModeEnabled && slot != AppGridSlot.DRAWER) {
    AppGridSlotActivation.EditSelection
} else {
    AppGridSlotActivation.None
}

@Stable
internal class AppGridSlotInteractionState {
    var openFolderSlot by mutableStateOf<AppGridSlot?>(null)
    var editingSelectionSlot by mutableStateOf<AppGridSlot?>(null)
    var pendingUnavailableTarget by mutableStateOf<LauncherTarget?>(null)
    var managingTarget by mutableStateOf<LauncherTarget?>(null)
    var managingSlot by mutableStateOf<AppGridSlot?>(null)
    var iconPickerTarget by mutableStateOf<LauncherTarget?>(null)
    var windowPlacementTarget by mutableStateOf<LauncherAppTarget?>(null)
}

@Composable
internal fun rememberAppGridSlotInteractionState(): AppGridSlotInteractionState =
    remember { AppGridSlotInteractionState() }

internal enum class AppGridFolderPresentation {
    STANDARD_DIALOG,
    DESKTOP_COMPACT,
}

internal fun performAppGridSlotActivation(
    activation: AppGridSlotActivation,
    resolvedSlot: ResolvedAppGridSlot,
    interactionState: AppGridSlotInteractionState,
    actions: DeviceActions,
    openDrawer: () -> Unit,
    onPausedApp: (String) -> Unit,
    launchTarget: ((LauncherTarget) -> Boolean)? = null,
    launchDefaultSlot: ((AppGridSlot) -> Boolean)? = null,
) {
    when (activation) {
        AppGridSlotActivation.None -> Unit
        AppGridSlotActivation.OpenDrawer -> openDrawer()
        AppGridSlotActivation.OpenFolder -> {
            interactionState.openFolderSlot = resolvedSlot.slot
        }
        AppGridSlotActivation.EditSelection -> {
            interactionState.editingSelectionSlot = resolvedSlot.slot
        }
        is AppGridSlotActivation.LaunchTarget -> {
            launchTarget?.invoke(activation.target) ?: actions.launchLauncherTarget(activation.target)
        }
        AppGridSlotActivation.LaunchDefault -> {
            if (launchDefaultSlot == null) {
                actions.launchAppGridSlot(
                    slot = resolvedSlot.slot,
                    assignedTarget = resolvedSlot.contents.targetKey,
                    openDrawer = openDrawer,
                )
            } else {
                launchDefaultSlot(resolvedSlot.slot)
            }
        }
        is AppGridSlotActivation.ShowPaused -> onPausedApp(activation.packageName)
        is AppGridSlotActivation.ShowUnavailable -> {
            interactionState.pendingUnavailableTarget = activation.target
        }
    }
}

@Composable
internal fun AppGridSlotDialogHost(
    store: LauncherStore,
    actions: DeviceActions,
    appAccessState: MinkAppAccessState,
    interactionState: AppGridSlotInteractionState,
    launcherAppsRevision: Long,
    launcherShortcutsRevision: Long,
    onPausedApp: (String) -> Unit,
    folderPresentation: AppGridFolderPresentation = AppGridFolderPresentation.STANDARD_DIALOG,
    appManagementPresentation: DesktopAppManagementPresentation =
        DesktopAppManagementPresentation.DIALOG,
    onInteractionCompleted: () -> Unit = {},
    launchTarget: ((LauncherTarget) -> Boolean)? = null,
    launchWindowTarget: ((LauncherAppTarget, DesktopWindowPlacement) -> Boolean)? = null,
) {
    interactionState.openFolderSlot?.let { slot ->
        val assignment = store.appGridAssignment(slot) as? AppGridAssignment.Folder
        val folder = assignment?.let { store.appFolder(it.folderId) }
        if (folder == null) {
            LaunchedEffect(slot) {
                if (interactionState.openFolderSlot == slot) {
                    interactionState.openFolderSlot = null
                }
            }
        } else {
            val onTarget: (LauncherTarget) -> Unit = { target ->
                when {
                    !target.isAvailable -> {
                        interactionState.pendingUnavailableTarget = target
                    }
                    appAccessState.isPaused(target) -> onPausedApp(target.packageName)
                    else -> launchTarget?.invoke(target) ?: actions.launchLauncherTarget(target)
                }
                interactionState.openFolderSlot = null
            }
            val onAppearanceChange: (String?, AppFolderColorMode, Int?) -> Unit =
                { customName, colorMode, colorArgb ->
                    store.updateAppFolderAppearance(
                        folder.id,
                        customName,
                        colorMode,
                        colorArgb,
                    )
                }
            val onEdit = {
                interactionState.openFolderSlot = null
                interactionState.editingSelectionSlot = slot
            }
            val onDismiss = { interactionState.openFolderSlot = null }
            when (folderPresentation) {
                AppGridFolderPresentation.DESKTOP_COMPACT -> DesktopAppFolderContentsDialog(
                    folder = folder,
                    animationStyle = store.folderAnimationStyle,
                    actions = actions,
                    isPaused = appAccessState::isPaused,
                    onTarget = onTarget,
                    onTargetLongClick = { target ->
                        interactionState.openFolderSlot = null
                        interactionState.managingTarget = target
                        interactionState.managingSlot = null
                    },
                    onAppearanceChange = onAppearanceChange,
                    onEdit = onEdit,
                    onDismiss = onDismiss,
                )
                AppGridFolderPresentation.STANDARD_DIALOG -> AppFolderContentsDialog(
                    folder = folder,
                    animationStyle = store.folderAnimationStyle,
                    actions = actions,
                    isPaused = appAccessState::isPaused,
                    onTarget = onTarget,
                    onAppearanceChange = onAppearanceChange,
                    onEdit = onEdit,
                    onDismiss = onDismiss,
                )
            }
        }
    }

    interactionState.editingSelectionSlot?.let { slot ->
        val apps = remember(slot, launcherAppsRevision) { actions.selectableApps() }
        val shortcuts = remember(slot, launcherShortcutsRevision) {
            actions.installedShortcuts()
        }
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
            onDismiss = {
                interactionState.editingSelectionSlot = null
                onInteractionCompleted()
            },
        )
    }

    interactionState.pendingUnavailableTarget?.let { target ->
        UnavailableLauncherTargetDialog(
            target = target,
            actions = actions,
            preferredWebPackage = store.preferredWebPackage,
            onRemove = {
                if (store.pruneLauncherTargets { it == target.selectionKey }) {
                    actions.syncPinnedLauncherShortcuts(store.pinnedLauncherSelectionKeys)
                }
                interactionState.pendingUnavailableTarget = null
                onInteractionCompleted()
            },
            onDismiss = {
                interactionState.pendingUnavailableTarget = null
                onInteractionCompleted()
            },
        )
    }

    DesktopAppManagementHost(
        store = store,
        actions = actions,
        interactionState = interactionState,
        launchWindowTarget = launchWindowTarget,
        presentation = appManagementPresentation,
        onInteractionCompleted = onInteractionCompleted,
    )
}
