package com.katoaapps.openminilaunch.ui.conversations

import org.junit.Assert.assertEquals
import org.junit.Test

class MessageShortcutActionVisibilityTest {
    @Test
    fun unclaimedMessageOffersBothOwnershipActions() {
        assertEquals(
            MessageShortcutActionVisibility(addToFavorites = true, linkToContact = true),
            messageShortcutActionVisibility(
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
                isFavorite = false,
                isLinkedToFavorite = true,
            ),
        )
    }
}
