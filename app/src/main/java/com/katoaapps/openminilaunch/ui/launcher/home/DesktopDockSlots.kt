@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.katoaapps.openminilaunch.ui.launcher.home

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.katoaapps.openminilaunch.data.LauncherStore
import com.katoaapps.openminilaunch.features.wellbeing.MinkAppAccessState
import com.katoaapps.openminilaunch.model.AppGridSlot
import com.katoaapps.openminilaunch.model.DesktopAppLaunchMode
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.ui.appgrid.backgroundColor
import com.katoaapps.openminilaunch.ui.components.minkBuiltInIconTint
import com.katoaapps.openminilaunch.ui.theme.Dimens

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
    val activePanelSelections by DesktopPanelSession.activeSelections.collectAsState()
    val launcherAppsRevision by actions.launcherAppsRevision.collectAsState()
    val launcherShortcutsRevision by actions.launcherShortcutsRevision.collectAsState()
    val builtInIconColor = store.iconAppearance.minkBuiltInIconTint(contentColor)
    val interactionState = rememberAppGridSlotInteractionState()
    val dockListState = rememberLazyListState()
    val demoModeEnabled = store.demoModeEnabled

    LazyRow(
        modifier = modifier,
        state = dockListState,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.dp4),
    ) {
        items(store.effectiveAppGridOrder, key = AppGridSlot::name) { slot ->
            val resolved = rememberResolvedAppGridSlot(
                slot = slot,
                store = store,
                actions = actions,
                appAccessState = appAccessState,
                launcherAppsRevision = launcherAppsRevision,
                launcherShortcutsRevision = launcherShortcutsRevision,
                demoModeEnabled = demoModeEnabled,
            )
            val dockSlotPanelActive = interactionState.openFolderSlot == slot ||
                DesktopPanelSelection(
                    destination = DesktopPanelDestination.FOLDER,
                    slot = slot,
                ) in activePanelSelections
            val itemRotation by animateFloatAsState(
                targetValue = if (dockSlotPanelActive) DesktopActiveRotationDegrees else 0f,
                animationSpec = tween(durationMillis = DesktopActionRotationDurationMillis),
                label = "${resolved.label} dock rotation",
            )
            val itemScale by animateFloatAsState(
                targetValue = if (dockSlotPanelActive) 1.08f else 1f,
                animationSpec = tween(durationMillis = DesktopActionScaleDurationMillis),
                label = "${resolved.label} dock scale",
            )
            val itemBackground = resolved.contents.folderToOpen?.backgroundColor(
                defaultColor = MaterialTheme.colorScheme.surfaceContainerLow,
                themeColor = MaterialTheme.colorScheme.primaryContainer,
            ) ?: MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = .72f)

            Box(
                Modifier.size(DesktopTaskbarButtonSize)
                    .graphicsLayer {
                        rotationZ = itemRotation
                        scaleX = itemScale
                        scaleY = itemScale
                    }
                    .clip(RoundedCornerShape(Dimens.dp14))
                    .background(itemBackground)
                    .semantics {
                        contentDescription = resolved.label
                        if (resolved.contents.savedFolder != null || resolved.assignedTarget != null) {
                            selected = dockSlotPanelActive
                        }
                    }
                    .combinedClickable(
                        onClick = {
                            val activation = resolved.activation(demoModeEnabled)
                            val openHomeSurface = {
                                performAppGridSlotActivation(
                                    activation = activation,
                                    resolvedSlot = resolved,
                                    interactionState = interactionState,
                                    actions = actions,
                                    openDrawer = onOpenDrawer,
                                    onPausedApp = onPausedApp,
                                    launchTarget = { target ->
                                        actions.launchDesktopTarget(
                                            target,
                                            store.desktopAppLaunchMode,
                                            store.desktopWindowPlacement(target.selectionKey),
                                        )
                                    },
                                    launchDefaultSlot = { defaultSlot ->
                                        actions.launchDesktopAppGridSlot(
                                            slot = defaultSlot,
                                            mode = store.desktopAppLaunchMode,
                                            openDrawer = onOpenDrawer,
                                        )
                                    },
                                )
                            }
                            if (activation == AppGridSlotActivation.OpenFolder) {
                                toggleDesktopDockSlotPanel(
                                    closeIfActive = {
                                        DesktopPanelSession.closeIfActive(
                                            DesktopPanelDestination.FOLDER,
                                            resolved.slot,
                                        )
                                    },
                                    openPanel = {
                                        actions.openDesktopFolderPanel(resolved.slot)
                                    },
                                    openHomeSurface = openHomeSurface,
                                )
                            } else {
                                closeDesktopDockSlotPanelThenActivate(
                                    closeIfActive = {
                                        DesktopPanelSession.closeIfActive(
                                            DesktopPanelDestination.FOLDER,
                                            resolved.slot,
                                        )
                                    },
                                    activate = openHomeSurface,
                                )
                            }
                        },
                        onLongClick = {
                            val assignedTarget = resolved.assignedTarget
                            val savedFolder = resolved.contents.savedFolder
                            if (!demoModeEnabled && savedFolder == null && assignedTarget != null) {
                                toggleDesktopDockSlotPanel(
                                    closeIfActive = {
                                        DesktopPanelSession.closeIfActive(
                                            DesktopPanelDestination.FOLDER,
                                            resolved.slot,
                                        )
                                    },
                                    openPanel = {
                                        actions.openDesktopFolderPanel(resolved.slot)
                                    },
                                    openHomeSurface = {
                                        interactionState.managingTarget = assignedTarget
                                        interactionState.managingSlot = slot
                                    },
                                )
                            } else if (!demoModeEnabled && savedFolder != null) {
                                openDesktopPanelOrFallback(
                                    openPanel = {
                                        actions.openDesktopFolderEditPanel(resolved.slot)
                                    },
                                    openHomeSurface = {
                                        interactionState.editingSelectionSlot = resolved.slot
                                    },
                                )
                            } else {
                                performAppGridSlotActivation(
                                    activation = resolved.longPressActivation(demoModeEnabled),
                                    resolvedSlot = resolved,
                                    interactionState = interactionState,
                                    actions = actions,
                                    openDrawer = onOpenDrawer,
                                    onPausedApp = onPausedApp,
                                )
                            }
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                AppGridSlotContent(
                    resolved = resolved,
                    store = store,
                    actions = actions,
                    folderSize = DesktopTaskbarButtonSize,
                    targetIconSize = Dimens.dp30,
                    defaultIconSize = Dimens.dp24,
                    folderBackgroundColor = itemBackground,
                    contentColor = contentColor,
                    builtInIconColor = builtInIconColor,
                    describeContent = false,
                )
            }
        }
    }

    AppGridSlotDialogHost(
        store = store,
        actions = actions,
        appAccessState = appAccessState,
        interactionState = interactionState,
        launcherAppsRevision = launcherAppsRevision,
        launcherShortcutsRevision = launcherShortcutsRevision,
        onPausedApp = onPausedApp,
        folderPresentation = AppGridFolderPresentation.DESKTOP_COMPACT,
        launchTarget = { target ->
            actions.launchDesktopTarget(
                target,
                store.desktopAppLaunchMode,
                store.desktopWindowPlacement(target.selectionKey),
            )
        },
        launchWindowTarget = { target, placement ->
            actions.launchDesktopTarget(target, DesktopAppLaunchMode.WINDOW, placement)
        },
    )
}

internal fun openDesktopPanelOrFallback(
    openPanel: () -> Boolean,
    openHomeSurface: () -> Unit,
) {
    if (!openPanel()) openHomeSurface()
}

internal fun toggleDesktopDockSlotPanel(
    closeIfActive: () -> Boolean,
    openPanel: () -> Boolean,
    openHomeSurface: () -> Unit,
) {
    if (!closeIfActive()) {
        openDesktopPanelOrFallback(
            openPanel = openPanel,
            openHomeSurface = openHomeSurface,
        )
    }
}

internal fun closeDesktopDockSlotPanelThenActivate(
    closeIfActive: () -> Boolean,
    activate: () -> Unit,
) {
    closeIfActive()
    activate()
}
