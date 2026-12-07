package com.katoaapps.openminilaunch.features.messaging.smartcompose

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal data class SmartComposeRouteWriteCandidate<Action : Any, Input : Any>(
    val key: SmartComposeRouteKey,
    val identityStrength: SmartComposeRouteIdentityStrength,
    val replyAction: Action,
    val freeFormInputs: List<Input>,
    val sourceNotificationKey: String,
    val observedAtEpochMillis: Long,
    val observationSource: SmartComposeRouteObservationSource =
        SmartComposeRouteObservationSource.LIVE,
    val creatorPackageName: String,
    val creatorUserSerial: Long,
    val presentation: SmartComposeRoutePresentation = SmartComposeRoutePresentation.Empty,
)

internal sealed interface SmartComposeRouteWriteResult {
    data class Learned(
        val availability: SmartComposeRouteAvailability,
        val generation: Long,
        val created: Boolean,
        val evictedRouteId: SmartComposeRouteId?,
    ) : SmartComposeRouteWriteResult

    data class LearnedWithoutHandle(
        val record: SmartComposeRouteRecord,
        val created: Boolean,
        val reason: SmartComposeRouteRejectionReason,
    ) : SmartComposeRouteWriteResult

    data class IgnoredStale(val current: SmartComposeRouteRecord) :
        SmartComposeRouteWriteResult

    data class Rejected(val reason: SmartComposeRouteRejectionReason) :
        SmartComposeRouteWriteResult
}

/**
 * Shared serialized write path for live notification callbacks and the later route primer.
 * Conversation-feed storage is intentionally not part of this class.
 */
internal class SmartComposeRouteWriter<Action : Any, Input : Any>(
    private val ledger: SmartComposeRouteLedger,
    private val vault: SmartComposeRouteHandleVault<Action, Input>,
) {
    private val writerMutex = Mutex()
    private var generation = 0L

    suspend fun ingest(
        candidate: SmartComposeRouteWriteCandidate<Action, Input>,
    ): SmartComposeRouteWriteResult = writerMutex.withLock {
        validate(candidate)?.let { return@withLock SmartComposeRouteWriteResult.Rejected(it) }
        when (
            val ledgerResult = ledger.upsertReadyRoute(
                key = candidate.key,
                identityStrength = candidate.identityStrength,
                observedAtEpochMillis = candidate.observedAtEpochMillis,
                presentation = candidate.presentation,
            )
        ) {
            is SmartComposeRouteLedgerUpsertResult.Rejected ->
                SmartComposeRouteWriteResult.Rejected(ledgerResult.reason)
            is SmartComposeRouteLedgerUpsertResult.IgnoredStale -> installHandle(
                candidate = candidate,
                record = ledgerResult.current,
                durability = SmartComposeRouteDurability.DURABLE,
                created = false,
            )
            is SmartComposeRouteLedgerUpsertResult.Persisted -> installHandle(
                candidate = candidate,
                record = ledgerResult.record,
                durability = SmartComposeRouteDurability.DURABLE,
                created = ledgerResult.created,
            )
            is SmartComposeRouteLedgerUpsertResult.VolatileOnly -> installHandle(
                candidate = candidate,
                record = ledgerResult.record,
                durability = SmartComposeRouteDurability.VOLATILE,
                created = false,
            )
        }
    }

    suspend fun notificationRemoved(
        key: SmartComposeRouteKey,
        sourceNotificationKey: String,
        generation: Long,
    ): SmartComposeRouteHandleMutationResult = writerMutex.withLock {
        vault.retain(key, sourceNotificationKey, generation)
    }

    /** Clears both durable route knowledge and every process-local executable reply handle. */
    suspend fun clearLocalData(): SmartComposeRouteLedgerMutationResult = writerMutex.withLock {
        val result = ledger.clearLearnedRoutes()
        // Even when durable deletion fails, stop this process from continuing to use retained
        // provider actions. The failure remains visible so the user can retry the disk cleanup.
        vault.clear()
        result
    }

    suspend fun pruneUnpreferredRoutes(
        nowEpochMillis: Long,
        protectedTargets: Set<SmartComposeRoutePreferenceTarget>,
        retentionMillis: Long = SmartComposeRouteLedger.DEFAULT_UNPREFERRED_RETENTION_MILLIS,
    ): SmartComposeRouteLedgerMutationResult = writerMutex.withLock {
        val snapshot = ledger.snapshot()
        if (snapshot is SmartComposeRouteLedgerLoadResult.Unavailable) {
            return@withLock SmartComposeRouteLedgerMutationResult.Failed(snapshot.failure)
        }
        val records = (snapshot as SmartComposeRouteLedgerLoadResult.Loaded).records
        val protectedRouteIds = records.protectedRouteIds(protectedTargets)
        val observedBefore = (nowEpochMillis - retentionMillis).coerceAtLeast(0L)
        val removableKeys = records.asSequence()
            .filter { record ->
                record.routeId !in protectedRouteIds &&
                    record.lastObservedEpochMillis < observedBefore
            }
            .mapTo(mutableSetOf(), SmartComposeRouteRecord::key)
        val result = ledger.pruneUnpreferredRoutes(
            nowEpochMillis = nowEpochMillis,
            protectedRouteIds = protectedRouteIds,
            retentionMillis = retentionMillis,
        )
        if (result is SmartComposeRouteLedgerMutationResult.Persisted && result.changedCount > 0) {
            removableKeys.forEach(vault::remove)
        }
        result
    }

    /** Makes one deterministic slot before a new durable route reaches the codec boundary. */
    suspend fun ensureCapacityFor(
        candidate: SmartComposeRouteWriteCandidate<Action, Input>,
        protectionSnapshot: () -> SmartComposeRouteProtectionSnapshot,
    ): SmartComposeRouteCapacityResult = writerMutex.withLock {
        validate(candidate)?.let {
            return@withLock SmartComposeRouteCapacityResult.CandidateRejected(it)
        }
        when (val snapshot = ledger.snapshot()) {
            is SmartComposeRouteLedgerLoadResult.Unavailable ->
                SmartComposeRouteCapacityResult.StorageUnavailable(snapshot.failure)
            is SmartComposeRouteLedgerLoadResult.Loaded -> {
                if (
                    snapshot.records.any { it.key == candidate.key } ||
                    snapshot.records.size < SMART_COMPOSE_ROUTE_MAX_RECORDS
                ) {
                    return@withLock SmartComposeRouteCapacityResult.Ready()
                }
                val protectedTargets = when (val protection = protectionSnapshot()) {
                    is SmartComposeRouteProtectionSnapshot.Available -> protection.targets
                    SmartComposeRouteProtectionSnapshot.Unavailable ->
                        return@withLock SmartComposeRouteCapacityResult.ProtectionUnavailable
                }
                val protectedRouteIds = snapshot.records.protectedRouteIds(protectedTargets)
                val eviction = snapshot.records.asSequence()
                    .filterNot { it.routeId in protectedRouteIds }
                    .minWithOrNull(
                        compareBy<SmartComposeRouteRecord>(
                            SmartComposeRouteRecord::lastObservedEpochMillis,
                        ).thenBy { it.routeId.value },
                    )
                    ?: return@withLock SmartComposeRouteCapacityResult.ProtectedCapacityExhausted
                when (val removal = ledger.removeRoute(eviction.key)) {
                    is SmartComposeRouteLedgerMutationResult.Failed ->
                        SmartComposeRouteCapacityResult.StorageUnavailable(removal.failure)
                    is SmartComposeRouteLedgerMutationResult.Persisted -> {
                        if (removal.changedCount > 0) vault.remove(eviction.key)
                        SmartComposeRouteCapacityResult.Ready(eviction.routeId)
                    }
                }
            }
        }
    }

    suspend fun availability(
        key: SmartComposeRouteKey,
    ): SmartComposeRouteAvailabilityResult = writerMutex.withLock {
        val handle = vault.snapshot(key)
        val durable = ledger.query(key)
        if (handle != null) {
            val isDurable = durable is SmartComposeRouteLedgerQueryResult.Found &&
                durable.record.routeId == handle.routeId
            return@withLock SmartComposeRouteAvailabilityResult.Available(
                SmartComposeRouteAvailability(
                    routeId = handle.routeId,
                    state = when (handle.lifecycle) {
                        SmartComposeRouteHandleLifecycle.ACTIVE ->
                            SmartComposeRouteRuntimeState.READY_ACTIVE
                        SmartComposeRouteHandleLifecycle.RETAINED ->
                            SmartComposeRouteRuntimeState.READY_RETAINED
                    },
                    durability = if (isDurable) {
                        SmartComposeRouteDurability.DURABLE
                    } else {
                        SmartComposeRouteDurability.VOLATILE
                    },
                ),
            )
        }
        when (durable) {
            is SmartComposeRouteLedgerQueryResult.Found ->
                SmartComposeRouteAvailabilityResult.Available(
                    SmartComposeRouteAvailability(
                        routeId = durable.record.routeId,
                        state = if (
                            durable.record.status == SmartComposeRouteRecordStatus.INVALID
                        ) {
                            SmartComposeRouteRuntimeState.INVALID
                        } else {
                            SmartComposeRouteRuntimeState.KNOWN_SAVED
                        },
                        durability = SmartComposeRouteDurability.DURABLE,
                    ),
                )
            SmartComposeRouteLedgerQueryResult.Missing ->
                SmartComposeRouteAvailabilityResult.Missing
            is SmartComposeRouteLedgerQueryResult.Unavailable ->
                SmartComposeRouteAvailabilityResult.StorageUnavailable(durable.failure)
        }
    }

    /** Returns the immutable generation that a later send operation will attempt. */
    suspend fun handleSnapshot(
        key: SmartComposeRouteKey,
    ): SmartComposeRouteHandleSnapshot<Action, Input>? = writerMutex.withLock {
        vault.snapshot(key)
    }

    /** Freezes every currently executable handle for one deterministic resolution pass. */
    suspend fun handleSnapshots(): List<SmartComposeRouteHandleSnapshot<Action, Input>> =
        writerMutex.withLock { vault.snapshots() }

    /** Durable route knowledge remains available even when no process-local action is executable. */
    suspend fun routeRecords(): SmartComposeRouteLedgerLoadResult = writerMutex.withLock {
        ledger.snapshot()
    }

    private fun installHandle(
        candidate: SmartComposeRouteWriteCandidate<Action, Input>,
        record: SmartComposeRouteRecord,
        durability: SmartComposeRouteDurability,
        created: Boolean,
    ): SmartComposeRouteWriteResult {
        generation += 1L
        val installResult = vault.install(
            SmartComposeRouteHandleSnapshot(
                routeId = record.routeId,
                key = candidate.key,
                identityStrength = candidate.identityStrength,
                generation = generation,
                replyAction = candidate.replyAction,
                freeFormInputs = candidate.freeFormInputs.toList(),
                sourceNotificationKey = candidate.sourceNotificationKey,
                observedAtEpochMillis = candidate.observedAtEpochMillis,
                observationSource = candidate.observationSource,
                lifecycle = SmartComposeRouteHandleLifecycle.ACTIVE,
                creatorPackageName = candidate.creatorPackageName,
                creatorUserSerial = candidate.creatorUserSerial,
            ),
        )
        return when (installResult) {
            is SmartComposeRouteHandleInstallResult.Installed ->
                SmartComposeRouteWriteResult.Learned(
                    availability = SmartComposeRouteAvailability(
                        routeId = record.routeId,
                        state = SmartComposeRouteRuntimeState.READY_ACTIVE,
                        durability = durability,
                    ),
                    generation = installResult.snapshot.generation,
                    created = created,
                    evictedRouteId = installResult.evictedRouteId,
                )
            is SmartComposeRouteHandleInstallResult.IgnoredStale ->
                SmartComposeRouteWriteResult.IgnoredStale(record)
            is SmartComposeRouteHandleInstallResult.Rejected ->
                SmartComposeRouteWriteResult.LearnedWithoutHandle(
                    record = record,
                    created = created,
                    reason = installResult.reason,
                )
        }
    }

    private fun validate(
        candidate: SmartComposeRouteWriteCandidate<Action, Input>,
    ): SmartComposeRouteRejectionReason? = when {
        candidate.identityStrength == SmartComposeRouteIdentityStrength.WEAK ->
            SmartComposeRouteRejectionReason.WEAK_IDENTITY
        candidate.identityStrength == SmartComposeRouteIdentityStrength.REJECTED ->
            SmartComposeRouteRejectionReason.REJECTED_IDENTITY
        candidate.creatorPackageName != candidate.key.packageName ->
            SmartComposeRouteRejectionReason.CREATOR_PACKAGE_MISMATCH
        candidate.creatorUserSerial != candidate.key.userSerial ->
            SmartComposeRouteRejectionReason.CREATOR_PROFILE_MISMATCH
        candidate.freeFormInputs.isEmpty() ->
            SmartComposeRouteRejectionReason.NO_FREE_FORM_INPUT
        candidate.sourceNotificationKey.isBlank() ->
            SmartComposeRouteRejectionReason.INVALID_SOURCE_NOTIFICATION
        candidate.observedAtEpochMillis < 0L ->
            SmartComposeRouteRejectionReason.INVALID_OBSERVED_TIME
        else -> null
    }
}

private fun Iterable<SmartComposeRouteRecord>.protectedRouteIds(
    protectedTargets: Set<SmartComposeRoutePreferenceTarget>,
): Set<SmartComposeRouteId> {
    val exactTargets = protectedTargets.filter(SmartComposeRoutePreferenceTarget::isExactConversation)
    if (exactTargets.isEmpty()) return emptySet()
    return asSequence()
        .filter { record -> exactTargets.any { target -> target.matches(record.key) } }
        .mapTo(mutableSetOf(), SmartComposeRouteRecord::routeId)
}
