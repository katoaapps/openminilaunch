package com.katoaapps.openminilaunch.features.messaging.integratedroutes

internal enum class IntegratedMessageRouteHandleLifecycle {
    ACTIVE,
    RETAINED,
}

/** Live callbacks outrank reconnect snapshots; active snapshots outrank snoozed snapshots. */
internal enum class IntegratedMessageRouteObservationSource(val priority: Int) {
    SNOOZED_PRIMER(1),
    ACTIVE_PRIMER(2),
    LIVE(3),
}

/** Immutable dispatch snapshot. Android executable objects never leave this process-local type. */
internal data class IntegratedMessageRouteHandleSnapshot<Action : Any, Input : Any>(
    val routeId: IntegratedMessageRouteId,
    val key: IntegratedMessageRouteKey,
    val identityStrength: IntegratedMessageRouteIdentityStrength,
    val generation: Long,
    val replyAction: Action,
    val freeFormInputs: List<Input>,
    val sourceNotificationKey: String,
    val observedAtEpochMillis: Long,
    val observationSource: IntegratedMessageRouteObservationSource,
    val lifecycle: IntegratedMessageRouteHandleLifecycle,
    val creatorPackageName: String,
    val creatorUserSerial: Long,
) {
    init {
        require(generation > 0L)
        require(freeFormInputs.isNotEmpty())
        require(sourceNotificationKey.isNotBlank())
        require(observedAtEpochMillis >= 0L)
        require(creatorPackageName == key.packageName)
        require(creatorUserSerial == key.userSerial)
    }
}

internal sealed interface IntegratedMessageRouteHandleInstallResult<Action : Any, Input : Any> {
    data class Installed<Action : Any, Input : Any>(
        val snapshot: IntegratedMessageRouteHandleSnapshot<Action, Input>,
        val evictedRouteId: IntegratedMessageRouteId?,
    ) : IntegratedMessageRouteHandleInstallResult<Action, Input>

    data class IgnoredStale<Action : Any, Input : Any>(val currentGeneration: Long) :
        IntegratedMessageRouteHandleInstallResult<Action, Input>

    data class Rejected<Action : Any, Input : Any>(
        val reason: IntegratedMessageRouteRejectionReason,
    ) : IntegratedMessageRouteHandleInstallResult<Action, Input>
}

internal sealed interface IntegratedMessageRouteHandleMutationResult {
    data class Updated(val generation: Long) : IntegratedMessageRouteHandleMutationResult
    data class IgnoredMismatch(val currentGeneration: Long?) :
        IntegratedMessageRouteHandleMutationResult
}

/**
 * Bounded process-only ownership of provider reply actions and free-form inputs.
 *
 * Retained handles are evicted before active handles. Within a lifecycle, the oldest observation
 * is evicted first. An older primer candidate can never evict a newer live handle.
 */
internal class IntegratedMessageRouteHandleVault<Action : Any, Input : Any>(
    private val maximumSize: Int = DEFAULT_MAXIMUM_SIZE,
) {
    init {
        require(maximumSize > 0)
    }

    private val handles: LinkedHashMap<
        IntegratedMessageRouteKey,
        IntegratedMessageRouteHandleSnapshot<Action, Input>,
        > = linkedMapOf()

    @Synchronized
    fun install(
        snapshot: IntegratedMessageRouteHandleSnapshot<Action, Input>,
    ): IntegratedMessageRouteHandleInstallResult<Action, Input> {
        val existing = handles[snapshot.key]
        if (existing != null && (
                snapshot.observationSource.priority < existing.observationSource.priority ||
                    (
                        snapshot.observationSource == existing.observationSource &&
                            snapshot.observedAtEpochMillis < existing.observedAtEpochMillis
                        ) ||
                    snapshot.generation <= existing.generation
                )) {
            return IntegratedMessageRouteHandleInstallResult.IgnoredStale(existing.generation)
        }
        if (handles.any { (key, value) -> key != snapshot.key && value.routeId == snapshot.routeId }) {
            return IntegratedMessageRouteHandleInstallResult.Rejected(
                IntegratedMessageRouteRejectionReason.ROUTE_ID_CONFLICT,
            )
        }

        var evictedRouteId: IntegratedMessageRouteId? = null
        if (existing == null && handles.size >= maximumSize) {
            val evictionCandidate = (handles.values + snapshot).minWithOrNull(EVICTION_ORDER)
                ?: return IntegratedMessageRouteHandleInstallResult.Rejected(
                    IntegratedMessageRouteRejectionReason.CAPACITY_REJECTED,
                )
            if (evictionCandidate === snapshot) {
                return IntegratedMessageRouteHandleInstallResult.Rejected(
                    IntegratedMessageRouteRejectionReason.CAPACITY_REJECTED,
                )
            }
            handles.remove(evictionCandidate.key)
            evictedRouteId = evictionCandidate.routeId
        }
        val immutableSnapshot = snapshot.copy(freeFormInputs = snapshot.freeFormInputs.toList())
        handles[snapshot.key] = immutableSnapshot
        return IntegratedMessageRouteHandleInstallResult.Installed(
            snapshot = immutableSnapshot,
            evictedRouteId = evictedRouteId,
        )
    }

    /** Notification removal only retains the exact source generation that was removed. */
    @Synchronized
    fun retain(
        key: IntegratedMessageRouteKey,
        sourceNotificationKey: String,
        generation: Long,
    ): IntegratedMessageRouteHandleMutationResult {
        val current = handles[key]
        if (
            current == null ||
            current.generation != generation ||
            current.sourceNotificationKey != sourceNotificationKey
        ) {
            return IntegratedMessageRouteHandleMutationResult.IgnoredMismatch(current?.generation)
        }
        handles[key] = current.copy(lifecycle = IntegratedMessageRouteHandleLifecycle.RETAINED)
        return IntegratedMessageRouteHandleMutationResult.Updated(generation)
    }

    /** A send failure can disarm only the immutable generation used by that attempt. */
    @Synchronized
    fun disarm(
        key: IntegratedMessageRouteKey,
        generation: Long,
    ): IntegratedMessageRouteHandleMutationResult {
        val current = handles[key]
        if (current == null || current.generation != generation) {
            return IntegratedMessageRouteHandleMutationResult.IgnoredMismatch(current?.generation)
        }
        handles.remove(key)
        return IntegratedMessageRouteHandleMutationResult.Updated(generation)
    }

    @Synchronized
    fun snapshot(
        key: IntegratedMessageRouteKey,
    ): IntegratedMessageRouteHandleSnapshot<Action, Input>? = handles[key]?.copy(
        freeFormInputs = handles.getValue(key).freeFormInputs.toList(),
    )

    /** Returns detached immutable snapshots so resolution never observes a changing vault. */
    @Synchronized
    fun snapshots(): List<IntegratedMessageRouteHandleSnapshot<Action, Input>> =
        handles.values.map { snapshot ->
            snapshot.copy(freeFormInputs = snapshot.freeFormInputs.toList())
        }

    @Synchronized
    fun clear() = handles.clear()

    @Synchronized
    fun size(): Int = handles.size

    private companion object {
        const val DEFAULT_MAXIMUM_SIZE = 64

        val EVICTION_ORDER = compareBy<IntegratedMessageRouteHandleSnapshot<*, *>>(
            { if (it.lifecycle == IntegratedMessageRouteHandleLifecycle.RETAINED) 0 else 1 },
            { it.observationSource.priority },
            IntegratedMessageRouteHandleSnapshot<*, *>::observedAtEpochMillis,
            IntegratedMessageRouteHandleSnapshot<*, *>::generation,
        )
    }
}
