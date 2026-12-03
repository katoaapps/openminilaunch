package com.katoaapps.openminilaunch.features.conversations

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class MessageThreadIdentityTest {
    @Test
    fun sameProviderProfileAndThreadKeepsOneStableIdentity() {
        assertEquals(
            messageThreadId("messages.app", 0L, false, "kelsey"),
            messageThreadId("messages.app", 0L, false, "kelsey"),
        )
    }

    @Test
    fun samePersonIdentityInDifferentAppsRemainsSeparate() {
        assertNotEquals(
            messageThreadId("messages.app", 0L, false, "kelsey"),
            messageThreadId("whatsapp.app", 0L, false, "kelsey"),
        )
    }

    @Test
    fun sameAppThreadInDifferentProfilesRemainsSeparate() {
        assertNotEquals(
            messageThreadId("chat.app", 0L, false, "shared-thread"),
            messageThreadId("chat.app", 10L, false, "shared-thread"),
        )
    }

    @Test
    fun directAndGroupThreadsRemainSeparate() {
        assertNotEquals(
            messageThreadId("chat.app", 0L, false, "weekend"),
            messageThreadId("chat.app", 0L, true, "weekend"),
        )
    }
}
