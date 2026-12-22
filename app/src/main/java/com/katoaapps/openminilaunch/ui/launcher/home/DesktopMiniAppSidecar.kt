package com.katoaapps.openminilaunch.ui.launcher.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.data.LauncherStore
import com.katoaapps.openminilaunch.features.minkspace.MinkSpaceMiniApp
import com.katoaapps.openminilaunch.features.wellbeing.MinkAppAccessState
import com.katoaapps.openminilaunch.model.DesktopEdgeBarPlacement
import com.katoaapps.openminilaunch.model.DesktopEdgeBarSide
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.ui.minkspace.core.MinkSpaceMiniAppCatalog
import com.katoaapps.openminilaunch.ui.minkspace.core.MinkSpacePresentationState
import com.katoaapps.openminilaunch.ui.minkspace.core.activeMinkSpaceMiniApps
import com.katoaapps.openminilaunch.ui.theme.Dimens
import kotlin.math.roundToInt

internal data class DesktopMiniAppSidecarState(
    val selectedMiniApp: MinkSpaceMiniApp?,
    val requestToken: Int = 0,
) {
    fun toggle(miniApp: MinkSpaceMiniApp): DesktopMiniAppSidecarState =
        if (selectedMiniApp == miniApp) {
            copy(selectedMiniApp = null)
        } else {
            select(miniApp)
        }

    fun select(miniApp: MinkSpaceMiniApp): DesktopMiniAppSidecarState =
        if (selectedMiniApp == miniApp) this
        else copy(selectedMiniApp = miniApp, requestToken = requestToken + 1)

    fun revealTodo(availableMiniApps: List<MinkSpaceMiniApp>): DesktopMiniAppSidecarState =
        if (MinkSpaceMiniApp.TODO in availableMiniApps) select(MinkSpaceMiniApp.TODO) else this

    fun retainAvailable(availableMiniApps: List<MinkSpaceMiniApp>): DesktopMiniAppSidecarState = when {
        selectedMiniApp == null -> this
        selectedMiniApp in availableMiniApps -> this
        else -> copy(
            selectedMiniApp = availableMiniApps.firstOrNull(),
            requestToken = requestToken + 1,
        )
    }

    fun syncVisible(miniApp: MinkSpaceMiniApp?): DesktopMiniAppSidecarState =
        if (selectedMiniApp != null && miniApp != null && selectedMiniApp != miniApp) {
            copy(selectedMiniApp = miniApp)
        } else {
            this
        }
}

private val DesktopMiniAppSidecarStateSaver = listSaver<DesktopMiniAppSidecarState, Any>(
    save = { state ->
        listOf(
            state.selectedMiniApp?.stableId.orEmpty(),
            state.requestToken,
        )
    },
    restore = { values ->
        DesktopMiniAppSidecarState(
            selectedMiniApp = MinkSpaceMiniApp.fromStableId(values[0] as String),
            requestToken = values[1] as Int,
        )
    },
)

@Composable
internal fun BoxScope.DesktopMiniAppSidecar(
    store: LauncherStore,
    actions: DeviceActions,
    appAccessState: MinkAppAccessState,
    maximumHeight: Dp,
    todoJumpToken: Int,
    openRequestToken: Int,
    minkSpacePresentation: MinkSpacePresentationState,
    openTodos: () -> Unit,
    openVCardSettings: () -> Unit,
    openMinkSpaceSettings: () -> Unit,
    onTodoCenterChanged: (Offset) -> Unit,
    onPausedApp: (String) -> Unit,
    onOpenDrawer: () -> Unit,
    placement: DesktopEdgeBarPlacement,
    occupiedPlacement: DesktopEdgeBarPlacement?,
    occupiedBarHeight: Dp,
    onPlacementRequest: (DesktopEdgeBarPlacement) -> Unit,
    active: Boolean,
) {
    val availableMiniApps = activeMinkSpaceMiniApps(store)
    var state by rememberSaveable(stateSaver = DesktopMiniAppSidecarStateSaver) {
        mutableStateOf(DesktopMiniAppSidecarState(availableMiniApps.firstOrNull()))
    }

    LaunchedEffect(availableMiniApps) {
        state = state.retainAvailable(availableMiniApps)
    }
    LaunchedEffect(state.selectedMiniApp) {
        if (state.selectedMiniApp == null) minkSpacePresentation.collapse()
    }
    LaunchedEffect(openRequestToken) {
        if (openRequestToken > 0 && state.selectedMiniApp == null) {
            availableMiniApps.firstOrNull()?.let { miniApp ->
                state = state.toggle(miniApp)
            }
        }
    }
    LaunchedEffect(todoJumpToken) {
        if (todoJumpToken > 0) state = state.revealTodo(availableMiniApps)
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val boundedHeight = minOf(maxHeight, maximumHeight)
        val sidecarSize = desktopCompactPopoverSide(
            availableWidth = maxWidth,
            availableHeight = boundedHeight,
            reservedWidth = DesktopMiniAppRailWidth,
        )
        val density = LocalDensity.current
        val railEstimatedHeight = desktopMiniAppRailHeight(
            miniAppCount = availableMiniApps.size,
            maximumHeight = sidecarSize,
        )
        val rowHeight = if (state.selectedMiniApp == null) railEstimatedHeight else sidecarSize
        val availableEdgeHeight = (boundedHeight - DesktopPopoverMargin * 2).coerceAtLeast(0.dp)
        val verticalTravelPixels = with(density) {
            (availableEdgeHeight - rowHeight)
                .coerceAtLeast(0.dp)
                .toPx()
        }
        val horizontalThresholdPixels = with(density) { Dimens.dp72.toPx() }
        val collisionGapPixels = with(density) { Dimens.dp8.toPx() }
        val railHeightPixels = with(density) { railEstimatedHeight.toPx() }
        val occupiedBarHeightPixels = with(density) { occupiedBarHeight.toPx() }
        val availableHeightPixels = with(density) { availableEdgeHeight.toPx() }
        var dragOffset by remember { mutableStateOf(Offset.Zero) }
        val sidecarContent: @Composable BoxScope.() -> Unit = {
            HomeFocusPanel(
                store = store,
                actions = actions,
                appAccessState = appAccessState,
                qwertyHome = false,
                expandToAvailableHeight = true,
                availableHeight = sidecarSize,
                focusPanelHeight = sidecarSize,
                todoJumpToken = todoJumpToken,
                minkSpacePresentation = minkSpacePresentation,
                openTodos = openTodos,
                openVCardSettings = openVCardSettings,
                openMinkSpaceSettings = openMinkSpaceSettings,
                onTodoCenterChanged = onTodoCenterChanged,
                onPausedApp = onPausedApp,
                onOpenDrawer = onOpenDrawer,
                active = active,
                showAppGrid = false,
                forceCompactMiniApps = true,
                requestedMiniApp = state.selectedMiniApp,
                miniAppRequestToken = state.requestToken,
                includeMinkSpaceSettingsPage = false,
                showMiniAppPageIndicator = false,
                onVisibleMiniAppChanged = { visibleMiniApp ->
                    state = state.syncVisible(visibleMiniApp)
                },
            )
        }
        val railContent: @Composable () -> Unit = {
            DesktopMiniAppRail(
                store = store,
                miniApps = availableMiniApps,
                selectedMiniApp = state.selectedMiniApp,
                maximumHeight = sidecarSize,
                onMiniAppClick = { miniApp -> state = state.toggle(miniApp) },
                onOpenSettings = openMinkSpaceSettings,
                modifier = Modifier.desktopEdgeBarDrag(
                    placement = placement,
                    movingHeightPixels = railHeightPixels,
                    occupiedPlacement = occupiedPlacement,
                    occupiedHeightPixels = occupiedBarHeightPixels,
                    availableHeightPixels = availableHeightPixels,
                    verticalTravelPixels = verticalTravelPixels,
                    horizontalThresholdPixels = horizontalThresholdPixels,
                    gapPixels = collisionGapPixels,
                    onDragOffsetChanged = { dragOffset = it },
                    onPlacementRequest = onPlacementRequest,
                ),
            )
        }

        Box(
            Modifier.fillMaxSize().padding(DesktopPopoverMargin),
        ) {
            val rowAlignment = placement.alignment()
            Row(
                modifier = Modifier
                    .align(rowAlignment)
                    .offset {
                        IntOffset(
                            x = dragOffset.x.roundToInt(),
                            y = dragOffset.y.roundToInt(),
                        )
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (placement.side == DesktopEdgeBarSide.LEFT) {
                    railContent()
                }

                DesktopMiniAppContent(
                    visible = state.selectedMiniApp != null,
                    side = placement.side,
                    sidecarSize = sidecarSize,
                    content = sidecarContent,
                )

                if (placement.side == DesktopEdgeBarSide.RIGHT) {
                    railContent()
                }
            }
        }
    }
}

@Composable
private fun DesktopMiniAppContent(
    visible: Boolean,
    side: DesktopEdgeBarSide,
    sidecarSize: Dp,
    content: @Composable BoxScope.() -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(DesktopPopoverEnterDurationMillis)) +
            expandHorizontally(
                animationSpec = tween(DesktopPopoverEnterDurationMillis),
                expandFrom = if (side == DesktopEdgeBarSide.LEFT) Alignment.Start else Alignment.End,
            ),
        exit = fadeOut(tween(160)) +
            shrinkHorizontally(
                animationSpec = tween(180),
                shrinkTowards = if (side == DesktopEdgeBarSide.LEFT) Alignment.Start else Alignment.End,
            ),
    ) {
        Box(Modifier.size(sidecarSize), content = content)
    }
}

@Composable
private fun DesktopMiniAppRail(
    store: LauncherStore,
    miniApps: List<MinkSpaceMiniApp>,
    selectedMiniApp: MinkSpaceMiniApp?,
    maximumHeight: Dp,
    onMiniAppClick: (MinkSpaceMiniApp) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val contentColor = launcherBackgroundContentColor(store)
    Surface(
        modifier = modifier.width(DesktopMiniAppRailWidth).heightIn(max = maximumHeight),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(Dimens.dp20),
        color = launcherBackgroundColor(store),
        contentColor = contentColor,
        tonalElevation = Dimens.dp8,
        shadowElevation = Dimens.dp12,
    ) {
        Column(
            Modifier.padding(vertical = Dimens.dp6)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Dimens.dp2),
        ) {
            Icon(
                imageVector = Icons.Default.DragHandle,
                contentDescription = stringResource(R.string.settings_tab_mini_apps),
                modifier = Modifier.size(Dimens.dp32).padding(Dimens.dp4),
                tint = contentColor.copy(alpha = .66f),
            )
            miniApps.forEach { miniApp ->
                val manifest = MinkSpaceMiniAppCatalog.get(miniApp)
                val selected = miniApp == selectedMiniApp
                Surface(
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(Dimens.dp14),
                    color = if (selected) {
                        contentColor.copy(alpha = .18f)
                    } else {
                        Color.Transparent
                    },
                    contentColor = contentColor,
                ) {
                    IconButton(
                        onClick = { onMiniAppClick(miniApp) },
                        modifier = Modifier.size(Dimens.dp48).semantics {
                            this.selected = selected
                            role = Role.Tab
                        },
                    ) {
                        Icon(
                            imageVector = manifest.icon,
                            contentDescription = stringResource(manifest.labelRes),
                            modifier = Modifier.size(Dimens.dp24),
                        )
                    }
                }
            }
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.size(Dimens.dp48),
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = stringResource(R.string.open_settings),
                    modifier = Modifier.size(Dimens.dp24),
                )
            }
        }
    }
}

internal fun desktopMiniAppRailHeight(
    miniAppCount: Int,
    maximumHeight: Dp,
): Dp = minOf(
    maximumHeight,
    // 32 dp handle + 48 dp Settings + 12 dp padding + 2 dp between every child.
    (94 + miniAppCount * 50).dp,
)
