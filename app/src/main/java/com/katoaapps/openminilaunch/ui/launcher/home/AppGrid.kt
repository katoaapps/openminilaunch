@file:OptIn(
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class,
)

package com.katoaapps.openminilaunch.ui.launcher.home

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.katoaapps.openminilaunch.data.LauncherStore
import com.katoaapps.openminilaunch.features.wellbeing.MinkAppAccessState
import com.katoaapps.openminilaunch.model.AppGridSlot
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.ui.appgrid.backgroundColor
import com.katoaapps.openminilaunch.ui.components.minkBuiltInIconTint
import com.katoaapps.openminilaunch.ui.onboarding.HomeTourTarget
import com.katoaapps.openminilaunch.ui.onboarding.homeTourTarget
import com.katoaapps.openminilaunch.ui.theme.Dimens
import com.katoaapps.openminilaunch.ui.theme.MinkTransparent

@Composable
internal fun AppGrid(
    store: LauncherStore,
    actions: DeviceActions,
    appAccessState: MinkAppAccessState,
    onPausedApp: (String) -> Unit,
    compact: Boolean = false,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    itemContainerColor: Color = MinkTransparent,
    modifier: Modifier = Modifier,
    openDrawer: () -> Unit,
    onSwipeUp: () -> Unit,
) {
    val launcherAppsRevision by actions.launcherAppsRevision.collectAsState()
    val launcherShortcutsRevision by actions.launcherShortcutsRevision.collectAsState()
    val builtInIconColor = store.iconAppearance.minkBuiltInIconTint(contentColor)
    val interactionState = rememberAppGridSlotInteractionState()
    val gridState = rememberLazyGridState()
    val demoModeEnabled = store.demoModeEnabled

    Column(modifier, verticalArrangement = Arrangement.spacedBy(Dimens.dp4)) {
        val visibleOrder = store.effectiveAppGridOrder
        val tourTargetSlot = visibleOrder.firstOrNull { it != AppGridSlot.DRAWER }
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val slotSize = appGridSlotCellSizeDp(maxWidth.value, maxHeight.value).dp
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                state = gridState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = Dimens.dp2),
                horizontalArrangement = Arrangement.spacedBy(Dimens.dp4),
                verticalArrangement = Arrangement.SpaceEvenly,
                userScrollEnabled = false,
            ) {
                items(visibleOrder, key = AppGridSlot::name) { slot ->
                    // Demo Mode is a visual overlay. Never read the user's real slot assignments
                    // into a capture scene or let the scene mutate them.
                    val resolved = rememberResolvedAppGridSlot(
                        slot = slot,
                        store = store,
                        actions = actions,
                        appAccessState = appAccessState,
                        launcherAppsRevision = launcherAppsRevision,
                        launcherShortcutsRevision = launcherShortcutsRevision,
                        demoModeEnabled = demoModeEnabled,
                    )
                    val isDemoFolder = demoModeEnabled && slot == AppGridSlot.EXTRA
                    val folderToOpen = resolved.contents.folderToOpen
                    val hasFolder = folderToOpen != null || isDemoFolder
                    val interactionModifier = Modifier.combinedClickable(
                        onClick = {
                            performAppGridSlotActivation(
                                activation = resolved.activation(demoModeEnabled),
                                resolvedSlot = resolved,
                                interactionState = interactionState,
                                actions = actions,
                                openDrawer = openDrawer,
                                onPausedApp = onPausedApp,
                            )
                        },
                        onLongClick = {
                            performAppGridSlotActivation(
                                activation = resolved.longPressActivation(demoModeEnabled),
                                resolvedSlot = resolved,
                                interactionState = interactionState,
                                actions = actions,
                                openDrawer = openDrawer,
                                onPausedApp = onPausedApp,
                            )
                        },
                    )
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Box(
                            Modifier
                                .size(slotSize)
                                .animateItem()
                                .then(
                                    when {
                                        slot == AppGridSlot.DRAWER -> Modifier.homeTourTarget(
                                            HomeTourTarget.QUICK_DRAWER,
                                        )
                                        slot == tourTargetSlot -> Modifier.homeTourTarget(
                                            HomeTourTarget.APP_GRID,
                                        )
                                        else -> Modifier
                                    },
                                )
                                .clip(RoundedCornerShape(if (compact) Dimens.dp14 else Dimens.dp18))
                                .background(
                                    if (folderToOpen != null) Color.Transparent
                                    else itemContainerColor,
                                )
                                .minkAppGridSwipeUp(onSwipeUp)
                                .then(interactionModifier)
                                .padding(
                                    if (resolved.hasAssignedTarget || hasFolder) Dimens.dp0
                                    else Dimens.dp6,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isDemoFolder) {
                                DemoAppFolderIcon(
                                    size = slotSize,
                                    contentColor = contentColor,
                                )
                            } else {
                                AppGridSlotContent(
                                    resolved = resolved,
                                    store = store,
                                    actions = actions,
                                    folderSize = slotSize,
                                    targetIconSize = (slotSize * .56f).coerceIn(
                                        if (compact) Dimens.dp28 else Dimens.dp32,
                                        if (compact) Dimens.dp42 else Dimens.dp48,
                                    ),
                                    defaultIconSize = if (compact) Dimens.dp24 else Dimens.dp28,
                                    folderBackgroundColor = folderToOpen?.backgroundColor(
                                        defaultColor = itemContainerColor,
                                        themeColor = MaterialTheme.colorScheme.primaryContainer,
                                    ) ?: itemContainerColor,
                                    contentColor = contentColor,
                                    builtInIconColor = builtInIconColor,
                                    describeContent = true,
                                )
                            }
                        }
                    }
                }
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
    )
}

@Composable
private fun DemoAppFolderIcon(
    size: Dp,
    contentColor: Color,
) {
    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        val layerSize = size * .58f
        Box(
            Modifier
                .size(layerSize)
                .padding(start = Dimens.dp7, top = Dimens.dp7)
                .clip(RoundedCornerShape(Dimens.dp12))
                .background(MaterialTheme.colorScheme.tertiaryContainer),
        )
        Box(
            Modifier
                .size(layerSize)
                .padding(end = Dimens.dp7, bottom = Dimens.dp7)
                .clip(RoundedCornerShape(Dimens.dp12))
                .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.GridView,
                contentDescription = null,
                modifier = Modifier.size(size * .27f),
                tint = contentColor,
            )
        }
    }
}
