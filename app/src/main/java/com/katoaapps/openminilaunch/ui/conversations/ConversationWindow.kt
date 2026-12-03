@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.katoaapps.openminilaunch.ui.conversations

import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.features.conversations.ConversationMessage
import com.katoaapps.openminilaunch.features.conversations.ConversationNotification
import com.katoaapps.openminilaunch.features.conversations.ConversationNotificationStore
import com.katoaapps.openminilaunch.features.conversations.ConversationProviderKey
import com.katoaapps.openminilaunch.features.conversations.ConversationProviderThread
import com.katoaapps.openminilaunch.features.conversations.NotificationConversation
import com.katoaapps.openminilaunch.model.FavoriteContact
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.ui.components.PageHeader
import com.katoaapps.openminilaunch.ui.theme.Dimens
import com.katoaapps.openminilaunch.ui.theme.Muted
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun ConversationWindow(
    conversation: NotificationConversation,
    displayName: String,
    favoriteContact: FavoriteContact?,
    actions: DeviceActions,
    initialProviderKey: ConversationProviderKey?,
    onProviderSelected: (ConversationProviderKey) -> Unit,
    favoriteProviderKeys: Set<String>,
    pendingFavoriteProviderKeys: Set<String>,
    onFavoriteProvider: (ConversationProviderThread, Offset) -> Unit,
    goBack: () -> Unit,
    embedded: Boolean,
    launcherKeyboardVisible: Boolean,
    onKeyboardVisibilityChanged: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val activity = context as ComponentActivity
    var replyText by remember(conversation.id) { mutableStateOf("") }
    var replyStatus by remember(conversation.id) { mutableStateOf<Int?>(null) }
    val providers = conversation.providerThreads
    var selectedProviderKey by remember(conversation.id) {
        mutableStateOf(initialProviderKey?.storageKey)
    }
    val selectedProvider = providers.firstOrNull {
        it.key.storageKey == selectedProviderKey
    }
    val replyTarget = selectedProvider?.replyTarget
    val displayedMessages = selectedProvider?.messages ?: conversation.messages
    val messageListState = rememberLazyListState()
    val keyboardVisible = WindowInsets.isImeVisible || launcherKeyboardVisible
    val currentOnKeyboardVisibilityChanged by rememberUpdatedState(onKeyboardVisibilityChanged)

    LaunchedEffect(keyboardVisible) {
        currentOnKeyboardVisibilityChanged(keyboardVisible)
    }
    LaunchedEffect(providers, initialProviderKey) {
        val selectedStillExists = providers.any { it.key.storageKey == selectedProviderKey }
        if (!selectedStillExists) {
            selectedProviderKey = initialProviderKey?.storageKey
                ?: providers.singleOrNull()?.key?.storageKey
        }
    }
    LaunchedEffect(selectedProviderKey) {
        replyText = ""
        replyStatus = null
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

    LaunchedEffect(replyText) {
        if (replyText.isNotBlank()) replyStatus = null
    }
    LaunchedEffect(displayedMessages.size, selectedProviderKey) {
        if (displayedMessages.isNotEmpty()) messageListState.scrollToItem(displayedMessages.size + 1)
    }

    val windowModifier = Modifier.fillMaxSize()
        .then(
            if (embedded) {
                Modifier
            } else {
                Modifier.statusBarsPadding().navigationBarsPadding()
            },
        )
        // Embedded Classic Conversations used to inherit the global Magic Box's IME inset.
        // Apply it at the conversation window instead so the reply composer remains visible
        // while the global Magic Box is intentionally absent.
        .imePadding()
    Column(windowModifier) {
        PageHeader(displayName, goBack)
        ConversationWindowHeader(
            conversation = conversation,
            provider = selectedProvider,
            favoriteContact = favoriteContact,
            actions = actions,
            activity = activity,
            favorite = selectedProvider?.key?.storageKey in favoriteProviderKeys,
            favoritePending = selectedProvider?.key?.storageKey in pendingFavoriteProviderKeys,
            onFavorite = { center -> selectedProvider?.let { onFavoriteProvider(it, center) } },
        )
        ConversationProviderSelector(
            providers = providers,
            selectedKey = selectedProvider?.key,
            actions = actions,
            onSelected = { providerKey ->
                selectedProviderKey = providerKey.storageKey
                onProviderSelected(providerKey)
            },
        )
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = Dimens.dp18),
            state = messageListState,
            verticalArrangement = Arrangement.spacedBy(Dimens.dp10),
        ) {
            item { Spacer(Modifier.height(Dimens.dp8)) }
            items(displayedMessages, key = ConversationMessage::id) { message ->
                ConversationBubble(message, selectedProvider == null && providers.size > 1, actions)
            }
            item { Spacer(Modifier.height(Dimens.dp8)) }
        }
        if (!keyboardVisible && selectedProvider != null) {
            ConversationActionRow(
                conversationActions = selectedProvider.actions,
                dismissAvailable = selectedProvider.canDismiss,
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
                    if (!ConversationNotificationStore.dismissProviderConversation(selectedProvider)) {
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
            focusSessionKey = "$conversation.id:${selectedProviderKey.orEmpty()}",
            replyText = replyText,
            replyStatus = replyStatus,
            replyAvailable = replyTarget != null,
            onReplyTextChange = { replyText = it },
            onSendReply = ::sendReply,
        )
    }
}
@Composable
private fun ConversationWindowHeader(
    conversation: NotificationConversation,
    provider: ConversationProviderThread?,
    favoriteContact: FavoriteContact?,
    actions: DeviceActions,
    activity: ComponentActivity,
    favorite: Boolean,
    favoritePending: Boolean,
    onFavorite: (Offset) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    fun openProviderConversation() {
        val target = provider?.openTarget ?: return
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
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val compactHeader = maxWidth <= Dimens.dp420
        val favoriteDescription = stringResource(
            R.string.two_part_label,
            if (favorite) stringResource(R.string.favorites) else stringResource(R.string.add_person),
            conversation.name,
        )
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Dimens.dp20, vertical = Dimens.dp6),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ConversationParticipantIcon(
                packages = conversation.sourcePackages,
                favoriteContact = favoriteContact,
                actions = actions,
            )
            Text(
                provider?.let { selected ->
                    actions.appLabel(selected.key.packageName)
                } ?: conversation.notifications.map(ConversationNotification::appName).distinct()
                    .joinToString(stringResource(R.string.middle_dot_separator)),
                Modifier.weight(1f).padding(horizontal = Dimens.dp10),
                color = Muted,
                fontSize = Dimens.sp12,
                maxLines = 2,
            )
            ConversationFavoriteButton(
                favorite = favorite,
                pending = favoritePending,
                available = provider?.shortcutId != null,
                label = favoriteDescription,
                onFavorite = onFavorite,
                modifier = Modifier.size(Dimens.dp32),
            )
            if (compactHeader) {
                IconButton(
                    onClick = ::openProviderConversation,
                    enabled = provider != null,
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.OpenInNew,
                        stringResource(R.string.view_full_conversation),
                    )
                }
            } else {
                OutlinedButton(
                    onClick = ::openProviderConversation,
                    enabled = provider != null,
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, null, Modifier.size(Dimens.dp17))
                    Text(
                        stringResource(R.string.view_full_conversation),
                        Modifier.padding(start = Dimens.dp6),
                    )
                }
            }
        }
    }
}
