package com.katoaapps.openminilaunch.features.messaging.smartcompose

import com.katoaapps.openminilaunch.model.LauncherShortcutTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartComposeRoutePreferenceTest {
    @Test fun explicitComposeChoiceOutranksFavoriteAndLauncher() {
        val explicit = integration("telegram", "org.telegram.messenger")
        val favorite = integration("whatsapp", "com.whatsapp")

        assertEquals(
            ResolvedSmartComposeRoutePreference(
                explicit,
                SmartComposeRoutePreferenceSource.CURRENT_COMPOSE,
            ),
            SmartComposeRoutePreferenceResolver.resolve(
                currentComposeChoice = explicit,
                favoritePreference = favorite,
                launcherPreferredPackage = "com.google.android.apps.messaging",
            ),
        )
    }

    @Test fun favoriteOutranksNewerOrDifferentLauncherProvider() {
        val favorite = integration("whatsapp", "com.whatsapp")

        assertEquals(
            ResolvedSmartComposeRoutePreference(
                favorite,
                SmartComposeRoutePreferenceSource.FAVORITE,
            ),
            SmartComposeRoutePreferenceResolver.resolve(
                currentComposeChoice = null,
                favoritePreference = favorite,
                launcherPreferredPackage = "org.telegram.messenger",
            ),
        )
    }

    @Test fun exactFavoriteSurvivesItsLegacyPackageOnlyComposeRoute() {
        val exactFavorite = SmartComposeRoutePreference.Integration(
            SmartComposeRoutePreferenceTarget.fromRouteKey(
                routeKey(userSerial = 4L, conversation = "conversation-a"),
            ),
        )
        val packageOnly = integration("whatsapp", "com.whatsapp")

        val resolved = SmartComposeRoutePreferenceResolver.resolve(
            currentComposeChoice = packageOnly,
            favoritePreference = exactFavorite,
            launcherPreferredPackage = "org.telegram.messenger",
        )

        assertEquals(SmartComposeRoutePreferenceSource.FAVORITE, resolved.source)
        assertEquals(exactFavorite, resolved.preference)
    }

    @Test fun inheritedAndroidFavoriteFollowsLauncherPreference() {
        val resolved = SmartComposeRoutePreferenceResolver.resolve(
            currentComposeChoice = null,
            favoritePreference = SmartComposeRoutePreference.Inherit,
            launcherPreferredPackage = "com.whatsapp",
        )

        assertEquals(SmartComposeRoutePreferenceSource.LAUNCHER, resolved.source)
        assertEquals("whatsapp", resolved.integrationTarget().integrationId)
    }

    @Test fun inheritedFavoriteUsesSystemMessagesWhenLauncherHasNoOverride() {
        assertEquals(
            ResolvedSmartComposeRoutePreference(
                SmartComposeRoutePreference.SystemMessages,
                SmartComposeRoutePreferenceSource.SYSTEM_DEFAULT,
            ),
            SmartComposeRoutePreferenceResolver.resolve(
                currentComposeChoice = null,
                favoritePreference = SmartComposeRoutePreference.Inherit,
                launcherPreferredPackage = null,
            ),
        )
    }

    @Test fun packageMigrationDoesNotInventProfileOrConversation() {
        val target = SmartComposeRoutePreference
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
        val target = SmartComposeRoutePreferenceTarget.fromRouteKey(key)

        assertTrue(target.isExactConversation)
        assertTrue(target.matches(key))
        assertFalse(target.matches(routeKey(userSerial = 0L, conversation = "conversation-a")))
        assertFalse(target.matches(routeKey(userSerial = 4L, conversation = "conversation-b")))
    }

    @Test fun conversationShortcutMatchesTheProviderConversationWithoutDirectOrGroupGuessing() {
        val shortcut = LauncherShortcutTarget(
            label = "Discord room",
            packageName = "com.discord",
            shortcutId = "room-123",
            userSerial = 4L,
            isWorkProfile = false,
        )
        val fingerprinter = SmartComposeRouteIdentityFingerprinter { purpose, value ->
            "${purpose.domain}:$value"
        }
        val target = SmartComposeRoutePreferenceTarget.fromConversationShortcut(
            integrationId = "discord",
            shortcut = shortcut,
            identityFingerprinter = fingerprinter,
        )
        val key = requireNotNull(
            SmartComposeRouteKey.create(
                minkRecipientFingerprint = "recipient",
                integrationId = "discord",
                packageName = "com.discord",
                userSerial = 4L,
                providerAccountFingerprint = null,
                providerConversationFingerprint = fingerprinter.fingerprint(
                    SmartComposeRouteFingerprintPurpose.PROVIDER_CONVERSATION,
                    "com.discord\u00004\u0000room-123",
                ),
                endpointFingerprint = null,
            ),
        )

        assertTrue(target.isExactConversation)
        assertTrue(target.matches(key))
    }

    @Test fun profileSpecificProviderPreferenceDoesNotPretendToBeAnExactConversation() {
        val target = SmartComposeRoutePreferenceTarget(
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
            SmartComposeRoutePreferenceTarget(
                integrationId = "whatsapp",
                packageName = "com.whatsapp",
                providerConversationFingerprint = "conversation",
            )
        }
    }

    private fun integration(
        id: String,
        packageName: String,
    ): SmartComposeRoutePreference = SmartComposeRoutePreference.Integration(
        SmartComposeRoutePreferenceTarget(id, packageName),
    )

    private fun ResolvedSmartComposeRoutePreference.integrationTarget() =
        (preference as SmartComposeRoutePreference.Integration).target

    private fun SmartComposeRoutePreference.integrationTarget() =
        (this as SmartComposeRoutePreference.Integration).target

    private fun routeKey(userSerial: Long, conversation: String) =
        SmartComposeRouteKey.create(
            minkRecipientFingerprint = "recipient",
            integrationId = "whatsapp",
            packageName = "com.whatsapp",
            userSerial = userSerial,
            providerAccountFingerprint = "account",
            providerConversationFingerprint = conversation,
            endpointFingerprint = "endpoint",
        )!!
}
