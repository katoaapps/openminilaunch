package com.katoaapps.openminilaunch.features.contacts

import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreference
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreferenceTarget
import com.katoaapps.openminilaunch.model.FavoriteAndroidContact
import com.katoaapps.openminilaunch.model.FavoriteContactActionRoutes
import com.katoaapps.openminilaunch.model.FavoriteContactId
import com.katoaapps.openminilaunch.model.FavoriteIntegratedContact
import com.katoaapps.openminilaunch.model.FavoriteMessagingClient
import com.katoaapps.openminilaunch.model.FavoriteMessagingClientMapping
import com.katoaapps.openminilaunch.model.IntegratedContactEndpoint
import com.katoaapps.openminilaunch.model.LauncherShortcutTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FavoriteConversationShortcutMatchingTest {
    @Test fun linkedShortcutMatchesItsExactAndroidFavorite() {
        val shortcut = shortcut(label = "Sparda")
        val favorite = FavoriteAndroidContact(
            id = FavoriteContactId.Android("desmond"),
            contactUri = "content://contacts/3",
            displayName = "Desmond",
            photoUri = null,
            organization = null,
            phones = emptyList(),
        )

        assertEquals(
            favorite.id,
            findLinkedConversationShortcutAndroidFavoriteId(
                shortcut = shortcut,
                favorites = listOf(favorite),
                mappingsForFavorite = { favoriteId ->
                    if (favoriteId == favorite.id) listOf(mapping(shortcut)) else emptyList()
                },
            ),
        )
        assertNull(
            findLinkedConversationShortcutAndroidFavoriteId(
                shortcut = shortcut.copy(userSerial = 10L, isWorkProfile = true),
                favorites = listOf(favorite),
                mappingsForFavorite = { listOf(mapping(shortcut)) },
            ),
        )
    }

    @Test fun exactIntegratedShortcutMatchesWithoutConsultingDisplayNames() {
        val shortcut = shortcut(label = "Lunch channel")
        val favorite = FavoriteIntegratedContact(
            id = FavoriteContactId.Integrated("lunch"),
            displayName = "A custom title",
            endpoints = listOf(
                IntegratedContactEndpoint.ConversationShortcut(
                    packageName = shortcut.packageName,
                    shortcutId = shortcut.shortcutId,
                    userSerial = shortcut.userSerial,
                    label = "Old provider title",
                ),
            ),
        )

        assertEquals(
            favorite.id,
            findExactConversationShortcutFavoriteId(
                shortcut = shortcut,
                exactPreference = preference(shortcut),
                favorites = listOf(favorite),
                preferenceForFavorite = { SmartComposeRoutePreference.Inherit },
            ),
        )
    }

    @Test fun exactSavedPreferenceMatchesAnAndroidFavorite() {
        val shortcut = shortcut()
        val preference = preference(shortcut)
        val favorite = FavoriteAndroidContact(
            id = FavoriteContactId.Android("lookup-key"),
            contactUri = "content://contacts/1",
            displayName = "Kelsey",
            photoUri = null,
            organization = null,
            phones = emptyList(),
        )

        assertEquals(
            favorite.id,
            findExactConversationShortcutFavoriteId(
                shortcut = shortcut,
                exactPreference = preference,
                favorites = listOf(favorite),
                preferenceForFavorite = { favoriteId ->
                    FavoriteContactActionRoutes(message = preference)
                        .takeIf { favoriteId == favorite.id }
                        ?.message
                        ?: SmartComposeRoutePreference.Inherit
                },
            ),
        )
    }

    @Test fun matchingLabelsNeverGuessThatTwoRecipientsAreTheSame() {
        val shortcut = shortcut(label = "Kelsey")
        val favorite = FavoriteAndroidContact(
            id = FavoriteContactId.Android("different-kelsey"),
            contactUri = "content://contacts/2",
            displayName = "Kelsey",
            photoUri = null,
            organization = null,
            phones = emptyList(),
        )

        assertNull(
            findExactConversationShortcutFavoriteId(
                shortcut = shortcut,
                exactPreference = preference(shortcut),
                favorites = listOf(favorite),
                preferenceForFavorite = { SmartComposeRoutePreference.Inherit },
            ),
        )
    }

    @Test fun sameShortcutIdInAnotherProviderOrProfileDoesNotMatch() {
        val favoriteShortcut = shortcut()
        val favorite = FavoriteIntegratedContact(
            id = FavoriteContactId.Integrated("messages-kelsey"),
            displayName = "Kelsey",
            endpoints = listOf(
                IntegratedContactEndpoint.ConversationShortcut(
                    packageName = favoriteShortcut.packageName,
                    shortcutId = favoriteShortcut.shortcutId,
                    userSerial = favoriteShortcut.userSerial,
                    label = favoriteShortcut.label,
                ),
            ),
        )
        val otherProvider = favoriteShortcut.copy(packageName = "com.example.whatsapp")
        val otherProfile = favoriteShortcut.copy(userSerial = 10L, isWorkProfile = true)

        listOf(otherProvider, otherProfile).forEach { candidate ->
            assertNull(
                findExactConversationShortcutFavoriteId(
                    shortcut = candidate,
                    exactPreference = preference(candidate),
                    favorites = listOf(favorite),
                    preferenceForFavorite = { SmartComposeRoutePreference.Inherit },
                ),
            )
        }
    }

    private fun shortcut(label: String = "Kelsey") = LauncherShortcutTarget(
        label = label,
        packageName = "com.example.messages",
        shortcutId = "conversation-1",
        userSerial = 0L,
        isWorkProfile = false,
    )

    private fun preference(
        shortcut: LauncherShortcutTarget,
    ) = SmartComposeRoutePreference.Integration(
        SmartComposeRoutePreferenceTarget(
            integrationId = "example",
            packageName = shortcut.packageName,
            userSerial = shortcut.userSerial,
            providerConversationFingerprint = "conversation-fingerprint",
        ),
    )

    private fun mapping(shortcut: LauncherShortcutTarget): FavoriteMessagingClientMapping {
        val target = preference(shortcut).target
        val client = FavoriteMessagingClient.Shortcut(
            packageName = shortcut.packageName,
            shortcutId = shortcut.shortcutId,
            userSerial = shortcut.userSerial,
            workProfile = shortcut.isWorkProfile,
            label = shortcut.label,
            preferenceTarget = target,
        )
        return FavoriteMessagingClientMapping(
            linkedClients = listOf(client),
            preferredClientKey = client.key,
        )
    }
}
