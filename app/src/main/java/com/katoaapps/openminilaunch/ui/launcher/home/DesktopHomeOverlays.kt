package com.katoaapps.openminilaunch.ui.launcher.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.data.LauncherStore
import com.katoaapps.openminilaunch.model.DesktopAppLaunchMode
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.ui.apps.AllAppsScreen
import com.katoaapps.openminilaunch.ui.theme.Dimens
import com.katoaapps.openminilaunch.ui.widgets.WidgetPage

internal enum class DesktopHomeOverlay {
    ALL_APPS,
    WIDGETS,
}

@Composable
internal fun DesktopHomeOverlayLayer(
    overlay: DesktopHomeOverlay?,
    store: LauncherStore,
    actions: DeviceActions,
    onDismiss: () -> Unit,
    onTransitionActiveChange: (Boolean) -> Unit = {},
) {
    val currentTransitionActiveChange by rememberUpdatedState(onTransitionActiveChange)
    var transition by remember { mutableStateOf(DesktopOverlayTransitionState()) }
    val visibilityState = remember { MutableTransitionState(false) }

    LaunchedEffect(overlay) {
        transition = transition.requestOverlay(overlay)
    }
    LaunchedEffect(transition.phase) {
        visibilityState.targetState = transition.targetVisible
    }
    LaunchedEffect(
        visibilityState.currentState,
        visibilityState.isIdle,
        transition.phase,
    ) {
        if (visibilityState.isIdle) {
            transition = transition.animationSettled(visibilityState.currentState)
        }
    }
    LaunchedEffect(transition.displayedOverlay != null) {
        currentTransitionActiveChange(transition.displayedOverlay != null)
    }
    BackHandler(enabled = transition.displayedOverlay != null, onBack = onDismiss)

    val transformOrigin = when (transition.displayedOverlay) {
        DesktopHomeOverlay.ALL_APPS -> TransformOrigin(0f, 1f)
        DesktopHomeOverlay.WIDGETS -> TransformOrigin(1f, 1f)
        null -> TransformOrigin.Center
    }

    AnimatedVisibility(
        visibleState = visibilityState,
        enter = fadeIn(tween(150)) +
            scaleIn(
                tween(DesktopPopoverEnterDurationMillis),
                initialScale = .94f,
                transformOrigin = transformOrigin,
            ) +
            slideInVertically(tween(DesktopPopoverEnterDurationMillis)) { it / 24 },
        exit = fadeOut(tween(130)) +
            scaleOut(tween(170), targetScale = .96f, transformOrigin = transformOrigin) +
            slideOutVertically(tween(170)) { it / 28 },
    ) {
        BoxWithConstraints(
            Modifier.fillMaxSize().pointerInput(onDismiss) {
                detectTapGestures { onDismiss() }
            },
        ) {
            val overlayMaxWidth = maxWidth
            val overlayMaxHeight = maxHeight
            Box(Modifier.fillMaxSize()) {
                when (transition.displayedOverlay) {
                    DesktopHomeOverlay.ALL_APPS -> {
                        val side = desktopCompactPopoverSide(
                            availableWidth = overlayMaxWidth,
                            availableHeight = overlayMaxHeight,
                        )
                        DesktopPopoverSurface(
                            modifier = Modifier.align(Alignment.BottomStart)
                                .padding(DesktopPopoverMargin)
                                .size(side),
                            paneTitle = stringResource(R.string.all_apps),
                        ) {
                            if (transition.contentMounted) {
                                AllAppsScreen(
                                    store = store,
                                    actions = actions,
                                    onClose = onDismiss,
                                    onSwipeDown = onDismiss,
                                    embedded = true,
                                    onAppLaunched = onDismiss,
                                    launchTarget = { target ->
                                        actions.launchDesktopTarget(
                                            target,
                                            store.desktopAppLaunchMode,
                                            store.desktopWindowPlacement(target.selectionKey),
                                        )
                                    },
                                    launchWindowTarget = { target, placement ->
                                        actions.launchDesktopTarget(
                                            target,
                                            DesktopAppLaunchMode.WINDOW,
                                            placement,
                                        )
                                    },
                                )
                            } else {
                                DesktopPopoverLoadingIndicator()
                            }
                        }
                    }

                    DesktopHomeOverlay.WIDGETS -> {
                        val width = minOf(overlayMaxWidth - Dimens.dp24, 380.dp)
                        DesktopPopoverSurface(
                            modifier = Modifier.align(Alignment.CenterEnd)
                                .padding(DesktopPopoverMargin)
                                .width(width)
                                .fillMaxHeight(),
                            paneTitle = stringResource(R.string.widgets),
                        ) {
                            if (transition.contentMounted) {
                                WidgetPage(
                                    store = store,
                                    actions = actions,
                                    goHome = onDismiss,
                                    embedded = true,
                                    showCloseAction = true,
                                )
                            } else {
                                DesktopPopoverLoadingIndicator()
                            }
                        }
                    }

                    null -> Unit
                }
            }
        }
    }
}

@Composable
internal fun DesktopPopoverLoadingIndicator() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

@Composable
internal fun DesktopPopoverSurface(
    paneTitle: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val focusRequester = remember(paneTitle) { FocusRequester() }

    LaunchedEffect(focusRequester) {
        focusRequester.requestFocus()
    }

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(Dimens.dp24))
            .pointerInput(Unit) { detectTapGestures {} }
            .focusRequester(focusRequester)
            .focusable()
            .semantics {
                isTraversalGroup = true
                this.paneTitle = paneTitle
            },
        shape = RoundedCornerShape(Dimens.dp24),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = Dimens.dp8,
        shadowElevation = Dimens.dp12,
        content = content,
    )
}
