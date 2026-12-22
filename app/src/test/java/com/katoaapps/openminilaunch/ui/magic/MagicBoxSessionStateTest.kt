package com.katoaapps.openminilaunch.ui.magic

import androidx.compose.runtime.saveable.SaverScope
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.katoaapps.openminilaunch.features.magic.MagicBoxRoute
import com.katoaapps.openminilaunch.model.LauncherShortcutTarget
import com.katoaapps.openminilaunch.ui.magic.communication.SelectedMessageRecipient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class MagicBoxSessionStateTest {
    @Test fun manualFeatureTourRequestIsConsumedOnceByPersistentHomeSession() {
        val state = MagicBoxSessionState.empty()

        state.prepareFeatureTour()
        assertTrue(state.featureTourRequestState.value)

        state.consumeFeatureTourRequest()
        assertFalse(state.featureTourRequestState.value)
    }

    @Test fun integratedConversationStartsLockedMagicBoxDraft() {
        val conversation = LauncherShortcutTarget(
            label = "May Wong",
            packageName = "com.example.messages",
            shortcutId = "may-conversation",
            userSerial = 0L,
            isWorkProfile = false,
        )
        val state = MagicBoxSessionState.empty()

        state.prepareConversationMessage(conversation)

        assertEquals("", state.textState.value.text)
        assertEquals(MagicBoxRoute.MESSAGE, state.routeState.value)
        assertEquals(
            SelectedMessageRecipient.ConversationRecipient(conversation),
            state.selectedRecipientState.value,
        )
        assertTrue(state.expanded)
    }

    @Test fun successfulMessageHandoffLeasesHomeMagicBoxUntilConfirmationEnds() {
        val state = MagicBoxSessionState.empty()

        assertFalse(state.messageHandoffConfirmationVisible)

        state.showMessageHandoffConfirmation()
        assertTrue(state.messageHandoffConfirmationVisible)

        state.dismissMessageHandoffConfirmation()
        assertFalse(state.messageHandoffConfirmationVisible)
    }

    @Test fun companionHotkeyRequestsAreDistinctAndConsumedBySerial() {
        val state = MagicBoxSessionState.empty()

        state.requestCompanionHotkey('@')
        val first = checkNotNull(state.companionHotkeyRequestState.value)
        assertEquals('@', first.trigger)

        state.requestCompanionHotkey('@')
        val second = checkNotNull(state.companionHotkeyRequestState.value)
        assertTrue(second.serial > first.serial)

        state.consumeCompanionHotkeyRequest(first.serial)
        assertEquals(second, state.companionHotkeyRequestState.value)

        state.consumeCompanionHotkeyRequest(second.serial)
        assertNull(state.companionHotkeyRequestState.value)
    }

    @Test fun recreatedEditorRestoresDraftSelectionAndExactShortcutButNotTransientUi() {
        val conversation = LauncherShortcutTarget(
            label = "Work chat",
            packageName = "com.example.messages",
            shortcutId = "work-conversation",
            userSerial = 42L,
            isWorkProfile = true,
        )
        val original = MagicBoxSessionState.empty().apply {
            prepareConversationMessage(conversation)
            textState.value = TextFieldValue("Keep this draft", selection = TextRange(5, 9))
            requestCompanionHotkey('@')
            showMessageHandoffConfirmation()
        }

        val restored = checkNotNull(MagicBoxSessionState.Saver.restore(save(original)))

        assertNotSame(original, restored)
        assertEquals(original.textState.value, restored.textState.value)
        assertEquals(MagicBoxRoute.MESSAGE, restored.routeState.value)
        assertEquals(
            SelectedMessageRecipient.ConversationRecipient(conversation),
            restored.selectedRecipientState.value,
        )
        assertTrue(restored.expanded)
        assertNull(restored.companionHotkeyRequestState.value)
        assertFalse(restored.messageHandoffConfirmationVisible)
    }

    @Test fun restoredLauncherHostsShareTheFirstLiveDraftAndAssistantStaysIndependent() {
        val homeSnapshot = MagicBoxSessionState.empty().apply {
            prepareDemoSearch("home draft")
        }
        val oldWindowSnapshot = MagicBoxSessionState.empty().apply {
            prepareDemoSearch("older window snapshot")
        }
        val home = checkNotNull(MagicBoxSessionState.LauncherSaver.restore(save(homeSnapshot)))
        try {
            home.textState.value = TextFieldValue("live launcher draft")
            val desktop = checkNotNull(
                MagicBoxSessionState.LauncherSaver.restore(save(oldWindowSnapshot)),
            )
            val assistant = checkNotNull(MagicBoxSessionState.Saver.restore(save(oldWindowSnapshot)))

            assertSame(home, desktop)
            assertNotSame(home, assistant)
            assertEquals("live launcher draft", desktop.textState.value.text)
            assertEquals("older window snapshot", assistant.textState.value.text)

            collapseLauncherMagicBoxSessionIfPresent()

            assertFalse(home.expanded)
            assertEquals("live launcher draft", home.textState.value.text)
            assertTrue(assistant.expanded)
        } finally {
            home.resetForDemoHome()
        }
    }

    private fun save(state: MagicBoxSessionState): Any =
        with(MagicBoxSessionState.Saver) {
            checkNotNull(SaverScope { true }.save(state))
        }
}
