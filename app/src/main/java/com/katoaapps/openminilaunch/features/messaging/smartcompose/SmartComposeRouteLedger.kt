package com.katoaapps.openminilaunch.features.messaging.smartcompose

/**
 * Durable provider-scoped route metadata.
 *
 * This class never accepts a message body, raw address, or Android executable object. Sanitized
 * provider labels are encrypted presentation metadata and never become matching keys. Failed loads
 * remain fail-closed so a transient storage problem cannot overwrite the persisted snapshot.
 */
internal class SmartComposeRouteLedger(
    private val persistence: SmartComposeRouteLedgerPersistence,
    private val idGenerator: SmartComposeRouteIdGenerator,
) {
    private var state: State = State.NotLoaded

    @Synchronized
    fun upsertReadyRoute(
        key: SmartComposeRouteKey,
        identityStrength: SmartComposeRouteIdentityStrength,
        observedAtEpochMillis: Long,
        presentation: SmartComposeRoutePresentation = SmartComposeRoutePresentation.Empty,
    ): SmartComposeRouteLedgerUpsertResult {
        val rejection = when (identityStrength) {
            SmartComposeRouteIdentityStrength.WEAK ->
                SmartComposeRouteRejectionReason.WEAK_IDENTITY
            SmartComposeRouteIdentityStrength.REJECTED ->
                SmartComposeRouteRejectionReason.REJECTED_IDENTITY
            SmartComposeRouteIdentityStrength.EXACT,
            SmartComposeRouteIdentityStrength.PROVIDER_EXACT,
            -> null
        }
        if (rejection != null) return SmartComposeRouteLedgerUpsertResult.Rejected(rejection)
        if (observedAtEpochMillis < 0L) {
            return SmartComposeRouteLedgerUpsertResult.Rejected(
                SmartComposeRouteRejectionReason.INVALID_OBSERVED_TIME,
            )
        }

        val currentState = ensureLoaded()
        val records = (currentState as? State.Loaded)?.records
        val existing = records?.get(key)
        if (existing != null && observedAtEpochMillis < existing.lastObservedEpochMillis) {
            return SmartComposeRouteLedgerUpsertResult.IgnoredStale(existing)
        }
        val candidate = SmartComposeRouteRecord(
            routeId = existing?.routeId ?: idGenerator.nextId(),
            key = key,
            identityStrength = identityStrength,
            status = SmartComposeRouteRecordStatus.KNOWN,
            observedReadiness = SmartComposeRouteObservedReadiness.READY_WHEN_OBSERVED,
            lastObservedEpochMillis = observedAtEpochMillis,
            presentation = existing?.presentation?.mergeNewer(presentation) ?: presentation,
        )
        if (records == null) {
            return SmartComposeRouteLedgerUpsertResult.VolatileOnly(
                record = candidate,
                failure = (currentState as State.Unavailable).failure,
            )
        }

        val nextRecords = records.toMutableMap().apply { put(key, candidate) }
        return when (val saveResult = persistence.save(nextRecords.values)) {
            SmartComposeRouteLedgerSaveResult.Saved -> {
                state = State.Loaded(nextRecords)
                SmartComposeRouteLedgerUpsertResult.Persisted(
                    record = candidate,
                    created = existing == null,
                )
            }
            is SmartComposeRouteLedgerSaveResult.Failed ->
                SmartComposeRouteLedgerUpsertResult.VolatileOnly(
                    record = candidate,
                    failure = saveResult.failure,
                )
        }
    }

    @Synchronized
    fun query(key: SmartComposeRouteKey): SmartComposeRouteLedgerQueryResult =
        when (val currentState = ensureLoaded()) {
            is State.Loaded -> currentState.records[key]
                ?.let(SmartComposeRouteLedgerQueryResult::Found)
                ?: SmartComposeRouteLedgerQueryResult.Missing
            is State.Unavailable -> SmartComposeRouteLedgerQueryResult.Unavailable(
                currentState.failure,
            )
            State.NotLoaded -> error("ensureLoaded returned NotLoaded")
        }

    @Synchronized
    fun snapshot(): SmartComposeRouteLedgerLoadResult = when (val currentState = ensureLoaded()) {
        is State.Loaded -> SmartComposeRouteLedgerLoadResult.Loaded(
            currentState.records.values.toList(),
        )
        is State.Unavailable -> SmartComposeRouteLedgerLoadResult.Unavailable(
            currentState.failure,
        )
        State.NotLoaded -> error("ensureLoaded returned NotLoaded")
    }

    @Synchronized
    fun markInvalid(
        key: SmartComposeRouteKey,
        observedAtEpochMillis: Long,
    ): SmartComposeRouteLedgerMutationResult {
        require(observedAtEpochMillis >= 0L)
        val currentState = ensureLoaded()
        if (currentState is State.Unavailable) {
            return SmartComposeRouteLedgerMutationResult.Failed(currentState.failure)
        }
        val records = (currentState as State.Loaded).records
        val existing = records[key]
            ?: return SmartComposeRouteLedgerMutationResult.Persisted(changedCount = 0)
        if (observedAtEpochMillis < existing.lastObservedEpochMillis) {
            return SmartComposeRouteLedgerMutationResult.Persisted(changedCount = 0)
        }
        val nextRecords = records.toMutableMap().apply {
            put(
                key,
                existing.copy(
                    status = SmartComposeRouteRecordStatus.INVALID,
                    observedReadiness =
                        SmartComposeRouteObservedReadiness.UNAVAILABLE_WHEN_OBSERVED,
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
        protectedRouteIds: Set<SmartComposeRouteId>,
        retentionMillis: Long = DEFAULT_UNPREFERRED_RETENTION_MILLIS,
    ): SmartComposeRouteLedgerMutationResult {
        require(nowEpochMillis >= 0L)
        require(retentionMillis > 0L)
        val observedBeforeEpochMillis = (nowEpochMillis - retentionMillis).coerceAtLeast(0L)
        val currentState = ensureLoaded()
        if (currentState is State.Unavailable) {
            return SmartComposeRouteLedgerMutationResult.Failed(currentState.failure)
        }
        val records = (currentState as State.Loaded).records
        val nextRecords = records.filterValues { record ->
            record.routeId in protectedRouteIds ||
                record.lastObservedEpochMillis >= observedBeforeEpochMillis
        }
        val changedCount = records.size - nextRecords.size
        if (changedCount == 0) {
            return SmartComposeRouteLedgerMutationResult.Persisted(changedCount = 0)
        }
        return saveMutation(nextRecords, changedCount)
    }

    @Synchronized
    fun removeRoute(key: SmartComposeRouteKey): SmartComposeRouteLedgerMutationResult {
        val currentState = ensureLoaded()
        if (currentState is State.Unavailable) {
            return SmartComposeRouteLedgerMutationResult.Failed(currentState.failure)
        }
        val records = (currentState as State.Loaded).records
        if (key !in records) {
            return SmartComposeRouteLedgerMutationResult.Persisted(changedCount = 0)
        }
        return saveMutation(records - key, changedCount = 1)
    }

    @Synchronized
    fun clearLearnedRoutes(): SmartComposeRouteLedgerMutationResult =
        when (val result = persistence.clear()) {
            SmartComposeRouteLedgerSaveResult.Saved -> {
                val count = (state as? State.Loaded)?.records?.size ?: 0
                state = State.Loaded(emptyMap())
                SmartComposeRouteLedgerMutationResult.Persisted(count)
            }
            is SmartComposeRouteLedgerSaveResult.Failed ->
                SmartComposeRouteLedgerMutationResult.Failed(result.failure)
        }

    /** User-confirmed recovery for corrupt or permanently unavailable encrypted storage. */
    @Synchronized
    fun recoverUnavailableStorage(): SmartComposeRouteLedgerMutationResult =
        when (val result = persistence.clearAndResetKey()) {
            SmartComposeRouteLedgerSaveResult.Saved -> {
                state = State.Loaded(emptyMap())
                SmartComposeRouteLedgerMutationResult.Persisted(changedCount = 0)
            }
            is SmartComposeRouteLedgerSaveResult.Failed -> {
                state = State.Unavailable(result.failure)
                SmartComposeRouteLedgerMutationResult.Failed(result.failure)
            }
        }

    private fun ensureLoaded(): State {
        if (state != State.NotLoaded) return state
        state = when (val loadResult = persistence.load()) {
            is SmartComposeRouteLedgerLoadResult.Loaded -> State.Loaded(
                loadResult.records.associateBy(SmartComposeRouteRecord::key),
            )
            is SmartComposeRouteLedgerLoadResult.Unavailable ->
                State.Unavailable(loadResult.failure)
        }
        return state
    }

    private fun saveMutation(
        nextRecords: Map<SmartComposeRouteKey, SmartComposeRouteRecord>,
        changedCount: Int,
    ): SmartComposeRouteLedgerMutationResult = when (
        val result = persistence.save(nextRecords.values)
    ) {
        SmartComposeRouteLedgerSaveResult.Saved -> {
            state = State.Loaded(nextRecords)
            SmartComposeRouteLedgerMutationResult.Persisted(changedCount)
        }
        is SmartComposeRouteLedgerSaveResult.Failed ->
            SmartComposeRouteLedgerMutationResult.Failed(result.failure)
    }

    private sealed interface State {
        data object NotLoaded : State
        data class Loaded(
            val records: Map<SmartComposeRouteKey, SmartComposeRouteRecord>,
        ) : State
        data class Unavailable(val failure: SmartComposeRouteStorageFailure) : State
    }

    companion object {
        /** Conservative default; favorite/default routes must be supplied as protected IDs. */
        const val DEFAULT_UNPREFERRED_RETENTION_MILLIS: Long = 180L * 24L * 60L * 60L * 1_000L
    }
}
