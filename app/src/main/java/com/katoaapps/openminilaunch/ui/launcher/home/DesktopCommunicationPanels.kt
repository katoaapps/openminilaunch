package com.katoaapps.openminilaunch.ui.launcher.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.data.LauncherStore
import com.katoaapps.openminilaunch.model.ContactAppRoute
import com.katoaapps.openminilaunch.model.Screen
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.todoFeatureRuntime
import com.katoaapps.openminilaunch.ui.conversations.ConversationCenterScreen
import com.katoaapps.openminilaunch.ui.launcher.MinkHomeRequest
import com.katoaapps.openminilaunch.ui.launcher.MinkHomeRequestIntent
import com.katoaapps.openminilaunch.ui.launcher.MinkWorkspaceActivity
import com.katoaapps.openminilaunch.ui.magic.MagicBoxContent
import com.katoaapps.openminilaunch.ui.magic.communication.SelectedMessageRecipient
import com.katoaapps.openminilaunch.ui.magic.rememberLauncherMagicBoxSessionState
import com.katoaapps.openminilaunch.ui.settings.SettingsDestination
import com.katoaapps.openminilaunch.ui.theme.FontAppearanceTheme
import com.katoaapps.openminilaunch.ui.wellbeing.rememberMinkAppAccessState
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first

/** Desktop host for the canonical launcher Magic Box session; this is not a second editor. */
@Composable
internal fun DesktopMagicBoxPanel(
    store: LauncherStore,
    actions: DeviceActions,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val session = rememberLauncherMagicBoxSessionState(initiallyExpanded = true)
    val appAccessState by rememberMinkAppAccessState(store)

    LaunchedEffect(session) {
        session.expandedState.value = true
        snapshotFlow {
            shouldCloseDesktopMagicBoxPanel(
                expanded = session.expanded,
                messageHandoffConfirmationVisible =
                    session.messageHandoffConfirmationVisible,
            )
        }.drop(1).first { shouldClose -> shouldClose }
        onClose()
    }

    FontAppearanceTheme(store) {
        DesktopCommunicationPane(stringResource(R.string.magic_box)) {
            MagicBoxContent(
                store = store,
                actions = actions,
                favoriteRowContentColor = launcherBackgroundContentColor(store),
                sessionState = session,
                modifier = Modifier.fillMaxSize(),
                keyboardInputEnabled = true,
                showSoftwareKeyboardOnStart = true,
                captureActivityCommandHotkeys = true,
                onTodoAdded = { todo, finished ->
                    context.todoFeatureRuntime.reportDesktopTodoAdded(todo)
                    finished()
                },
                onOpenTodos = {
                    context.startActivity(MinkWorkspaceActivity.todosIntent(context))
                },
                onOpenMagicBoxSettings = {
                    context.startActivity(
                        MinkWorkspaceActivity.intent(
                            context,
                            Screen.SETTINGS,
                            SettingsDestination.MAGIC_BOX,
                        ),
                    )
                },
                onOpenKeyboardSettings = {
                    context.startActivity(
                        MinkWorkspaceActivity.intent(
                            context,
                            Screen.SETTINGS,
                            SettingsDestination.KEYBOARD,
                        ),
                    )
                },
                appAccessState = appAccessState,
                companionHotkeyBarEnabled = true,
                launchAppTarget = { target ->
                    actions.launchDesktopTarget(
                        target,
                        store.desktopAppLaunchMode,
                        store.desktopWindowPlacement(target.selectionKey),
                    )
                },
            )
        }
    }
}

/** A successful send keeps the Desktop task alive until its confirmation countdown completes. */
internal fun shouldCloseDesktopMagicBoxPanel(
    expanded: Boolean,
    messageHandoffConfirmationVisible: Boolean,
): Boolean = !expanded && !messageHandoffConfirmationVisible

/** Desktop host for the existing Messages, Favorites, and Shortcuts feature surface. */
@Composable
internal fun DesktopConversationsPanel(
    store: LauncherStore,
    actions: DeviceActions,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val magicBoxSession = rememberLauncherMagicBoxSessionState()

    fun openMagicBoxOrHome(recipient: SelectedMessageRecipient) {
        magicBoxSession.prepareMessageRecipient(recipient)
        if (!actions.openDesktopMagicBoxPanel()) {
            context.startActivity(
                MinkHomeRequestIntent.create(
                    context,
                    MinkHomeRequest.Message(
                        token = android.os.SystemClock.elapsedRealtimeNanos(),
                        recipient = recipient,
                    ),
                ),
            )
        }
    }

    FontAppearanceTheme(store, applyFontColor = true) {
        DesktopCommunicationPane(stringResource(R.string.conversations)) {
            ConversationCenterScreen(
                store = store,
                actions = actions,
                onComposeMessage = { recipient, route ->
                    openMagicBoxOrHome(
                        SelectedMessageRecipient.AddressRecipient(
                            recipient = recipient,
                            providerPackage = (route as? ContactAppRoute.Package)?.packageName,
                            providerRouteOverridden = route != ContactAppRoute.Inherit,
                        ),
                    )
                },
                onComposeConversationMessage = { conversation ->
                    openMagicBoxOrHome(
                        SelectedMessageRecipient.ConversationRecipient(conversation),
                    )
                },
                goBack = onClose,
            )
        }
    }
}

@Composable
private fun DesktopCommunicationPane(
    title: String,
    content: @Composable () -> Unit,
) {
    Box(
        Modifier.fillMaxSize().semantics {
            isTraversalGroup = true
            paneTitle = title
        },
    ) {
        content()
    }
}
