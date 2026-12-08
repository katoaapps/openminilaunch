package com.katoaapps.openminilaunch.features.messaging.smartcompose

import com.katoaapps.openminilaunch.platform.storage.LocalDataBlobStorage
import com.katoaapps.openminilaunch.platform.storage.LocalDataCipher

/** Encrypted fail-closed persistence with typed failures and explicit corruption recovery. */
internal class SmartComposeRouteLedgerPersistence(
    private val storage: LocalDataBlobStorage,
    private val cipher: LocalDataCipher,
    private val codec: SmartComposeRouteLedgerCodec,
) {
    fun load(): SmartComposeRouteLedgerLoadResult {
        val encrypted = try {
            storage.read()
        } catch (_: Exception) {
            return SmartComposeRouteLedgerLoadResult.Unavailable(
                SmartComposeRouteStorageFailure.READ_FAILED,
            )
        } ?: return SmartComposeRouteLedgerLoadResult.Loaded(emptyList())

        var plaintext: ByteArray? = null
        return try {
            plaintext = try {
                cipher.decrypt(encrypted)
            } catch (_: Exception) {
                return SmartComposeRouteLedgerLoadResult.Unavailable(
                    SmartComposeRouteStorageFailure.DECRYPT_FAILED,
                )
            }
            try {
                SmartComposeRouteLedgerLoadResult.Loaded(codec.decode(checkNotNull(plaintext)))
            } catch (_: UnsupportedSmartComposeRouteSchemaException) {
                SmartComposeRouteLedgerLoadResult.Unavailable(
                    SmartComposeRouteStorageFailure.UNSUPPORTED_SCHEMA,
                )
            } catch (_: Exception) {
                SmartComposeRouteLedgerLoadResult.Unavailable(
                    SmartComposeRouteStorageFailure.CORRUPT_DATA,
                )
            }
        } finally {
            encrypted.fill(0)
            plaintext?.fill(0)
        }
    }

    fun save(records: Collection<SmartComposeRouteRecord>): SmartComposeRouteLedgerSaveResult {
        var plaintext: ByteArray? = null
        var encrypted: ByteArray? = null
        return try {
            plaintext = try {
                codec.encode(records)
            } catch (_: Exception) {
                return SmartComposeRouteLedgerSaveResult.Failed(
                    SmartComposeRouteStorageFailure.ENCODE_FAILED,
                )
            }
            encrypted = try {
                cipher.encrypt(checkNotNull(plaintext))
            } catch (_: Exception) {
                return SmartComposeRouteLedgerSaveResult.Failed(
                    SmartComposeRouteStorageFailure.ENCRYPT_FAILED,
                )
            }
            try {
                storage.write(checkNotNull(encrypted))
                SmartComposeRouteLedgerSaveResult.Saved
            } catch (_: Exception) {
                SmartComposeRouteLedgerSaveResult.Failed(
                    SmartComposeRouteStorageFailure.WRITE_FAILED,
                )
            }
        } finally {
            plaintext?.fill(0)
            encrypted?.fill(0)
        }
    }

    fun clear(): SmartComposeRouteLedgerSaveResult = try {
        storage.clear()
        SmartComposeRouteLedgerSaveResult.Saved
    } catch (_: Exception) {
        SmartComposeRouteLedgerSaveResult.Failed(
            SmartComposeRouteStorageFailure.CLEAR_FAILED,
        )
    }

    /** Explicit recovery only. Normal read failures never delete or re-key the last good blob. */
    fun clearAndResetKey(): SmartComposeRouteLedgerSaveResult {
        when (val clearResult = clear()) {
            is SmartComposeRouteLedgerSaveResult.Failed -> return clearResult
            SmartComposeRouteLedgerSaveResult.Saved -> Unit
        }
        return try {
            cipher.resetKey()
            SmartComposeRouteLedgerSaveResult.Saved
        } catch (_: Exception) {
            SmartComposeRouteLedgerSaveResult.Failed(
                SmartComposeRouteStorageFailure.KEY_RESET_FAILED,
            )
        }
    }
}
