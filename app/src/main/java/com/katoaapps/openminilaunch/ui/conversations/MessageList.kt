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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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

/** Notification-backed entries rendered by the Messages tab. */
@Composable
internal fun MessageList(
    messages: List<NotificationConversation>,
    favoriteRowStyles: Map<String, MessageFavoriteRowStyle>,
    favoriteContacts: Map<String, FavoriteContact>,
    linkedAndroidFavoriteIds: Map<String, FavoriteContactId.Android>,
    actions: DeviceActions,
    onLinkToFavorite: (NotificationConversation) -> Unit,
    onOpenLinkedFavorite: (FavoriteContactId.Android) -> Unit,
    onMessage: (NotificationConversation) -> Unit,
) {
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = Dimens.dp18),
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
            MessageCard(
                message = message,
                favoriteContact = favoriteContacts[message.id],
                linkedAndroidClient = message.id in linkedAndroidFavoriteIds,
                actions = actions,
                favoriteStyle = favoriteRowStyles[message.id],
                linkedToFavorite = message.id in linkedAndroidFavoriteIds,
                onLinkToFavorite = {
                    linkedAndroidFavoriteIds[message.id]?.let(onOpenLinkedFavorite)
                        ?: onLinkToFavorite(message)
                },
                onOpen = { onMessage(message) },
            )
        }
        item { Spacer(Modifier.height(Dimens.dp28)) }
    }
}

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
