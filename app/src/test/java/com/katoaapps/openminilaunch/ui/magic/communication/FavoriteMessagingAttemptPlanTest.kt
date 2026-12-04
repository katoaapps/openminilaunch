package com.katoaapps.openminilaunch.ui.magic.communication

import com.katoaapps.openminilaunch.features.messaging.MessageDraft
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreferenceTarget
import com.katoaapps.openminilaunch.model.CommunicationRecipient
import com.katoaapps.openminilaunch.model.FavoriteMessagingClient
import com.katoaapps.openminilaunch.model.FavoriteMessagingClientMapping
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class FavoriteMessagingAttemptPlanTest {
    private val recipient = CommunicationRecipient(
        address = "+15551234567",
        displayName = "Kelsey",
        detail = "Mobile",
        contactLookupKey = "kelsey",
        favoriteEndpointFingerprint = "endpoint",
    )

    @Test
    fun noLinkedClientsKeepsGlobalRouting() {
        val attempt = addressAttempt()

        assertSame(
            FavoriteMessagingAttemptPlan.Passthrough,
            planFavoriteMessagingAttempt(attempt, FavoriteMessagingClientMapping()),
        )
    }

    @Test
    fun severalLinkedClientsWithoutPreferenceRequireChoice() {
        val clients = listOf(messagesApp(), discordShortcut())
        val mapping = FavoriteMessagingClientMapping(clients, preferredClientKey = null)

        val plan = planFavoriteMessagingAttempt(addressAttempt(), mapping)

        assertTrue(plan is FavoriteMessagingAttemptPlan.Choose)
        assertEquals(clients, (plan as FavoriteMessagingAttemptPlan.Choose).clients)
    }

    @Test
    fun preferredShortcutBecomesExactConversationAttempt() {
        val shortcut = discordShortcut()
        val mapping = FavoriteMessagingClientMapping(listOf(shortcut), shortcut.key)

        val plan = planFavoriteMessagingAttempt(addressAttempt(), mapping)

        val conversation = (plan as FavoriteMessagingAttemptPlan.Use).attempt
            as AutomaticMessageAttempt.Conversation
        assertEquals(shortcut.shortcutId, conversation.draft.shortcut.shortcutId)
        assertEquals(recipient, conversation.draft.fallbackRecipient)
    }

    @Test
    fun explicitClientSelectionDoesNotReopenLinkedClientChooser() {
        val clients = listOf(messagesApp(), discordShortcut())
        val mapping = FavoriteMessagingClientMapping(clients, preferredClientKey = null)
        val explicit = addressAttempt().forClient(messagesApp()) as AutomaticMessageAttempt.Address

        val plan = planFavoriteMessagingAttempt(explicit, mapping)

        assertEquals(explicit, (plan as FavoriteMessagingAttemptPlan.Use).attempt)
        assertEquals(0L, explicit.draft.conversationUserSerial)
    }

    private fun addressAttempt() = AutomaticMessageAttempt.Address(
        MessageDraft(recipient = recipient, body = "hello"),
    )

    private fun messagesApp() = FavoriteMessagingClient.App(
        integrationId = "system-sms",
        packageName = "com.google.android.apps.messaging",
        label = "Messages",
        userSerial = 0L,
    )

    private fun discordShortcut() = FavoriteMessagingClient.Shortcut(
        packageName = "com.discord",
        shortcutId = "general",
        userSerial = 10L,
        workProfile = false,
        label = "#general",
        preferenceTarget = SmartComposeRoutePreferenceTarget(
            integrationId = "discord",
            packageName = "com.discord",
            userSerial = 10L,
            providerConversationFingerprint = "conversation",
        ),
    )
}
