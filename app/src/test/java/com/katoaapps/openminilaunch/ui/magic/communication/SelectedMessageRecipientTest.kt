package com.katoaapps.openminilaunch.ui.magic.communication

import com.katoaapps.openminilaunch.model.CommunicationRecipient
import com.katoaapps.openminilaunch.model.LauncherShortcutTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SelectedMessageRecipientTest {
    @Test fun addressChipSurvivesSnapshot() {
        val selected = SelectedMessageRecipient.AddressRecipient(
            CommunicationRecipient(
                address = "+15551234567",
                displayName = "Alex",
                detail = "Mobile",
                contactLookupKey = "lookup-alex",
            ),
            providerPackage = "org.example.messages",
        )
        assertEquals(selected, recipientFromSnapshot(selected.snapshot()))
    }

    @Test fun conversationChipSurvivesSnapshot() {
        val selected = SelectedMessageRecipient.ConversationRecipient(
            LauncherShortcutTarget(
                label = "Alex - Molly",
                packageName = "im.molly.app",
                shortcutId = "conversation:alex",
                userSerial = 0,
                isWorkProfile = false,
            ),
        )
        assertEquals(selected, recipientFromSnapshot(selected.snapshot()))
    }

    @Test fun conversationAddressFallbackSurvivesSnapshot() {
        val selected = SelectedMessageRecipient.ConversationRecipient(
            conversationShortcut = LauncherShortcutTarget(
                label = "Kelsey",
                packageName = "com.google.android.apps.messaging",
                shortcutId = "conversation:kelsey",
                userSerial = 0,
                isWorkProfile = false,
            ),
            recipient = CommunicationRecipient(
                address = "+15551234567",
                displayName = "Kelsey",
                detail = "Mobile",
                contactLookupKey = "lookup-kelsey",
            ),
        )

        assertEquals(selected, recipientFromSnapshot(selected.snapshot()))
    }

    @Test fun explicitSystemMessagesRouteSurvivesSnapshot() {
        val selected = SelectedMessageRecipient.AddressRecipient(
            CommunicationRecipient("+15551234567", "Alex", "Mobile"),
            providerPackage = null,
            providerRouteOverridden = true,
        )

        assertEquals(selected, recipientFromSnapshot(selected.snapshot()))
    }

    @Test fun activeConversationSurvivesSnapshot() {
        val selected = SelectedMessageRecipient.ActiveConversationRecipient(
            conversationId = "contact:opaque-kelsey",
            label = "Kelsey",
            providerPackage = "com.example.messages",
            userSerial = 12L,
        )

        assertEquals(selected, recipientFromSnapshot(selected.snapshot()))
    }

    @Test fun legacyActiveConversationSnapshotKeepsAnUnscopedProfile() {
        val restored = recipientFromSnapshot(
            """
            {
              "type": "active_conversation",
              "conversationId": "kelsey",
              "label": "Kelsey",
              "package": "com.example.messages"
            }
            """.trimIndent(),
        ) as SelectedMessageRecipient.ActiveConversationRecipient

        assertEquals(null, restored.userSerial)
    }

    @Test fun invalidSnapshotDoesNotRestoreAChip() {
        assertNull(recipientFromSnapshot("not JSON"))
    }
}
