package com.katoaapps.openminilaunch.ui.magic.communication

import com.katoaapps.openminilaunch.features.messaging.MessageDraft
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreference
import com.katoaapps.openminilaunch.model.CommunicationRecipient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class AutomaticMessageFallbackTest {
    private val draft = MessageDraft(
        recipient = CommunicationRecipient(
            address = "+12225550101",
            displayName = "Kelsey",
            detail = "Mobile",
        ),
        body = "Hello",
    )

    @Test fun favoriteSystemMessagesDoesNotFallBackToLauncherProvider() {
        assertSame(
            AutomaticAddressMessageFallback.DirectSystemMessage,
            automaticAddressMessageFallback(
                draft = draft,
                providerPackageOverride = null,
                resolvedPreference = SmartComposeRoutePreference.SystemMessages,
            ),
        )
    }

    @Test fun favoriteIntegrationStaysSelectedDuringFallback() {
        val preference = SmartComposeRoutePreference.fromLegacyPackage("org.telegram.messenger")
        val fallback = automaticAddressMessageFallback(
            draft = draft,
            providerPackageOverride = null,
            resolvedPreference = preference,
        ) as AutomaticAddressMessageFallback.ProviderDraft

        assertEquals("org.telegram.messenger", fallback.draft.conversationPackage)
        assertEquals(true, fallback.draft.providerRouteOverridden)
    }

    @Test fun expiredExactHandleKeepsTheCandidateProvider() {
        val fallback = automaticAddressMessageFallback(
            draft = draft,
            providerPackageOverride = "com.whatsapp",
            resolvedPreference = SmartComposeRoutePreference.SystemMessages,
        ) as AutomaticAddressMessageFallback.ProviderDraft

        assertEquals("com.whatsapp", fallback.draft.conversationPackage)
        assertEquals(true, fallback.draft.providerRouteOverridden)
    }
}
