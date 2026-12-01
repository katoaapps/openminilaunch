package com.katoaapps.openminilaunch.features.messaging.integratedroutes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import javax.crypto.spec.SecretKeySpec

class PhoneAddressCanonicalizerTest {
    private val fingerprinter = HmacSha256IntegratedMessageEndpointFingerprinter(
        SecretKeySpec(ByteArray(32) { index -> index.toByte() }, "HmacSHA256"),
    )
    private val canonicalizer = PhoneAddressCanonicalizer(
        formatter = E164PhoneFormatter { raw, region ->
            when (region to raw.filter(Char::isDigit)) {
                "US" to "12225551010" -> "+12225551010"
                "US" to "2225551010" -> "+12225551010"
                "GB" to "02079460018" -> "+442079460018"
                else -> null
            }
        },
        fingerprinter = fingerprinter,
    )

    @Test fun equivalentNationalAndInternationalFormsShareOneFingerprint() {
        val aliases = listOf(
            canonicalizer.canonicalize("1 (222) 555-1010", "us"),
            canonicalizer.canonicalize("12225551010", "US"),
            canonicalizer.canonicalize("+1 222 555 1010", null),
        ).map(::requireNotNull)

        assertEquals(setOf("+12225551010"), aliases.map { it.e164 }.toSet())
        assertEquals(1, aliases.map { it.endpointFingerprint }.toSet().size)
    }

    @Test fun countryContextAllowsSafeNationalNumberCanonicalization() {
        val canonical = requireNotNull(canonicalizer.canonicalize("020 7946 0018", "gb"))

        assertEquals("+442079460018", canonical.e164)
    }

    @Test fun explicitInternationalNumberDoesNotNeedCountryContext() {
        val canonical = requireNotNull(canonicalizer.canonicalize("+44 (20) 7946 0018", null))

        assertEquals("+442079460018", canonical.e164)
    }

    @Test fun differentNumbersProduceDifferentOpaqueFingerprints() {
        val first = requireNotNull(canonicalizer.canonicalize("+12225551010", null))
        val second = requireNotNull(canonicalizer.canonicalize("+12225551011", null))

        assertNotEquals(first.endpointFingerprint, second.endpointFingerprint)
    }

    @Test fun aDifferentInstallationKeyCannotProduceTheSameCorrelationToken() {
        val otherInstallation = PhoneAddressCanonicalizer(
            formatter = E164PhoneFormatter { _, _ -> null },
            fingerprinter = HmacSha256IntegratedMessageEndpointFingerprinter(
                SecretKeySpec(ByteArray(32) { index -> (index + 1).toByte() }, "HmacSHA256"),
            ),
        )
        val first = requireNotNull(canonicalizer.canonicalize("+12225551010", null))
        val second = requireNotNull(otherInstallation.canonicalize("+12225551010", null))

        assertNotEquals(first.endpointFingerprint, second.endpointFingerprint)
    }

    @Test fun usernamesAndUncertainNationalNumbersAreNotReinterpreted() {
        assertNull(canonicalizer.canonicalize("alex_2026", "US"))
        assertNull(canonicalizer.canonicalize("2225551010", null))
        assertNull(canonicalizer.canonicalize("+1-800-FLOWERS", null))
    }

    @Test fun invalidInternationalShapesAreRejected() {
        assertNull(canonicalizer.canonicalize("+0123456789", null))
        assertNull(canonicalizer.canonicalize("+1234567890123456", null))
        assertNull(canonicalizer.canonicalize("+", null))
    }

    @Test fun phoneRegionPrefersNetworkThenSimThenLocale() {
        assertEquals("CA", preferredPhoneRegion(" ca ", "us", "gb"))
        assertEquals("US", preferredPhoneRegion("", "us", "gb"))
        assertEquals("GB", preferredPhoneRegion("USA", null, "gb"))
        assertNull(preferredPhoneRegion("USA", "1", ""))
    }
}
