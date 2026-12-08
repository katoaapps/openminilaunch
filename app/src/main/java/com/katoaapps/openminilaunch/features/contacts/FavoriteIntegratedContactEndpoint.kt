package com.katoaapps.openminilaunch.features.contacts

import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreference
import com.katoaapps.openminilaunch.model.FavoriteIntegratedContactNameSource
import com.katoaapps.openminilaunch.model.FavoriteIntegratedContact
import com.katoaapps.openminilaunch.model.FavoriteIntegratedContactKind
import com.katoaapps.openminilaunch.model.IntegratedContactCallEndpoint
import com.katoaapps.openminilaunch.model.IntegratedContactEndpoint
import com.katoaapps.openminilaunch.model.LauncherShortcutTarget
import com.katoaapps.openminilaunch.model.ProviderAddressType
import com.katoaapps.openminilaunch.model.launcherShortcutSelectionKey
import com.katoaapps.openminilaunch.model.looksLikePhoneRecipient
import java.util.Locale

internal val IntegratedContactEndpoint.identity: String
    get() = when (this) {
        is IntegratedContactEndpoint.ConversationShortcut ->
            "$userSerial\u0000$packageName\u0000$shortcutId"
        is IntegratedContactEndpoint.ProviderAddress ->
            "address\u0000$providerId\u0000${addressType.name}\u0000" +
                address.normalizedProviderAddress(addressType)
    }

internal fun IntegratedContactEndpoint.isValid(): Boolean = when (this) {
    is IntegratedContactEndpoint.ConversationShortcut ->
        userSerial >= 0 && packageName.isNotBlank() && shortcutId.isNotBlank()
    is IntegratedContactEndpoint.ProviderAddress ->
        providerId.isNotBlank() && packageName.isNotBlank() &&
            address.cleanProviderAddress(addressType) == address
}

/** Infers pre-provenance records without overwriting names the user had customized. */
internal fun inferredIntegratedContactNameSource(
    displayName: String,
    endpoints: List<IntegratedContactEndpoint>,
): FavoriteIntegratedContactNameSource {
    val shortcut = endpoints.singleOrNull() as? IntegratedContactEndpoint.ConversationShortcut
    return if (shortcut?.label?.trim() == displayName.trim()) {
        FavoriteIntegratedContactNameSource.PROVIDER
    } else {
        FavoriteIntegratedContactNameSource.USER
    }
}

internal val IntegratedContactCallEndpoint.identity: String
    get() = when (this) {
        is IntegratedContactCallEndpoint.PhoneNumber ->
            "phone\u0000${packageName.orEmpty()}\u0000${number.normalizedCallNumber()}"
    }

internal fun IntegratedContactCallEndpoint.isValid(): Boolean = when (this) {
    is IntegratedContactCallEndpoint.PhoneNumber ->
        number.cleanCallNumber() == number &&
            (packageName == null || packageName.isNotBlank())
}

internal fun FavoriteIntegratedContact.hasValidKindShape(): Boolean = when (kind) {
    FavoriteIntegratedContactKind.PERSON -> true
    FavoriteIntegratedContactKind.CONVERSATION_GROUP ->
        callEndpoint == null &&
            endpoints.isNotEmpty() &&
            endpoints.all { it is IntegratedContactEndpoint.ConversationShortcut }
}

/** Resolves the endpoint selected for messaging without flattening an exact favorite preference. */
internal fun FavoriteIntegratedContact.preferredMessageEndpoint(
    preference: SmartComposeRoutePreference,
): IntegratedContactEndpoint? {
    val preferredTarget = (preference as? SmartComposeRoutePreference.Integration)?.target
    return preferredTarget
        ?.let { target ->
            endpoints.firstOrNull { endpoint ->
                endpoint.packageName == target.packageName &&
                    (endpoint !is IntegratedContactEndpoint.ConversationShortcut ||
                        endpoint.userSerial == target.userSerial)
            }
        }
        ?: endpoints.firstOrNull()
}

internal fun String.cleanCallNumber(): String? {
    val clean = trim()
    if (clean.length > FAVORITE_PROVIDER_ADDRESS_MAX_CHARS) return null
    return clean.takeIf(String::looksLikePhoneRecipient)
}

internal fun String.cleanProviderAddress(type: ProviderAddressType): String? {
    val clean = trim()
    if (clean.isBlank() || clean.length > FAVORITE_PROVIDER_ADDRESS_MAX_CHARS) return null
    return when (type) {
        ProviderAddressType.PHONE -> clean.takeIf(String::looksLikePhoneRecipient)
        ProviderAddressType.USERNAME -> clean.removePrefix("@").trim().takeIf { username ->
            username.isNotBlank() && username.none(Char::isWhitespace)
        }
    }
}

private fun String.normalizedProviderAddress(type: ProviderAddressType): String = when (type) {
    ProviderAddressType.PHONE -> {
        val clean = trim()
        (if (clean.startsWith("+")) "+" else "") + clean.filter(Char::isDigit)
    }
    ProviderAddressType.USERNAME -> trim().removePrefix("@").lowercase(Locale.ROOT)
}

private fun String.normalizedCallNumber(): String {
    val clean = trim()
    return (if (clean.startsWith("+")) "+" else "") + clean.filter(Char::isDigit)
}

internal fun LauncherShortcutTarget.toIntegratedEndpoint(): IntegratedContactEndpoint =
    IntegratedContactEndpoint.ConversationShortcut(
        packageName = packageName,
        shortcutId = shortcutId,
        userSerial = userSerial,
        label = label.takeIf(String::isNotBlank),
    )

/** Exact app/profile shortcuts already owned by top-level Mink favorites. */
internal fun Iterable<FavoriteIntegratedContact>.conversationShortcutSelectionKeys(): Set<String> =
    flatMap(FavoriteIntegratedContact::endpoints)
        .filterIsInstance<IntegratedContactEndpoint.ConversationShortcut>()
        .mapTo(mutableSetOf()) { endpoint ->
            launcherShortcutSelectionKey(
                userSerial = endpoint.userSerial,
                packageName = endpoint.packageName,
                shortcutId = endpoint.shortcutId,
            )
        }
