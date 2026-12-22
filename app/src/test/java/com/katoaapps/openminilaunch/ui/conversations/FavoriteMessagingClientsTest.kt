package com.katoaapps.openminilaunch.ui.conversations

import android.content.ComponentName
import com.katoaapps.openminilaunch.features.messaging.MessagingProviderOption
import com.katoaapps.openminilaunch.features.messaging.MessagingSupportTier
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreferenceTarget
import com.katoaapps.openminilaunch.model.FavoriteMessagingClient
import com.katoaapps.openminilaunch.model.FavoriteMessagingClientMapping
import com.katoaapps.openminilaunch.model.LauncherAppTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FavoriteMessagingClientsTest {
    @Test fun providerCreatesOneExactClientForEachInstalledProfile() {
        val option = MessagingProviderOption(
            id = "whatsapp",
            label = "WhatsApp",
            preferencePackageName = "com.whatsapp",
            installedPackageName = "com.whatsapp",
            supportTier = MessagingSupportTier.CONTACT_AND_DRAFT,
            bundledIconRes = null,
            installed = true,
        )
        val clients = option.toFavoriteMessagingAppClients(
            listOf(
                app(serial = 0L, work = false),
                app(serial = 10L, work = true),
            ),
        )

        assertEquals(listOf(0L, 10L), clients.map { it.userSerial })
        assertFalse(clients.first().workProfile)
        assertTrue(clients.last().workProfile)
        assertEquals(2, clients.map { it.key }.toSet().size)
    }

    @Test fun preferredPickerCandidatesStartWithLinkedClientsAndAvoidDuplicates() {
        val messages = messagingClient("messages", "com.example.messages", 0L)
        val whatsappPersonal = messagingClient("whatsapp", "com.whatsapp", 0L)
        val whatsappWork = messagingClient("whatsapp", "com.whatsapp", 10L, work = true)
        val discord = shortcutClient("chat")
        val mapping = FavoriteMessagingClientMapping(
            linkedClients = listOf(messages, discord),
            preferredClientKey = discord.key,
        )

        val candidates = preferredMessagingClientCandidates(
            mapping = mapping,
            appClients = listOf(messages, whatsappPersonal, whatsappWork),
        )

        assertEquals(
            listOf(messages.key, discord.key, whatsappPersonal.key, whatsappWork.key),
            candidates.map(FavoriteMessagingClient::key),
        )
    }

    @Test fun preferredPickerCandidatesExposeInstalledAppsForUnconfiguredContact() {
        val messages = messagingClient("messages", "com.example.messages", 0L)
        val whatsapp = messagingClient("whatsapp", "com.whatsapp", 0L)

        val candidates = preferredMessagingClientCandidates(
            mapping = FavoriteMessagingClientMapping(),
            appClients = listOf(messages, whatsapp),
        )

        assertEquals(listOf(messages, whatsapp), candidates)
    }

    private fun app(serial: Long, work: Boolean) = LauncherAppTarget(
        label = "WhatsApp",
        packageName = "com.whatsapp",
        componentName = ComponentName("com.whatsapp", "com.whatsapp.Main"),
        userSerial = serial,
        isWorkProfile = work,
        selectionKey = "app:$serial:com.whatsapp/.Main",
    )

    private fun messagingClient(
        id: String,
        packageName: String,
        serial: Long,
        work: Boolean = false,
    ) = FavoriteMessagingClient.App(
        integrationId = id,
        packageName = packageName,
        label = id,
        userSerial = serial,
        workProfile = work,
    )

    private fun shortcutClient(id: String) = FavoriteMessagingClient.Shortcut(
        packageName = "com.example.discord",
        shortcutId = id,
        userSerial = 0L,
        workProfile = false,
        label = id,
        preferenceTarget = SmartComposeRoutePreferenceTarget(
            integrationId = "discord",
            packageName = "com.example.discord",
            userSerial = 0L,
            providerConversationFingerprint = "conversation-$id",
        ),
    )
}
