@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.katoaapps.openminilaunch.ui.conversations

import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.features.conversations.ConversationMessage
import com.katoaapps.openminilaunch.features.conversations.ConversationNotification
import com.katoaapps.openminilaunch.features.conversations.ConversationNotificationStore
import com.katoaapps.openminilaunch.features.conversations.NotificationConversation
import com.katoaapps.openminilaunch.model.FavoriteContact
import com.katoaapps.openminilaunch.model.LauncherShortcutTarget
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.ui.components.PageHeader
import com.katoaapps.openminilaunch.ui.theme.Dimens
import com.katoaapps.openminilaunch.ui.theme.Muted
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Detail view for one exact app/profile/thread entry from the Messages tab. */
@Composable
internal fun MessageWindow(
    message: NotificationConversation,
    displayName: String,
    favoriteContact: FavoriteContact?,
    actions: DeviceActions,
    shortcutsRevision: Long,
    pendingFavoriteShortcutKeys: Set<String>,
    linkedToFavorite: Boolean,
    onAddToFavorites: (LauncherShortcutTarget, Offset) -> Unit,
    onLinkToFavorite: () -> Unit,
    goBack: () -> Unit,
    embedded: Boolean,
    launcherKeyboardVisible: Boolean,
    onKeyboardVisibilityChanged: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val activity = context as ComponentActivity
    var replyText by remember(message.id) { mutableStateOf("") }
    var replyStatus by remember(message.id) { mutableStateOf<Int?>(null) }
    var showActions by remember(message.id) { mutableStateOf(false) }
    var actionSourceCenter by remember(message.id) { mutableStateOf(Offset.Zero) }
    val replyTarget = message.replyTarget
    val messageShortcut = remember(message.id, shortcutsRevision) {
        message.launcherShortcutTarget(actions)
    }
    val messageListState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val keyboardVisible = WindowInsets.isImeVisible || launcherKeyboardVisible
    val currentOnKeyboardVisibilityChanged by rememberUpdatedState(onKeyboardVisibilityChanged)
    val shortcutActionVisibility = messageShortcutActionVisibility(
        hasShortcut = messageShortcut != null,
        isFavorite = favoriteContact != null,
        isLinkedToFavorite = linkedToFavorite,
    )

    LaunchedEffect(keyboardVisible) {
        currentOnKeyboardVisibilityChanged(keyboardVisible)
    }
    DisposableEffect(Unit) {
        onDispose { currentOnKeyboardVisibilityChanged(false) }
    }

    fun sendReply() {
        val target = replyTarget ?: return
        if (ConversationNotificationStore.sendReply(target, replyText)) {
            replyText = ""
            replyStatus = R.string.sent
        } else {
            replyStatus = R.string.reply_unavailable
        }
    }

    fun openMessage() {
        val target = message.openTarget
        if (!ConversationNotificationStore.openConversation(context, target)) {
            if (!actions.launchPackage(target.packageName)) {
                Toast.makeText(
                    context,
                    context.getString(R.string.could_not_open_app, target.appName),
                    Toast.LENGTH_SHORT,
                ).show()
            }
        } else {
            scope.launch {
                delay(500)
                if (
                    activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) &&
                    !actions.launchPackage(target.packageName)
                ) {
                    Toast.makeText(
                        context,
                        context.getString(R.string.could_not_open_app, target.appName),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        }
    }

    LaunchedEffect(replyText) {
        if (replyText.isNotBlank()) replyStatus = null
    }
    LaunchedEffect(message.messages.size) {
        if (message.messages.isNotEmpty()) {
            messageListState.scrollToItem(message.messages.size + 1)
        }
    }

    val windowModifier = Modifier.fillMaxSize()
        .then(
            if (embedded) {
                Modifier
            } else {
                Modifier.statusBarsPadding().navigationBarsPadding()
            },
        )
        // Keep the reply composer above the system IME when Conversation Center is standalone.
        .imePadding()
    Column(windowModifier) {
        PageHeader(displayName, goBack)
        MessageWindowHeader(
            message = message,
            favoriteContact = favoriteContact,
            actions = actions,
            onActions = { center ->
                actionSourceCenter = center
                showActions = true
            },
        )
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = Dimens.dp18),
            state = messageListState,
            verticalArrangement = Arrangement.spacedBy(Dimens.dp10),
        ) {
            item { Spacer(Modifier.height(Dimens.dp8)) }
            items(message.messages, key = ConversationMessage::id) { item ->
                ConversationBubble(item, false, actions)
            }
            item { Spacer(Modifier.height(Dimens.dp8)) }
        }
        if (!keyboardVisible) {
            ConversationActionRow(
                conversationActions = message.actions,
                dismissAvailable = message.canDismiss,
                actions = actions,
                onAction = { action ->
                    if (!ConversationNotificationStore.performAction(context, action)) {
                        Toast.makeText(
                            context,
                            context.getString(R.string.conversation_action_unavailable),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                },
                onDismiss = {
                    if (!ConversationNotificationStore.dismissConversation(message)) {
                        Toast.makeText(
                            context,
                            context.getString(R.string.conversation_action_unavailable),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                },
            )
        }
        ConversationReplyBox(
            focusSessionKey = message.id,
            replyText = replyText,
            replyStatus = replyStatus,
            replyAvailable = replyTarget != null,
            onReplyTextChange = { replyText = it },
            onSendReply = ::sendReply,
        )
    }

    if (showActions) {
        ConversationShortcutActionDialog(
            title = displayName,
            shortcut = messageShortcut,
            actions = actions,
            shortcutsRevision = shortcutsRevision,
            showAddToFavorites = shortcutActionVisibility.addToFavorites,
            addToFavoritesPending = messageShortcut?.selectionKey
                ?.let(pendingFavoriteShortcutKeys::contains) == true,
            showLinkToContact = shortcutActionVisibility.linkToContact,
            onOpenChat = {
                showActions = false
                openMessage()
            },
            onAddToFavorites = {
                showActions = false
                messageShortcut?.let { shortcut ->
                    onAddToFavorites(shortcut, actionSourceCenter)
                }
            },
            onLinkToContact = {
                showActions = false
                if (messageShortcut != null) onLinkToFavorite()
            },
            onDismiss = { showActions = false },
        )
    }
}

internal data class MessageShortcutActionVisibility(
    val addToFavorites: Boolean,
    val linkToContact: Boolean,
)

internal fun messageShortcutActionVisibility(
    hasShortcut: Boolean,
    isFavorite: Boolean,
    isLinkedToFavorite: Boolean,
): MessageShortcutActionVisibility = MessageShortcutActionVisibility(
    addToFavorites = hasShortcut && !isFavorite && !isLinkedToFavorite,
    linkToContact = hasShortcut && !isLinkedToFavorite,
)

@Composable
private fun MessageWindowHeader(
    message: NotificationConversation,
    favoriteContact: FavoriteContact?,
    actions: DeviceActions,
    onActions: (Offset) -> Unit,
) {
    var actionCenter by remember { mutableStateOf(Offset.Zero) }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Dimens.dp20, vertical = Dimens.dp6),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ConversationParticipantIcon(
            packages = message.sourcePackages,
            favoriteContact = favoriteContact,
            actions = actions,
        )
        Text(
            message.notifications.map(ConversationNotification::appName).distinct()
                .joinToString(stringResource(R.string.middle_dot_separator)),
            Modifier.weight(1f).padding(horizontal = Dimens.dp10),
            color = Muted,
            fontSize = Dimens.sp12,
            maxLines = 2,
        )
        IconButton(
            onClick = { onActions(actionCenter) },
            modifier = Modifier.onGloballyPositioned { coordinates ->
                val position = coordinates.positionInRoot()
                actionCenter = position + Offset(
                    coordinates.size.width / 2f,
                    coordinates.size.height / 2f,
                )
            },
        ) {
            Icon(Icons.Default.MoreVert, stringResource(R.string.chat_actions))
        }
    }
}
