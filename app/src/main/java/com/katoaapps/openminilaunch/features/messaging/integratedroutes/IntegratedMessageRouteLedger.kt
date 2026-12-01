package com.katoaapps.openminilaunch.features.messaging.integratedroutes

/**
 * Durable provider-scoped route metadata.
 *
 * This class never accepts a message body, display name, raw address, or Android executable
 * object. Failed loads remain fail-closed until explicit recovery so a transient storage problem
 * cannot overwrite the last successfully persisted snapshot.
 */
internal class IntegratedMessageRouteLedger(
    private val persistence: IntegratedMessageRouteLedgerPersistence,
    private val idGenerator: IntegratedMessageRouteIdGenerator,
) {
    private var state: State = State.NotLoaded

    @Synchronized
    fun upsertReadyRoute(
        key: IntegratedMessageRouteKey,
        identityStrength: IntegratedMessageRouteIdentityStrength,
        observedAtEpochMillis: Long,
    ): IntegratedMessageRouteLedgerUpsertResult {
        val rejection = when (identityStrength) {
            IntegratedMessageRouteIdentityStrength.WEAK ->
                IntegratedMessageRouteRejectionReason.WEAK_IDENTITY
            IntegratedMessageRouteIdentityStrength.REJECTED ->
                IntegratedMessageRouteRejectionReason.REJECTED_IDENTITY
            IntegratedMessageRouteIdentityStrength.EXACT,
            IntegratedMessageRouteIdentityStrength.PROVIDER_EXACT,
            -> null
        }
        if (rejection != null) return IntegratedMessageRouteLedgerUpsertResult.Rejected(rejection)
        if (observedAtEpochMillis < 0L) {
            return IntegratedMessageRouteLedgerUpsertResult.Rejected(
                IntegratedMessageRouteRejectionReason.INVALID_OBSERVED_TIME,
            )
        }

        val currentState = ensureLoaded()
        val records = (currentState as? State.Loaded)?.records
        val existing = records?.get(key)
        if (existing != null && observedAtEpochMillis < existing.lastObservedEpochMillis) {
            return IntegratedMessageRouteLedgerUpsertResult.IgnoredStale(existing)
        }
        val candidate = IntegratedMessageRouteRecord(
            routeId = existing?.routeId ?: idGenerator.nextId(),
            key = key,
            identityStrength = identityStrength,
            status = IntegratedMessageRouteRecordStatus.KNOWN,
            observedReadiness = IntegratedMessageRouteObservedReadiness.READY_WHEN_OBSERVED,
            lastObservedEpochMillis = observedAtEpochMillis,
        )
        if (records == null) {
            return IntegratedMessageRouteLedgerUpsertResult.VolatileOnly(
                record = candidate,
                failure = (currentState as State.Unavailable).failure,
            )
        }

        val nextRecords = records.toMutableMap().apply { put(key, candidate) }
        return when (val saveResult = persistence.save(nextRecords.values)) {
            IntegratedMessageRouteLedgerSaveResult.Saved -> {
                state = State.Loaded(nextRecords)
                IntegratedMessageRouteLedgerUpsertResult.Persisted(
                    record = candidate,
                    created = existing == null,
                )
            }
            is IntegratedMessageRouteLedgerSaveResult.Failed ->
                IntegratedMessageRouteLedgerUpsertResult.VolatileOnly(
                    record = candidate,
                    failure = saveResult.failure,
                )
        }
    }

    @Synchronized
    fun query(key: IntegratedMessageRouteKey): IntegratedMessageRouteLedgerQueryResult =
        when (val currentState = ensureLoaded()) {
            is State.Loaded -> currentState.records[key]
                ?.let(IntegratedMessageRouteLedgerQueryResult::Found)
                ?: IntegratedMessageRouteLedgerQueryResult.Missing
            is State.Unavailable -> IntegratedMessageRouteLedgerQueryResult.Unavailable(
                currentState.failure,
            )
            State.NotLoaded -> error("ensureLoaded returned NotLoaded")
        }

    @Synchronized
    fun snapshot(): IntegratedMessageRouteLedgerLoadResult = when (val currentState = ensureLoaded()) {
        is State.Loaded -> IntegratedMessageRouteLedgerLoadResult.Loaded(
            currentState.records.values.toList(),
        )
        is State.Unavailable -> IntegratedMessageRouteLedgerLoadResult.Unavailable(
            currentState.failure,
        )
        State.NotLoaded -> error("ensureLoaded returned NotLoaded")
    }

    @Synchronized
    fun markInvalid(
        key: IntegratedMessageRouteKey,
        observedAtEpochMillis: Long,
    ): IntegratedMessageRouteLedgerMutationResult {
        require(observedAtEpochMillis >= 0L)
        val currentState = ensureLoaded()
        if (currentState is State.Unavailable) {
            return IntegratedMessageRouteLedgerMutationResult.Failed(currentState.failure)
        }
        val records = (currentState as State.Loaded).records
        val existing = records[key]
            ?: return IntegratedMessageRouteLedgerMutationResult.Persisted(changedCount = 0)
        if (observedAtEpochMillis < existing.lastObservedEpochMillis) {
            return IntegratedMessageRouteLedgerMutationResult.Persisted(changedCount = 0)
        }
        val nextRecords = records.toMutableMap().apply {
            put(
                key,
                existing.copy(
                    status = IntegratedMessageRouteRecordStatus.INVALID,
                    observedReadiness =
                        IntegratedMessageRouteObservedReadiness.UNARMED_WHEN_OBSERVED,
                    lastObservedEpochMillis = observedAtEpochMillis,
                ),
            )
        }
        return saveMutation(nextRecords, changedCount = 1)
    }

    /**
     * Retention is deliberately caller-driven. Later preference work must pass favorite/default
     * route IDs here so they can never expire merely because their provider has been quiet.
     */
    @Synchronized
    fun pruneUnpreferredRoutes(
        nowEpochMillis: Long,
        protectedRouteIds: Set<IntegratedMessageRouteId>,
        retentionMillis: Long = DEFAULT_UNPREFERRED_RETENTION_MILLIS,
    ): IntegratedMessageRouteLedgerMutationResult {
        require(nowEpochMillis >= 0L)
        require(retentionMillis > 0L)
        val observedBeforeEpochMillis = (nowEpochMillis - retentionMillis).coerceAtLeast(0L)
        val currentState = ensureLoaded()
        if (currentState is State.Unavailable) {
            return IntegratedMessageRouteLedgerMutationResult.Failed(currentState.failure)
        }
        val records = (currentState as State.Loaded).records
        val nextRecords = records.filterValues { record ->
            record.routeId in protectedRouteIds ||
                record.lastObservedEpochMillis >= observedBeforeEpochMillis
        }
        val changedCount = records.size - nextRecords.size
        if (changedCount == 0) {
            return IntegratedMessageRouteLedgerMutationResult.Persisted(changedCount = 0)
        }
        return saveMutation(nextRecords, changedCount)
    }

    @Synchronized
    fun removeRoute(key: IntegratedMessageRouteKey): IntegratedMessageRouteLedgerMutationResult {
        val currentState = ensureLoaded()
        if (currentState is State.Unavailable) {
            return IntegratedMessageRouteLedgerMutationResult.Failed(currentState.failure)
        }
        val records = (currentState as State.Loaded).records
        if (key !in records) {
            return IntegratedMessageRouteLedgerMutationResult.Persisted(changedCount = 0)
        }
        return saveMutation(records - key, changedCount = 1)
    }

    @Synchronized
    fun clearLearnedRoutes(): IntegratedMessageRouteLedgerMutationResult =
        when (val result = persistence.clear()) {
            IntegratedMessageRouteLedgerSaveResult.Saved -> {
                val count = (state as? State.Loaded)?.records?.size ?: 0
                state = State.Loaded(emptyMap())
                IntegratedMessageRouteLedgerMutationResult.Persisted(count)
            }
            is IntegratedMessageRouteLedgerSaveResult.Failed ->
                IntegratedMessageRouteLedgerMutationResult.Failed(result.failure)
        }

    /** User-confirmed recovery for corrupt or permanently unavailable encrypted storage. */
    @Synchronized
    fun recoverUnavailableStorage(): IntegratedMessageRouteLedgerMutationResult =
        when (val result = persistence.clearAndResetKey()) {
            IntegratedMessageRouteLedgerSaveResult.Saved -> {
                state = State.Loaded(emptyMap())
                IntegratedMessageRouteLedgerMutationResult.Persisted(changedCount = 0)
            }
            is IntegratedMessageRouteLedgerSaveResult.Failed -> {
                state = State.Unavailable(result.failure)
                IntegratedMessageRouteLedgerMutationResult.Failed(result.failure)
            }
        }

    private fun ensureLoaded(): State {
        if (state != State.NotLoaded) return state
        state = when (val loadResult = persistence.load()) {
            is IntegratedMessageRouteLedgerLoadResult.Loaded -> State.Loaded(
                loadResult.records.associateBy(IntegratedMessageRouteRecord::key),
            )
            is IntegratedMessageRouteLedgerLoadResult.Unavailable ->
                State.Unavailable(loadResult.failure)
        }
        return state
    }

    private fun saveMutation(
        nextRecords: Map<IntegratedMessageRouteKey, IntegratedMessageRouteRecord>,
        changedCount: Int,
    ): IntegratedMessageRouteLedgerMutationResult = when (
        val result = persistence.save(nextRecords.values)
    ) {
        IntegratedMessageRouteLedgerSaveResult.Saved -> {
            state = State.Loaded(nextRecords)
            IntegratedMessageRouteLedgerMutationResult.Persisted(changedCount)
        }
        is IntegratedMessageRouteLedgerSaveResult.Failed ->
            IntegratedMessageRouteLedgerMutationResult.Failed(result.failure)
    }

    private sealed interface State {
        data object NotLoaded : State
        data class Loaded(
            val records: Map<IntegratedMessageRouteKey, IntegratedMessageRouteRecord>,
        ) : State
        data class Unavailable(val failure: IntegratedMessageRouteStorageFailure) : State
    }

    companion object {
        /** Conservative default; favorite/default routes must be supplied as protected IDs. */
        const val DEFAULT_UNPREFERRED_RETENTION_MILLIS: Long = 180L * 24L * 60L * 60L * 1_000L
    }
}
