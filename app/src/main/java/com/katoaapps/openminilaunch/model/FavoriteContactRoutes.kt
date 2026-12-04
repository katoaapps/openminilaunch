package com.katoaapps.openminilaunch.model

import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreference
import java.security.MessageDigest

/**
 * A package-level app override used by calling and the current compose handoff boundary.
 *
 * Inherit keeps the launcher-wide setting authoritative. SystemDefault deliberately bypasses a
 * launcher-wide app choice, while Package selects one installed handler for this person only.
 * Favorite messaging preferences use SmartComposeRoutePreference so exact provider/profile
 * identity can be retained without overloading this legacy package-only contract.
 */
internal sealed interface ContactAppRoute {
    data object Inherit : ContactAppRoute
    data object SystemDefault : ContactAppRoute
    data class Package(val packageName: String) : ContactAppRoute
}

/** Resolves one person's route without conflating inherit with an explicit system choice. */
internal fun ContactAppRoute.resolvePackage(inheritedPackage: String?): String? = when (this) {
    ContactAppRoute.Inherit -> inheritedPackage
    ContactAppRoute.SystemDefault -> null
    is ContactAppRoute.Package -> packageName
}

internal data class FavoriteContactActionRoutes(
    val message: SmartComposeRoutePreference = SmartComposeRoutePreference.Inherit,
    val call: ContactAppRoute = ContactAppRoute.Inherit,
    val preferredPhoneFingerprint: String? = null,
    val messagingClientsByEndpoint: Map<String, FavoriteMessagingClientMapping> = emptyMap(),
)

internal fun FavoriteContactActionRoutes.messagingClients(
    endpointFingerprint: String?,
): FavoriteMessagingClientMapping = endpointFingerprint
    ?.let(messagingClientsByEndpoint::get)
    ?: FavoriteMessagingClientMapping()

/** New endpoint mappings win; the legacy package preference remains an upgrade fallback. */
internal fun FavoriteContactActionRoutes.messagePreference(
    endpointFingerprint: String?,
): SmartComposeRoutePreference {
    val mapping = endpointFingerprint?.let(messagingClientsByEndpoint::get)
    return when {
        mapping != null -> mapping.preferredClient?.preference ?: SmartComposeRoutePreference.Inherit
        else -> message
    }
}

/** One-way correlation token; no phone number is copied into Mink's route store. */
internal fun favoritePhoneFingerprint(
    contactId: FavoriteContactId.Android,
    normalizedNumber: String,
): String {
    val identity = "${contactId.storageKey}\u0000$normalizedNumber".toByteArray(Charsets.UTF_8)
    return try {
        MessageDigest.getInstance("SHA-256").digest(identity)
            .joinToString(separator = "") { byte ->
                (byte.toInt() and 0xff).toString(radix = 16).padStart(length = 2, padChar = '0')
            }
    } finally {
        identity.fill(0)
    }
}
