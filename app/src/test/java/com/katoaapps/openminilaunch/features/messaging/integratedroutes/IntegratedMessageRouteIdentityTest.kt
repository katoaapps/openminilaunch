package com.katoaapps.openminilaunch.features.messaging.integratedroutes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IntegratedMessageRouteIdentityTest {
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

    @Test fun directAndGroupRoutesCannotCollide() {
        assertNotEquals(
            route(kind = IntegratedMessageRouteKind.DIRECT),
            route(kind = IntegratedMessageRouteKind.GROUP),
        )
    }

    @Test fun keyTrimsOpaqueIdsButPreservesPackageCase() {
        val route = requireNotNull(
            IntegratedMessageRouteKey.create(
                minkRecipientFingerprint = " contact-hash ",
                integrationId = " WhatsApp ",
                packageName = " com.enflick.android.TextNow ",
                userSerial = 0,
                providerAccountFingerprint = " account-hash ",
                providerConversationFingerprint = " shortcut-hash ",
                kind = IntegratedMessageRouteKind.DIRECT,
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
            IntegratedMessageRouteIdentityStrength.EXACT
                .isEligibleForAutomaticSend(explicitConversationSelection = false),
        )
        assertFalse(
            IntegratedMessageRouteIdentityStrength.PROVIDER_EXACT
                .isEligibleForAutomaticSend(explicitConversationSelection = false),
        )
        assertTrue(
            IntegratedMessageRouteIdentityStrength.PROVIDER_EXACT
                .isEligibleForAutomaticSend(explicitConversationSelection = true),
        )
        assertFalse(
            IntegratedMessageRouteIdentityStrength.WEAK
                .isEligibleForAutomaticSend(explicitConversationSelection = true),
        )
        assertFalse(
            IntegratedMessageRouteIdentityStrength.REJECTED
                .isEligibleForAutomaticSend(explicitConversationSelection = true),
        )
    }

    private fun route(
        integrationId: String = "whatsapp",
        packageName: String = "com.whatsapp",
        userSerial: Long = 0,
        providerAccountFingerprint: String? = "account-hash",
        providerConversationFingerprint: String = "thread-hash",
        kind: IntegratedMessageRouteKind = IntegratedMessageRouteKind.DIRECT,
    ): IntegratedMessageRouteKey = requireNotNull(
        createRoute(
            integrationId = integrationId,
            packageName = packageName,
            userSerial = userSerial,
            providerAccountFingerprint = providerAccountFingerprint,
            providerConversationFingerprint = providerConversationFingerprint,
            kind = kind,
        ),
    )

    private fun createRoute(
        minkRecipientFingerprint: String = "contact-hash",
        integrationId: String = "whatsapp",
        packageName: String = "com.whatsapp",
        userSerial: Long = 0,
        providerAccountFingerprint: String? = "account-hash",
        providerConversationFingerprint: String = "thread-hash",
        kind: IntegratedMessageRouteKind = IntegratedMessageRouteKind.DIRECT,
    ): IntegratedMessageRouteKey? = IntegratedMessageRouteKey.create(
        minkRecipientFingerprint = minkRecipientFingerprint,
        integrationId = integrationId,
        packageName = packageName,
        userSerial = userSerial,
        providerAccountFingerprint = providerAccountFingerprint,
        providerConversationFingerprint = providerConversationFingerprint,
        kind = kind,
        endpointFingerprint = "phone-hash",
    )
}
