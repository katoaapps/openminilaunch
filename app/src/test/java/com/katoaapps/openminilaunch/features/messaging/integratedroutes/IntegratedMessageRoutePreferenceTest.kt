package com.katoaapps.openminilaunch.features.messaging.integratedroutes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class IntegratedMessageRoutePreferenceTest {
    @Test fun explicitComposeChoiceOutranksFavoriteAndLauncher() {
        val explicit = integration("telegram", "org.telegram.messenger")
        val favorite = integration("whatsapp", "com.whatsapp")

        assertEquals(
            ResolvedIntegratedMessageRoutePreference(
                explicit,
                IntegratedMessageRoutePreferenceSource.CURRENT_COMPOSE,
            ),
            IntegratedMessageRoutePreferenceResolver.resolve(
                currentComposeChoice = explicit,
                favoritePreference = favorite,
                launcherPreferredPackage = "com.google.android.apps.messaging",
            ),
        )
    }

    @Test fun favoriteOutranksNewerOrDifferentLauncherProvider() {
        val favorite = integration("whatsapp", "com.whatsapp")

        assertEquals(
            ResolvedIntegratedMessageRoutePreference(
                favorite,
                IntegratedMessageRoutePreferenceSource.FAVORITE,
            ),
            IntegratedMessageRoutePreferenceResolver.resolve(
                currentComposeChoice = null,
                favoritePreference = favorite,
                launcherPreferredPackage = "org.telegram.messenger",
            ),
        )
    }

    @Test fun inheritedAndroidFavoriteFollowsLauncherPreference() {
        val resolved = IntegratedMessageRoutePreferenceResolver.resolve(
            currentComposeChoice = null,
            favoritePreference = IntegratedMessageRoutePreference.Inherit,
            launcherPreferredPackage = "com.whatsapp",
        )

        assertEquals(IntegratedMessageRoutePreferenceSource.LAUNCHER, resolved.source)
        assertEquals("whatsapp", resolved.integrationTarget().integrationId)
    }

    @Test fun inheritedFavoriteUsesSystemMessagesWhenLauncherHasNoOverride() {
        assertEquals(
            ResolvedIntegratedMessageRoutePreference(
                IntegratedMessageRoutePreference.SystemMessages,
                IntegratedMessageRoutePreferenceSource.SYSTEM_DEFAULT,
            ),
            IntegratedMessageRoutePreferenceResolver.resolve(
                currentComposeChoice = null,
                favoritePreference = IntegratedMessageRoutePreference.Inherit,
                launcherPreferredPackage = null,
            ),
        )
    }

    @Test fun packageMigrationDoesNotInventProfileOrConversation() {
        val target = IntegratedMessageRoutePreference
            .fromLegacyPackage("com.whatsapp")
            .integrationTarget()

        assertEquals("whatsapp", target.integrationId)
        assertEquals("com.whatsapp", target.packageName)
        assertFalse(target.isExactConversation)
        assertEquals(null, target.userSerial)
        assertEquals(null, target.providerConversationFingerprint)
    }

    @Test fun exactTargetMatchesOnlyTheSameProviderConversationAndProfile() {
        val key = routeKey(userSerial = 4L, conversation = "conversation-a")
        val target = IntegratedMessageRoutePreferenceTarget.fromRouteKey(key)

        assertTrue(target.isExactConversation)
        assertTrue(target.matches(key))
        assertFalse(target.matches(routeKey(userSerial = 0L, conversation = "conversation-a")))
        assertFalse(target.matches(routeKey(userSerial = 4L, conversation = "conversation-b")))
    }

    @Test fun profileSpecificProviderPreferenceDoesNotPretendToBeAnExactConversation() {
        val target = IntegratedMessageRoutePreferenceTarget(
            integrationId = "whatsapp",
            packageName = "com.whatsapp",
            userSerial = 10L,
        )

        assertFalse(target.isExactConversation)
        assertTrue(target.matches(routeKey(userSerial = 10L, conversation = "conversation-a")))
        assertFalse(target.matches(routeKey(userSerial = 0L, conversation = "conversation-a")))
    }

    @Test fun partialExactConversationIdentityIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            IntegratedMessageRoutePreferenceTarget(
                integrationId = "whatsapp",
                packageName = "com.whatsapp",
                providerConversationFingerprint = "conversation",
            )
        }
    }

    private fun integration(
        id: String,
        packageName: String,
    ): IntegratedMessageRoutePreference = IntegratedMessageRoutePreference.Integration(
        IntegratedMessageRoutePreferenceTarget(id, packageName),
    )

    private fun ResolvedIntegratedMessageRoutePreference.integrationTarget() =
        (preference as IntegratedMessageRoutePreference.Integration).target

    private fun IntegratedMessageRoutePreference.integrationTarget() =
        (this as IntegratedMessageRoutePreference.Integration).target

    private fun routeKey(userSerial: Long, conversation: String) =
        IntegratedMessageRouteKey.create(
            minkRecipientFingerprint = "recipient",
            integrationId = "whatsapp",
            packageName = "com.whatsapp",
            userSerial = userSerial,
            providerAccountFingerprint = "account",
            providerConversationFingerprint = conversation,
            kind = IntegratedMessageRouteKind.DIRECT,
            endpointFingerprint = "endpoint",
        )!!
}
