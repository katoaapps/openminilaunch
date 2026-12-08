package com.katoaapps.openminilaunch.ui.magic.communication

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.katoaapps.openminilaunch.features.messaging.MessageDraft

/**
 * The single UI state for one Magic Box message submission.
 *
 * Keeping these stages mutually exclusive prevents the provider, linked-client, exact-route,
 * recovery, dispatch, and handoff surfaces from accidentally being active at the same time.
 */
internal sealed interface MagicMessageComposeSession {
    data object Idle : MagicMessageComposeSession

    sealed interface ProviderPrompt : MagicMessageComposeSession {
        val draft: MessageDraft
        val recoveryMessage: String?
        val suppressedRouteIds: Set<String>
    }

    data class ChoosingProvider(
        override val draft: MessageDraft,
        override val recoveryMessage: String? = null,
        override val suppressedRouteIds: Set<String> = emptySet(),
    ) : ProviderPrompt

    data class Recovering(
        override val draft: MessageDraft,
        override val recoveryMessage: String,
        override val suppressedRouteIds: Set<String> = emptySet(),
    ) : ProviderPrompt

    data class ChoosingRoute(
        val pending: PendingAutomaticMessageRouteChoice,
    ) : MagicMessageComposeSession

    data class ChoosingClient(
        val pending: AutomaticMessageRouteStartResult.NeedsClientChoice,
    ) : MagicMessageComposeSession

    data class Dispatching(
        /** Keeps the accepted chooser visible, but disabled, while its selection is dispatched. */
        val retainedPrompt: MagicMessageComposeSession? = null,
    ) : MagicMessageComposeSession

    data class ConfirmingHandoff(
        val confirmation: MessageHandoffConfirmation,
    ) : MagicMessageComposeSession
}

/** Mutable holder for the sealed message state; all transitions are explicit and testable. */
@Stable
internal class MagicMessageComposeState {
    var session: MagicMessageComposeSession by mutableStateOf(MagicMessageComposeSession.Idle)
        private set

    private var nextHandoffToken = 0

    val providerPrompt: MagicMessageComposeSession.ProviderPrompt?
        get() = when (val current = session) {
            is MagicMessageComposeSession.ProviderPrompt -> current
            is MagicMessageComposeSession.Dispatching ->
                current.retainedPrompt as? MagicMessageComposeSession.ProviderPrompt
            else -> null
        }

    val routeChoice: PendingAutomaticMessageRouteChoice?
        get() = when (val current = session) {
            is MagicMessageComposeSession.ChoosingRoute -> current.pending
            is MagicMessageComposeSession.Dispatching ->
                (current.retainedPrompt as? MagicMessageComposeSession.ChoosingRoute)?.pending
            else -> null
        }

    val clientChoice: AutomaticMessageRouteStartResult.NeedsClientChoice?
        get() = (session as? MagicMessageComposeSession.ChoosingClient)?.pending

    val handoffConfirmation: MessageHandoffConfirmation?
        get() = (session as? MagicMessageComposeSession.ConfirmingHandoff)?.confirmation

    val submissionInFlight: Boolean
        get() = session is MagicMessageComposeSession.Dispatching

    fun reset() {
        session = MagicMessageComposeSession.Idle
    }

    fun showProviderChoice(
        draft: MessageDraft,
        recoveryMessage: String? = null,
        suppressedRouteIds: Set<String> = emptySet(),
    ) {
        session = if (recoveryMessage == null) {
            MagicMessageComposeSession.ChoosingProvider(
                draft = draft,
                suppressedRouteIds = suppressedRouteIds,
            )
        } else {
            MagicMessageComposeSession.Recovering(
                draft = draft,
                recoveryMessage = recoveryMessage,
                suppressedRouteIds = suppressedRouteIds,
            )
        }
    }

    fun updateProviderDraft(draft: MessageDraft) {
        val current = providerPrompt ?: return
        showProviderChoice(
            draft = draft,
            recoveryMessage = current.recoveryMessage,
            suppressedRouteIds = current.suppressedRouteIds,
        )
    }

    fun showRouteChoice(pending: PendingAutomaticMessageRouteChoice) {
        session = MagicMessageComposeSession.ChoosingRoute(pending)
    }

    fun showClientChoice(pending: AutomaticMessageRouteStartResult.NeedsClientChoice) {
        session = MagicMessageComposeSession.ChoosingClient(pending)
    }

    fun startDispatch(retainCurrentPrompt: Boolean = false): Boolean {
        if (submissionInFlight) return false
        val retainedPrompt = session.takeIf {
            retainCurrentPrompt && (
                it is MagicMessageComposeSession.ProviderPrompt ||
                    it is MagicMessageComposeSession.ChoosingRoute
                )
        }
        session = MagicMessageComposeSession.Dispatching(retainedPrompt)
        return true
    }

    fun finishDispatch() {
        if (submissionInFlight) reset()
    }

    fun restoreProviderPromptAfterDispatch() {
        val retainedPrompt = (session as? MagicMessageComposeSession.Dispatching)
            ?.retainedPrompt as? MagicMessageComposeSession.ProviderPrompt
        session = retainedPrompt ?: MagicMessageComposeSession.Idle
    }

    fun confirmHandoff(
        providerLabel: String,
        destinationLabel: String,
        providerPackage: String?,
        sourceNotificationKey: String? = null,
        sentAsSms: Boolean,
    ) {
        nextHandoffToken += 1
        session = MagicMessageComposeSession.ConfirmingHandoff(
            MessageHandoffConfirmation(
                token = nextHandoffToken,
                providerLabel = providerLabel,
                destinationLabel = destinationLabel,
                providerPackage = providerPackage,
                sourceNotificationKey = sourceNotificationKey,
                sentAsSms = sentAsSms,
            ),
        )
    }

    fun consumeHandoff(): MessageHandoffConfirmation? {
        val confirmation = handoffConfirmation ?: return null
        reset()
        return confirmation
    }
}
