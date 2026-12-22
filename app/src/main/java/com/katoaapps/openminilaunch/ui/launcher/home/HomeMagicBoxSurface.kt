package com.katoaapps.openminilaunch.ui.launcher.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.katoaapps.minklauncher.todos.home.TodoAdded
import com.katoaapps.openminilaunch.data.LauncherStore
import com.katoaapps.openminilaunch.features.wellbeing.MinkAppAccessState
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.ui.magic.CollapsedMagicBar
import com.katoaapps.openminilaunch.ui.magic.HomeMagicBox
import com.katoaapps.openminilaunch.ui.magic.MagicBoxSessionState
import com.katoaapps.openminilaunch.ui.minkspace.core.MinkSpaceMiniAppCatalog
import com.katoaapps.openminilaunch.ui.minkspace.core.MinkSpacePresentationState
import com.katoaapps.openminilaunch.ui.settings.SettingsDestination
import com.katoaapps.openminilaunch.ui.theme.Dimens

internal enum class HomeMagicBoxMount {
    HIDDEN,
    TASKBAR_PASSIVE,
    TASKBAR_EDITOR,
    FULL_HOME_EDITOR,
}

internal fun homeMagicBoxMount(
    desktopLayout: Boolean,
    desktopPanelActive: Boolean,
    showOnHome: Boolean,
    expandedOnHome: Boolean,
    launcherKeyboardVisible: Boolean,
): HomeMagicBoxMount = when {
    desktopPanelActive -> HomeMagicBoxMount.TASKBAR_PASSIVE
    !showOnHome -> HomeMagicBoxMount.HIDDEN
    desktopLayout && !expandedOnHome && !launcherKeyboardVisible ->
        HomeMagicBoxMount.TASKBAR_EDITOR
    else -> HomeMagicBoxMount.FULL_HOME_EDITOR
}

/** Mounts the Home editor or its passive taskbar representation, never both. */
@Composable
internal fun BoxScope.HomeMagicBoxSurface(
    store: LauncherStore,
    actions: DeviceActions,
    sessionState: MagicBoxSessionState,
    appAccessState: MinkAppAccessState,
    desktopLayout: Boolean,
    desktopMagicBoxPanelActive: Boolean,
    showHomeMagicBox: Boolean,
    homeMagicExpanded: Boolean,
    desktopMagicWidth: Dp,
    collapsedBarMaxWidth: Dp,
    collapsedBarOffsetX: Dp,
    launcherKeyboardVisible: Boolean,
    homeKeyboardInputEnabled: Boolean,
    autoOpenSoftwareKeyboardOnHome: Boolean,
    homeRequestToken: Int,
    magicBoxFocusRearmToken: Int,
    keyboardDismissRequestToken: Int,
    companionHotkeyRequestConsumerEnabled: Boolean,
    minkSpacePresentation: MinkSpacePresentationState,
    openSettings: (SettingsDestination) -> Unit,
    openTodos: () -> Unit,
    onTodoAdded: (TodoAdded) -> Unit,
    onMagicCenterChanged: (Offset) -> Unit,
    onLauncherKeyboardVisibilityChanged: (Boolean) -> Unit,
) {
    val mount = homeMagicBoxMount(
        desktopLayout = desktopLayout,
        desktopPanelActive = desktopMagicBoxPanelActive,
        showOnHome = showHomeMagicBox,
        expandedOnHome = homeMagicExpanded,
        launcherKeyboardVisible = launcherKeyboardVisible,
    )
    if (mount == HomeMagicBoxMount.HIDDEN) return
    val desktopCollapsedMagicBox = desktopLayout && !homeMagicExpanded
    val desktopConstrainedMagicHost = mount == HomeMagicBoxMount.TASKBAR_EDITOR
    val desktopSystemKeyboardLift = desktopTaskbarKeyboardLift(
        desktopLayout = desktopLayout,
        imeBottom = WindowInsets.ime.asPaddingValues().calculateBottomPadding(),
        navigationBottom = WindowInsets.navigationBars.asPaddingValues()
            .calculateBottomPadding(),
        dockedMinkKeyboardHeight = 0.dp,
    )
    val onOpenTotalScreen = store.minkSpaceTotalScreenShortcut
        ?.takeIf { MinkSpaceMiniAppCatalog.get(it).supportsTotalScreen }
        ?.let { miniApp ->
            { minkSpacePresentation.showTotalScreen(MinkSpaceMiniAppCatalog.get(miniApp)) }
        }

    if (mount != HomeMagicBoxMount.TASKBAR_PASSIVE) {
        HomeMagicBox(
            store = store,
            actions = actions,
            sessionState = sessionState,
            modifier = if (desktopConstrainedMagicHost) {
                desktopTaskbarMagicBoxSlot(desktopMagicWidth, desktopSystemKeyboardLift)
            } else {
                Modifier.fillMaxSize()
                    .zIndex(if (homeMagicExpanded) 20f else 0f)
                    .then(
                        if (desktopLayout) {
                            Modifier.desktopTalkBackTraversalGroup(
                                DesktopTalkBackRegion.MAGIC_BOX,
                            )
                        } else {
                            Modifier
                        },
                    )
            },
            collapsedModifier = if (desktopCollapsedMagicBox) {
                if (desktopConstrainedMagicHost) {
                    Modifier.fillMaxWidth()
                        .padding(bottom = DesktopTaskbarContentPadding)
                } else {
                    Modifier.width(desktopMagicWidth)
                        .offset(
                            x = DesktopTaskbarHorizontalPadding + DesktopTaskbarContentPadding +
                                DesktopTaskbarButtonSize + DesktopTaskbarGap,
                        )
                        .navigationBarsPadding()
                        .padding(
                            bottom = DesktopTaskbarBottomPadding +
                                DesktopTaskbarContentPadding,
                        )
                }
            } else {
                Modifier.widthIn(max = collapsedBarMaxWidth).fillMaxWidth()
                    .offset(x = collapsedBarOffsetX).navigationBarsPadding().imePadding()
                    .padding(horizontal = Dimens.dp22, vertical = Dimens.dp12)
            },
            collapsedAlignment = if (desktopLayout) {
                Alignment.BottomStart
            } else {
                Alignment.BottomCenter
            },
            collapsedMinimumHeight = if (desktopLayout) {
                DesktopTaskbarContentHeight
            } else {
                Dimens.dp64
            },
            collapsedSystemInsetsHandledByHost = desktopConstrainedMagicHost,
            collapsedCompanionHotkeyBarEnabled = !desktopLayout,
            companionHotkeyRequestConsumerEnabled = companionHotkeyRequestConsumerEnabled,
            keyboardInputEnabled = homeKeyboardInputEnabled,
            autoOpenSoftwareKeyboardOnHome = autoOpenSoftwareKeyboardOnHome,
            homeRequestToken = homeRequestToken,
            focusRearmToken = magicBoxFocusRearmToken,
            keyboardDismissRequestToken = keyboardDismissRequestToken,
            onTodoAdded = onTodoAdded,
            onOpenMagicBoxSettings = { openSettings(SettingsDestination.MAGIC_BOX) },
            onOpenKeyboardSettings = { openSettings(SettingsDestination.KEYBOARD) },
            onOpenTotalScreen = onOpenTotalScreen,
            onOpenTodos = openTodos,
            appAccessState = appAccessState,
            onCollapsedMagicCenterChanged = onMagicCenterChanged,
            onLauncherKeyboardVisibilityChanged = onLauncherKeyboardVisibilityChanged,
            launchAppTarget = if (desktopLayout) {
                { target ->
                    actions.launchDesktopTarget(
                        target,
                        store.desktopAppLaunchMode,
                        store.desktopWindowPlacement(target.selectionKey),
                    )
                }
            } else {
                null
            },
            onCollapsedOpenRequest = if (desktopLayout) {
                actions::openDesktopMagicBoxPanel
            } else {
                null
            },
            onExpandedFromCollapsed = if (desktopLayout) {
                { actions.openDesktopMagicBoxPanel() }
            } else {
                null
            },
        )
    } else {
        DesktopActiveMagicBoxBar(
            onOpen = { actions.openDesktopMagicBoxPanel() },
            onOpenSettings = { openSettings(SettingsDestination.MAGIC_BOX) },
            onOpenTotalScreen = onOpenTotalScreen,
            onCenterChanged = onMagicCenterChanged,
            modifier = desktopTaskbarMagicBoxSlot(desktopMagicWidth, desktopSystemKeyboardLift),
        )
    }
}

@Composable
private fun BoxScope.desktopTaskbarMagicBoxSlot(width: Dp, keyboardLift: Dp): Modifier =
    Modifier.align(Alignment.BottomStart)
        .offset(
            x = DesktopTaskbarHorizontalPadding + DesktopTaskbarContentPadding +
                DesktopTaskbarButtonSize + DesktopTaskbarGap,
        )
        .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
        .padding(bottom = DesktopTaskbarBottomPadding + keyboardLift)
        .width(width)
        .height(DesktopTaskbarHeight)
        .zIndex(1f)
        .desktopTalkBackTraversalGroup(DesktopTalkBackRegion.MAGIC_BOX)

/** Passive taskbar representation while the canonical Magic Box editor lives in its own window. */
@Composable
private fun DesktopActiveMagicBoxBar(
    onOpen: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTotalScreen: (() -> Unit)?,
    onCenterChanged: (Offset) -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusRequester = remember { FocusRequester() }
    Box(modifier, contentAlignment = Alignment.BottomStart) {
        CollapsedMagicBar(
            modifier = Modifier.fillMaxWidth()
                .focusProperties { canFocus = false }
                .padding(bottom = DesktopTaskbarContentPadding)
                .onGloballyPositioned { coordinates ->
                    onCenterChanged(
                        coordinates.positionInRoot() +
                            Offset(coordinates.size.width / 2f, coordinates.size.height / 2f),
                    )
                },
            minimumHeight = DesktopTaskbarContentHeight,
            armedFocusRequester = focusRequester,
            onArmedPlaced = {},
            onPrintableKeyDown = { _, _ -> onOpen() },
            onOpen = onOpen,
            onOpenSettings = onOpenSettings,
            settingsEnabled = true,
            onOpenTotalScreen = onOpenTotalScreen,
        )
    }
}
