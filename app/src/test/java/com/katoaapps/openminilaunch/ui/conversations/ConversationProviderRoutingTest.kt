package com.katoaapps.openminilaunch.ui.conversations

import com.katoaapps.openminilaunch.features.conversations.ConversationProviderKey
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreference
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreferenceTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ConversationProviderRoutingTest {
    private val messagesKey = ConversationProviderKey("messages.app", 0L, "messages-thread")
    private val whatsappKey = ConversationProviderKey("whatsapp.app", 0L, "whatsapp-thread")
    private val messagesPreference = exactPreference("messages.app", "messages-fingerprint")
    private val whatsappPreference = exactPreference("whatsapp.app", "whatsapp-fingerprint")

    @Test
    fun oneProviderIsSelectedWithoutPrompting() {
        assertEquals(
            messagesKey,
            preferredConversationProvider(
                candidates = listOf(candidate(messagesKey, messagesPreference)),
                favoritePreference = null,
                preferredMessagingPackage = null,
                defaultMessagingPackage = "messages.app",
            ),
        )
    }

    @Test
    fun exactFavoritePreferenceWinsAcrossMultipleProviders() {
        assertEquals(
            whatsappKey,
            preferredConversationProvider(
                candidates = listOf(
                    candidate(messagesKey, messagesPreference),
                    candidate(whatsappKey, whatsappPreference),
                ),
                favoritePreference = whatsappPreference,
                preferredMessagingPackage = "messages.app",
                defaultMessagingPackage = "messages.app",
            ),
        )
    }

    @Test
    fun uniqueLauncherProviderIsUsedWhenFavoriteHasNoExactChoice() {
        assertEquals(
            messagesKey,
            preferredConversationProvider(
                candidates = listOf(
                    candidate(messagesKey, messagesPreference),
                    candidate(whatsappKey, whatsappPreference),
                ),
                favoritePreference = SmartComposeRoutePreference.Inherit,
                preferredMessagingPackage = "messages.app",
                defaultMessagingPackage = "messages.app",
            ),
        )
    }

    @Test
    fun ambiguousProvidersRequireAnExplicitChoice() {
        assertNull(
            preferredConversationProvider(
                candidates = listOf(
                    candidate(messagesKey, messagesPreference),
                    candidate(whatsappKey, whatsappPreference),
                ),
                favoritePreference = SmartComposeRoutePreference.Inherit,
                preferredMessagingPackage = null,
                defaultMessagingPackage = "messages.app",
            ),
        )
    }

    @Test
    fun preferredPackageDoesNotGuessBetweenPersonalAndWorkProfiles() {
        val workKey = ConversationProviderKey("messages.app", 10L, "work-thread")

        assertNull(
            preferredConversationProvider(
                candidates = listOf(
                    candidate(messagesKey, messagesPreference),
                    candidate(workKey, exactPreference("messages.app", "work-fingerprint")),
                ),
                favoritePreference = SmartComposeRoutePreference.Inherit,
                preferredMessagingPackage = "messages.app",
                defaultMessagingPackage = "messages.app",
            ),
        )
    }

    @Test
    fun systemMessagesFavoriteOverridesTheLauncherProvider() {
        assertEquals(
            messagesKey,
            preferredConversationProvider(
                candidates = listOf(
                    candidate(messagesKey, messagesPreference),
                    candidate(whatsappKey, whatsappPreference),
                ),
                favoritePreference = SmartComposeRoutePreference.SystemMessages,
                preferredMessagingPackage = "whatsapp.app",
                defaultMessagingPackage = "messages.app",
            ),
        )
    }

    @Test
    fun unavailableExactFavoriteDoesNotFallThroughToAnotherProfile() {
        val workKey = ConversationProviderKey("messages.app", 10L, "work-thread")

        assertNull(
            preferredConversationProvider(
                candidates = listOf(
                    candidate(workKey, exactPreference("messages.app", "work-fingerprint")),
                    candidate(whatsappKey, whatsappPreference),
                ),
                favoritePreference = messagesPreference,
                preferredMessagingPackage = "messages.app",
                defaultMessagingPackage = "messages.app",
            ),
        )
    }

    private fun candidate(
        key: ConversationProviderKey,
        preference: SmartComposeRoutePreference.Integration,
    ) = ConversationProviderCandidate(key, key.packageName, preference)

    private fun exactPreference(
        packageName: String,
        conversationFingerprint: String,
    ) = SmartComposeRoutePreference.Integration(
        SmartComposeRoutePreferenceTarget(
            integrationId = "test",
            packageName = packageName,
            userSerial = 0L,
            providerConversationFingerprint = conversationFingerprint,
        ),
    )
}
