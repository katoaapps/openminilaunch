package com.katoaapps.openminilaunch.features.messaging.integratedroutes

import com.katoaapps.openminilaunch.features.messaging.MessagingProviderCatalog

/** Exact recipient evidence created transiently for one compose action. */
internal data class IntegratedMessageRouteRecipientSelector(
    val minkRecipientFingerprints: Set<String> = emptySet(),
    val endpointFingerprint: String? = null,
    val explicitConversationTarget: IntegratedMessageRoutePreferenceTarget? = null,
) {
    val isUsable: Boolean
        get() = minkRecipientFingerprints.isNotEmpty() ||
            endpointFingerprint != null ||
            explicitConversationTarget?.isExactConversation == true
}

/** Non-executable description safe to hold in Compose state and present in a chooser. */
internal data class IntegratedMessageRouteCandidate(
    val routeId: IntegratedMessageRouteId,
    val key: IntegratedMessageRouteKey,
    val generation: Long,
    val lifecycle: IntegratedMessageRouteHandleLifecycle,
    val identityStrength: IntegratedMessageRouteIdentityStrength,
    val observedAtEpochMillis: Long,
)

internal sealed interface IntegratedMessageRouteResolution {
    data class Ready(val candidate: IntegratedMessageRouteCandidate) :
        IntegratedMessageRouteResolution

    data class NeedsExactRouteChoice(val candidates: List<IntegratedMessageRouteCandidate>) :
        IntegratedMessageRouteResolution {
        init {
            require(candidates.size > 1)
        }
    }

    data object RouteUnarmed : IntegratedMessageRouteResolution
    data object InvalidRecipient : IntegratedMessageRouteResolution
}

/**
 * Resolves only executable handles belonging to the chosen provider and exact recipient.
 * Candidate order is stable by provider/profile identity. Notification recency never visually
 * favors one ambiguous account merely because it notified most recently.
 */
internal object IntegratedMessageRouteResolver {
    fun resolve(
        preference: IntegratedMessageRoutePreference,
        recipient: IntegratedMessageRouteRecipientSelector,
        handles: List<IntegratedMessageRouteHandleSnapshot<*, *>>,
    ): IntegratedMessageRouteResolution {
        if (!recipient.isUsable) return IntegratedMessageRouteResolution.InvalidRecipient
        val explicitConversation = recipient.explicitConversationTarget?.isExactConversation == true
        val candidates = handles.asSequence()
            .filter { handle -> preference.matchesChosenProvider(handle.key) }
            .filter { handle -> recipient.matchesExactRecipient(handle.key) }
            .filter { handle ->
                handle.identityStrength.isEligibleForAutomaticSend(explicitConversation)
            }
            .map { handle ->
                IntegratedMessageRouteCandidate(
                    routeId = handle.routeId,
                    key = handle.key,
                    generation = handle.generation,
                    lifecycle = handle.lifecycle,
                    identityStrength = handle.identityStrength,
                    observedAtEpochMillis = handle.observedAtEpochMillis,
                )
            }
            .distinctBy { it.key }
            .sortedWith(CANDIDATE_ORDER)
            .toList()

        return when (candidates.size) {
            0 -> IntegratedMessageRouteResolution.RouteUnarmed
            1 -> IntegratedMessageRouteResolution.Ready(candidates.single())
            else -> IntegratedMessageRouteResolution.NeedsExactRouteChoice(candidates)
        }
    }

    private fun IntegratedMessageRoutePreference.matchesChosenProvider(
        key: IntegratedMessageRouteKey,
    ): Boolean = when (this) {
        IntegratedMessageRoutePreference.Inherit -> false
        IntegratedMessageRoutePreference.SystemMessages ->
            key.integrationId == MessagingProviderCatalog.SYSTEM_DEFAULT_PROVIDER_ID
        is IntegratedMessageRoutePreference.Integration -> when {
            target.integrationId == LEGACY_PACKAGE_INTEGRATION_ID ->
                target.packageName == key.packageName
            else -> target.matches(key)
        }
    }

    private fun IntegratedMessageRouteRecipientSelector.matchesExactRecipient(
        key: IntegratedMessageRouteKey,
    ): Boolean = explicitConversationTarget
        ?.takeIf(IntegratedMessageRoutePreferenceTarget::isExactConversation)
        ?.matches(key)
        ?: (
            key.kind == IntegratedMessageRouteKind.DIRECT &&
                (
                    key.minkRecipientFingerprint in minkRecipientFingerprints ||
                        endpointFingerprint != null && endpointFingerprint == key.endpointFingerprint
                    )
            )

    private val CANDIDATE_ORDER = compareBy<IntegratedMessageRouteCandidate>(
        { if (it.lifecycle == IntegratedMessageRouteHandleLifecycle.ACTIVE) 0 else 1 },
        { it.key.packageName },
        { it.key.userSerial },
        { it.key.providerConversationFingerprint },
    )
}
