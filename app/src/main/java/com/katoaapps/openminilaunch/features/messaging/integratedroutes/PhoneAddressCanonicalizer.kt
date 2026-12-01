package com.katoaapps.openminilaunch.features.messaging.integratedroutes

import java.util.Locale

/** Converts a national phone-number form into E.164 using the supplied country context. */
internal fun interface E164PhoneFormatter {
    fun format(rawAddress: String, defaultRegion: String): String?
}

/** A short-lived canonical endpoint plus the non-readable token used for durable correlation. */
internal data class TransientCanonicalPhoneAddress(
    val e164: String,
    val endpointFingerprint: String,
)

/**
 * Canonicalizes telephone endpoints without treating arbitrary provider usernames as numbers.
 *
 * The caller must deliberately identify the source value as a phone address. Values without an
 * international prefix require a valid two-letter country context and the injected formatter.
 */
internal class PhoneAddressCanonicalizer(
    private val formatter: E164PhoneFormatter,
    private val fingerprinter: IntegratedMessageEndpointFingerprinter,
) {
    fun canonicalize(
        rawPhoneAddress: String,
        defaultRegion: String?,
    ): TransientCanonicalPhoneAddress? {
        val raw = rawPhoneAddress.trim().takeIf(String::isNotEmpty) ?: return null
        val e164 = if (raw.startsWith('+')) {
            raw.normalizedExplicitInternationalNumber()
        } else {
            val region = defaultRegion.normalizedRegion() ?: return null
            formatter.format(raw, region)?.strictE164()
        } ?: return null

        return TransientCanonicalPhoneAddress(
            e164 = e164,
            endpointFingerprint = fingerprinter.fingerprint(e164),
        )
    }

    private fun String.normalizedExplicitInternationalNumber(): String? {
        if (any { it !in ALLOWED_PHONE_CHARACTERS }) return null
        return "+${filter(Char::isDigit)}".strictE164()
    }

    private fun String.strictE164(): String? {
        val clean = trim()
        if (!clean.startsWith('+')) return null
        val digits = clean.drop(1)
        return clean.takeIf {
            digits.length in 2..15 &&
                digits.firstOrNull() != '0' &&
                digits.all(Char::isDigit)
        }
    }

    private companion object {
        val ALLOWED_PHONE_CHARACTERS = setOf('+', ' ', '-', '(', ')', '.', '/') + ('0'..'9')
    }
}

/** Selects the first usable ISO region without inventing a country from a number's digits. */
internal fun preferredPhoneRegion(
    networkCountryIso: String?,
    simCountryIso: String?,
    localeCountry: String?,
): String? = sequenceOf(networkCountryIso, simCountryIso, localeCountry)
    .mapNotNull(String?::normalizedRegion)
    .firstOrNull()

private fun String?.normalizedRegion(): String? = this
    ?.trim()
    ?.uppercase(Locale.ROOT)
    ?.takeIf { region -> region.length == 2 && region.all { it in 'A'..'Z' } }
