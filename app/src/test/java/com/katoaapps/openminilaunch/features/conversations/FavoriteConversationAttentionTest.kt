package com.katoaapps.openminilaunch.features.conversations

import com.katoaapps.openminilaunch.model.FavoriteContactId
import org.junit.Assert.assertEquals
import org.junit.Test

class FavoriteConversationAttentionTest {
    @Test
    fun includesOnlyExactFavoriteMessagesAndKeepsFavoriteOrder() {
        val high = FavoriteContactId.Integrated("high")
        val low = FavoriteContactId.Android("low")
        val messages = listOf(
            message("other", 300L),
            message("low", 200L),
            message("high", 100L),
        )
        val matches = mapOf(
            "low" to FavoriteMessageMatch(low, favoriteRank = 1),
            "high" to FavoriteMessageMatch(high, favoriteRank = 0),
        )

        val pending = pendingFavoriteConversationAttention(
            messages = messages,
            matches = matches,
            defaultColorArgb = DEFAULT_COLOR,
            acknowledgedThrough = { 0L },
            colorFor = { id -> if (id == low) ANDROID_COLOR else null },
        )

        assertEquals(listOf(high, low), pending.map(FavoriteConversationAttention::favoriteId))
        assertEquals(listOf(DEFAULT_COLOR, ANDROID_COLOR), pending.map { it.colorArgb })
    }

    @Test
    fun acknowledgedFavoriteStopsRequestingAttention() {
        val favoriteId = FavoriteContactId.Android("amy")
        val message = message("amy-message", 200L)

        val pending = pendingFavoriteConversationAttention(
            messages = listOf(message),
            matches = mapOf(
                message.id to FavoriteMessageMatch(favoriteId, favoriteRank = 0),
            ),
            defaultColorArgb = DEFAULT_COLOR,
            acknowledgedThrough = { 200L },
            colorFor = { null },
        )

        assertEquals(emptyList<FavoriteConversationAttention>(), pending)
    }

    @Test
    fun newestUnreadMessageWinsWhenOneFavoriteHasSeveralExactEntries() {
        val favoriteId = FavoriteContactId.Integrated("favorite")
        val older = message("older", 100L)
        val newer = message("newer", 300L)
        val matches = mapOf(
            older.id to FavoriteMessageMatch(favoriteId, favoriteRank = 0),
            newer.id to FavoriteMessageMatch(favoriteId, favoriteRank = 0),
        )

        val pending = pendingFavoriteConversationAttention(
            messages = listOf(older, newer),
            matches = matches,
            defaultColorArgb = DEFAULT_COLOR,
            acknowledgedThrough = { 0L },
            colorFor = { null },
        )

        assertEquals(listOf(newer.id), pending.map(FavoriteConversationAttention::conversationId))
    }

    @Test
    fun unmatchedMessagesNeverRequestFavoriteAttention() {
        assertEquals(
            emptyList<FavoriteConversationAttention>(),
            pendingFavoriteConversationAttention(
                messages = listOf(message("unmatched", 100L)),
                matches = emptyMap(),
                defaultColorArgb = DEFAULT_COLOR,
                acknowledgedThrough = { 0L },
                colorFor = { null },
            ),
        )
    }

    private fun message(id: String, timestamp: Long): NotificationConversation {
        val notification = ConversationNotification(
            key = "key:$id",
            conversationId = id,
            conversationName = id,
            packageName = "chat.app",
            appName = "Chat",
            postedAt = timestamp,
            isDismissible = true,
            messages = listOf(
                ConversationMessage(
                    id = "message:$id",
                    conversationId = id,
                    notificationKey = "key:$id",
                    packageName = "chat.app",
                    appName = "Chat",
                    text = "hello",
                    timestamp = timestamp,
                    senderName = id,
                    isOutgoing = false,
                ),
            ),
            contentIntent = null,
            replyAction = null,
        )
        return NotificationConversation(
            id = id,
            name = id,
            notifications = listOf(notification),
            messages = notification.messages,
        )
    }

    private companion object {
        const val DEFAULT_COLOR = 0xFF602C00.toInt()
        const val ANDROID_COLOR = 0xFF005BBB.toInt()
    }
}
