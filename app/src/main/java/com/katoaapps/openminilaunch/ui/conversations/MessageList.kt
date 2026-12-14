package com.katoaapps.openminilaunch.ui.conversations

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.features.conversations.NotificationConversation
import com.katoaapps.openminilaunch.model.FavoriteContact
import com.katoaapps.openminilaunch.model.FavoriteContactId
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.ui.theme.Dimens
import com.katoaapps.openminilaunch.ui.theme.Muted
import com.katoaapps.openminilaunch.ui.theme.Rust
import com.katoaapps.openminilaunch.ui.theme.Sage
import kotlinx.coroutines.launch

/** Notification-backed entries rendered by the Messages tab. */
@Composable
internal fun MessageList(
    messages: List<NotificationConversation>,
    favoriteRowStyles: Map<String, MessageFavoriteRowStyle>,
    favoriteContacts: Map<String, FavoriteContact>,
    linkedAndroidFavoriteIds: Map<String, FavoriteContactId.Android>,
    actions: DeviceActions,
    onMessage: (NotificationConversation) -> Unit,
) {
    val listState = rememberLazyListState()
    val selectedMessageId = remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(messages) {
        if (
            selectedMessageId.value != null &&
            messages.none { message -> message.id == selectedMessageId.value }
        ) {
            selectedMessageId.value = null
        }
    }

    LazyColumn(
        Modifier.fillMaxSize()
            .conversationKeyboardNavigation(
                enabled = true,
                allowedCommands = ConversationKeyboardCommands.verticalList,
                onCommand = { command ->
                    val selectedIndex = messages.indexOfFirst { message ->
                        message.id == selectedMessageId.value
                    }
                    when (command) {
                        ConversationKeyboardCommand.MoveUp,
                        ConversationKeyboardCommand.MoveDown,
                        -> {
                            val next = moveConversationGridSelection(
                                rowSizes = List(messages.size) { 1 },
                                current = selectedIndex.takeIf { it >= 0 }
                                    ?.let { ConversationGridSelection(it, 0) },
                                command = command,
                            )
                            val nextIndex = next?.row
                            selectedMessageId.value = nextIndex?.let { messages[it].id }
                            val lazyListIndex = nextIndex?.plus(MESSAGE_LIST_HEADER_COUNT)
                            if (
                                lazyListIndex != null &&
                                listState.layoutInfo.visibleItemsInfo.none { item ->
                                    item.index == lazyListIndex
                                }
                            ) {
                                scope.launch { listState.animateScrollToItem(lazyListIndex) }
                            }
                        }
                        ConversationKeyboardCommand.Open -> messages
                            .getOrNull(selectedIndex)
                            ?.let(onMessage)
                        else -> Unit
                    }
                },
            )
            .padding(horizontal = Dimens.dp18),
        state = listState,
        verticalArrangement = Arrangement.spacedBy(Dimens.dp10),
    ) {
        item {
            Text(
                stringResource(R.string.active_conversations),
                Modifier.padding(top = Dimens.dp14, bottom = Dimens.dp2),
                letterSpacing = Dimens.sp1,
                fontWeight = FontWeight.Black,
                fontSize = Dimens.sp12,
            )
        }
        items(messages, key = NotificationConversation::id) { message ->
            val keyboardSelected by remember(message.id) {
                derivedStateOf { selectedMessageId.value == message.id }
            }
            MessageCard(
                message = message,
                favoriteContact = favoriteContacts[message.id],
                linkedAndroidClient = message.id in linkedAndroidFavoriteIds,
                actions = actions,
                favoriteStyle = favoriteRowStyles[message.id],
                keyboardSelected = keyboardSelected,
                onOpen = { onMessage(message) },
            )
        }
        item { Spacer(Modifier.height(Dimens.dp28)) }
    }
}

private const val MESSAGE_LIST_HEADER_COUNT = 1

@Composable
internal fun MessageAccessEmptyState(onEnable: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(Dimens.dp28),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Default.NotificationsOff, null, Modifier.size(Dimens.dp54), tint = Rust)
        Text(
            stringResource(R.string.conversation_access_off),
            modifier = Modifier.padding(top = Dimens.dp18),
            fontSize = Dimens.sp22,
            fontWeight = FontWeight.Black,
        )
        Text(
            stringResource(
                R.string.conversation_access_local_description,
                stringResource(R.string.app_name),
            ),
            color = Muted,
            modifier = Modifier.padding(vertical = Dimens.dp14),
            textAlign = TextAlign.Center,
        )
        Button(onClick = onEnable) {
            Text(stringResource(R.string.open_notification_access))
        }
    }
}

@Composable
internal fun NoMessagesEmptyState() {
    Column(
        Modifier.fillMaxSize().padding(Dimens.dp28),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Default.Forum, null, Modifier.size(Dimens.dp54), tint = Sage)
        Text(
            stringResource(R.string.no_active_conversations),
            modifier = Modifier.padding(top = Dimens.dp18),
            fontSize = Dimens.sp22,
            fontWeight = FontWeight.Black,
        )
        Text(
            stringResource(R.string.no_active_conversations_description),
            color = Muted,
            textAlign = TextAlign.Center,
        )
    }
}
