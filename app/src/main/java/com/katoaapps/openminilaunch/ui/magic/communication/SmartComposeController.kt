package com.katoaapps.openminilaunch.ui.magic.communication

import android.util.Log
import com.katoaapps.openminilaunch.features.contacts.FavoriteContactRouteStore
import com.katoaapps.openminilaunch.features.messaging.ConversationShortcutDraft
import com.katoaapps.openminilaunch.features.messaging.MessageDraft
import com.katoaapps.openminilaunch.features.messaging.smartcompose.AndroidSmartComposeRouteRuntime
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeDispatchToken
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRouteCandidate
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRouteDispatchResult
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRouteId
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreference
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreferenceResolver
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRouteResolution
import com.katoaapps.openminilaunch.features.messaging.smartcompose.ResolvedSmartComposeRoutePreference
import com.katoaapps.openminilaunch.features.messaging.smartcompose.matchesChosenProvider
import com.katoaapps.openminilaunch.features.messaging.smartcompose.visuallyDistinguishableChoices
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

internal val AutomaticMessageAttempt.recipientLabel: String
    get() = when (this) {
        is AutomaticMessageAttempt.Address -> draft.recipient.displayName
        is AutomaticMessageAttempt.Conversation -> draft.shortcut.label
    }

internal data class PendingAutomaticMessageRouteChoice(
    val token: SmartComposeDispatchToken,
    val attempt: AutomaticMessageAttempt,
    val candidates: List<SmartComposeRouteCandidate>,
)

/** Exact, currently executable choices shown ahead of provider-owned draft fallbacks. */
internal data class ManualMessageRouteChoices(
    val candidates: List<SmartComposeRouteCandidate> = emptyList(),
    val preferredRouteId: SmartComposeRouteId? = null,
)

internal sealed interface AutomaticMessageRouteStartResult {
    data class Ready(
        val pending: PendingAutomaticMessageRouteChoice,
        val candidate: SmartComposeRouteCandidate,
    ) : AutomaticMessageRouteStartResult

    data class NeedsChoice(val pending: PendingAutomaticMessageRouteChoice) :
        AutomaticMessageRouteStartResult

    data class UseFallback(
        val attempt: AutomaticMessageAttempt,
        val reason: AutomaticMessageRouteFallbackReason,
        /** The already-resolved provider choice must survive the draft fallback boundary. */
        val resolvedPreference: SmartComposeRoutePreference? = null,
    ) :
        AutomaticMessageRouteStartResult

    data object AlreadyInFlight : AutomaticMessageRouteStartResult
    data object Abandoned : AutomaticMessageRouteStartResult
}

internal enum class AutomaticMessageRouteFallbackReason {
    NO_SAVED_ROUTE,
    SAVED_ROUTE_UNAVAILABLE,
    INDISTINGUISHABLE_ROUTES,
    ROUTE_LOOKUP_FAILED,
    PERMISSION_UNAVAILABLE,
    INVALID_RECIPIENT,
}

/**
 * Process-local coordinator for one automatic Magic Box compose action.
 *
 * Magic Box remains responsible for UI and draft fallback. This class owns exact preference
 * resolution, immutable compose tokens, stale-session rejection, and one-shot route dispatch.
 */
internal class SmartComposeController(
    private val runtime: AndroidSmartComposeRouteRuntime,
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

    suspend fun discoverManualAddressRoutes(
        draft: MessageDraft,
        launcherPreferredPackage: String?,
    ): ManualMessageRouteChoices {
        val resolvedPreference = resolveAddressPreference(draft, launcherPreferredPackage).preference
        val candidates = runtime.discoverAddressRoutes(
            rawAddress = draft.recipient.address,
            contactLookupKey = draft.recipient.contactLookupKey,
        ).mapNotNull { it.executable }
            .distinctBy(SmartComposeRouteCandidate::routeId)
            .visuallyDistinguishableChoices()
        val preferredRouteId = candidates
            .filter { resolvedPreference.matchesChosenProvider(it.key) }
            .singleOrNull()
            ?.routeId
        return ManualMessageRouteChoices(
            candidates = candidates,
            preferredRouteId = preferredRouteId,
        )
    }

    /** Starts one user-confirmed manual dispatch under the same duplicate guard as automatic mode. */
    suspend fun dispatchManual(
        attempt: AutomaticMessageAttempt,
        candidate: SmartComposeRouteCandidate,
    ): SmartComposeRouteDispatchResult {
        if (!inFlight.compareAndSet(false, true)) {
            return SmartComposeRouteDispatchResult.DuplicateSuppressed
        }
        return dispatch(
            pending = PendingAutomaticMessageRouteChoice(
                token = token,
                attempt = attempt,
                candidates = listOf(candidate),
            ),
            candidate = candidate,
        )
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
        val resolvedAddressPreference = (attempt as? AutomaticMessageAttempt.Address)
            ?.let { resolveAddressPreference(it.draft, launcherPreferredPackage) }
        resolvedAddressPreference?.let { resolved ->
            Log.d(
                LOG_TAG,
                "Compose preference source=${resolved.source} " +
                    "provider=${resolved.preference.diagnosticProviderLabel()}",
            )
        }
        val resolution = try {
            if (!runtime.hasNotificationAccess()) {
                inFlight.set(false)
                return AutomaticMessageRouteStartResult.UseFallback(
                    attempt = attempt,
                    reason = AutomaticMessageRouteFallbackReason.PERMISSION_UNAVAILABLE,
                    resolvedPreference = resolvedAddressPreference?.preference,
                )
            } else {
                when (attempt) {
                    is AutomaticMessageAttempt.Address -> resolveAddress(
                        attempt,
                        checkNotNull(resolvedAddressPreference).preference,
                    )
                    is AutomaticMessageAttempt.Conversation ->
                        runtime.resolveConversation(attempt.draft.shortcut)
                }
            }
        } catch (cancelled: CancellationException) {
            inFlight.set(false)
            throw cancelled
        } catch (_: Exception) {
            return useFallback(
                attempt,
                AutomaticMessageRouteFallbackReason.ROUTE_LOOKUP_FAILED,
                resolvedAddressPreference,
            )
        }

        if (token != pending.token || !inFlight.get()) {
            return AutomaticMessageRouteStartResult.Abandoned
        }
        return when (resolution) {
            is SmartComposeRouteResolution.Ready ->
                AutomaticMessageRouteStartResult.Ready(pending, resolution.candidate)
            is SmartComposeRouteResolution.NeedsExactRouteChoice ->
                AutomaticMessageRouteStartResult.NeedsChoice(
                    pending.copy(candidates = resolution.candidates),
                )
            SmartComposeRouteResolution.InvalidRecipient -> {
                inFlight.set(false)
                AutomaticMessageRouteStartResult.UseFallback(
                    attempt = attempt,
                    reason = AutomaticMessageRouteFallbackReason.INVALID_RECIPIENT,
                    resolvedPreference = resolvedAddressPreference?.preference,
                )
            }
            SmartComposeRouteResolution.NoSavedRoute -> useFallback(
                attempt,
                AutomaticMessageRouteFallbackReason.NO_SAVED_ROUTE,
                resolvedAddressPreference,
            )
            is SmartComposeRouteResolution.SavedRouteUnavailable -> useFallback(
                attempt,
                AutomaticMessageRouteFallbackReason.SAVED_ROUTE_UNAVAILABLE,
                resolvedAddressPreference,
            )
            is SmartComposeRouteResolution.IndistinguishableRoutes -> useFallback(
                attempt,
                AutomaticMessageRouteFallbackReason.INDISTINGUISHABLE_ROUTES,
                resolvedAddressPreference,
            )
        }
    }

    suspend fun dispatch(
        pending: PendingAutomaticMessageRouteChoice,
        candidate: SmartComposeRouteCandidate,
    ): SmartComposeRouteDispatchResult {
        if (token != pending.token || !inFlight.get()) {
            return SmartComposeRouteDispatchResult.DuplicateSuppressed
        }
        val result = try {
            runtime.dispatch(pending.token, candidate, pending.attempt.body)
        } catch (cancelled: CancellationException) {
            inFlight.set(false)
            throw cancelled
        }
        when (result) {
            is SmartComposeRouteDispatchResult.HandleChanged,
            is SmartComposeRouteDispatchResult.ReplyActionFailed,
            -> reset()
            SmartComposeRouteDispatchResult.InvalidMessage -> inFlight.set(false)
            is SmartComposeRouteDispatchResult.HandedOff,
            SmartComposeRouteDispatchResult.DuplicateSuppressed,
            -> Unit
        }
        return result
    }

    private suspend fun resolveAddress(
        attempt: AutomaticMessageAttempt.Address,
        preference: SmartComposeRoutePreference,
    ): SmartComposeRouteResolution = runtime.resolveAddress(
        preference = preference,
        rawAddress = attempt.draft.recipient.address,
        contactLookupKey = attempt.draft.recipient.contactLookupKey,
    )

    private fun resolveAddressPreference(
        draft: MessageDraft,
        launcherPreferredPackage: String?,
    ): ResolvedSmartComposeRoutePreference {
        val currentComposeChoice = when {
            draft.providerRouteOverridden && draft.conversationPackage == null ->
                SmartComposeRoutePreference.SystemMessages
            draft.conversationPackage != null ->
                runtime.preferenceForPackage(checkNotNull(draft.conversationPackage))
            else -> null
        }
        val favoritePreference = draft.recipient.contactLookupKey
            ?.let { FavoriteContactId.Android(it) }
            ?.let(favoriteRoutes::routes)
            ?.message
            ?: SmartComposeRoutePreference.Inherit
        return SmartComposeRoutePreferenceResolver.resolve(
            currentComposeChoice = currentComposeChoice,
            favoritePreference = favoritePreference,
            launcherPreferredPackage = launcherPreferredPackage,
        )
    }

    private fun useFallback(
        attempt: AutomaticMessageAttempt,
        reason: AutomaticMessageRouteFallbackReason,
        resolvedPreference: ResolvedSmartComposeRoutePreference?,
    ): AutomaticMessageRouteStartResult.UseFallback {
        inFlight.set(false)
        return AutomaticMessageRouteStartResult.UseFallback(
            attempt = attempt,
            reason = reason,
            resolvedPreference = resolvedPreference?.preference,
        )
    }

    private fun newToken(): SmartComposeDispatchToken =
        SmartComposeDispatchToken(UUID.randomUUID().toString())

    private companion object {
        const val LOG_TAG = "SmartCompose"
    }
}

private fun SmartComposeRoutePreference.diagnosticProviderLabel(): String = when (this) {
    SmartComposeRoutePreference.Inherit -> "inherit"
    SmartComposeRoutePreference.SystemMessages -> "system-messages"
    is SmartComposeRoutePreference.Integration -> target.packageName
}
