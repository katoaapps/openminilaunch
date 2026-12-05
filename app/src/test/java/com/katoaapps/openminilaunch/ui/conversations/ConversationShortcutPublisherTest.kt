package com.katoaapps.openminilaunch.ui.conversations

import com.katoaapps.openminilaunch.model.LauncherShortcutTarget
import org.junit.Assert.assertEquals
import org.junit.Test

class ConversationShortcutPublisherTest {
    @Test fun claimedShortcutsAndEmptyPublishersLeaveTheDiscoveryPool() {
        val available = shortcut("available")
        val claimed = shortcut("claimed")
        val claimedOnly = ConversationShortcutPublisher(
            packageName = "com.example.claimed",
            userSerial = 0L,
            workProfile = false,
            shortcuts = listOf(claimed),
        )
        val mixed = ConversationShortcutPublisher(
            packageName = "com.example.mixed",
            userSerial = 0L,
            workProfile = false,
            shortcuts = listOf(claimed, available),
        )

        assertEquals(
            listOf(mixed.copy(shortcuts = listOf(available))),
            listOf(claimedOnly, mixed).withoutClaimedShortcuts(setOf(claimed.selectionKey)),
        )
    }

    private fun shortcut(id: String) = LauncherShortcutTarget(
        label = id,
        packageName = "com.example.$id",
        shortcutId = id,
        userSerial = 0L,
        isWorkProfile = false,
    )
}
