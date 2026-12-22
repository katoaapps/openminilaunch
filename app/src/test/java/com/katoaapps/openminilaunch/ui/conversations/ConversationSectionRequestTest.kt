package com.katoaapps.openminilaunch.ui.conversations

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ConversationSectionRequestTest {
    @Test
    fun explicitTabFromWorkspaceKeepsItsToken() {
        assertEquals(
            ConversationSectionRequest(ConversationSection.FAVORITES, 42L),
            ConversationSectionRequest.parse(ConversationSection.FAVORITES.name, 42L),
        )
    }

    @Test
    fun ordinaryWorkspaceOpenDoesNotRequestAnExplicitTab() {
        assertNull(ConversationSectionRequest.parse(null, 0L))
        assertNull(ConversationSectionRequest.parse("UNKNOWN", 42L))
        assertNull(ConversationSectionRequest.parse(ConversationSection.FAVORITES.name, 0L))
    }
}
