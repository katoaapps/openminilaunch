package com.katoaapps.openminilaunch.ui.conversations

import com.katoaapps.openminilaunch.features.messaging.MessagingProviderOption
import com.katoaapps.openminilaunch.features.messaging.MessagingSupportTier
import org.junit.Assert.assertEquals
import org.junit.Test

class ConversationShortcutAppsDialogTest {
    @Test fun unavailableProvidersStayAfterInstalledProvidersEvenWithAStaleSelection() {
        val selectedInstalled = publisher("chat.selected", 1L)
        val selectedUnavailable = publisher("chat.selected.missing", 1L)
        val installed = publisher("chat.installed", 1L)
        val unavailable = publisher("chat.missing", 1L)
        val publishers = listOf(unavailable, installed, selectedUnavailable, selectedInstalled)

        val sorted = publishers.sortedForAppPicker(
            selectedProviderKeys = setOf(
                selectedInstalled.providerKey,
                selectedUnavailable.providerKey,
            ),
            installedProviderKeys = setOf(
                selectedInstalled.providerKey,
                installed.providerKey,
            ),
            appLabel = { packageName -> packageName },
        )

        assertEquals(
            listOf(selectedInstalled, installed, unavailable, selectedUnavailable),
            sorted,
        )
    }

    @Test fun unavailableCatalogProvidersStillAppearInThePicker() {
        val currentPublisher = publisher("chat.installed", 7L)
        val unavailableProvider = MessagingProviderOption(
            id = "missing",
            label = "Missing Chat",
            preferencePackageName = "chat.missing",
            installedPackageName = null,
            supportTier = MessagingSupportTier.CONDITIONAL,
            bundledIconRes = null,
            installed = false,
        )

        val presented = conversationShortcutPickerPublishers(
            publishers = listOf(currentPublisher),
            providerOptions = listOf(unavailableProvider),
            personalUserSerial = 7L,
        )

        assertEquals(
            listOf("chat.installed", "chat.missing"),
            presented.map(ConversationShortcutPublisher::packageName),
        )
    }

    private fun publisher(packageName: String, userSerial: Long) =
        ConversationShortcutPublisher(
            packageName = packageName,
            userSerial = userSerial,
            workProfile = false,
            shortcuts = emptyList(),
        )
}
