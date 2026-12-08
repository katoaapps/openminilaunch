package com.katoaapps.openminilaunch.features.messaging.smartcompose

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal sealed interface SmartComposeRouteProtectionSnapshot {
    data class Available(
        val targets: Set<SmartComposeRoutePreferenceTarget>,
    ) : SmartComposeRouteProtectionSnapshot

    data object Unavailable : SmartComposeRouteProtectionSnapshot
}

internal fun interface SmartComposeRouteProtectionSource {
    fun snapshot(): SmartComposeRouteProtectionSnapshot
}

internal sealed interface SmartComposeRouteMaintenanceRunResult {
    data class Completed(
        val mutation: SmartComposeRouteLedgerMutationResult,
    ) : SmartComposeRouteMaintenanceRunResult

    data object ProtectionUnavailable : SmartComposeRouteMaintenanceRunResult
}

internal sealed interface SmartComposeRouteCapacityResult {
    data class Ready(
        val evictedRouteId: SmartComposeRouteId? = null,
    ) : SmartComposeRouteCapacityResult

    data object ProtectedCapacityExhausted : SmartComposeRouteCapacityResult

    data object ProtectionUnavailable : SmartComposeRouteCapacityResult

    data class CandidateRejected(
        val reason: SmartComposeRouteRejectionReason,
    ) : SmartComposeRouteCapacityResult

    data class StorageUnavailable(
        val failure: SmartComposeRouteStorageFailure,
    ) : SmartComposeRouteCapacityResult
}

/**
 * Owns the low-frequency durable-route lifecycle policy.
 *
 * Retention runs at most once per process. Capacity is checked before each production ingest, but
 * only reads Favorite protection state when the encrypted ledger is actually full.
 */
internal class SmartComposeRouteMaintenance<Action : Any, Input : Any>(
    private val writer: SmartComposeRouteWriter<Action, Input>,
    private val protectionSource: SmartComposeRouteProtectionSource,
    private val nowEpochMillis: () -> Long = System::currentTimeMillis,
) {
    private val lifecycleMutex = Mutex()
    private var retentionResult: SmartComposeRouteMaintenanceRunResult? = null

    suspend fun runRetention(): SmartComposeRouteMaintenanceRunResult = lifecycleMutex.withLock {
        retentionResult ?: when (val protection = protectionSource.snapshot()) {
            is SmartComposeRouteProtectionSnapshot.Available ->
                SmartComposeRouteMaintenanceRunResult.Completed(
                    writer.pruneUnpreferredRoutes(
                        nowEpochMillis = nowEpochMillis().coerceAtLeast(0L),
                        protectedTargets = protection.targets,
                    ),
                )
            SmartComposeRouteProtectionSnapshot.Unavailable ->
                SmartComposeRouteMaintenanceRunResult.ProtectionUnavailable
        }.also { retentionResult = it }
    }

    suspend fun prepareForIngest(
        candidate: SmartComposeRouteWriteCandidate<Action, Input>,
    ): SmartComposeRouteCapacityResult {
        runRetention()
        return writer.ensureCapacityFor(
            candidate = candidate,
            protectionSnapshot = protectionSource::snapshot,
        )
    }
}
