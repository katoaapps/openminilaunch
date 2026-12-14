package com.katoaapps.openminilaunch.features.conversations

import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreference
import com.katoaapps.openminilaunch.model.FavoriteAndroidContact
import com.katoaapps.openminilaunch.model.FavoriteContact
import com.katoaapps.openminilaunch.model.FavoriteContactId
import com.katoaapps.openminilaunch.model.ProviderAddressType
import java.security.MessageDigest
import java.util.Locale

/** Provider-scoped matching helpers for entries rendered by the Messages tab. */

internal data class FavoriteMessageMatch(
    val favoriteId: FavoriteContactId,
    val favoriteRank: Int,
)

/**
 * Demo data uses fictional Android-contact IDs instead of live provider shortcuts. Keep that
 * capture-only mapping separate from the production Messages identity model.
 */
internal fun matchDemoFavoriteMessages(
    messages: List<NotificationConversation>,
    orderedFavorites: List<FavoriteContact>,
): Map<String, FavoriteMessageMatch> {
    if (messages.isEmpty() || orderedFavorites.isEmpty()) return emptyMap()

    return buildMap {
        orderedFavorites.forEachIndexed { favoriteRank, favorite ->
            val androidFavorite = favorite as? FavoriteAndroidContact ?: return@forEachIndexed
            messages.asSequence()
                .filter { it.id == "contact:${androidFavorite.id.lookupKey}" }
                .forEach { message ->
                    put(
                        message.id,
                        FavoriteMessageMatch(
                            favoriteId = favorite.id,
                            favoriteRank = favoriteRank,
                        ),
                    )
                }
        }
    }
}

/** Builds row ownership only from exact provider-specific favorite matches. */
internal fun matchFavoriteMessages(
    favoriteIdByMessageId: Map<String, FavoriteContactId>,
    orderedFavorites: List<FavoriteContact>,
): Map<String, FavoriteMessageMatch> {
    if (favoriteIdByMessageId.isEmpty() || orderedFavorites.isEmpty()) return emptyMap()
    val favoriteRanks = orderedFavorites.mapIndexed { index, favorite ->
        favorite.id to index
    }.toMap()
    return favoriteIdByMessageId.mapNotNull { (messageId, favoriteId) ->
        favoriteRanks[favoriteId]?.let { rank ->
            messageId to FavoriteMessageMatch(favoriteId, rank)
        }
    }.toMap()
}

/**
 * Matches an Android favorite only inside its selected messaging provider. Phone evidence identifies
 * the recipient; the saved provider prevents the same number in another app from becoming the same
 * favorite Message.
 */
internal fun matchingProviderScopedAndroidFavoriteId(
    message: NotificationConversation,
    orderedFavorites: List<FavoriteContact>,
    defaultSmsPackage: String?,
    preferenceForFavorite: (FavoriteContactId) -> SmartComposeRoutePreference,
): FavoriteContactId.Android? {
    if (message.isGroupConversation) return null
    return orderedFavorites.filterIsInstance<FavoriteAndroidContact>().firstOrNull { favorite ->
        val preference = preferenceForFavorite(favorite.id)
        val providerMatches = when (preference) {
            SmartComposeRoutePreference.Inherit,
            SmartComposeRoutePreference.SystemMessages,
            -> !message.isWorkProfile && message.packageName == defaultSmsPackage
            is SmartComposeRoutePreference.Integration -> {
                val target = preference.target
                !target.isExactConversation &&
                    target.packageName == message.packageName &&
                    (target.userSerial == null || target.userSerial == message.userSerial)
            }
        }
        providerMatches && favorite.phones.any { phone ->
            providerAddressIdentityHint(ProviderAddressType.PHONE, phone.normalizedNumber) in
                message.identityHints
        }
    }?.id
}

/** Moves exact favorite Messages first without performing any additional identity correlation. */
internal fun prioritizeFavoriteMessages(
    messages: List<NotificationConversation>,
    matches: Map<String, FavoriteMessageMatch>,
): List<NotificationConversation> {
    if (messages.size < 2 || matches.isEmpty()) return messages
    return messages.withIndex()
        .sortedWith(
            compareBy<IndexedValue<NotificationConversation>>(
                { matches[it.value.id]?.favoriteRank ?: Int.MAX_VALUE },
                IndexedValue<NotificationConversation>::index,
            ),
        )
        .map(IndexedValue<NotificationConversation>::value)
}

/** Produces an opaque, process-local comparison value without retaining provider addresses. */
internal fun providerAddressIdentityHint(
    type: ProviderAddressType,
    address: String,
): String? {
    val normalized = when (type) {
        ProviderAddressType.PHONE -> address.filter(Char::isDigit)
        ProviderAddressType.USERNAME -> address.trim().lowercase(Locale.ROOT)
    }.takeIf(String::isNotBlank) ?: return null
    return opaqueIdentityHint(type.name, normalized)
}

internal fun conversationShortcutIdentityHint(
    packageName: String,
    shortcutId: String?,
    userSerial: Long? = null,
): String? {
    val normalizedPackage = packageName.trim().takeIf(String::isNotBlank) ?: return null
    val normalizedShortcut = shortcutId?.trim()?.takeIf(String::isNotBlank) ?: return null
    val profileAwareIdentity = if (userSerial != null) {
        "$userSerial:$normalizedPackage:$normalizedShortcut"
    } else {
        "$normalizedPackage:$normalizedShortcut"
    }
    return opaqueIdentityHint("SHORTCUT", profileAwareIdentity)
}

private fun opaqueIdentityHint(kind: String, normalizedValue: String): String {
    val digestInput = "$kind:$normalizedValue".toByteArray(Charsets.UTF_8)
    return try {
        MessageDigest.getInstance("SHA-256")
            .digest(digestInput)
            .joinToString(separator = "") { byte -> "%02x".format(byte.toInt() and 0xff) }
    } finally {
        digestInput.fill(0)
    }
}
