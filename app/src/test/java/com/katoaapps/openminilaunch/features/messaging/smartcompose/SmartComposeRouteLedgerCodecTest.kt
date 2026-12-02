package com.katoaapps.openminilaunch.features.messaging.smartcompose

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.IOException
import javax.crypto.KeyGenerator
import com.katoaapps.openminilaunch.platform.storage.AesGcmLocalDataCipher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartComposeRouteLedgerCodecTest {
    private val codec = SmartComposeRouteLedgerCodec()

    @Test fun roundTripPreservesOpaqueProviderScopedMetadata() {
        val records = listOf(
            testRecord(
                presentation = SmartComposeRoutePresentation(
                    shortcutLabel = "Kelsey",
                    conversationTitle = "Weekend plans",
                    notificationTitle = "Kelsey",
                    accountLabel = "Personal",
                    isGroupConversation = false,
                ),
            ),
            testRecord(
                id = "route-2",
                key = testRouteKey(
                    integration = "messages",
                    packageName = "com.google.android.apps.messaging",
                    userSerial = 14L,
                    account = null,
                    conversation = "second-conversation",
                    endpoint = null,
                ),
                observedAt = 2_000L,
            ),
        )

        assertEquals(records, codec.decode(codec.encode(records)))
    }

    @Test(expected = IOException::class)
    fun duplicateCompleteRouteKeysAreRejected() {
        codec.encode(listOf(testRecord(id = "route-1"), testRecord(id = "route-2")))
    }

    @Test fun authenticatedEncryptionHidesProviderAndRelationshipMetadata() {
        val generator = KeyGenerator.getInstance("AES").apply { init(256) }
        val key = generator.generateKey()
        val cipher = AesGcmLocalDataCipher(
            keyProvider = { key },
            envelopeMagic = 0x494D5245,
            authenticatedContext = "route-ledger-test".toByteArray(),
        )
        val record = testRecord(
            presentation = SmartComposeRoutePresentation(conversationTitle = "Kelsey"),
        )
        val plaintext = codec.encode(listOf(record))

        val encrypted = cipher.encrypt(plaintext)

        assertFalse(encrypted.containsBytes("contact-hash".toByteArray()))
        assertFalse(encrypted.containsBytes("com.whatsapp".toByteArray()))
        assertFalse(encrypted.containsBytes("Kelsey".toByteArray()))
        assertEquals(listOf(record), codec.decode(cipher.decrypt(encrypted)))
    }

    @Test fun versionOneLedgerMigratesWithoutInventingPresentationLabels() {
        val bytes = versionOneRecordBytes()

        val records = codec.decode(bytes)

        assertEquals(1, records.size)
        assertEquals(SmartComposeRoutePresentation.Empty, records.single().presentation)
        assertEquals(SmartComposeRouteRecord.CURRENT_SCHEMA_VERSION, records.single().schemaVersion)
    }

    @Test fun futureSchemaIsReportedWithoutAttemptingToDecodeRecords() {
        val bytes = ByteArrayOutputStream().use { outputBytes ->
            DataOutputStream(outputBytes).use { output ->
                output.writeInt(0x494D524C)
                output.writeInt(999)
                output.writeInt(0)
            }
            outputBytes.toByteArray()
        }
        val result = SmartComposeRouteLedgerPersistence(
            storage = MemoryRouteBlobStorage(bytes),
            cipher = CopyingRouteCipher(),
            codec = codec,
        ).load()

        assertTrue(result is SmartComposeRouteLedgerLoadResult.Unavailable)
        assertEquals(
            SmartComposeRouteStorageFailure.UNSUPPORTED_SCHEMA,
            (result as SmartComposeRouteLedgerLoadResult.Unavailable).failure,
        )
    }

    private fun versionOneRecordBytes(): ByteArray = ByteArrayOutputStream().use { outputBytes ->
        DataOutputStream(outputBytes).use { output ->
            output.writeInt(0x494D524C)
            output.writeInt(1)
            output.writeInt(1)
            output.writeInt(1)
            output.writeLegacyString("route-1")
            output.writeInt(1)
            output.writeInt(1)
            output.writeInt(1)
            output.writeLong(1_000L)
            output.writeLegacyString("contact-hash")
            output.writeLegacyString("whatsapp")
            output.writeLegacyString("com.whatsapp")
            output.writeLong(0L)
            output.writeLegacyOptionalString("account-hash")
            output.writeLegacyString("conversation-hash")
            output.writeInt(1)
            output.writeLegacyOptionalString("endpoint-hash")
        }
        outputBytes.toByteArray()
    }
}

private fun DataOutputStream.writeLegacyOptionalString(value: String?) {
    writeBoolean(value != null)
    if (value != null) writeLegacyString(value)
}

private fun DataOutputStream.writeLegacyString(value: String) {
    val bytes = value.toByteArray(Charsets.UTF_8)
    writeInt(bytes.size)
    write(bytes)
}

private fun ByteArray.containsBytes(candidate: ByteArray): Boolean {
    if (candidate.isEmpty() || candidate.size > size) return false
    return indices.any { start ->
        start + candidate.size <= size && candidate.indices.all { offset ->
            this[start + offset] == candidate[offset]
        }
    }
}
