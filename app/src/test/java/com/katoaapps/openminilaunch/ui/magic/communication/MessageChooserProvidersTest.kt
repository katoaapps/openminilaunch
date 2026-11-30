package com.katoaapps.openminilaunch.ui.magic.communication

import com.katoaapps.openminilaunch.features.messaging.MessagingProviderOption
import com.katoaapps.openminilaunch.features.messaging.MessagingSupportTier

import org.junit.Assert.assertEquals
import org.junit.Test

class MessageChooserProvidersTest {
    @Test fun systemAndInstalledDestinationsAppearBeforeDownloads() {
        val options = listOf(
            provider(id = "missing", label = "Alpha", installed = false),
            provider(
                id = "installed",
                label = "Zulu",
                installed = true,
                supportTier = MessagingSupportTier.RECIPIENT_IN_APP,
            ),
            provider(id = "system", label = "Messages", installed = true, systemDefault = true),
        )

        assertEquals(
            listOf("system", "installed", "missing"),
            orderedMessageChooserProviders(options).map(MessagingProviderOption::id),
        )
    }

    @Test fun installedRequestedDestinationRemainsSelected() {
        val options = listOf(
            provider(id = "system", label = "Messages", installed = true, systemDefault = true),
            provider(id = "preferred", label = "Preferred", installed = true),
        )

        assertEquals(
            "preferred",
            availableMessageChooserProviderId(options, requestedProviderId = "preferred"),
        )
    }

    @Test fun unavailableRequestedDestinationFallsBackToSystem() {
        val options = listOf(
            provider(id = "preferred", label = "Preferred", installed = false),
            provider(id = "system", label = "Messages", installed = true, systemDefault = true),
        )

        assertEquals(
            "system",
            availableMessageChooserProviderId(options, requestedProviderId = "preferred"),
        )
    }

    private fun provider(
        id: String,
        label: String,
        installed: Boolean,
        systemDefault: Boolean = false,
        supportTier: MessagingSupportTier = MessagingSupportTier.CONTACT_AND_DRAFT,
    ) = MessagingProviderOption(
        id = id,
        label = label,
        preferencePackageName = if (systemDefault) null else "com.example.$id",
        installedPackageName = "com.example.$id".takeIf { installed },
        supportTier = supportTier,
        bundledIconRes = null,
        installed = installed,
        systemDefault = systemDefault,
    )
}
