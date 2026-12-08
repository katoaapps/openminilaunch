package com.katoaapps.openminilaunch.features.messaging.smartcompose

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartComposeRouteIdentityTest {
    @Test fun samePersonAcrossProvidersProducesSiblingRoutes() {
        val messages = route(
            integrationId = "system_sms",
            packageName = "com.google.android.apps.messaging",
        )
        val whatsapp = route(integrationId = "whatsapp", packageName = "com.whatsapp")

        assertNotEquals(messages, whatsapp)
        assertEquals(messages.minkRecipientFingerprint, whatsapp.minkRecipientFingerprint)
        assertEquals(messages.endpointFingerprint, whatsapp.endpointFingerprint)
    }

    @Test fun workAndPersonalCopiesOfOneProviderCannotCollide() {
        assertNotEquals(route(userSerial = 0), route(userSerial = 17))
    }

    @Test fun distinctRecipientsCannotCollideEvenWhenTheUiUsesTheSameDisplayName() {
        assertNotEquals(
            createRoute(minkRecipientFingerprint = "contact-a"),
            createRoute(minkRecipientFingerprint = "contact-b"),
        )
    }

    @Test fun providerAccountsAndConversationsCannotCollide() {
        assertNotEquals(
            route(providerAccountFingerprint = "account-a"),
            route(providerAccountFingerprint = "account-b"),
        )
        assertNotEquals(
            route(providerConversationFingerprint = "thread-a"),
            route(providerConversationFingerprint = "thread-b"),
        )
    }

    @Test fun keyTrimsOpaqueIdsButPreservesPackageCase() {
        val route = requireNotNull(
            SmartComposeRouteKey.create(
                minkRecipientFingerprint = " contact-hash ",
                integrationId = " WhatsApp ",
                packageName = " com.enflick.android.TextNow ",
                userSerial = 0,
                providerAccountFingerprint = " account-hash ",
                providerConversationFingerprint = " shortcut-hash ",
                endpointFingerprint = " phone-hash ",
            ),
        )

        assertEquals("contact-hash", route.minkRecipientFingerprint)
        assertEquals("whatsapp", route.integrationId)
        assertEquals("com.enflick.android.TextNow", route.packageName)
        assertEquals("account-hash", route.providerAccountFingerprint)
        assertEquals("shortcut-hash", route.providerConversationFingerprint)
        assertEquals("phone-hash", route.endpointFingerprint)
    }

    @Test fun incompleteOrInvalidExecutableKeysAreRejected() {
        assertNull(createRoute(minkRecipientFingerprint = " "))
        assertNull(createRoute(providerConversationFingerprint = ""))
        assertNull(createRoute(userSerial = -1))
    }

    @Test fun automaticSendEligibilityRequiresStrongOrExplicitEvidence() {
        assertTrue(
            SmartComposeRouteIdentityStrength.EXACT
                .isEligibleForAutomaticSend(explicitConversationSelection = false),
        )
        assertFalse(
            SmartComposeRouteIdentityStrength.PROVIDER_EXACT
                .isEligibleForAutomaticSend(explicitConversationSelection = false),
        )
        assertTrue(
            SmartComposeRouteIdentityStrength.PROVIDER_EXACT
                .isEligibleForAutomaticSend(explicitConversationSelection = true),
        )
        assertFalse(
            SmartComposeRouteIdentityStrength.WEAK
                .isEligibleForAutomaticSend(explicitConversationSelection = true),
        )
        assertFalse(
            SmartComposeRouteIdentityStrength.REJECTED
                .isEligibleForAutomaticSend(explicitConversationSelection = true),
        )
    }

    private fun route(
        integrationId: String = "whatsapp",
        packageName: String = "com.whatsapp",
        userSerial: Long = 0,
        providerAccountFingerprint: String? = "account-hash",
        providerConversationFingerprint: String = "thread-hash",
    ): SmartComposeRouteKey = requireNotNull(
        createRoute(
            integrationId = integrationId,
            packageName = packageName,
            userSerial = userSerial,
            providerAccountFingerprint = providerAccountFingerprint,
            providerConversationFingerprint = providerConversationFingerprint,
        ),
    )

    private fun createRoute(
        minkRecipientFingerprint: String = "contact-hash",
        integrationId: String = "whatsapp",
        packageName: String = "com.whatsapp",
        userSerial: Long = 0,
        providerAccountFingerprint: String? = "account-hash",
        providerConversationFingerprint: String = "thread-hash",
    ): SmartComposeRouteKey? = SmartComposeRouteKey.create(
        minkRecipientFingerprint = minkRecipientFingerprint,
        integrationId = integrationId,
        packageName = packageName,
        userSerial = userSerial,
        providerAccountFingerprint = providerAccountFingerprint,
        providerConversationFingerprint = providerConversationFingerprint,
        endpointFingerprint = "phone-hash",
    )
}
