package com.katoaapps.openminilaunch.features.messaging.smartcompose

import java.util.Locale

/** Opaque identifier that connects durable route metadata to a process-local executable handle. */
internal data class SmartComposeRouteId(val value: String) {
    init {
        require(value == value.trim() && value.isNotEmpty())
        require(value.length <= MAX_LENGTH)
    }

    companion object {
        private const val MAX_LENGTH = 128

        fun create(value: String): SmartComposeRouteId? = value
            .trim()
            .takeIf { it.isNotEmpty() && it.length <= MAX_LENGTH }
            ?.let(::SmartComposeRouteId)
    }
}

internal fun interface SmartComposeRouteIdGenerator {
    fun nextId(): SmartComposeRouteId
}

/** Durable validity. Executable readiness is always derived from the process-local vault. */
internal enum class SmartComposeRouteRecordStatus {
    KNOWN,
    INVALID,
}

/** Historical metadata only; it never claims that an action survived process death. */
internal enum class SmartComposeRouteObservedReadiness {
    READY_WHEN_OBSERVED,
    UNAVAILABLE_WHEN_OBSERVED,
}

/**
 * Human-readable provider metadata kept only to explain a saved route to its owner.
 * These labels are encrypted, device-local, and never participate in route matching.
 */
internal data class SmartComposeRoutePresentation(
    val shortcutLabel: String? = null,
    val conversationTitle: String? = null,
    val notificationTitle: String? = null,
    val accountLabel: String? = null,
    val isGroupConversation: Boolean? = null,
) {
    init {
        listOf(shortcutLabel, conversationTitle, notificationTitle, accountLabel).forEach { label ->
            require(label == null || isValidLabel(label))
        }
    }

    fun labels(): List<String> = listOfNotNull(
        conversationTitle,
        shortcutLabel,
        notificationTitle,
        accountLabel,
    ).distinctBy { it.lowercase(Locale.ROOT) }

    fun mergeNewer(newer: SmartComposeRoutePresentation): SmartComposeRoutePresentation =
        SmartComposeRoutePresentation(
            shortcutLabel = newer.shortcutLabel ?: shortcutLabel,
            conversationTitle = newer.conversationTitle ?: conversationTitle,
            notificationTitle = newer.notificationTitle ?: notificationTitle,
            accountLabel = newer.accountLabel ?: accountLabel,
            isGroupConversation = newer.isGroupConversation ?: isGroupConversation,
        )

    companion object {
        const val MAX_LABEL_LENGTH = 256
        val Empty = SmartComposeRoutePresentation()

        fun label(value: CharSequence?): String? = value
            ?.toString()
            ?.replace(WHITESPACE, " ")
            ?.trim()
            ?.takeIf(String::isNotEmpty)
            ?.take(MAX_LABEL_LENGTH)

        private val WHITESPACE = Regex("\\s+")

        private fun isValidLabel(value: String): Boolean =
            value.isNotBlank() && value == value.trim() && value.length <= MAX_LABEL_LENGTH
    }
}

internal data class SmartComposeRouteRecord(
    val routeId: SmartComposeRouteId,
    val key: SmartComposeRouteKey,
    val identityStrength: SmartComposeRouteIdentityStrength,
    val status: SmartComposeRouteRecordStatus,
    val observedReadiness: SmartComposeRouteObservedReadiness,
    val lastObservedEpochMillis: Long,
    val presentation: SmartComposeRoutePresentation = SmartComposeRoutePresentation.Empty,
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
) {
    init {
        require(lastObservedEpochMillis >= 0L)
        require(schemaVersion == CURRENT_SCHEMA_VERSION)
    }

    companion object {
        const val CURRENT_SCHEMA_VERSION = 2
    }
}

internal enum class SmartComposeRouteStorageFailure {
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

internal sealed interface SmartComposeRouteLedgerLoadResult {
    data class Loaded(val records: List<SmartComposeRouteRecord>) :
        SmartComposeRouteLedgerLoadResult

    data class Unavailable(val failure: SmartComposeRouteStorageFailure) :
        SmartComposeRouteLedgerLoadResult
}

internal sealed interface SmartComposeRouteLedgerSaveResult {
    data object Saved : SmartComposeRouteLedgerSaveResult

    data class Failed(val failure: SmartComposeRouteStorageFailure) :
        SmartComposeRouteLedgerSaveResult
}

internal sealed interface SmartComposeRouteLedgerUpsertResult {
    data class Persisted(
        val record: SmartComposeRouteRecord,
        val created: Boolean,
    ) : SmartComposeRouteLedgerUpsertResult

    /** The current process may use the matching handle, but this route was not learned durably. */
    data class VolatileOnly(
        val record: SmartComposeRouteRecord,
        val failure: SmartComposeRouteStorageFailure,
    ) : SmartComposeRouteLedgerUpsertResult

    data class IgnoredStale(val current: SmartComposeRouteRecord) :
        SmartComposeRouteLedgerUpsertResult

    data class Rejected(val reason: SmartComposeRouteRejectionReason) :
        SmartComposeRouteLedgerUpsertResult
}

internal enum class SmartComposeRouteRejectionReason {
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

internal sealed interface SmartComposeRouteLedgerQueryResult {
    data class Found(val record: SmartComposeRouteRecord) :
        SmartComposeRouteLedgerQueryResult

    data object Missing : SmartComposeRouteLedgerQueryResult

    data class Unavailable(val failure: SmartComposeRouteStorageFailure) :
        SmartComposeRouteLedgerQueryResult
}

internal sealed interface SmartComposeRouteLedgerMutationResult {
    data class Persisted(val changedCount: Int) : SmartComposeRouteLedgerMutationResult

    data class Failed(val failure: SmartComposeRouteStorageFailure) :
        SmartComposeRouteLedgerMutationResult
}

internal enum class SmartComposeRouteRuntimeState {
    READY_ACTIVE,
    READY_RETAINED,
    KNOWN_SAVED,
    INVALID,
}

internal enum class SmartComposeRouteDurability {
    DURABLE,
    VOLATILE,
}

internal data class SmartComposeRouteAvailability(
    val routeId: SmartComposeRouteId,
    val state: SmartComposeRouteRuntimeState,
    val durability: SmartComposeRouteDurability,
)

internal sealed interface SmartComposeRouteAvailabilityResult {
    data class Available(val value: SmartComposeRouteAvailability) :
        SmartComposeRouteAvailabilityResult

    data object Missing : SmartComposeRouteAvailabilityResult

    data class StorageUnavailable(val failure: SmartComposeRouteStorageFailure) :
        SmartComposeRouteAvailabilityResult
}
