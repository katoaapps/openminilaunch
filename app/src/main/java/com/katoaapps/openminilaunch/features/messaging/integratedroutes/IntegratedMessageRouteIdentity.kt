package com.katoaapps.openminilaunch.features.messaging.integratedroutes

import java.util.Locale

/** Whether an executable messaging route addresses one person or a provider-owned group. */
internal enum class IntegratedMessageRouteKind {
    DIRECT,
    GROUP,
}

/**
 * The strength of the evidence connecting a provider conversation to a Mink recipient.
 *
 * Display names and notification titles are deliberately excluded from executable route keys.
 */
internal enum class IntegratedMessageRouteIdentityStrength {
    /** Exact Mink recipient plus endpoint or an equivalent user-confirmed binding. */
    EXACT,

    /** Exact provider conversation/profile, without an exact Mink contact correlation. */
    PROVIDER_EXACT,

    /** A presentation-only hint such as a display name. Never eligible for automatic sending. */
    WEAK,

    /** Conflicting, group-inferred, or otherwise unusable identity evidence. */
    REJECTED,
    ;

    /** Provider-only identity is safe only after the user explicitly selects that conversation. */
    fun isEligibleForAutomaticSend(explicitConversationSelection: Boolean): Boolean = when (this) {
        EXACT -> true
        PROVIDER_EXACT -> explicitConversationSelection
        WEAK, REJECTED -> false
    }
}

/**
 * Stable, provider-scoped identity for one executable message route.
 *
 * All identity values are expected to be opaque IDs or one-way fingerprints. Human-readable
 * contact names, notification titles, phone numbers, and message content do not belong here.
 * Package identity remains case-preserving because Android package names are case-sensitive in
 * practice and existing integrations include uppercase segments.
 */
internal data class IntegratedMessageRouteKey(
    val minkRecipientFingerprint: String,
    val integrationId: String,
    val packageName: String,
    val userSerial: Long,
    val providerAccountFingerprint: String?,
    val providerConversationFingerprint: String,
    val kind: IntegratedMessageRouteKind,
    val endpointFingerprint: String?,
) {
    init {
        require(minkRecipientFingerprint == minkRecipientFingerprint.cleanRequiredIdentity())
        require(integrationId == integrationId.cleanRequiredIdentity()?.lowercase(Locale.ROOT))
        require(packageName == packageName.cleanRequiredIdentity())
        require(userSerial >= 0L)
        require(providerAccountFingerprint == providerAccountFingerprint.cleanOptionalIdentity())
        require(
            providerConversationFingerprint ==
                providerConversationFingerprint.cleanRequiredIdentity(),
        )
        require(endpointFingerprint == endpointFingerprint.cleanOptionalIdentity())
    }

    companion object {
        fun create(
            minkRecipientFingerprint: String,
            integrationId: String,
            packageName: String,
            userSerial: Long,
            providerAccountFingerprint: String?,
            providerConversationFingerprint: String,
            kind: IntegratedMessageRouteKind,
            endpointFingerprint: String?,
        ): IntegratedMessageRouteKey? {
            val cleanMinkFingerprint = minkRecipientFingerprint.cleanRequiredIdentity()
                ?: return null
            val cleanIntegrationId = integrationId
                .cleanRequiredIdentity()
                ?.lowercase(Locale.ROOT)
                ?: return null
            val cleanPackageName = packageName.cleanRequiredIdentity() ?: return null
            val cleanConversationFingerprint = providerConversationFingerprint
                .cleanRequiredIdentity()
                ?: return null
            val cleanAccountFingerprint = providerAccountFingerprint.cleanOptionalIdentity()
            val cleanEndpointFingerprint = endpointFingerprint.cleanOptionalIdentity()
            if (userSerial < 0L) return null

            return IntegratedMessageRouteKey(
                minkRecipientFingerprint = cleanMinkFingerprint,
                integrationId = cleanIntegrationId,
                packageName = cleanPackageName,
                userSerial = userSerial,
                providerAccountFingerprint = cleanAccountFingerprint,
                providerConversationFingerprint = cleanConversationFingerprint,
                kind = kind,
                endpointFingerprint = cleanEndpointFingerprint,
            )
        }
    }
}

private fun String.cleanRequiredIdentity(): String? = trim().takeIf(String::isNotEmpty)

private fun String?.cleanOptionalIdentity(): String? = this?.trim()?.takeIf(String::isNotEmpty)
