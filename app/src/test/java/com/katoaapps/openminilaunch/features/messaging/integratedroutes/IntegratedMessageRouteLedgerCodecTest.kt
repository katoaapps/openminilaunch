package com.katoaapps.openminilaunch.features.messaging.integratedroutes

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.IOException
import javax.crypto.KeyGenerator
import com.katoaapps.openminilaunch.platform.storage.AesGcmLocalDataCipher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IntegratedMessageRouteLedgerCodecTest {
    private val codec = IntegratedMessageRouteLedgerCodec()

    @Test fun roundTripPreservesOpaqueProviderScopedMetadata() {
        val records = listOf(
            testRecord(),
            testRecord(
                id = "route-2",
                key = testRouteKey(
                    integration = "messages",
                    packageName = "com.google.android.apps.messaging",
                    userSerial = 14L,
                    account = null,
                    conversation = "second-conversation",
                    kind = IntegratedMessageRouteKind.GROUP,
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
        val plaintext = codec.encode(listOf(testRecord()))

        val encrypted = cipher.encrypt(plaintext)

        assertFalse(encrypted.containsBytes("contact-hash".toByteArray()))
        assertFalse(encrypted.containsBytes("com.whatsapp".toByteArray()))
        assertEquals(listOf(testRecord()), codec.decode(cipher.decrypt(encrypted)))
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
        val result = IntegratedMessageRouteLedgerPersistence(
            storage = MemoryRouteBlobStorage(bytes),
            cipher = CopyingRouteCipher(),
            codec = codec,
        ).load()

        assertTrue(result is IntegratedMessageRouteLedgerLoadResult.Unavailable)
        assertEquals(
            IntegratedMessageRouteStorageFailure.UNSUPPORTED_SCHEMA,
            (result as IntegratedMessageRouteLedgerLoadResult.Unavailable).failure,
        )
    }
}

private fun ByteArray.containsBytes(candidate: ByteArray): Boolean {
    if (candidate.isEmpty() || candidate.size > size) return false
    return indices.any { start ->
        start + candidate.size <= size && candidate.indices.all { offset ->
            this[start + offset] == candidate[offset]
        }
    }
}
