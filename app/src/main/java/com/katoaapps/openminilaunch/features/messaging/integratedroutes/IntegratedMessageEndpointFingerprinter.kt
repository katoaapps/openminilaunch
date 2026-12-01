package com.katoaapps.openminilaunch.features.messaging.integratedroutes

import javax.crypto.Mac
import javax.crypto.SecretKey

/** Creates an installation-scoped correlation token without persisting a readable endpoint. */
internal fun interface IntegratedMessageEndpointFingerprinter {
    fun fingerprint(canonicalAddress: String): String
}

/** Domains non-address route identities without ever persisting their readable source values. */
internal enum class IntegratedMessageRouteFingerprintPurpose(val domain: String) {
    MINK_RECIPIENT("mink-recipient"),
    PROVIDER_ACCOUNT("provider-account"),
    PROVIDER_CONVERSATION("provider-conversation"),
}

internal fun interface IntegratedMessageRouteIdentityFingerprinter {
    fun fingerprint(
        purpose: IntegratedMessageRouteFingerprintPurpose,
        canonicalValue: String,
    ): String
}

/**
 * HMAC implementation whose protected key is supplied by the later persistence layer.
 *
 * The key must not be hardcoded, placed in backup, or derived from a device identifier. Keeping
 * key ownership outside this class allows the ledger to use Android Keystore without coupling the
 * route identity model to Android storage APIs.
 */
internal class HmacSha256IntegratedMessageEndpointFingerprinter(
    private val secretKey: SecretKey,
) : IntegratedMessageEndpointFingerprinter {
    override fun fingerprint(canonicalAddress: String): String {
        val source = "$FINGERPRINT_DOMAIN\u0000$canonicalAddress".toByteArray(Charsets.UTF_8)
        return try {
            Mac.getInstance(HMAC_SHA_256).run {
                init(secretKey)
                doFinal(source).toHexString()
            }
        } finally {
            source.fill(0)
        }
    }

    private fun ByteArray.toHexString(): String = buildString(size * 2) {
        for (byte in this@toHexString) {
            val value = byte.toInt() and 0xff
            append(HEX_DIGITS[value ushr 4])
            append(HEX_DIGITS[value and 0x0f])
        }
    }

    private companion object {
        const val HMAC_SHA_256 = "HmacSHA256"
        const val FINGERPRINT_DOMAIN = "openmink:integrated-message-route:endpoint:v1"
        const val HEX_DIGITS = "0123456789abcdef"
    }
}

internal class HmacSha256IntegratedMessageRouteIdentityFingerprinter(
    private val secretKey: SecretKey,
) : IntegratedMessageRouteIdentityFingerprinter {
    override fun fingerprint(
        purpose: IntegratedMessageRouteFingerprintPurpose,
        canonicalValue: String,
    ): String {
        val source = buildString {
            append(FINGERPRINT_DOMAIN)
            append('\u0000')
            append(purpose.domain)
            append('\u0000')
            append(canonicalValue)
        }.toByteArray(Charsets.UTF_8)
        return try {
            Mac.getInstance(HMAC_SHA_256).run {
                init(secretKey)
                doFinal(source).toHexString()
            }
        } finally {
            source.fill(0)
        }
    }

    private fun ByteArray.toHexString(): String = buildString(size * 2) {
        for (byte in this@toHexString) {
            val value = byte.toInt() and 0xff
            append(HEX_DIGITS[value ushr 4])
            append(HEX_DIGITS[value and 0x0f])
        }
    }

    private companion object {
        const val HMAC_SHA_256 = "HmacSHA256"
        const val FINGERPRINT_DOMAIN = "openmink:integrated-message-route:identity:v1"
        const val HEX_DIGITS = "0123456789abcdef"
    }
}
