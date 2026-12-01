package com.katoaapps.openminilaunch.features.messaging.integratedroutes

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.katoaapps.openminilaunch.platform.storage.AesGcmLocalDataCipher
import com.katoaapps.openminilaunch.platform.storage.AndroidKeystoreLocalDataKeyProvider
import com.katoaapps.openminilaunch.platform.storage.AtomicLocalDataBlobStorage
import java.io.File
import java.security.KeyStore
import java.util.UUID
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/** Owns the non-exportable HMAC key used to fingerprint route identities for this installation. */
internal class AndroidKeystoreIntegratedMessageRouteHmacKeyProvider(
    private val alias: String,
) {
    fun secretKey(): SecretKey = synchronized(KEYSTORE_LOCK) {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = runCatching { keyStore.getKey(alias, null) }.getOrNull()
        if (existing is SecretKey) return@synchronized existing
        if (keyStore.containsAlias(alias)) keyStore.deleteEntry(alias)
        generateKey()
    }

    /** Reserved for an explicit user-confirmed full learned-identity reset. */
    fun reset() = synchronized(KEYSTORE_LOCK) {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        if (keyStore.containsAlias(alias)) keyStore.deleteEntry(alias)
    }

    private fun generateKey(): SecretKey {
        val generator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_HMAC_SHA256,
            ANDROID_KEYSTORE,
        )
        generator.init(
            KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY,
            )
                .setDigests(KeyProperties.DIGEST_SHA256)
                .setKeySize(HMAC_KEY_BITS)
                .build(),
        )
        return generator.generateKey()
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val HMAC_KEY_BITS = 256
        val KEYSTORE_LOCK = Any()
    }
}

/** Android-owned Phase 2 storage objects. Nothing here is included in launcher backup/export. */
internal class AndroidIntegratedMessageRouteStorage private constructor(
    val ledger: IntegratedMessageRouteLedger,
    private val hmacKeyProvider: AndroidKeystoreIntegratedMessageRouteHmacKeyProvider,
) {
    fun endpointFingerprinter(): IntegratedMessageEndpointFingerprinter =
        HmacSha256IntegratedMessageEndpointFingerprinter(hmacKeyProvider.secretKey())

    fun identityFingerprinter(): IntegratedMessageRouteIdentityFingerprinter =
        HmacSha256IntegratedMessageRouteIdentityFingerprinter(hmacKeyProvider.secretKey())

    /** Rotates route identity only after the corresponding ledger has been cleared. */
    fun clearLearnedRoutesAndRotateIdentityKey(): IntegratedMessageRouteLedgerMutationResult {
        val clearResult = ledger.clearLearnedRoutes()
        if (clearResult is IntegratedMessageRouteLedgerMutationResult.Failed) return clearResult
        return try {
            hmacKeyProvider.reset()
            clearResult
        } catch (_: Exception) {
            IntegratedMessageRouteLedgerMutationResult.Failed(
                IntegratedMessageRouteStorageFailure.KEY_RESET_FAILED,
            )
        }
    }

    companion object {
        fun create(context: Context): AndroidIntegratedMessageRouteStorage {
            val appContext = context.applicationContext
            val cipher = AesGcmLocalDataCipher(
                keyProvider = AndroidKeystoreLocalDataKeyProvider(LEDGER_KEY_ALIAS),
                envelopeMagic = ENVELOPE_MAGIC,
                authenticatedContext = LEDGER_AAD.toByteArray(Charsets.UTF_8),
            )
            val persistence = IntegratedMessageRouteLedgerPersistence(
                storage = AtomicLocalDataBlobStorage(
                    File(appContext.noBackupFilesDir, LEDGER_FILE_NAME),
                ),
                cipher = cipher,
                codec = IntegratedMessageRouteLedgerCodec(),
            )
            return AndroidIntegratedMessageRouteStorage(
                ledger = IntegratedMessageRouteLedger(
                    persistence = persistence,
                    idGenerator = IntegratedMessageRouteIdGenerator {
                        IntegratedMessageRouteId(UUID.randomUUID().toString())
                    },
                ),
                hmacKeyProvider = AndroidKeystoreIntegratedMessageRouteHmacKeyProvider(
                    ROUTE_IDENTITY_HMAC_KEY_ALIAS,
                ),
            )
        }

        private const val LEDGER_FILE_NAME = "integrated_message_routes_v1.bin"
        private const val LEDGER_KEY_ALIAS =
            "openmink_integrated_message_route_ledger_aes_v1"
        // Keep this alias stable: Phase 2 originally named the shared identity key for endpoints.
        private const val ROUTE_IDENTITY_HMAC_KEY_ALIAS =
            "openmink_integrated_message_route_endpoint_hmac_v1"
        private const val LEDGER_AAD =
            "com.katoaapps.openminilaunch:integrated-message-route-ledger:v1"
        private const val ENVELOPE_MAGIC = 0x494D5245 // IMRE
    }
}
