package com.katoaapps.openminilaunch.features.messaging.smartcompose

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException

internal class UnsupportedSmartComposeRouteSchemaException : IOException()

internal const val SMART_COMPOSE_ROUTE_MAX_RECORDS = 4_096

/** Strict, versioned binary codec for the encrypted ledger payload. */
internal class SmartComposeRouteLedgerCodec {
    fun encode(records: Collection<SmartComposeRouteRecord>): ByteArray {
        require(records.size <= SMART_COMPOSE_ROUTE_MAX_RECORDS)
        validateUnique(records)
        return ByteArrayOutputStream().use { bytes ->
            DataOutputStream(bytes).use { output ->
                output.writeInt(FILE_MAGIC)
                output.writeInt(FILE_SCHEMA_VERSION)
                output.writeInt(records.size)
                records.sortedBy { it.routeId.value }.forEach { output.writeRecord(it) }
            }
            bytes.toByteArray()
        }
    }

    fun decode(bytes: ByteArray): List<SmartComposeRouteRecord> =
        DataInputStream(ByteArrayInputStream(bytes)).use { input ->
            if (input.readInt() != FILE_MAGIC) throw IOException("Invalid route ledger")
            val fileSchemaVersion = input.readInt()
            if (fileSchemaVersion !in MINIMUM_FILE_SCHEMA_VERSION..FILE_SCHEMA_VERSION) {
                throw UnsupportedSmartComposeRouteSchemaException()
            }
            val count = input.readInt()
            if (count !in 0..SMART_COMPOSE_ROUTE_MAX_RECORDS) {
                throw IOException("Invalid route record count")
            }
            val decoded = List(count) { input.readRecord(fileSchemaVersion) }
            if (input.read() != -1) throw IOException("Trailing route ledger data")
            if (decoded.map { it.record.routeId }.toSet().size != decoded.size) {
                throw IOException("Duplicate route id")
            }
            val records = decoded.groupBy { it.record.key }.values.map { matches ->
                if (matches.map(DecodedRecord::legacyKind).toSet().size != matches.size) {
                    throw IOException("Duplicate route key")
                }
                matches.maxWith(
                    compareBy<DecodedRecord> { it.record.lastObservedEpochMillis }
                        .thenBy { it.record.routeId.value },
                ).record
            }
            validateUnique(records)
            records
        }

    private fun DataOutputStream.writeRecord(record: SmartComposeRouteRecord) {
        writeInt(record.schemaVersion)
        writeBoundedString(record.routeId.value)
        writeInt(record.identityStrength.stableCode)
        writeInt(record.status.stableCode)
        writeInt(record.observedReadiness.stableCode)
        writeLong(record.lastObservedEpochMillis)
        writeBoundedString(record.key.minkRecipientFingerprint)
        writeBoundedString(record.key.integrationId)
        writeBoundedString(record.key.packageName)
        writeLong(record.key.userSerial)
        writeOptionalString(record.key.providerAccountFingerprint)
        writeBoundedString(record.key.providerConversationFingerprint)
        // Retain the v1 wire slot while route kind is no longer part of executable identity.
        writeInt(LEGACY_ROUTE_KIND_DIRECT)
        writeOptionalString(record.key.endpointFingerprint)
        writeOptionalString(record.presentation.shortcutLabel)
        writeOptionalString(record.presentation.conversationTitle)
        writeOptionalString(record.presentation.notificationTitle)
        writeOptionalString(record.presentation.accountLabel)
        writeOptionalBoolean(record.presentation.isGroupConversation)
    }

    private fun DataInputStream.readRecord(fileSchemaVersion: Int): DecodedRecord {
        val recordVersion = readInt()
        if (recordVersion != fileSchemaVersion) {
            throw UnsupportedSmartComposeRouteSchemaException()
        }
        val routeId = SmartComposeRouteId.create(readBoundedString())
            ?: throw IOException("Invalid route id")
        val identityStrength = readIdentityStrength(readInt())
        val status = readStatus(readInt())
        val readiness = readReadiness(readInt())
        val lastObserved = readLong()
        val rawMinkRecipientFingerprint = readBoundedString()
        val rawIntegrationId = readBoundedString()
        val rawPackageName = readBoundedString()
        val rawUserSerial = readLong()
        val rawAccountFingerprint = readOptionalString()
        val rawConversationFingerprint = readBoundedString()
        val legacyKind = readLegacyKind(readInt())
        val endpointFingerprint = readOptionalString()
        val presentation = if (fileSchemaVersion >= 2) {
            SmartComposeRoutePresentation(
                shortcutLabel = readOptionalString(),
                conversationTitle = readOptionalString(),
                notificationTitle = readOptionalString(),
                accountLabel = readOptionalString(),
                isGroupConversation = readOptionalBoolean(),
            )
        } else {
            SmartComposeRoutePresentation.Empty
        }
        val key = SmartComposeRouteKey.create(
            minkRecipientFingerprint = rawMinkRecipientFingerprint,
            integrationId = rawIntegrationId,
            packageName = rawPackageName,
            userSerial = rawUserSerial,
            providerAccountFingerprint = rawAccountFingerprint,
            providerConversationFingerprint = rawConversationFingerprint,
            endpointFingerprint = endpointFingerprint,
        ) ?: throw IOException("Invalid route key")
        return try {
            DecodedRecord(
                record = SmartComposeRouteRecord(
                    routeId = routeId,
                    key = key,
                    identityStrength = identityStrength,
                    status = status,
                    observedReadiness = readiness,
                    lastObservedEpochMillis = lastObserved,
                    presentation = presentation,
                    schemaVersion = SmartComposeRouteRecord.CURRENT_SCHEMA_VERSION,
                ),
                legacyKind = legacyKind,
            )
        } catch (_: IllegalArgumentException) {
            throw IOException("Invalid route record")
        }
    }

    private fun DataOutputStream.writeOptionalString(value: String?) {
        writeBoolean(value != null)
        if (value != null) writeBoundedString(value)
    }

    private fun DataInputStream.readOptionalString(): String? =
        if (readBoolean()) readBoundedString() else null

    private fun DataOutputStream.writeOptionalBoolean(value: Boolean?) {
        writeByte(
            when (value) {
                null -> 0
                false -> 1
                true -> 2
            },
        )
    }

    private fun DataInputStream.readOptionalBoolean(): Boolean? = when (readByte().toInt()) {
        0 -> null
        1 -> false
        2 -> true
        else -> throw IOException("Invalid optional boolean")
    }

    private fun DataOutputStream.writeBoundedString(value: String) {
        val encoded = value.toByteArray(Charsets.UTF_8)
        try {
            require(encoded.size in 1..MAX_STRING_BYTES)
            writeInt(encoded.size)
            write(encoded)
        } finally {
            encoded.fill(0)
        }
    }

    private fun DataInputStream.readBoundedString(): String {
        val size = readInt()
        if (size !in 1..MAX_STRING_BYTES) throw IOException("Invalid route string")
        val encoded = ByteArray(size)
        return try {
            readFully(encoded)
            encoded.toString(Charsets.UTF_8)
        } finally {
            encoded.fill(0)
        }
    }

    private fun validateUnique(records: Collection<SmartComposeRouteRecord>) {
        if (records.map { it.routeId }.toSet().size != records.size) {
            throw IOException("Duplicate route id")
        }
        if (records.map { it.key }.toSet().size != records.size) {
            throw IOException("Duplicate route key")
        }
    }

    private val SmartComposeRouteIdentityStrength.stableCode: Int
        get() = when (this) {
            SmartComposeRouteIdentityStrength.EXACT -> 1
            SmartComposeRouteIdentityStrength.PROVIDER_EXACT -> 2
            SmartComposeRouteIdentityStrength.WEAK -> 3
            SmartComposeRouteIdentityStrength.REJECTED -> 4
        }

    private val SmartComposeRouteRecordStatus.stableCode: Int
        get() = when (this) {
            SmartComposeRouteRecordStatus.KNOWN -> 1
            SmartComposeRouteRecordStatus.INVALID -> 2
        }

    private val SmartComposeRouteObservedReadiness.stableCode: Int
        get() = when (this) {
            SmartComposeRouteObservedReadiness.READY_WHEN_OBSERVED -> 1
            SmartComposeRouteObservedReadiness.UNAVAILABLE_WHEN_OBSERVED -> 2
        }

    private fun readIdentityStrength(code: Int): SmartComposeRouteIdentityStrength = when (code) {
        1 -> SmartComposeRouteIdentityStrength.EXACT
        2 -> SmartComposeRouteIdentityStrength.PROVIDER_EXACT
        3 -> SmartComposeRouteIdentityStrength.WEAK
        4 -> SmartComposeRouteIdentityStrength.REJECTED
        else -> throw IOException("Invalid identity strength")
    }

    private fun readStatus(code: Int): SmartComposeRouteRecordStatus = when (code) {
        1 -> SmartComposeRouteRecordStatus.KNOWN
        2 -> SmartComposeRouteRecordStatus.INVALID
        else -> throw IOException("Invalid route status")
    }

    private fun readReadiness(code: Int): SmartComposeRouteObservedReadiness = when (code) {
        1 -> SmartComposeRouteObservedReadiness.READY_WHEN_OBSERVED
        2 -> SmartComposeRouteObservedReadiness.UNAVAILABLE_WHEN_OBSERVED
        else -> throw IOException("Invalid route readiness")
    }

    private fun readLegacyKind(code: Int): LegacyRouteKind = when (code) {
        LEGACY_ROUTE_KIND_DIRECT -> LegacyRouteKind.DIRECT
        LEGACY_ROUTE_KIND_GROUP -> LegacyRouteKind.GROUP
        else -> throw IOException("Invalid route kind")
    }

    private data class DecodedRecord(
        val record: SmartComposeRouteRecord,
        val legacyKind: LegacyRouteKind,
    )

    private enum class LegacyRouteKind {
        DIRECT,
        GROUP,
    }

    private companion object {
        const val FILE_MAGIC = 0x494D524C // IMRL
        const val MINIMUM_FILE_SCHEMA_VERSION = 1
        const val FILE_SCHEMA_VERSION = 2
        const val MAX_STRING_BYTES = 1_024
        const val LEGACY_ROUTE_KIND_DIRECT = 1
        const val LEGACY_ROUTE_KIND_GROUP = 2
    }
}
