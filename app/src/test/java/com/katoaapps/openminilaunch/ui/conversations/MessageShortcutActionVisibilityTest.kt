package com.katoaapps.openminilaunch.ui.conversations

import org.junit.Assert.assertEquals
import org.junit.Test

class MessageShortcutActionVisibilityTest {
    @Test
    fun unclaimedMessageOffersBothOwnershipActions() {
        assertEquals(
            MessageShortcutActionVisibility(addToFavorites = true, linkToContact = true),
            messageShortcutActionVisibility(
                hasShortcut = true,
                isFavorite = false,
                isLinkedToFavorite = false,
            ),
        )
    }

    @Test
    fun topLevelFavoriteDoesNotOfferAddAgain() {
        assertEquals(
            MessageShortcutActionVisibility(addToFavorites = false, linkToContact = true),
            messageShortcutActionVisibility(
                hasShortcut = true,
                isFavorite = true,
                isLinkedToFavorite = false,
            ),
        )
    }

    @Test
    fun linkedMessageDoesNotOfferEitherOwnershipAction() {
        assertEquals(
            MessageShortcutActionVisibility(addToFavorites = false, linkToContact = false),
            messageShortcutActionVisibility(
                hasShortcut = true,
                isFavorite = true,
                isLinkedToFavorite = true,
            ),
        )
    }

    @Test
    fun linkedMessageDoesNotOfferAddWhileFavoriteDataIsResolving() {
        assertEquals(
            MessageShortcutActionVisibility(addToFavorites = false, linkToContact = false),
            messageShortcutActionVisibility(
                hasShortcut = true,
                isFavorite = false,
                isLinkedToFavorite = true,
            ),
        )
    }

    @Test
    fun messageWithoutShortcutOffersNoOwnershipActions() {
        assertEquals(
            MessageShortcutActionVisibility(addToFavorites = false, linkToContact = false),
            messageShortcutActionVisibility(
                hasShortcut = false,
                isFavorite = false,
                isLinkedToFavorite = false,
            ),
        )
    }
}
