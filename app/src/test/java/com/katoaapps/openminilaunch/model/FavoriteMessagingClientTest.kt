package com.katoaapps.openminilaunch.model

import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreferenceTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FavoriteMessagingClientTest {
    @Test fun soleLinkedClientBecomesPreferred() {
        val messages = appClient("messages", "com.example.messages")

        val mapping = FavoriteMessagingClientMapping().toggle(messages)

        assertEquals(listOf(messages), mapping.linkedClients)
        assertEquals(messages, mapping.preferredClient)
    }

    @Test fun addingShortcutRetainsExistingAppPreference() {
        val messages = appClient("messages", "com.example.messages")
        val discord = shortcutClient("discord")

        val mapping = FavoriteMessagingClientMapping()
            .toggle(messages)
            .toggle(discord)

        assertEquals(messages, mapping.preferredClient)
        assertEquals(listOf(discord), mapping.linkedShortcutClients)
    }

    @Test fun removingPreferredWithSeveralRemainingRequiresChoice() {
        val messages = appClient("messages", "com.example.messages")
        val whatsapp = shortcutClient("whatsapp", packageName = "com.example.whatsapp")
        val discord = shortcutClient("discord")
        val mapping = FavoriteMessagingClientMapping(
            linkedClients = listOf(messages, whatsapp, discord),
            preferredClientKey = messages.key,
        )

        val updated = mapping.toggle(messages)

        assertEquals(listOf(whatsapp, discord), updated.linkedClients)
        assertNull(updated.preferredClient)
    }

    @Test fun replacingShortcutInOneAppProfilePreservesPreference() {
        val first = shortcutClient("first")
        val second = shortcutClient("second")
        val mapping = FavoriteMessagingClientMapping().toggle(first)

        val updated = mapping.toggle(second)

        assertEquals(listOf(second), updated.linkedClients)
        assertEquals(second, updated.preferredClient)
    }

    @Test fun selectingWorkCopyReplacesPersonalAppProvider() {
        val personal = appClient("whatsapp", "com.whatsapp")
        val work = personal.copy(userSerial = 10L, workProfile = true)

        val mapping = FavoriteMessagingClientMapping()
            .toggle(personal)
            .toggle(work)

        assertEquals(listOf(work), mapping.linkedClients)
        assertEquals(work, mapping.preferredClient)
    }

    @Test fun selectingAnotherAppTransfersAppPreference() {
        val messages = appClient("messages", "com.example.messages")
        val whatsapp = appClient("whatsapp", "com.example.whatsapp")

        val mapping = FavoriteMessagingClientMapping()
            .toggle(messages)
            .toggle(whatsapp)

        assertEquals(listOf(whatsapp), mapping.linkedClients)
        assertEquals(whatsapp, mapping.preferredClient)
    }

    @Test fun persistedMultiAppDraftKeepsPreferredAppAndShortcuts() {
        val messages = appClient("messages", "com.example.messages")
        val whatsapp = appClient("whatsapp", "com.example.whatsapp")
        val discord = shortcutClient("discord")

        val mapping = FavoriteMessagingClientMapping.fromPersisted(
            clients = listOf(messages, whatsapp, discord),
            preferredClientKey = whatsapp.key,
        )

        assertEquals(listOf(whatsapp, discord), mapping.linkedClients)
        assertEquals(whatsapp, mapping.preferredClient)
    }

    @Test fun selectingAvailableAppLinksAndPrefersIt() {
        val messages = appClient("messages", "com.example.messages")

        val mapping = FavoriteMessagingClientMapping().selectPreferred(messages)

        assertEquals(listOf(messages), mapping.linkedClients)
        assertEquals(messages, mapping.preferredClient)
    }

    @Test fun selectingAnotherAvailableAppReplacesOnlyTheAppOverride() {
        val messages = appClient("messages", "com.example.messages")
        val whatsapp = appClient("whatsapp", "com.example.whatsapp")
        val discord = shortcutClient("discord")
        val mapping = FavoriteMessagingClientMapping(
            linkedClients = listOf(messages, discord),
            preferredClientKey = discord.key,
        )

        val updated = mapping.selectPreferred(whatsapp)

        assertEquals(listOf(discord, whatsapp), updated.linkedClients)
        assertEquals(whatsapp, updated.preferredClient)
    }

    @Test fun askEveryTimeKeepsClientsAndClearsPreference() {
        val messages = appClient("messages", "com.example.messages")
        val discord = shortcutClient("discord")
        val mapping = FavoriteMessagingClientMapping(
            linkedClients = listOf(messages, discord),
            preferredClientKey = messages.key,
        )

        val updated = mapping.askEveryTime()

        assertEquals(listOf(messages, discord), updated.linkedClients)
        assertNull(updated.preferredClient)
    }

    @Test fun askEveryTimeDoesNotBreakSingleClientAutoPreference() {
        val discord = shortcutClient("discord")
        val mapping = FavoriteMessagingClientMapping().selectPreferred(discord)

        val updated = mapping.askEveryTime()

        assertEquals(discord, updated.preferredClient)
    }

    @Test fun removingAppOverrideReturnsEmptyMappingToGlobalSetting() {
        val messages = appClient("messages", "com.example.messages")
        val mapping = FavoriteMessagingClientMapping().selectPreferred(messages)

        val updated = mapping.withoutAppClient()

        assertEquals(emptyList<FavoriteMessagingClient>(), updated.linkedClients)
        assertNull(updated.preferredClient)
    }

    @Test fun removingPreferredAppAutoPrefersTheOnlyRemainingShortcut() {
        val messages = appClient("messages", "com.example.messages")
        val discord = shortcutClient("discord")
        val mapping = FavoriteMessagingClientMapping(
            linkedClients = listOf(messages, discord),
            preferredClientKey = messages.key,
        )

        val updated = mapping.withoutAppClient()

        assertEquals(listOf(discord), updated.linkedClients)
        assertEquals(discord, updated.preferredClient)
    }

    private fun appClient(id: String, packageName: String) = FavoriteMessagingClient.App(
        integrationId = id,
        packageName = packageName,
        label = id,
        userSerial = 0L,
    )

    private fun shortcutClient(
        id: String,
        packageName: String = "com.example.discord",
    ) = FavoriteMessagingClient.Shortcut(
        packageName = packageName,
        shortcutId = id,
        userSerial = 10L,
        workProfile = false,
        label = id,
        preferenceTarget = SmartComposeRoutePreferenceTarget(
            integrationId = "discord",
            packageName = packageName,
            userSerial = 10L,
            providerConversationFingerprint = "conversation-$id",
        ),
    )
}
