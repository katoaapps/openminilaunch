package com.katoaapps.openminilaunch.features.messaging.smartcompose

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
internal class AndroidKeystoreSmartComposeRouteHmacKeyProvider(
    private val alias: String,
) {
    fun secretKey(): SecretKey = synchronized(KEYSTORE_LOCK) {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = runCatching { keyStore.getKey(alias, null) }.getOrNull()
        if (existing is SecretKey) return@synchronized existing
        if (keyStore.containsAlias(alias)) keyStore.deleteEntry(alias)
        generateKey()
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
internal class AndroidSmartComposeRouteStorage private constructor(
    val ledger: SmartComposeRouteLedger,
    private val hmacKeyProvider: AndroidKeystoreSmartComposeRouteHmacKeyProvider,
) {
    fun endpointFingerprinter(): SmartComposeEndpointFingerprinter =
        HmacSha256SmartComposeEndpointFingerprinter(hmacKeyProvider.secretKey())

    fun identityFingerprinter(): SmartComposeRouteIdentityFingerprinter =
        HmacSha256SmartComposeRouteIdentityFingerprinter(hmacKeyProvider.secretKey())

    companion object {
        fun create(context: Context): AndroidSmartComposeRouteStorage {
            val appContext = context.applicationContext
            retirePreSmartComposeDevelopmentStorage(appContext)
            val cipher = AesGcmLocalDataCipher(
                keyProvider = AndroidKeystoreLocalDataKeyProvider(LEDGER_KEY_ALIAS),
                envelopeMagic = ENVELOPE_MAGIC,
                authenticatedContext = LEDGER_AAD.toByteArray(Charsets.UTF_8),
            )
            val persistence = SmartComposeRouteLedgerPersistence(
                storage = AtomicLocalDataBlobStorage(
                    File(appContext.noBackupFilesDir, LEDGER_FILE_NAME),
                ),
                cipher = cipher,
                codec = SmartComposeRouteLedgerCodec(),
            )
            return AndroidSmartComposeRouteStorage(
                ledger = SmartComposeRouteLedger(
                    persistence = persistence,
                    idGenerator = SmartComposeRouteIdGenerator {
                        SmartComposeRouteId(UUID.randomUUID().toString())
                    },
                ),
                hmacKeyProvider = AndroidKeystoreSmartComposeRouteHmacKeyProvider(
                    ROUTE_IDENTITY_HMAC_KEY_ALIAS,
                ),
            )
        }

        private const val LEDGER_FILE_NAME = "smart_compose_routes_v1.bin"
        private const val LEDGER_KEY_ALIAS =
            "openmink_smart_compose_route_ledger_aes_v1"
        // Keep this alias stable: Phase 2 originally named the shared identity key for endpoints.
        private const val ROUTE_IDENTITY_HMAC_KEY_ALIAS =
            "openmink_smart_compose_route_endpoint_hmac_v1"
        private const val LEDGER_AAD =
            "com.katoaapps.openminilaunch:smart-compose-route-ledger:v1"
        private const val ENVELOPE_MAGIC = 0x534D4345 // SMCE

        /**
         * Messages 2.0 route storage never shipped. Retire those development-only names instead
         * of silently importing experimental records into the now-defined Smart Compose contract.
         */
        private fun retirePreSmartComposeDevelopmentStorage(context: Context) {
            File(context.noBackupFilesDir, LEGACY_LEDGER_FILE_NAME).delete()
            runCatching {
                val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
                listOf(LEGACY_LEDGER_KEY_ALIAS, LEGACY_IDENTITY_KEY_ALIAS).forEach { alias ->
                    if (keyStore.containsAlias(alias)) keyStore.deleteEntry(alias)
                }
            }
        }

        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val LEGACY_LEDGER_FILE_NAME = "integrated_message_routes_v1.bin"
        private const val LEGACY_LEDGER_KEY_ALIAS =
            "openmink_integrated_message_route_ledger_aes_v1"
        private const val LEGACY_IDENTITY_KEY_ALIAS =
            "openmink_integrated_message_route_endpoint_hmac_v1"
    }
}
