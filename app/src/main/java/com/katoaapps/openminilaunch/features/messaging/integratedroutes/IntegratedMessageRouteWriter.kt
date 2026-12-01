package com.katoaapps.openminilaunch.features.messaging.integratedroutes

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal data class IntegratedMessageRouteWriteCandidate<Action : Any, Input : Any>(
    val key: IntegratedMessageRouteKey,
    val identityStrength: IntegratedMessageRouteIdentityStrength,
    val replyAction: Action,
    val freeFormInputs: List<Input>,
    val sourceNotificationKey: String,
    val observedAtEpochMillis: Long,
    val observationSource: IntegratedMessageRouteObservationSource =
        IntegratedMessageRouteObservationSource.LIVE,
    val creatorPackageName: String,
    val creatorUserSerial: Long,
)

internal sealed interface IntegratedMessageRouteWriteResult {
    data class Learned(
        val availability: IntegratedMessageRouteAvailability,
        val generation: Long,
        val created: Boolean,
        val evictedRouteId: IntegratedMessageRouteId?,
    ) : IntegratedMessageRouteWriteResult

    data class LearnedWithoutHandle(
        val record: IntegratedMessageRouteRecord,
        val created: Boolean,
        val reason: IntegratedMessageRouteRejectionReason,
    ) : IntegratedMessageRouteWriteResult

    data class IgnoredStale(val current: IntegratedMessageRouteRecord) :
        IntegratedMessageRouteWriteResult

    data class Rejected(val reason: IntegratedMessageRouteRejectionReason) :
        IntegratedMessageRouteWriteResult
}

/**
 * Shared serialized write path for live notification callbacks and the later route primer.
 * Conversation-feed storage is intentionally not part of this class.
 */
internal class IntegratedMessageRouteWriter<Action : Any, Input : Any>(
    private val ledger: IntegratedMessageRouteLedger,
    private val vault: IntegratedMessageRouteHandleVault<Action, Input>,
) {
    private val writerMutex = Mutex()
    private var generation = 0L

    suspend fun ingest(
        candidate: IntegratedMessageRouteWriteCandidate<Action, Input>,
    ): IntegratedMessageRouteWriteResult = writerMutex.withLock {
        validate(candidate)?.let { return@withLock IntegratedMessageRouteWriteResult.Rejected(it) }
        when (
            val ledgerResult = ledger.upsertReadyRoute(
                key = candidate.key,
                identityStrength = candidate.identityStrength,
                observedAtEpochMillis = candidate.observedAtEpochMillis,
            )
        ) {
            is IntegratedMessageRouteLedgerUpsertResult.Rejected ->
                IntegratedMessageRouteWriteResult.Rejected(ledgerResult.reason)
            is IntegratedMessageRouteLedgerUpsertResult.IgnoredStale -> installHandle(
                candidate = candidate,
                record = ledgerResult.current,
                durability = IntegratedMessageRouteDurability.DURABLE,
                created = false,
            )
            is IntegratedMessageRouteLedgerUpsertResult.Persisted -> installHandle(
                candidate = candidate,
                record = ledgerResult.record,
                durability = IntegratedMessageRouteDurability.DURABLE,
                created = ledgerResult.created,
            )
            is IntegratedMessageRouteLedgerUpsertResult.VolatileOnly -> installHandle(
                candidate = candidate,
                record = ledgerResult.record,
                durability = IntegratedMessageRouteDurability.VOLATILE,
                created = false,
            )
        }
    }

    suspend fun notificationRemoved(
        key: IntegratedMessageRouteKey,
        sourceNotificationKey: String,
        generation: Long,
    ): IntegratedMessageRouteHandleMutationResult = writerMutex.withLock {
        vault.retain(key, sourceNotificationKey, generation)
    }

    suspend fun disarmFailedHandle(
        key: IntegratedMessageRouteKey,
        generation: Long,
    ): IntegratedMessageRouteHandleMutationResult = writerMutex.withLock {
        vault.disarm(key, generation)
    }

    suspend fun availability(
        key: IntegratedMessageRouteKey,
    ): IntegratedMessageRouteAvailabilityResult = writerMutex.withLock {
        val handle = vault.snapshot(key)
        val durable = ledger.query(key)
        if (handle != null) {
            val isDurable = durable is IntegratedMessageRouteLedgerQueryResult.Found &&
                durable.record.routeId == handle.routeId
            return@withLock IntegratedMessageRouteAvailabilityResult.Available(
                IntegratedMessageRouteAvailability(
                    routeId = handle.routeId,
                    state = when (handle.lifecycle) {
                        IntegratedMessageRouteHandleLifecycle.ACTIVE ->
                            IntegratedMessageRouteRuntimeState.READY_ACTIVE
                        IntegratedMessageRouteHandleLifecycle.RETAINED ->
                            IntegratedMessageRouteRuntimeState.READY_RETAINED
                    },
                    durability = if (isDurable) {
                        IntegratedMessageRouteDurability.DURABLE
                    } else {
                        IntegratedMessageRouteDurability.VOLATILE
                    },
                ),
            )
        }
        when (durable) {
            is IntegratedMessageRouteLedgerQueryResult.Found ->
                IntegratedMessageRouteAvailabilityResult.Available(
                    IntegratedMessageRouteAvailability(
                        routeId = durable.record.routeId,
                        state = if (
                            durable.record.status == IntegratedMessageRouteRecordStatus.INVALID
                        ) {
                            IntegratedMessageRouteRuntimeState.INVALID
                        } else {
                            IntegratedMessageRouteRuntimeState.KNOWN_UNARMED
                        },
                        durability = IntegratedMessageRouteDurability.DURABLE,
                    ),
                )
            IntegratedMessageRouteLedgerQueryResult.Missing ->
                IntegratedMessageRouteAvailabilityResult.Missing
            is IntegratedMessageRouteLedgerQueryResult.Unavailable ->
                IntegratedMessageRouteAvailabilityResult.StorageUnavailable(durable.failure)
        }
    }

    /** Returns the immutable generation that a later send operation must conditionally disarm. */
    suspend fun handleSnapshot(
        key: IntegratedMessageRouteKey,
    ): IntegratedMessageRouteHandleSnapshot<Action, Input>? = writerMutex.withLock {
        vault.snapshot(key)
    }

    /** Freezes every currently executable handle for one deterministic resolution pass. */
    suspend fun handleSnapshots(): List<IntegratedMessageRouteHandleSnapshot<Action, Input>> =
        writerMutex.withLock { vault.snapshots() }

    private fun installHandle(
        candidate: IntegratedMessageRouteWriteCandidate<Action, Input>,
        record: IntegratedMessageRouteRecord,
        durability: IntegratedMessageRouteDurability,
        created: Boolean,
    ): IntegratedMessageRouteWriteResult {
        generation += 1L
        val installResult = vault.install(
            IntegratedMessageRouteHandleSnapshot(
                routeId = record.routeId,
                key = candidate.key,
                identityStrength = candidate.identityStrength,
                generation = generation,
                replyAction = candidate.replyAction,
                freeFormInputs = candidate.freeFormInputs.toList(),
                sourceNotificationKey = candidate.sourceNotificationKey,
                observedAtEpochMillis = candidate.observedAtEpochMillis,
                observationSource = candidate.observationSource,
                lifecycle = IntegratedMessageRouteHandleLifecycle.ACTIVE,
                creatorPackageName = candidate.creatorPackageName,
                creatorUserSerial = candidate.creatorUserSerial,
            ),
        )
        return when (installResult) {
            is IntegratedMessageRouteHandleInstallResult.Installed ->
                IntegratedMessageRouteWriteResult.Learned(
                    availability = IntegratedMessageRouteAvailability(
                        routeId = record.routeId,
                        state = IntegratedMessageRouteRuntimeState.READY_ACTIVE,
                        durability = durability,
                    ),
                    generation = installResult.snapshot.generation,
                    created = created,
                    evictedRouteId = installResult.evictedRouteId,
                )
            is IntegratedMessageRouteHandleInstallResult.IgnoredStale ->
                IntegratedMessageRouteWriteResult.IgnoredStale(record)
            is IntegratedMessageRouteHandleInstallResult.Rejected ->
                IntegratedMessageRouteWriteResult.LearnedWithoutHandle(
                    record = record,
                    created = created,
                    reason = installResult.reason,
                )
        }
    }

    private fun validate(
        candidate: IntegratedMessageRouteWriteCandidate<Action, Input>,
    ): IntegratedMessageRouteRejectionReason? = when {
        candidate.identityStrength == IntegratedMessageRouteIdentityStrength.WEAK ->
            IntegratedMessageRouteRejectionReason.WEAK_IDENTITY
        candidate.identityStrength == IntegratedMessageRouteIdentityStrength.REJECTED ->
            IntegratedMessageRouteRejectionReason.REJECTED_IDENTITY
        candidate.creatorPackageName != candidate.key.packageName ->
            IntegratedMessageRouteRejectionReason.CREATOR_PACKAGE_MISMATCH
        candidate.creatorUserSerial != candidate.key.userSerial ->
            IntegratedMessageRouteRejectionReason.CREATOR_PROFILE_MISMATCH
        candidate.freeFormInputs.isEmpty() ->
            IntegratedMessageRouteRejectionReason.NO_FREE_FORM_INPUT
        candidate.sourceNotificationKey.isBlank() ->
            IntegratedMessageRouteRejectionReason.INVALID_SOURCE_NOTIFICATION
        candidate.observedAtEpochMillis < 0L ->
            IntegratedMessageRouteRejectionReason.INVALID_OBSERVED_TIME
        else -> null
    }
}
