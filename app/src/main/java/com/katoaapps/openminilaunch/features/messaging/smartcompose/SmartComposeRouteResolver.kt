package com.katoaapps.openminilaunch.features.messaging.smartcompose

import com.katoaapps.openminilaunch.features.messaging.MessagingProviderCatalog
import java.util.Locale

/** Exact recipient evidence created transiently for one compose action. */
internal data class SmartComposeRouteRecipientSelector(
    val minkRecipientFingerprints: Set<String> = emptySet(),
    val endpointFingerprint: String? = null,
    val explicitConversationTarget: SmartComposeRoutePreferenceTarget? = null,
) {
    val isUsable: Boolean
        get() = minkRecipientFingerprints.isNotEmpty() ||
            endpointFingerprint != null ||
            explicitConversationTarget?.isExactConversation == true
}

/** Non-executable description safe to hold in Compose state and present in a chooser. */
internal data class SmartComposeRouteCandidate(
    val routeId: SmartComposeRouteId,
    val key: SmartComposeRouteKey,
    val generation: Long,
    val lifecycle: SmartComposeRouteHandleLifecycle,
    val identityStrength: SmartComposeRouteIdentityStrength,
    val observedAtEpochMillis: Long,
    /** Encrypted device-local labels used only to explain this exact choice to the user. */
    val presentation: SmartComposeRoutePresentation = SmartComposeRoutePresentation.Empty,
    /** Process-local source used only to reopen the exact conversation after a handoff. */
    val sourceNotificationKey: String? = null,
)

/** Durable route knowledge joined to an executable handle when one exists in this process. */
internal data class SmartComposeRouteDiscovery(
    val routeId: SmartComposeRouteId,
    val key: SmartComposeRouteKey,
    val identityStrength: SmartComposeRouteIdentityStrength,
    val observedAtEpochMillis: Long,
    val presentation: SmartComposeRoutePresentation = SmartComposeRoutePresentation.Empty,
    val executable: SmartComposeRouteCandidate?,
)

internal sealed interface SmartComposeRouteResolution {
    data class Ready(val candidate: SmartComposeRouteCandidate) :
        SmartComposeRouteResolution

    data class NeedsExactRouteChoice(val candidates: List<SmartComposeRouteCandidate>) :
        SmartComposeRouteResolution {
        init {
            require(candidates.size > 1)
        }
    }

    data object NoSavedRoute : SmartComposeRouteResolution
    data class SavedRouteUnavailable(val routes: List<SmartComposeRouteDiscovery>) :
        SmartComposeRouteResolution {
        init {
            require(routes.isNotEmpty())
            require(routes.none { it.executable != null })
        }
    }
    data class IndistinguishableRoutes(val candidates: List<SmartComposeRouteCandidate>) :
        SmartComposeRouteResolution {
        init {
            require(candidates.size > 1)
        }
    }
    data object InvalidRecipient : SmartComposeRouteResolution
}

/**
 * Resolves only executable handles belonging to the chosen provider and exact recipient.
 * Candidate order is stable by provider/profile identity. Notification recency never visually
 * favors one ambiguous account merely because it notified most recently.
 */
internal object SmartComposeRouteResolver {
    /**
     * Finds every saved route that can be joined to the selected recipient. An executable handle is
     * attached when the current process still owns one; durable knowledge is never hidden merely
     * because the handle is temporarily unavailable.
     *
     * Provider preference is intentionally absent here. Ordinary Android contacts need the full
     * set for the manual chooser even though automatic sending may later filter that set to an
     * explicitly selected favorite or launcher provider.
     */
    fun discover(
        recipient: SmartComposeRouteRecipientSelector,
        records: List<SmartComposeRouteRecord>,
        handles: List<SmartComposeRouteHandleSnapshot<*, *>>,
    ): List<SmartComposeRouteDiscovery> {
        if (!recipient.isUsable) return emptyList()
        val explicitConversation = recipient.explicitConversationTarget?.isExactConversation == true
        val handlesByKey = handles.associateBy(SmartComposeRouteHandleSnapshot<*, *>::key)
        val durable = records.asSequence()
            .filter { it.status == SmartComposeRouteRecordStatus.KNOWN }
            .filter { record -> recipient.matchesExactRecipient(record.key) }
            .filter { record ->
                record.identityStrength.isEligibleForAutomaticSend(explicitConversation)
            }
            .map { record ->
                val handle = handlesByKey[record.key]
                    ?.takeIf { it.routeId == record.routeId }
                SmartComposeRouteDiscovery(
                    routeId = record.routeId,
                    key = record.key,
                    identityStrength = record.identityStrength,
                    observedAtEpochMillis = record.lastObservedEpochMillis,
                    presentation = record.presentation,
                    executable = handle?.toCandidate(record.presentation),
                )
            }
            .toList()
        val durableKeys = durable.mapTo(mutableSetOf(), SmartComposeRouteDiscovery::key)
        val volatile = handles.asSequence()
            .filter { it.key !in durableKeys }
            .filter { handle -> recipient.matchesExactRecipient(handle.key) }
            .filter { handle ->
                handle.identityStrength.isEligibleForAutomaticSend(explicitConversation)
            }
            .map { handle ->
                SmartComposeRouteDiscovery(
                    routeId = handle.routeId,
                    key = handle.key,
                    identityStrength = handle.identityStrength,
                    observedAtEpochMillis = handle.observedAtEpochMillis,
                    presentation = SmartComposeRoutePresentation.Empty,
                    executable = handle.toCandidate(),
                )
            }
            .toList()
        return (durable + volatile)
            .distinctBy(SmartComposeRouteDiscovery::key)
            .sortedWith(DISCOVERY_ORDER)
            .toList()
    }

    fun resolve(
        preference: SmartComposeRoutePreference,
        recipient: SmartComposeRouteRecipientSelector,
        records: List<SmartComposeRouteRecord>,
        handles: List<SmartComposeRouteHandleSnapshot<*, *>>,
    ): SmartComposeRouteResolution {
        if (!recipient.isUsable) return SmartComposeRouteResolution.InvalidRecipient
        val discoveries = discover(recipient, records, handles)
            .filter { route -> preference.matchesChosenProvider(route.key) }
        val candidates = discoveries.mapNotNull(SmartComposeRouteDiscovery::executable)

        return when (candidates.size) {
            0 -> if (discoveries.isEmpty()) {
                SmartComposeRouteResolution.NoSavedRoute
            } else {
                SmartComposeRouteResolution.SavedRouteUnavailable(discoveries)
            }
            1 -> SmartComposeRouteResolution.Ready(candidates.single())
            else -> SmartComposeRouteResolution.NeedsExactRouteChoice(candidates)
        }
    }

    private fun SmartComposeRouteHandleSnapshot<*, *>.toCandidate(
        presentation: SmartComposeRoutePresentation = SmartComposeRoutePresentation.Empty,
    ) =
        SmartComposeRouteCandidate(
            routeId = routeId,
            key = key,
            generation = generation,
            lifecycle = lifecycle,
            identityStrength = identityStrength,
            observedAtEpochMillis = observedAtEpochMillis,
            presentation = presentation,
            sourceNotificationKey = sourceNotificationKey,
        )

    private fun SmartComposeRouteRecipientSelector.matchesExactRecipient(
        key: SmartComposeRouteKey,
    ): Boolean = explicitConversationTarget
        ?.takeIf(SmartComposeRoutePreferenceTarget::isExactConversation)
        ?.matches(key)
        ?: (
            key.minkRecipientFingerprint in minkRecipientFingerprints ||
                endpointFingerprint != null && endpointFingerprint == key.endpointFingerprint
            )

    private val DISCOVERY_ORDER = compareBy<SmartComposeRouteDiscovery>(
        { if (it.executable?.lifecycle == SmartComposeRouteHandleLifecycle.ACTIVE) 0 else 1 },
        { if (it.executable != null) 0 else 1 },
        { it.key.packageName },
        { it.key.userSerial },
        { it.key.providerConversationFingerprint },
    )
}

/** Applies the already-resolved provider choice without changing the selected recipient. */
internal fun SmartComposeRoutePreference.matchesChosenProvider(
    key: SmartComposeRouteKey,
): Boolean = when (this) {
    SmartComposeRoutePreference.Inherit -> false
    SmartComposeRoutePreference.SystemMessages ->
        key.integrationId == MessagingProviderCatalog.SYSTEM_DEFAULT_PROVIDER_ID
    is SmartComposeRoutePreference.Integration -> when {
        target.integrationId == LEGACY_PACKAGE_INTEGRATION_ID ->
            target.packageName == key.packageName
        else -> target.matches(key)
    }
}

/** Removes same-provider/profile groups whose user-facing labels cannot be told apart safely. */
internal fun List<SmartComposeRouteCandidate>.visuallyDistinguishableChoices():
    List<SmartComposeRouteCandidate> =
    groupBy { candidate ->
        candidate.key.packageName to candidate.key.userSerial
    }.values.flatMap { sameProfileChoices ->
        if (sameProfileChoices.size == 1) return@flatMap sameProfileChoices
        val labels = sameProfileChoices.map { candidate ->
            candidate.presentation.labels().firstOrNull()?.lowercase(Locale.ROOT)
        }
        if (labels.none(String?::isNullOrBlank) && labels.distinct().size == labels.size) {
            sameProfileChoices
        } else {
            emptyList()
        }
    }
