package com.katoaapps.openminilaunch.ui.launcher.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import com.katoaapps.openminilaunch.data.LauncherStore
import com.katoaapps.openminilaunch.features.conversations.ConversationNotificationStore
import com.katoaapps.openminilaunch.features.conversations.FavoriteConversationAttention
import com.katoaapps.openminilaunch.features.conversations.NotificationConversation
import com.katoaapps.openminilaunch.features.conversations.matchDemoFavoriteMessages
import com.katoaapps.openminilaunch.features.conversations.matchFavoriteMessages
import com.katoaapps.openminilaunch.features.conversations.pendingFavoriteConversationAttention
import com.katoaapps.openminilaunch.ui.conversations.rememberMessageFavoriteIds
import com.katoaapps.openminilaunch.ui.conversations.rememberOrderedConversationFavorites

/** Loads favorite identities only when Home needs to resolve notification attention. */
@Composable
internal fun rememberPendingFavoriteAttention(
    store: LauncherStore,
    conversations: List<NotificationConversation>,
    defaultColorArgb: Int,
): List<FavoriteConversationAttention> {
    val favorites = rememberOrderedConversationFavorites(store, refreshKey = conversations)
    val exactFavoriteState = rememberMessageFavoriteIds(
        messages = conversations,
        favorites = favorites,
        refreshKey = conversations,
    )
    LaunchedEffect(
        store.demoModeEnabled,
        exactFavoriteState.resolved,
        exactFavoriteState.favoriteIdByMessageId,
    ) {
        if (!store.demoModeEnabled && exactFavoriteState.resolved) {
            ConversationNotificationStore.updateFavoriteConversationIds(
                exactFavoriteState.favoriteIdByMessageId.keys,
            )
        }
    }
    val exactFavoriteIds = exactFavoriteState.favoriteIdByMessageId
    val matches = remember(
        conversations,
        favorites,
        store.demoModeEnabled,
        exactFavoriteIds,
    ) {
        if (store.demoModeEnabled) {
            matchDemoFavoriteMessages(conversations, favorites)
        } else {
            matchFavoriteMessages(exactFavoriteIds, favorites)
        }
    }

    return pendingFavoriteConversationAttention(
        messages = conversations,
        matches = matches,
        defaultColorArgb = defaultColorArgb,
        acknowledgedThrough = if (store.demoModeEnabled) {
            { 0L }
        } else {
            store::acknowledgedConversationActivityAt
        },
        colorFor = if (store.demoModeEnabled) {
            store::demoFavoriteAttentionColor
        } else {
            store.favoriteAttentionColorStore::color
        },
    )
}
