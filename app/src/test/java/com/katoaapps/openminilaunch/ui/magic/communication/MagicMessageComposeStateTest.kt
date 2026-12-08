package com.katoaapps.openminilaunch.ui.magic.communication

import com.katoaapps.openminilaunch.features.messaging.MessageDraft
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeDispatchToken
import com.katoaapps.openminilaunch.model.CommunicationRecipient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MagicMessageComposeStateTest {
    private val recipient = CommunicationRecipient(
        address = "+15551234567",
        displayName = "Kelsey",
        detail = "Mobile",
        contactLookupKey = "kelsey",
        favoriteEndpointFingerprint = "endpoint",
    )
    private val draft = MessageDraft(recipient, "hello")
    private val attempt = AutomaticMessageAttempt.Address(draft)

    @Test
    fun messageStagesAreMutuallyExclusive() {
        val state = MagicMessageComposeState()
        val pending = PendingAutomaticMessageRouteChoice(
            token = SmartComposeDispatchToken("token"),
            attempt = attempt,
            candidates = emptyList(),
        )

        state.showProviderChoice(draft)
        assertEquals(draft, state.providerPrompt?.draft)

        state.showRouteChoice(pending)

        assertNull(state.providerPrompt)
        assertEquals(pending, state.routeChoice)
        assertNull(state.clientChoice)
        assertFalse(state.submissionInFlight)
    }

    @Test
    fun recoveryDetailsSurviveDraftEditing() {
        val state = MagicMessageComposeState()
        val updated = draft.copy(body = "updated")

        state.showProviderChoice(
            draft = draft,
            recoveryMessage = "Choose another route",
            suppressedRouteIds = setOf("stale-route"),
        )
        state.updateProviderDraft(updated)

        assertEquals(updated, state.providerPrompt?.draft)
        assertEquals("Choose another route", state.providerPrompt?.recoveryMessage)
        assertEquals(setOf("stale-route"), state.providerPrompt?.suppressedRouteIds)
        assertTrue(state.session is MagicMessageComposeSession.Recovering)
    }

    @Test
    fun duplicateDispatchIsRejectedUntilTheCurrentAttemptFinishes() {
        val state = MagicMessageComposeState()

        assertTrue(state.startDispatch())
        assertFalse(state.startDispatch())
        assertTrue(state.submissionInFlight)

        state.finishDispatch()

        assertFalse(state.submissionInFlight)
        assertTrue(state.session is MagicMessageComposeSession.Idle)
    }

    @Test
    fun chosenRouteStaysVisibleButBusyDuringDispatch() {
        val state = MagicMessageComposeState()
        val pending = PendingAutomaticMessageRouteChoice(
            token = SmartComposeDispatchToken("token"),
            attempt = attempt,
            candidates = emptyList(),
        )
        state.showRouteChoice(pending)

        assertTrue(state.startDispatch(retainCurrentPrompt = true))

        assertTrue(state.submissionInFlight)
        assertEquals(pending, state.routeChoice)
        assertNull(state.providerPrompt)
    }

    @Test
    fun manualProviderPromptCanBeRestoredAfterRejectedDispatch() {
        val state = MagicMessageComposeState()
        state.showProviderChoice(draft)
        state.startDispatch(retainCurrentPrompt = true)

        state.restoreProviderPromptAfterDispatch()

        assertFalse(state.submissionInFlight)
        assertEquals(draft, state.providerPrompt?.draft)
    }

    @Test
    fun handoffConfirmationIsConsumedOnceAndTokensAdvance() {
        val state = MagicMessageComposeState()

        state.confirmHandoff(
            providerLabel = "Messages",
            destinationLabel = "Kelsey",
            providerPackage = "com.example.messages",
            sentAsSms = false,
        )
        val first = state.consumeHandoff()
        assertEquals(1, first?.token)
        assertNull(state.consumeHandoff())

        state.confirmHandoff(
            providerLabel = "Messages",
            destinationLabel = "Kelsey",
            providerPackage = "com.example.messages",
            sentAsSms = false,
        )

        assertEquals(2, state.handoffConfirmation?.token)
    }
}
