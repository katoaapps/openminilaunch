package com.katoaapps.openminilaunch.ui.magic.communication

import com.katoaapps.openminilaunch.features.messaging.ConversationShortcutDraft
import com.katoaapps.openminilaunch.features.messaging.ConversationShortcutDraftHandoffResult
import com.katoaapps.openminilaunch.model.CommunicationRecipient
import com.katoaapps.openminilaunch.model.LauncherShortcutTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecentConversationActionsTest {
    @Test fun exactShortcutDraftWinsBeforeEveryFallback() {
        var pickerAttempted = false

        val result = resolveConversationShortcutDraftHandoff(
            draft = draft(),
            openExactDraft = { true },
            openProviderRecipientPicker = {
                pickerAttempted = true
                true
            },
        )

        assertEquals(ConversationShortcutDraftHandoffResult.EXACT_DRAFT_OPENED, result)
        assertFalse(pickerAttempted)
    }

    @Test fun matchedAddressStaysAheadOfTheProviderRecipientPicker() {
        var pickerAttempted = false

        val result = resolveConversationShortcutDraftHandoff(
            draft = draft(
                fallbackRecipient = CommunicationRecipient(
                    address = "+15551234567",
                    displayName = "Momo",
                    detail = "Mobile",
                ),
            ),
            openExactDraft = { false },
            openProviderRecipientPicker = {
                pickerAttempted = true
                true
            },
        )

        assertEquals(ConversationShortcutDraftHandoffResult.ADDRESS_DRAFT_REQUIRED, result)
        assertFalse(pickerAttempted)
    }

    @Test fun providerRecipientPickerRetainsTheBodyWhenNoExactIdentityExists() {
        var pickerAttempted = false

        val result = resolveConversationShortcutDraftHandoff(
            draft = draft(),
            openExactDraft = { false },
            openProviderRecipientPicker = {
                pickerAttempted = true
                true
            },
        )

        assertEquals(ConversationShortcutDraftHandoffResult.RECIPIENT_PICKER_OPENED, result)
        assertTrue(pickerAttempted)
    }

    @Test fun unavailableProviderLeavesTheMagicBoxDraftUntouched() {
        val result = resolveConversationShortcutDraftHandoff(
            draft = draft(),
            openExactDraft = { false },
            openProviderRecipientPicker = { false },
        )

        assertEquals(ConversationShortcutDraftHandoffResult.UNAVAILABLE, result)
    }

    private fun draft(
        fallbackRecipient: CommunicationRecipient? = null,
    ) = ConversationShortcutDraft(
        shortcut = LauncherShortcutTarget(
            label = "momomomo4",
            packageName = "com.whatsapp",
            shortcutId = "shortcut-id",
            userSerial = 0L,
            isWorkProfile = false,
        ),
        body = "Hello from Mink",
        fallbackRecipient = fallbackRecipient,
    )
}
