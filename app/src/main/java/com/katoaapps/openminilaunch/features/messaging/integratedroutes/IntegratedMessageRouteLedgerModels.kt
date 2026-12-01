package com.katoaapps.openminilaunch.features.messaging.integratedroutes

/** Opaque identifier that connects durable route metadata to a process-local executable handle. */
internal data class IntegratedMessageRouteId(val value: String) {
    init {
        require(value == value.trim() && value.isNotEmpty())
        require(value.length <= MAX_LENGTH)
    }

    companion object {
        private const val MAX_LENGTH = 128

        fun create(value: String): IntegratedMessageRouteId? = value
            .trim()
            .takeIf { it.isNotEmpty() && it.length <= MAX_LENGTH }
            ?.let(::IntegratedMessageRouteId)
    }
}

internal fun interface IntegratedMessageRouteIdGenerator {
    fun nextId(): IntegratedMessageRouteId
}

/** Durable validity. Executable readiness is always derived from the process-local vault. */
internal enum class IntegratedMessageRouteRecordStatus {
    KNOWN,
    INVALID,
}

/** Historical metadata only; it never claims that an action survived process death. */
internal enum class IntegratedMessageRouteObservedReadiness {
    READY_WHEN_OBSERVED,
    UNARMED_WHEN_OBSERVED,
}

internal data class IntegratedMessageRouteRecord(
    val routeId: IntegratedMessageRouteId,
    val key: IntegratedMessageRouteKey,
    val identityStrength: IntegratedMessageRouteIdentityStrength,
    val status: IntegratedMessageRouteRecordStatus,
    val observedReadiness: IntegratedMessageRouteObservedReadiness,
    val lastObservedEpochMillis: Long,
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
) {
    init {
        require(lastObservedEpochMillis >= 0L)
        require(schemaVersion == CURRENT_SCHEMA_VERSION)
    }

    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

internal enum class IntegratedMessageRouteStorageFailure {
    READ_FAILED,
    DECRYPT_FAILED,
    UNSUPPORTED_SCHEMA,
    CORRUPT_DATA,
    ENCODE_FAILED,
    ENCRYPT_FAILED,
    WRITE_FAILED,
    CLEAR_FAILED,
    KEY_RESET_FAILED,
}

internal sealed interface IntegratedMessageRouteLedgerLoadResult {
    data class Loaded(val records: List<IntegratedMessageRouteRecord>) :
        IntegratedMessageRouteLedgerLoadResult

    data class Unavailable(val failure: IntegratedMessageRouteStorageFailure) :
        IntegratedMessageRouteLedgerLoadResult
}

internal sealed interface IntegratedMessageRouteLedgerSaveResult {
    data object Saved : IntegratedMessageRouteLedgerSaveResult

    data class Failed(val failure: IntegratedMessageRouteStorageFailure) :
        IntegratedMessageRouteLedgerSaveResult
}

internal sealed interface IntegratedMessageRouteLedgerUpsertResult {
    data class Persisted(
        val record: IntegratedMessageRouteRecord,
        val created: Boolean,
    ) : IntegratedMessageRouteLedgerUpsertResult

    /** The current process may use the matching handle, but this route was not learned durably. */
    data class VolatileOnly(
        val record: IntegratedMessageRouteRecord,
        val failure: IntegratedMessageRouteStorageFailure,
    ) : IntegratedMessageRouteLedgerUpsertResult

    data class IgnoredStale(val current: IntegratedMessageRouteRecord) :
        IntegratedMessageRouteLedgerUpsertResult

    data class Rejected(val reason: IntegratedMessageRouteRejectionReason) :
        IntegratedMessageRouteLedgerUpsertResult
}

internal enum class IntegratedMessageRouteRejectionReason {
    WEAK_IDENTITY,
    REJECTED_IDENTITY,
    CREATOR_PACKAGE_MISMATCH,
    CREATOR_PROFILE_MISMATCH,
    NO_FREE_FORM_INPUT,
    INVALID_SOURCE_NOTIFICATION,
    INVALID_OBSERVED_TIME,
    ROUTE_ID_CONFLICT,
    CAPACITY_REJECTED,
}

internal sealed interface IntegratedMessageRouteLedgerQueryResult {
    data class Found(val record: IntegratedMessageRouteRecord) :
        IntegratedMessageRouteLedgerQueryResult

    data object Missing : IntegratedMessageRouteLedgerQueryResult

    data class Unavailable(val failure: IntegratedMessageRouteStorageFailure) :
        IntegratedMessageRouteLedgerQueryResult
}

internal sealed interface IntegratedMessageRouteLedgerMutationResult {
    data class Persisted(val changedCount: Int) : IntegratedMessageRouteLedgerMutationResult

    data class Failed(val failure: IntegratedMessageRouteStorageFailure) :
        IntegratedMessageRouteLedgerMutationResult
}

internal enum class IntegratedMessageRouteRuntimeState {
    READY_ACTIVE,
    READY_RETAINED,
    KNOWN_UNARMED,
    INVALID,
}

internal enum class IntegratedMessageRouteDurability {
    DURABLE,
    VOLATILE,
}

internal data class IntegratedMessageRouteAvailability(
    val routeId: IntegratedMessageRouteId,
    val state: IntegratedMessageRouteRuntimeState,
    val durability: IntegratedMessageRouteDurability,
)

internal sealed interface IntegratedMessageRouteAvailabilityResult {
    data class Available(val value: IntegratedMessageRouteAvailability) :
        IntegratedMessageRouteAvailabilityResult

    data object Missing : IntegratedMessageRouteAvailabilityResult

    data class StorageUnavailable(val failure: IntegratedMessageRouteStorageFailure) :
        IntegratedMessageRouteAvailabilityResult
}
