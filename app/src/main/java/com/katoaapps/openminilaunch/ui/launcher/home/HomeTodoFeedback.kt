package com.katoaapps.openminilaunch.ui.launcher.home

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.zIndex
import com.katoaapps.minklauncher.todos.home.TodoAdded
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.data.LauncherStore
import com.katoaapps.openminilaunch.features.minkspace.MinkSpaceMiniApp
import com.katoaapps.openminilaunch.todoFeatureRuntime
import com.katoaapps.openminilaunch.ui.launcher.MinkWorkspaceActivity
import com.katoaapps.openminilaunch.ui.minkspace.todo.TodoFlightChip
import com.katoaapps.openminilaunch.ui.minkspace.todo.todoFlightAnimationSpec
import com.katoaapps.openminilaunch.ui.theme.Dimens
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Feedback for an already-added Todo. The editor and board still own submission. */
@Stable
internal class HomeTodoFeedbackState {
    val snackbar = SnackbarHostState()
    val flightProgress = Animatable(0f)

    var jumpToken by mutableIntStateOf(0)
        private set
    var pendingFlight by mutableStateOf<String?>(null)
        private set
    var source by mutableStateOf(Offset.Zero)
        private set
    var destination by mutableStateOf(Offset.Zero)
        private set
    private var flightActive by mutableStateOf(false)

    val flightAnchorsReady: Boolean
        get() = source != Offset.Zero && destination != Offset.Zero
    val visibleFlight: String?
        get() = pendingFlight.takeIf { flightActive }

    fun updateSource(center: Offset) {
        source = center
    }

    fun updateDestination(center: Offset) {
        destination = center
    }

    fun onTodoAdded(text: String, useFlight: Boolean, showSnackbar: () -> Unit) {
        if (useFlight) {
            pendingFlight = text
            jumpToken++
        } else {
            showSnackbar()
        }
    }

    suspend fun animatePendingFlight() {
        if (pendingFlight == null) return
        snapshotFlow { flightAnchorsReady }.first { it }
        flightProgress.snapTo(0f)
        flightActive = true
        flightProgress.animateTo(1f, todoFlightAnimationSpec())
        flightActive = false
        pendingFlight = null
    }
}

internal class HomeTodoFeedback(
    val state: HomeTodoFeedbackState,
    val onAdded: (TodoAdded) -> Unit,
)

@Composable
internal fun rememberHomeTodoFeedback(store: LauncherStore): HomeTodoFeedback {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state = remember { HomeTodoFeedbackState() }
    LaunchedEffect(state.pendingFlight) {
        state.animatePendingFlight()
    }
    val onAdded: (TodoAdded) -> Unit = { todo ->
        state.onTodoAdded(todo.title, useFlight = MinkSpaceMiniApp.TODO in store.enabledMinkSpaceMiniApps) {
            scope.launch {
                state.snackbar.currentSnackbarData?.dismiss()
                val result = state.snackbar.showSnackbar(
                    message = context.getString(R.string.todo_added),
                    actionLabel = context.getString(R.string.open_todos),
                    duration = SnackbarDuration.Long,
                )
                if (result == SnackbarResult.ActionPerformed) {
                    context.startActivity(MinkWorkspaceActivity.revealTodoIntent(context, todo))
                }
            }
        }
    }
    val currentOnAdded by rememberUpdatedState(onAdded)
    val runtime = remember(context) { context.todoFeatureRuntime }
    LaunchedEffect(runtime) {
        runtime.desktopTodosAdded.collect { currentOnAdded(it) }
    }
    return HomeTodoFeedback(state, onAdded)
}

@Composable
internal fun HomeTodoFlight(state: HomeTodoFeedbackState) {
    state.visibleFlight?.let { text ->
        TodoFlightChip(
            text = text,
            progress = state.flightProgress,
            start = state.source,
            destination = state.destination,
        )
    }
}

@Composable
internal fun BoxScope.HomeTodoSnackbar(state: HomeTodoFeedbackState) {
    SnackbarHost(
        hostState = state.snackbar,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = Dimens.dp16)
            .padding(bottom = Dimens.dp88)
            .zIndex(30f),
    )
}
