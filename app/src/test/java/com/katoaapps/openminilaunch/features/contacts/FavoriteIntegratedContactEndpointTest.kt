package com.katoaapps.openminilaunch.features.contacts

import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreference
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreferenceTarget
import com.katoaapps.openminilaunch.model.FavoriteContactId
import com.katoaapps.openminilaunch.model.FavoriteIntegratedContact
import com.katoaapps.openminilaunch.model.IntegratedContactEndpoint
import com.katoaapps.openminilaunch.model.launcherShortcutSelectionKey
import org.junit.Assert.assertEquals
import org.junit.Test

class FavoriteIntegratedContactEndpointTest {
    @Test fun preferredMessageEndpointRetainsTheSelectedAndroidProfile() {
        val personal = shortcut(userSerial = 1L, shortcutId = "personal")
        val work = shortcut(userSerial = 9L, shortcutId = "work")
        val contact = favorite(personal, work)
        val preference = SmartComposeRoutePreference.Integration(
            SmartComposeRoutePreferenceTarget(
                integrationId = "messages",
                packageName = PACKAGE_NAME,
                userSerial = 9L,
            ),
        )

        assertEquals(work, contact.preferredMessageEndpoint(preference))
    }

    @Test fun inheritedPreferenceUsesTheFavoritesFirstEndpoint() {
        val first = shortcut(userSerial = 1L, shortcutId = "first")
        val second = shortcut(userSerial = 1L, shortcutId = "second")

        assertEquals(
            first,
            favorite(first, second).preferredMessageEndpoint(SmartComposeRoutePreference.Inherit),
        )
    }

    @Test fun topLevelFavoriteShortcutKeysPreserveAppAndProfileIdentity() {
        val personal = shortcut(userSerial = 1L, shortcutId = "conversation")
        val work = shortcut(userSerial = 9L, shortcutId = "conversation")

        assertEquals(
            setOf(
                launcherShortcutSelectionKey(1L, PACKAGE_NAME, "conversation"),
                launcherShortcutSelectionKey(9L, PACKAGE_NAME, "conversation"),
            ),
            listOf(favorite(personal, work)).conversationShortcutSelectionKeys(),
        )
    }

    private fun favorite(
        vararg endpoints: IntegratedContactEndpoint,
    ) = FavoriteIntegratedContact(
        id = FavoriteContactId.Integrated("favorite"),
        displayName = "Favorite",
        endpoints = endpoints.toList(),
    )

    private fun shortcut(
        userSerial: Long,
        shortcutId: String,
    ) = IntegratedContactEndpoint.ConversationShortcut(
        packageName = PACKAGE_NAME,
        shortcutId = shortcutId,
        userSerial = userSerial,
        label = "Favorite",
    )

    private companion object {
        const val PACKAGE_NAME = "com.example.messages"
    }
}
