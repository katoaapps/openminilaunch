package com.katoaapps.openminilaunch.features.conversations

import com.katoaapps.openminilaunch.model.FavoriteContactId

internal data class FavoriteConversationAttention(
    val favoriteId: FavoriteContactId,
    val conversationId: String,
    val colorArgb: Int,
)

private data class RankedFavoriteAttention(
    val favoriteRank: Int,
    val attention: FavoriteConversationAttention,
)

/**
 * Produces one pending attention state per exact favorite/message match. Identity resolution happens
 * before this function so the Home indicator cannot create its own cross-provider correlation.
 */
internal fun pendingFavoriteConversationAttention(
    messages: List<NotificationConversation>,
    matches: Map<String, FavoriteMessageMatch>,
    defaultColorArgb: Int,
    acknowledgedThrough: (String) -> Long,
    colorFor: (FavoriteContactId) -> Int?,
): List<FavoriteConversationAttention> {
    val messagesById = messages.associateBy(NotificationConversation::id)
    return matches.entries
        .groupBy { entry -> entry.value.favoriteId }
        .mapNotNull { (favoriteId, messageMatches) ->
            val latestUnreadMessage = messageMatches.asSequence()
                .mapNotNull { entry -> messagesById[entry.key] }
                .filter { message ->
                    shouldShowConversationAttention(
                        latestActivityAt = conversationActivityAt(message),
                        acknowledgedThrough = acknowledgedThrough(message.id),
                    )
                }
                .maxByOrNull(::conversationActivityAt)
                ?: return@mapNotNull null
            RankedFavoriteAttention(
                favoriteRank = messageMatches.minOf { entry -> entry.value.favoriteRank },
                attention = FavoriteConversationAttention(
                    favoriteId = favoriteId,
                    conversationId = latestUnreadMessage.id,
                    colorArgb = colorFor(favoriteId) ?: defaultColorArgb,
                ),
            )
        }
        .sortedBy(RankedFavoriteAttention::favoriteRank)
        .map(RankedFavoriteAttention::attention)
}
