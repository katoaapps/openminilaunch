package com.katoaapps.openminilaunch.ui.magic

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Dp
import com.katoaapps.minklauncher.todos.home.TodoAdded
import com.katoaapps.openminilaunch.data.LauncherStore
import com.katoaapps.openminilaunch.features.wellbeing.MinkAppAccessState
import com.katoaapps.openminilaunch.model.LauncherTarget
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.ui.launcher.home.launcherBackgroundContentColor
import com.katoaapps.openminilaunch.ui.magic.bubbles.MagicAppBubbleHost
import com.katoaapps.openminilaunch.ui.minkspace.todo.AssistantTodoFlightChip
import com.katoaapps.openminilaunch.ui.minkspace.todo.todoFlightAnimationSpec
import com.katoaapps.openminilaunch.ui.theme.Dimens
import com.katoaapps.openminilaunch.ui.theme.MinkWhite

/** Home owns a persistent session and can present the collapsed keyboard-first entry bar. */
@Composable
internal fun HomeMagicBox(
    store: LauncherStore,
    actions: DeviceActions,
    sessionState: MagicBoxSessionState,
    keyboardInputEnabled: Boolean,
    autoOpenSoftwareKeyboardOnHome: Boolean,
    homeRequestToken: Int,
    focusRearmToken: Int = 0,
    keyboardDismissRequestToken: Int = 0,
    onTodoAdded: (TodoAdded) -> Unit,
    onOpenTodos: () -> Unit,
    onOpenMagicBoxSettings: () -> Unit,
    onOpenKeyboardSettings: () -> Unit,
    onOpenTotalScreen: (() -> Unit)?,
    appAccessState: MinkAppAccessState,
    onCollapsedMagicCenterChanged: (Offset) -> Unit = {},
    onLauncherKeyboardVisibilityChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
    collapsedModifier: Modifier = Modifier,
    collapsedAlignment: Alignment = Alignment.BottomCenter,
    collapsedMinimumHeight: Dp = Dimens.dp64,
    collapsedSystemInsetsHandledByHost: Boolean = false,
    collapsedCompanionHotkeyBarEnabled: Boolean = true,
    companionHotkeyRequestConsumerEnabled: Boolean = true,
    launchAppTarget: ((LauncherTarget) -> Boolean)? = null,
    onCollapsedOpenRequest: (() -> Boolean)? = null,
    onExpandedFromCollapsed: (() -> Unit)? = null,
) {
    MagicBoxContent(
        store = store,
        actions = actions,
        favoriteRowContentColor = launcherBackgroundContentColor(store),
        sessionState = sessionState,
        modifier = modifier,
        collapsedModifier = collapsedModifier,
        collapsedAlignment = collapsedAlignment,
        collapsedMinimumHeight = collapsedMinimumHeight,
        collapsedSystemInsetsHandledByHost = collapsedSystemInsetsHandledByHost,
        keyboardInputEnabled = keyboardInputEnabled,
        autoOpenSoftwareKeyboardOnHome = autoOpenSoftwareKeyboardOnHome,
        captureActivityCommandHotkeys = true,
        homeRequestToken = homeRequestToken,
        focusRearmToken = focusRearmToken,
        keyboardDismissRequestToken = keyboardDismissRequestToken,
        enableFirstOpenTour = true,
        onTodoAdded = { todo, animationFinished ->
            onTodoAdded(todo)
            animationFinished()
        },
        onOpenTodos = onOpenTodos,
        onOpenMagicBoxSettings = onOpenMagicBoxSettings,
        onOpenKeyboardSettings = onOpenKeyboardSettings,
        onOpenTotalScreen = onOpenTotalScreen,
        appAccessState = appAccessState,
        companionHotkeyBarEnabled = true,
        collapsedCompanionHotkeyBarEnabled = collapsedCompanionHotkeyBarEnabled,
        companionHotkeyRequestConsumerEnabled = companionHotkeyRequestConsumerEnabled,
        onCollapsedMagicCenterChanged = onCollapsedMagicCenterChanged,
        onLauncherKeyboardVisibilityChanged = onLauncherKeyboardVisibilityChanged,
        launchAppTarget = launchAppTarget,
        onCollapsedOpenRequest = onCollapsedOpenRequest,
        onExpandedFromCollapsed = onExpandedFromCollapsed,
    )
}

/** Android's assistant entry point uses the same feature in a temporary expanded session. */
@Composable
internal fun AssistantMagicBox(
    store: LauncherStore,
    actions: DeviceActions,
    onSessionComplete: () -> Unit,
    onBubblePublished: () -> Unit,
    onOpenTodos: () -> Unit,
    onOpenMagicBoxSettings: () -> Unit,
    onOpenKeyboardSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var todoFeedback by remember { mutableStateOf<AssistantTodoFeedback?>(null) }
    val todoFlightProgress = remember { Animatable(0f) }

    LaunchedEffect(todoFeedback) {
        val feedback = todoFeedback ?: return@LaunchedEffect
        todoFlightProgress.snapTo(0f)
        todoFlightProgress.animateTo(
            targetValue = 1f,
            animationSpec = todoFlightAnimationSpec(),
        )
        todoFeedback = null
        feedback.onAnimationFinished()
    }

    Box(modifier) {
        MagicBoxContent(
            store = store,
            actions = actions,
            favoriteRowContentColor = MinkWhite,
            modifier = Modifier.fillMaxSize(),
            keyboardInputEnabled = true,
            initiallyExpanded = true,
            showSoftwareKeyboardOnStart = true,
            onTodoAdded = { todo, animationFinished ->
                todoFeedback = AssistantTodoFeedback(todo.title, animationFinished)
            },
            onSessionComplete = onSessionComplete,
            onBubblePublished = onBubblePublished,
            onOpenTodos = onOpenTodos,
            onOpenMagicBoxSettings = onOpenMagicBoxSettings,
            onOpenKeyboardSettings = onOpenKeyboardSettings,
            appBubbleHost = MagicAppBubbleHost.ASSISTANT,
            companionHotkeyBarEnabled = true,
        )
        todoFeedback?.let { feedback ->
            AssistantTodoFlightChip(
                text = feedback.text,
                progress = todoFlightProgress,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

private data class AssistantTodoFeedback(
    val text: String,
    val onAnimationFinished: () -> Unit,
)
