package com.katoaapps.openminilaunch.ui.conversations

import com.katoaapps.openminilaunch.model.FavoriteContactId
import com.katoaapps.openminilaunch.model.FavoriteIntegratedContact
import org.junit.Assert.assertEquals
import org.junit.Test

class ConversationShortcutPublisherTest {
    @Test fun linkedShortcutResolvesItsFavoriteWithoutLeavingTheDirectory() {
        val favorite = FavoriteIntegratedContact(
            id = FavoriteContactId.Integrated("favorite"),
            displayName = "Kelsey",
            endpoints = emptyList(),
        )
        val owner = resolveConversationShortcutFavoriteOwner(
            shortcutKey = "shortcut-key",
            favoritesById = mapOf(favorite.id to favorite),
            linkedOwnerIds = emptyMap(),
            exactOwnerId = favorite.id,
        )

        assertEquals(
            ConversationShortcutFavoriteOwner(favorite.id, "Kelsey"),
            owner,
        )
    }

    @Test fun retainedRouteOwnershipStillDisablesDuplicateOwnershipWithoutAVisibleName() {
        val routeOwner = FavoriteContactId.Android("route-owner")

        assertEquals(
            ConversationShortcutFavoriteOwner(routeOwner, null),
            resolveConversationShortcutFavoriteOwner(
                shortcutKey = "shortcut-key",
                favoritesById = emptyMap(),
                linkedOwnerIds = mapOf("shortcut-key" to routeOwner),
                exactOwnerId = null,
            ),
        )
    }
}
