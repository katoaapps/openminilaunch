package com.katoaapps.openminilaunch.features.messaging.integratedroutes

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException

internal class UnsupportedIntegratedMessageRouteSchemaException : IOException()

/** Strict, versioned binary codec for the encrypted ledger payload. */
internal class IntegratedMessageRouteLedgerCodec {
    fun encode(records: Collection<IntegratedMessageRouteRecord>): ByteArray {
        require(records.size <= MAX_RECORDS)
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

    fun decode(bytes: ByteArray): List<IntegratedMessageRouteRecord> =
        DataInputStream(ByteArrayInputStream(bytes)).use { input ->
            if (input.readInt() != FILE_MAGIC) throw IOException("Invalid route ledger")
            when (input.readInt()) {
                FILE_SCHEMA_VERSION -> Unit
                else -> throw UnsupportedIntegratedMessageRouteSchemaException()
            }
            val count = input.readInt()
            if (count !in 0..MAX_RECORDS) throw IOException("Invalid route record count")
            val records = List(count) { input.readRecord() }
            if (input.read() != -1) throw IOException("Trailing route ledger data")
            validateUnique(records)
            records
        }

    private fun DataOutputStream.writeRecord(record: IntegratedMessageRouteRecord) {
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
        writeInt(record.key.kind.stableCode)
        writeOptionalString(record.key.endpointFingerprint)
    }

    private fun DataInputStream.readRecord(): IntegratedMessageRouteRecord {
        val recordVersion = readInt()
        if (recordVersion != IntegratedMessageRouteRecord.CURRENT_SCHEMA_VERSION) {
            throw UnsupportedIntegratedMessageRouteSchemaException()
        }
        val routeId = IntegratedMessageRouteId.create(readBoundedString())
            ?: throw IOException("Invalid route id")
        val identityStrength = readIdentityStrength(readInt())
        val status = readStatus(readInt())
        val readiness = readReadiness(readInt())
        val lastObserved = readLong()
        val key = IntegratedMessageRouteKey.create(
            minkRecipientFingerprint = readBoundedString(),
            integrationId = readBoundedString(),
            packageName = readBoundedString(),
            userSerial = readLong(),
            providerAccountFingerprint = readOptionalString(),
            providerConversationFingerprint = readBoundedString(),
            kind = readKind(readInt()),
            endpointFingerprint = readOptionalString(),
        ) ?: throw IOException("Invalid route key")
        return try {
            IntegratedMessageRouteRecord(
                routeId = routeId,
                key = key,
                identityStrength = identityStrength,
                status = status,
                observedReadiness = readiness,
                lastObservedEpochMillis = lastObserved,
                schemaVersion = recordVersion,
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

    private fun validateUnique(records: Collection<IntegratedMessageRouteRecord>) {
        if (records.map { it.routeId }.toSet().size != records.size) {
            throw IOException("Duplicate route id")
        }
        if (records.map { it.key }.toSet().size != records.size) {
            throw IOException("Duplicate route key")
        }
    }

    private val IntegratedMessageRouteIdentityStrength.stableCode: Int
        get() = when (this) {
            IntegratedMessageRouteIdentityStrength.EXACT -> 1
            IntegratedMessageRouteIdentityStrength.PROVIDER_EXACT -> 2
            IntegratedMessageRouteIdentityStrength.WEAK -> 3
            IntegratedMessageRouteIdentityStrength.REJECTED -> 4
        }

    private val IntegratedMessageRouteRecordStatus.stableCode: Int
        get() = when (this) {
            IntegratedMessageRouteRecordStatus.KNOWN -> 1
            IntegratedMessageRouteRecordStatus.INVALID -> 2
        }

    private val IntegratedMessageRouteObservedReadiness.stableCode: Int
        get() = when (this) {
            IntegratedMessageRouteObservedReadiness.READY_WHEN_OBSERVED -> 1
            IntegratedMessageRouteObservedReadiness.UNARMED_WHEN_OBSERVED -> 2
        }

    private val IntegratedMessageRouteKind.stableCode: Int
        get() = when (this) {
            IntegratedMessageRouteKind.DIRECT -> 1
            IntegratedMessageRouteKind.GROUP -> 2
        }

    private fun readIdentityStrength(code: Int): IntegratedMessageRouteIdentityStrength = when (code) {
        1 -> IntegratedMessageRouteIdentityStrength.EXACT
        2 -> IntegratedMessageRouteIdentityStrength.PROVIDER_EXACT
        3 -> IntegratedMessageRouteIdentityStrength.WEAK
        4 -> IntegratedMessageRouteIdentityStrength.REJECTED
        else -> throw IOException("Invalid identity strength")
    }

    private fun readStatus(code: Int): IntegratedMessageRouteRecordStatus = when (code) {
        1 -> IntegratedMessageRouteRecordStatus.KNOWN
        2 -> IntegratedMessageRouteRecordStatus.INVALID
        else -> throw IOException("Invalid route status")
    }

    private fun readReadiness(code: Int): IntegratedMessageRouteObservedReadiness = when (code) {
        1 -> IntegratedMessageRouteObservedReadiness.READY_WHEN_OBSERVED
        2 -> IntegratedMessageRouteObservedReadiness.UNARMED_WHEN_OBSERVED
        else -> throw IOException("Invalid route readiness")
    }

    private fun readKind(code: Int): IntegratedMessageRouteKind = when (code) {
        1 -> IntegratedMessageRouteKind.DIRECT
        2 -> IntegratedMessageRouteKind.GROUP
        else -> throw IOException("Invalid route kind")
    }

    private companion object {
        const val FILE_MAGIC = 0x494D524C // IMRL
        const val FILE_SCHEMA_VERSION = 1
        const val MAX_RECORDS = 4_096
        const val MAX_STRING_BYTES = 1_024
    }
}
