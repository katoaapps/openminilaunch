package com.katoaapps.openminilaunch.ui.magic.communication

import com.katoaapps.openminilaunch.features.contacts.FavoriteContactRouteStore
import com.katoaapps.openminilaunch.features.messaging.ConversationShortcutDraft
import com.katoaapps.openminilaunch.features.messaging.MessageDraft
import com.katoaapps.openminilaunch.features.messaging.integratedroutes.AndroidIntegratedMessageRouteRuntime
import com.katoaapps.openminilaunch.features.messaging.integratedroutes.IntegratedMessageComposeToken
import com.katoaapps.openminilaunch.features.messaging.integratedroutes.IntegratedMessageRouteCandidate
import com.katoaapps.openminilaunch.features.messaging.integratedroutes.IntegratedMessageRouteDispatchResult
import com.katoaapps.openminilaunch.features.messaging.integratedroutes.IntegratedMessageRoutePreference
import com.katoaapps.openminilaunch.features.messaging.integratedroutes.IntegratedMessageRoutePreferenceResolver
import com.katoaapps.openminilaunch.features.messaging.integratedroutes.IntegratedMessageRouteResolution
import com.katoaapps.openminilaunch.model.FavoriteContactId
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException

internal sealed interface AutomaticMessageAttempt {
    val body: String

    data class Address(val draft: MessageDraft) : AutomaticMessageAttempt {
        override val body: String = draft.body
    }

    data class Conversation(val draft: ConversationShortcutDraft) : AutomaticMessageAttempt {
        override val body: String = draft.body
    }
}

internal data class PendingAutomaticMessageRouteChoice(
    val token: IntegratedMessageComposeToken,
    val attempt: AutomaticMessageAttempt,
    val candidates: List<IntegratedMessageRouteCandidate>,
)

internal sealed interface AutomaticMessageRouteStartResult {
    data class Ready(
        val pending: PendingAutomaticMessageRouteChoice,
        val candidate: IntegratedMessageRouteCandidate,
    ) : AutomaticMessageRouteStartResult

    data class NeedsChoice(val pending: PendingAutomaticMessageRouteChoice) :
        AutomaticMessageRouteStartResult

    data class UseFallback(
        val attempt: AutomaticMessageAttempt,
        val reason: AutomaticMessageRouteFallbackReason,
    ) :
        AutomaticMessageRouteStartResult

    data object AlreadyInFlight : AutomaticMessageRouteStartResult
    data object Abandoned : AutomaticMessageRouteStartResult
}

internal enum class AutomaticMessageRouteFallbackReason {
    ROUTE_UNARMED,
    PERMISSION_UNAVAILABLE,
    INVALID_RECIPIENT,
}

/**
 * Process-local coordinator for one automatic Magic Box compose action.
 *
 * Magic Box remains responsible for UI and draft fallback. This class owns exact preference
 * resolution, immutable compose tokens, stale-session rejection, and one-shot route dispatch.
 */
internal class IntegratedMessageRouteComposeController(
    private val runtime: AndroidIntegratedMessageRouteRuntime,
    private val favoriteRoutes: FavoriteContactRouteStore,
) {
    @Volatile
    private var token = newToken()
    private val inFlight = AtomicBoolean(false)

    fun reset() {
        token = newToken()
        inFlight.set(false)
    }

    fun beginRecipient() = reset()

    fun cancelChoice() {
        inFlight.set(false)
    }

    suspend fun resolve(
        attempt: AutomaticMessageAttempt,
        launcherPreferredPackage: String?,
    ): AutomaticMessageRouteStartResult {
        if (!inFlight.compareAndSet(false, true)) {
            return AutomaticMessageRouteStartResult.AlreadyInFlight
        }
        val pending = PendingAutomaticMessageRouteChoice(
            token = token,
            attempt = attempt,
            candidates = emptyList(),
        )
        val resolution = try {
            if (!runtime.hasNotificationAccess()) {
                inFlight.set(false)
                return AutomaticMessageRouteStartResult.UseFallback(
                    attempt = attempt,
                    reason = AutomaticMessageRouteFallbackReason.PERMISSION_UNAVAILABLE,
                )
            } else {
                when (attempt) {
                    is AutomaticMessageAttempt.Address -> resolveAddress(
                        attempt,
                        launcherPreferredPackage,
                    )
                    is AutomaticMessageAttempt.Conversation ->
                        runtime.resolveConversation(attempt.draft.shortcut)
                }
            }
        } catch (cancelled: CancellationException) {
            inFlight.set(false)
            throw cancelled
        } catch (_: Exception) {
            IntegratedMessageRouteResolution.RouteUnarmed
        }

        if (token != pending.token || !inFlight.get()) {
            return AutomaticMessageRouteStartResult.Abandoned
        }
        return when (resolution) {
            is IntegratedMessageRouteResolution.Ready ->
                AutomaticMessageRouteStartResult.Ready(pending, resolution.candidate)
            is IntegratedMessageRouteResolution.NeedsExactRouteChoice ->
                AutomaticMessageRouteStartResult.NeedsChoice(
                    pending.copy(candidates = resolution.candidates),
                )
            IntegratedMessageRouteResolution.InvalidRecipient,
            IntegratedMessageRouteResolution.RouteUnarmed,
            -> {
                inFlight.set(false)
                AutomaticMessageRouteStartResult.UseFallback(
                    attempt = attempt,
                    reason = if (resolution == IntegratedMessageRouteResolution.InvalidRecipient) {
                        AutomaticMessageRouteFallbackReason.INVALID_RECIPIENT
                    } else {
                        AutomaticMessageRouteFallbackReason.ROUTE_UNARMED
                    },
                )
            }
        }
    }

    suspend fun dispatch(
        pending: PendingAutomaticMessageRouteChoice,
        candidate: IntegratedMessageRouteCandidate,
    ): IntegratedMessageRouteDispatchResult {
        if (token != pending.token || !inFlight.get()) {
            return IntegratedMessageRouteDispatchResult.DuplicateSuppressed
        }
        val result = try {
            runtime.dispatch(pending.token, candidate, pending.attempt.body)
        } catch (cancelled: CancellationException) {
            inFlight.set(false)
            throw cancelled
        }
        when (result) {
            is IntegratedMessageRouteDispatchResult.HandleExpired -> reset()
            IntegratedMessageRouteDispatchResult.InvalidMessage -> inFlight.set(false)
            is IntegratedMessageRouteDispatchResult.HandedOff,
            IntegratedMessageRouteDispatchResult.DuplicateSuppressed,
            -> Unit
        }
        return result
    }

    private suspend fun resolveAddress(
        attempt: AutomaticMessageAttempt.Address,
        launcherPreferredPackage: String?,
    ): IntegratedMessageRouteResolution {
        val draft = attempt.draft
        val currentComposeChoice = when {
            draft.providerRouteOverridden && draft.conversationPackage == null ->
                IntegratedMessageRoutePreference.SystemMessages
            draft.conversationPackage != null ->
                runtime.preferenceForPackage(checkNotNull(draft.conversationPackage))
            else -> null
        }
        val favoritePreference = draft.recipient.contactLookupKey
            ?.let { FavoriteContactId.Android(it) }
            ?.let(favoriteRoutes::routes)
            ?.message
            ?: IntegratedMessageRoutePreference.Inherit
        val preference = IntegratedMessageRoutePreferenceResolver.resolve(
            currentComposeChoice = currentComposeChoice,
            favoritePreference = favoritePreference,
            launcherPreferredPackage = launcherPreferredPackage,
        ).preference
        return runtime.resolveAddress(
            preference = preference,
            rawAddress = draft.recipient.address,
            contactLookupKey = draft.recipient.contactLookupKey,
        )
    }

    private fun newToken(): IntegratedMessageComposeToken =
        IntegratedMessageComposeToken(UUID.randomUUID().toString())
}
