package com.katoaapps.openminilaunch.features.messaging.integratedroutes

import com.katoaapps.openminilaunch.platform.storage.LocalDataBlobStorage
import com.katoaapps.openminilaunch.platform.storage.LocalDataCipher

/** Encrypted fail-closed persistence with typed failures and explicit corruption recovery. */
internal class IntegratedMessageRouteLedgerPersistence(
    private val storage: LocalDataBlobStorage,
    private val cipher: LocalDataCipher,
    private val codec: IntegratedMessageRouteLedgerCodec,
) {
    fun load(): IntegratedMessageRouteLedgerLoadResult {
        val encrypted = try {
            storage.read()
        } catch (_: Exception) {
            return IntegratedMessageRouteLedgerLoadResult.Unavailable(
                IntegratedMessageRouteStorageFailure.READ_FAILED,
            )
        } ?: return IntegratedMessageRouteLedgerLoadResult.Loaded(emptyList())

        var plaintext: ByteArray? = null
        return try {
            plaintext = try {
                cipher.decrypt(encrypted)
            } catch (_: Exception) {
                return IntegratedMessageRouteLedgerLoadResult.Unavailable(
                    IntegratedMessageRouteStorageFailure.DECRYPT_FAILED,
                )
            }
            try {
                IntegratedMessageRouteLedgerLoadResult.Loaded(codec.decode(checkNotNull(plaintext)))
            } catch (_: UnsupportedIntegratedMessageRouteSchemaException) {
                IntegratedMessageRouteLedgerLoadResult.Unavailable(
                    IntegratedMessageRouteStorageFailure.UNSUPPORTED_SCHEMA,
                )
            } catch (_: Exception) {
                IntegratedMessageRouteLedgerLoadResult.Unavailable(
                    IntegratedMessageRouteStorageFailure.CORRUPT_DATA,
                )
            }
        } finally {
            encrypted.fill(0)
            plaintext?.fill(0)
        }
    }

    fun save(records: Collection<IntegratedMessageRouteRecord>): IntegratedMessageRouteLedgerSaveResult {
        var plaintext: ByteArray? = null
        var encrypted: ByteArray? = null
        return try {
            plaintext = try {
                codec.encode(records)
            } catch (_: Exception) {
                return IntegratedMessageRouteLedgerSaveResult.Failed(
                    IntegratedMessageRouteStorageFailure.ENCODE_FAILED,
                )
            }
            encrypted = try {
                cipher.encrypt(checkNotNull(plaintext))
            } catch (_: Exception) {
                return IntegratedMessageRouteLedgerSaveResult.Failed(
                    IntegratedMessageRouteStorageFailure.ENCRYPT_FAILED,
                )
            }
            try {
                storage.write(checkNotNull(encrypted))
                IntegratedMessageRouteLedgerSaveResult.Saved
            } catch (_: Exception) {
                IntegratedMessageRouteLedgerSaveResult.Failed(
                    IntegratedMessageRouteStorageFailure.WRITE_FAILED,
                )
            }
        } finally {
            plaintext?.fill(0)
            encrypted?.fill(0)
        }
    }

    fun clear(): IntegratedMessageRouteLedgerSaveResult = try {
        storage.clear()
        IntegratedMessageRouteLedgerSaveResult.Saved
    } catch (_: Exception) {
        IntegratedMessageRouteLedgerSaveResult.Failed(
            IntegratedMessageRouteStorageFailure.CLEAR_FAILED,
        )
    }

    /** Explicit recovery only. Normal read failures never delete or re-key the last good blob. */
    fun clearAndResetKey(): IntegratedMessageRouteLedgerSaveResult {
        when (val clearResult = clear()) {
            is IntegratedMessageRouteLedgerSaveResult.Failed -> return clearResult
            IntegratedMessageRouteLedgerSaveResult.Saved -> Unit
        }
        return try {
            cipher.resetKey()
            IntegratedMessageRouteLedgerSaveResult.Saved
        } catch (_: Exception) {
            IntegratedMessageRouteLedgerSaveResult.Failed(
                IntegratedMessageRouteStorageFailure.KEY_RESET_FAILED,
            )
        }
    }
}
