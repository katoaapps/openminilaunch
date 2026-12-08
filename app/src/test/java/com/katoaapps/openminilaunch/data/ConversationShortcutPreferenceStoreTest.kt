package com.katoaapps.openminilaunch.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConversationShortcutPreferenceStoreTest {
    @Test
    fun automaticVisibilityIncludesCurrentAndFutureProviders() {
        assertTrue(
            isConversationShortcutProviderVisible(
                usesAllProviders = true,
                visibleProviderKeys = emptySet(),
                providerKey = conversationShortcutProviderKey("chat.example", 10L),
            ),
        )
    }

    @Test
    fun explicitVisibilityCanHideEveryProvider() {
        assertFalse(
            isConversationShortcutProviderVisible(
                usesAllProviders = false,
                visibleProviderKeys = emptySet(),
                providerKey = conversationShortcutProviderKey("chat.example", 10L),
            ),
        )
    }

    @Test
    fun visibilityKeepsPersonalAndWorkProfilesIndependent() {
        val personal = conversationShortcutProviderKey("chat.example", 10L)
        val work = conversationShortcutProviderKey("chat.example", 20L)

        assertNotEquals(personal, work)
        assertTrue(isConversationShortcutProviderVisible(false, setOf(personal), personal))
        assertFalse(isConversationShortcutProviderVisible(false, setOf(personal), work))
    }
}
