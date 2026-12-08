package com.katoaapps.openminilaunch.features.messaging.smartcompose

internal enum class SmartComposeRouteHandleLifecycle {
    ACTIVE,
    RETAINED,
}

/** Breaks ties between observations with the same provider timestamp. */
internal enum class SmartComposeRouteObservationSource(val priority: Int) {
    SNOOZED_PRIMER(1),
    ACTIVE_PRIMER(2),
    LIVE(3),
}

/** Immutable dispatch snapshot. Android executable objects never leave this process-local type. */
internal data class SmartComposeRouteHandleSnapshot<Action : Any, Input : Any>(
    val routeId: SmartComposeRouteId,
    val key: SmartComposeRouteKey,
    val identityStrength: SmartComposeRouteIdentityStrength,
    val generation: Long,
    val replyAction: Action,
    val freeFormInputs: List<Input>,
    val sourceNotificationKey: String,
    val observedAtEpochMillis: Long,
    val observationSource: SmartComposeRouteObservationSource,
    val lifecycle: SmartComposeRouteHandleLifecycle,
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

internal sealed interface SmartComposeRouteHandleInstallResult<Action : Any, Input : Any> {
    data class Installed<Action : Any, Input : Any>(
        val snapshot: SmartComposeRouteHandleSnapshot<Action, Input>,
        val evictedRouteId: SmartComposeRouteId?,
    ) : SmartComposeRouteHandleInstallResult<Action, Input>

    data class IgnoredStale<Action : Any, Input : Any>(val currentGeneration: Long) :
        SmartComposeRouteHandleInstallResult<Action, Input>

    data class Rejected<Action : Any, Input : Any>(
        val reason: SmartComposeRouteRejectionReason,
    ) : SmartComposeRouteHandleInstallResult<Action, Input>
}

internal sealed interface SmartComposeRouteHandleMutationResult {
    data class Updated(val generation: Long) : SmartComposeRouteHandleMutationResult
    data class IgnoredMismatch(val currentGeneration: Long?) :
        SmartComposeRouteHandleMutationResult
}

/**
 * Bounded process-only ownership of provider reply actions and free-form inputs.
 *
 * Retained handles are evicted before active handles. Within a lifecycle, the oldest observation
 * is evicted first. A newer valid observation always replaces the previous handle for its exact
 * route key; source priority is used only when two observations have the same timestamp.
 */
internal class SmartComposeRouteHandleVault<Action : Any, Input : Any>(
    private val maximumSize: Int = DEFAULT_MAXIMUM_SIZE,
) {
    init {
        require(maximumSize > 0)
    }

    private val handles: LinkedHashMap<
        SmartComposeRouteKey,
        SmartComposeRouteHandleSnapshot<Action, Input>,
        > = linkedMapOf()

    @Synchronized
    fun install(
        snapshot: SmartComposeRouteHandleSnapshot<Action, Input>,
    ): SmartComposeRouteHandleInstallResult<Action, Input> {
        val existing = handles[snapshot.key]
        if (existing != null && (
                snapshot.observedAtEpochMillis < existing.observedAtEpochMillis ||
                    (
                        snapshot.observedAtEpochMillis == existing.observedAtEpochMillis &&
                            snapshot.observationSource.priority <
                            existing.observationSource.priority
                        ) ||
                    snapshot.generation <= existing.generation
                )) {
            return SmartComposeRouteHandleInstallResult.IgnoredStale(existing.generation)
        }
        if (handles.any { (key, value) -> key != snapshot.key && value.routeId == snapshot.routeId }) {
            return SmartComposeRouteHandleInstallResult.Rejected(
                SmartComposeRouteRejectionReason.ROUTE_ID_CONFLICT,
            )
        }

        var evictedRouteId: SmartComposeRouteId? = null
        if (existing == null && handles.size >= maximumSize) {
            val evictionCandidate = (handles.values + snapshot).minWithOrNull(EVICTION_ORDER)
                ?: return SmartComposeRouteHandleInstallResult.Rejected(
                    SmartComposeRouteRejectionReason.CAPACITY_REJECTED,
                )
            if (evictionCandidate === snapshot) {
                return SmartComposeRouteHandleInstallResult.Rejected(
                    SmartComposeRouteRejectionReason.CAPACITY_REJECTED,
                )
            }
            handles.remove(evictionCandidate.key)
            evictedRouteId = evictionCandidate.routeId
        }
        val immutableSnapshot = snapshot.copy(freeFormInputs = snapshot.freeFormInputs.toList())
        handles[snapshot.key] = immutableSnapshot
        return SmartComposeRouteHandleInstallResult.Installed(
            snapshot = immutableSnapshot,
            evictedRouteId = evictedRouteId,
        )
    }

    /** Notification removal only retains the exact source generation that was removed. */
    @Synchronized
    fun retain(
        key: SmartComposeRouteKey,
        sourceNotificationKey: String,
        generation: Long,
    ): SmartComposeRouteHandleMutationResult {
        val current = handles[key]
        if (
            current == null ||
            current.generation != generation ||
            current.sourceNotificationKey != sourceNotificationKey
        ) {
            return SmartComposeRouteHandleMutationResult.IgnoredMismatch(current?.generation)
        }
        handles[key] = current.copy(lifecycle = SmartComposeRouteHandleLifecycle.RETAINED)
        return SmartComposeRouteHandleMutationResult.Updated(generation)
    }

    @Synchronized
    fun snapshot(
        key: SmartComposeRouteKey,
    ): SmartComposeRouteHandleSnapshot<Action, Input>? = handles[key]?.copy(
        freeFormInputs = handles.getValue(key).freeFormInputs.toList(),
    )

    /** Returns detached immutable snapshots so resolution never observes a changing vault. */
    @Synchronized
    fun snapshots(): List<SmartComposeRouteHandleSnapshot<Action, Input>> =
        handles.values.map { snapshot ->
            snapshot.copy(freeFormInputs = snapshot.freeFormInputs.toList())
        }

    @Synchronized
    fun remove(key: SmartComposeRouteKey) {
        handles.remove(key)
    }

    @Synchronized
    fun clear() = handles.clear()

    @Synchronized
    fun size(): Int = handles.size

    private companion object {
        const val DEFAULT_MAXIMUM_SIZE = 64

        val EVICTION_ORDER = compareBy<SmartComposeRouteHandleSnapshot<*, *>>(
            { if (it.lifecycle == SmartComposeRouteHandleLifecycle.RETAINED) 0 else 1 },
            { it.observationSource.priority },
            SmartComposeRouteHandleSnapshot<*, *>::observedAtEpochMillis,
            SmartComposeRouteHandleSnapshot<*, *>::generation,
        )
    }
}
