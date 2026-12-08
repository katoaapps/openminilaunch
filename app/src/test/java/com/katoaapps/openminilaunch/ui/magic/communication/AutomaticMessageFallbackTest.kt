package com.katoaapps.openminilaunch.ui.magic.communication

import com.katoaapps.openminilaunch.features.messaging.MessageDraft
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreference
import com.katoaapps.openminilaunch.model.CommunicationRecipient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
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
                allowDirectSms = true,
            ),
        )
    }

    @Test fun favoriteIntegrationStaysSelectedDuringFallback() {
        val preference = SmartComposeRoutePreference.fromLegacyPackage("org.telegram.messenger")
        val fallback = automaticAddressMessageFallback(
            draft = draft,
            providerPackageOverride = null,
            resolvedPreference = preference,
            allowDirectSms = false,
        ) as AutomaticAddressMessageFallback.ProviderDraft

        assertEquals("org.telegram.messenger", fallback.draft.conversationPackage)
        assertEquals(true, fallback.draft.providerRouteOverridden)
    }

    @Test fun expiredExactHandleKeepsTheCandidateProvider() {
        val fallback = automaticAddressMessageFallback(
            draft = draft,
            providerPackageOverride = "com.whatsapp",
            resolvedPreference = SmartComposeRoutePreference.SystemMessages,
            allowDirectSms = false,
        ) as AutomaticAddressMessageFallback.ProviderDraft

        assertEquals("com.whatsapp", fallback.draft.conversationPackage)
        assertEquals(true, fallback.draft.providerRouteOverridden)
    }

    @Test fun systemMessagesOpensDraftWhenItIsNotTheGlobalAutomaticClient() {
        val fallback = automaticAddressMessageFallback(
            draft = draft,
            providerPackageOverride = null,
            resolvedPreference = SmartComposeRoutePreference.SystemMessages,
            allowDirectSms = false,
        ) as AutomaticAddressMessageFallback.ProviderDraft

        assertEquals(null, fallback.draft.conversationPackage)
        assertEquals(true, fallback.draft.providerRouteOverridden)
    }

    @Test fun exactLinkedAppCanSendSmsOnlyWhileItIsTheDefaultSmsPackage() {
        val messages = SmartComposeRoutePreference.fromLegacyPackage(
            "com.google.android.apps.messaging",
        )

        assertEquals(
            true,
            allowsDirectCarrierSms(
                resolvedPreference = messages,
                defaultSmsPackage = "com.google.android.apps.messaging",
                personalUserSerial = 0L,
                sendAutomatically = true,
            ),
        )
        assertEquals(
            false,
            allowsDirectCarrierSms(
                resolvedPreference = messages,
                defaultSmsPackage = "com.samsung.android.messaging",
                personalUserSerial = 0L,
                sendAutomatically = true,
            ),
        )
    }

    @Test fun directSmsRequiresAutomaticSending() {
        assertEquals(
            false,
            allowsDirectCarrierSms(
                resolvedPreference = SmartComposeRoutePreference.SystemMessages,
                defaultSmsPackage = "com.google.android.apps.messaging",
                personalUserSerial = 0L,
                sendAutomatically = false,
            ),
        )
    }

    @Test fun workProfileCopyOfDefaultSmsPackageCannotUseCarrierSms() {
        val workMessages = SmartComposeRoutePreference.Integration(
            com.katoaapps.openminilaunch.features.messaging.smartcompose
                .SmartComposeRoutePreferenceTarget(
                    integrationId = "system_sms",
                    packageName = "com.google.android.apps.messaging",
                    userSerial = 10L,
                ),
        )

        assertEquals(
            false,
            allowsDirectCarrierSms(
                resolvedPreference = workMessages,
                defaultSmsPackage = "com.google.android.apps.messaging",
                personalUserSerial = 0L,
                sendAutomatically = true,
            ),
        )
    }

    @Test fun unavailableSmartComposeRouteFallsThroughToAutomaticSystemSms() {
        assertFalse(
            shouldShowAutomaticMessageRecovery(
                reason = AutomaticMessageRouteFallbackReason.SAVED_ROUTE_UNAVAILABLE,
                draft = draft,
                resolvedPreference = SmartComposeRoutePreference.SystemMessages,
                defaultSmsPackage = "com.google.android.apps.messaging",
                personalUserSerial = 0L,
                sendAutomatically = true,
            ),
        )
    }

    @Test fun routeLookupFailureFallsThroughToAutomaticSystemSms() {
        assertFalse(
            shouldShowAutomaticMessageRecovery(
                reason = AutomaticMessageRouteFallbackReason.ROUTE_LOOKUP_FAILED,
                draft = draft,
                resolvedPreference = SmartComposeRoutePreference.SystemMessages,
                defaultSmsPackage = "com.google.android.apps.messaging",
                personalUserSerial = 0L,
                sendAutomatically = true,
            ),
        )
    }

    @Test fun recoveryStillAppearsWhenAutomaticSmsIsOff() {
        assertTrue(
            shouldShowAutomaticMessageRecovery(
                reason = AutomaticMessageRouteFallbackReason.SAVED_ROUTE_UNAVAILABLE,
                draft = draft,
                resolvedPreference = SmartComposeRoutePreference.SystemMessages,
                defaultSmsPackage = "com.google.android.apps.messaging",
                personalUserSerial = 0L,
                sendAutomatically = false,
            ),
        )
    }

    @Test fun invalidRecipientStillRequiresRecoveryInsteadOfDirectSms() {
        assertTrue(
            shouldShowAutomaticMessageRecovery(
                reason = AutomaticMessageRouteFallbackReason.INVALID_RECIPIENT,
                draft = draft,
                resolvedPreference = SmartComposeRoutePreference.SystemMessages,
                defaultSmsPackage = "com.google.android.apps.messaging",
                personalUserSerial = 0L,
                sendAutomatically = true,
            ),
        )
    }
}
