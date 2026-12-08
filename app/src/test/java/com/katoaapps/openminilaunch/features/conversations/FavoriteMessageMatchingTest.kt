package com.katoaapps.openminilaunch.features.conversations

import com.katoaapps.openminilaunch.features.demo.DemoConversationState
import com.katoaapps.openminilaunch.features.demo.DemoFavoriteData
import com.katoaapps.openminilaunch.features.demo.DemoScenario
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreference
import com.katoaapps.openminilaunch.model.AndroidContactPhone
import com.katoaapps.openminilaunch.model.FavoriteAndroidContact
import com.katoaapps.openminilaunch.model.FavoriteContactId
import com.katoaapps.openminilaunch.model.ProviderAddressType
import org.junit.Assert.assertEquals
import org.junit.Test

class FavoriteMessageMatchingTest {
    @Test
    fun demoFavoritesMatchDemoMessagesWithoutDeviceContacts() {
        val messages = ConversationNotificationStore.groupConversations(
            sourceNotifications = DemoConversationData.notifications(
                now = 1_000_000L,
                scenario = DemoScenario.PET_MINK,
                state = DemoConversationState.ONE_FAVORITE,
            ),
            replies = emptyList(),
        )

        val matches = matchDemoFavoriteMessages(
            messages = messages,
            orderedFavorites = DemoFavoriteData.contacts(DemoScenario.PET_MINK),
        )

        assertEquals(1, matches.size)
        assertEquals("May Wong", messages.single().name)
    }

    @Test
    fun exactFavoriteOrderOverridesMessageRecency() {
        val high = androidFavorite("high")
        val low = androidFavorite("low")
        val messages = listOf(
            message("mail", 400L),
            message("low", 300L),
            message("high", 100L),
        )
        val matches = matchFavoriteMessages(
            favoriteIdByMessageId = mapOf(
                "low" to low.id,
                "high" to high.id,
            ),
            orderedFavorites = listOf(high, low),
        )

        assertEquals(
            listOf("high", "low", "mail"),
            prioritizeFavoriteMessages(messages, matches).map(NotificationConversation::id),
        )
    }

    @Test
    fun messageWithoutAnExactFavoriteMatchKeepsItsExistingPosition() {
        val messages = listOf(message("newer", 200L), message("older", 100L))

        assertEquals(messages, prioritizeFavoriteMessages(messages, emptyMap()))
    }

    @Test
    fun favoriteIdsOutsideTheVisibleFavoritesListAreIgnored() {
        assertEquals(
            emptyMap<String, FavoriteMessageMatch>(),
            matchFavoriteMessages(
                favoriteIdByMessageId = mapOf(
                    "message" to FavoriteContactId.Integrated("not-visible"),
                ),
                orderedFavorites = listOf(androidFavorite("visible")),
            ),
        )
    }

    @Test
    fun androidFavoriteMatchesItsNumberOnlyInsideItsSelectedProvider() {
        val favorite = androidFavorite("kelsey", phone = "12225550101")
        val phoneHint = requireNotNull(
            providerAddressIdentityHint(ProviderAddressType.PHONE, "+1 (222) 555-0101"),
        )
        val systemMessage = message(
            id = "system-kelsey",
            timestamp = 200L,
            packageName = "messages.app",
            identityHints = setOf(phoneHint),
        )
        val whatsappMessage = message(
            id = "whatsapp-kelsey",
            timestamp = 100L,
            packageName = "whatsapp.app",
            identityHints = setOf(phoneHint),
        )
        val preference = { _: FavoriteContactId ->
            SmartComposeRoutePreference.SystemMessages
        }

        assertEquals(
            favorite.id,
            matchingProviderScopedAndroidFavoriteId(
                message = systemMessage,
                orderedFavorites = listOf(favorite),
                defaultSmsPackage = "messages.app",
                preferenceForFavorite = preference,
            ),
        )
        assertEquals(
            null,
            matchingProviderScopedAndroidFavoriteId(
                message = whatsappMessage,
                orderedFavorites = listOf(favorite),
                defaultSmsPackage = "messages.app",
                preferenceForFavorite = preference,
            ),
        )
    }

    private fun androidFavorite(
        lookupKey: String,
        phone: String? = null,
    ) = FavoriteAndroidContact(
        id = FavoriteContactId.Android(lookupKey),
        contactUri = "content://contacts/$lookupKey",
        displayName = lookupKey,
        photoUri = null,
        organization = null,
        phones = phone?.let { number ->
            listOf(
                AndroidContactPhone(
                    rawNumber = number,
                    normalizedNumber = number,
                    label = "Mobile",
                    isPrimary = true,
                    isSuperPrimary = true,
                ),
            )
        }.orEmpty(),
    )

    private fun message(
        id: String,
        timestamp: Long,
        packageName: String = "chat.app",
        identityHints: Set<String> = emptySet(),
    ): NotificationConversation {
        val notification = ConversationNotification(
            key = "key:$id",
            conversationId = id,
            conversationName = id,
            packageName = packageName,
            appName = "Chat",
            postedAt = timestamp,
            isDismissible = true,
            messages = emptyList(),
            contentIntent = null,
            replyAction = null,
            identityHints = identityHints,
        )
        return NotificationConversation(
            id = id,
            name = id,
            notifications = listOf(notification),
            messages = emptyList(),
        )
    }
}
