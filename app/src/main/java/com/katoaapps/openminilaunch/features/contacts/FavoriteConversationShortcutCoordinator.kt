package com.katoaapps.openminilaunch.features.contacts

import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRouteIdentityFingerprinter
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreference
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreferenceTarget
import com.katoaapps.openminilaunch.model.FavoriteAndroidContact
import com.katoaapps.openminilaunch.model.FavoriteContact
import com.katoaapps.openminilaunch.model.FavoriteContactId
import com.katoaapps.openminilaunch.model.FavoriteIntegratedContact
import com.katoaapps.openminilaunch.model.FavoriteIntegratedContactKind
import com.katoaapps.openminilaunch.model.FavoriteMessagingClientMapping
import com.katoaapps.openminilaunch.model.IntegratedContactEndpoint
import com.katoaapps.openminilaunch.model.LauncherShortcutTarget
import com.katoaapps.openminilaunch.model.launcherShortcutSelectionKey

/** Finds the Android favorite that explicitly linked this exact app/profile shortcut client. */
internal fun findLinkedConversationShortcutAndroidFavoriteId(
    shortcut: LauncherShortcutTarget,
    favorites: List<FavoriteContact>,
    mappingsForFavorite: (FavoriteContactId.Android) -> Collection<FavoriteMessagingClientMapping>,
): FavoriteContactId.Android? {
    val shortcutKey = launcherShortcutSelectionKey(
        userSerial = shortcut.userSerial,
        packageName = shortcut.packageName,
        shortcutId = shortcut.shortcutId,
    )
    return favorites.filterIsInstance<FavoriteAndroidContact>()
        .firstOrNull { favorite ->
            mappingsForFavorite(favorite.id).any { mapping ->
                shortcutKey in mapping.linkedShortcutKeys
            }
        }
        ?.id
}

internal sealed interface FavoriteConversationShortcutStarResult {
    data class Starred(val favoriteId: FavoriteContactId) :
        FavoriteConversationShortcutStarResult

    data class AlreadyStarred(val favoriteId: FavoriteContactId) :
        FavoriteConversationShortcutStarResult

    data object Failed : FavoriteConversationShortcutStarResult
}

internal sealed interface FavoriteConversationShortcutUnstarResult {
    data class Unstarred(val favoriteId: FavoriteContactId) :
        FavoriteConversationShortcutUnstarResult

    data class NeedsFavoriteRemovalConfirmation(val favoriteId: FavoriteContactId.Integrated) :
        FavoriteConversationShortcutUnstarResult

    data object Failed : FavoriteConversationShortcutUnstarResult
}

/**
 * Finds the favorite that already owns this exact provider/profile shortcut route.
 *
 * This deliberately ignores display names and phone correlation. Those are Smart Compose concerns,
 * not evidence that a Messages entry or Shortcuts tile belongs to an existing favorite.
 */
internal fun findExactConversationShortcutFavoriteId(
    shortcut: LauncherShortcutTarget,
    exactPreference: SmartComposeRoutePreference.Integration?,
    favorites: List<FavoriteContact>,
    preferenceForFavorite: (FavoriteContactId) -> SmartComposeRoutePreference,
): FavoriteContactId? {
    favorites.filterIsInstance<FavoriteIntegratedContact>().firstOrNull { favorite ->
        favorite.endpoints.any { endpoint ->
            endpoint is IntegratedContactEndpoint.ConversationShortcut &&
                endpoint.packageName == shortcut.packageName &&
                endpoint.userSerial == shortcut.userSerial &&
                endpoint.shortcutId == shortcut.shortcutId
        }
    }?.let { return it.id }

    return exactPreference?.let { exact ->
        favorites.firstOrNull { favorite ->
            preferenceForFavorite(favorite.id) == exact
        }?.id
    }
}

/**
 * Favorite mutation boundary shared by the Messages and Shortcuts tabs.
 *
 * The caller may supply an existing exact favorite, but this boundary verifies the provider,
 * Android profile, and shortcut before reusing it. Labels and phone correlation are never accepted.
 */
internal class FavoriteConversationShortcutCoordinator(
    private val integratedContacts: FavoriteIntegratedContactStore,
    private val preferences: FavoriteContactRouteStore,
    private val identityFingerprinter: SmartComposeRouteIdentityFingerprinter,
) {
    fun star(
        shortcut: LauncherShortcutTarget,
        integrationId: String,
        exactFavoriteId: FavoriteContactId?,
        group: Boolean,
    ): FavoriteConversationShortcutStarResult {
        val exactPreference = runCatching {
            SmartComposeRoutePreferenceTarget.fromConversationShortcut(
                integrationId = integrationId,
                shortcut = shortcut,
                identityFingerprinter = identityFingerprinter,
            )
        }.getOrNull()?.let(SmartComposeRoutePreference::Integration)
            ?: return FavoriteConversationShortcutStarResult.Failed
        return starFavoriteConversationShortcut(
            integratedContacts = integratedContacts,
            preferences = preferences,
            shortcut = shortcut,
            exactPreference = exactPreference,
            exactFavoriteId = exactFavoriteId,
            group = group,
        )
    }

    fun unstar(
        shortcut: LauncherShortcutTarget,
        integrationId: String,
        favoriteId: FavoriteContactId,
        group: Boolean,
    ): FavoriteConversationShortcutUnstarResult {
        val exactTarget = runCatching {
            SmartComposeRoutePreferenceTarget.fromConversationShortcut(
                integrationId = integrationId,
                shortcut = shortcut,
                identityFingerprinter = identityFingerprinter,
            )
        }.getOrNull() ?: return FavoriteConversationShortcutUnstarResult.Failed
        val exactPreference = SmartComposeRoutePreference.Integration(exactTarget)
        val clearsDefault = preferences.routes(favoriteId).message == exactPreference

        if (favoriteId is FavoriteContactId.Android) {
            if (group || !clearsDefault) return FavoriteConversationShortcutUnstarResult.Failed
            return if (
                preferences.updateMessage(favoriteId, SmartComposeRoutePreference.Inherit)
            ) {
                FavoriteConversationShortcutUnstarResult.Unstarred(favoriteId)
            } else {
                FavoriteConversationShortcutUnstarResult.Failed
            }
        }
        val integratedFavoriteId = favoriteId as? FavoriteContactId.Integrated
            ?: return FavoriteConversationShortcutUnstarResult.Failed

        return when (
            val mutation = integratedContacts.detachShortcut(integratedFavoriteId, shortcut)
        ) {
            is FavoriteShortcutMutationResult.NeedsRemovalConfirmation ->
                FavoriteConversationShortcutUnstarResult.NeedsFavoriteRemovalConfirmation(
                    integratedFavoriteId,
                )
            is FavoriteShortcutMutationResult.Detached -> {
                if (!clearsDefault || preferences.updateMessage(
                        favoriteId,
                        SmartComposeRoutePreference.Inherit,
                    )
                ) {
                    FavoriteConversationShortcutUnstarResult.Unstarred(favoriteId)
                } else {
                    integratedContacts.addOrAttachShortcut(
                        shortcut = shortcut,
                        kind = if (group) {
                            FavoriteIntegratedContactKind.CONVERSATION_GROUP
                        } else {
                            FavoriteIntegratedContactKind.PERSON
                        },
                        existingFavoriteId = integratedFavoriteId,
                    )
                    FavoriteConversationShortcutUnstarResult.Failed
                }
            }
            else -> FavoriteConversationShortcutUnstarResult.Failed
        }
    }
}

/**
 * Adds an already verified exact shortcut preference without exposing Smart Compose's HMAC key to
 * Conversation Center. The runtime creates [exactPreference]; this boundary owns favorite
 * mutation and rollback if the preference cannot be persisted.
 */
internal fun starFavoriteConversationShortcut(
    integratedContacts: FavoriteIntegratedContactStore,
    preferences: FavoriteContactRouteStore,
    shortcut: LauncherShortcutTarget,
    exactPreference: SmartComposeRoutePreference.Integration,
    exactFavoriteId: FavoriteContactId?,
    group: Boolean,
): FavoriteConversationShortcutStarResult {
    if (shortcut.selectionKey in preferences.linkedMessagingShortcutKeys()) {
        return FavoriteConversationShortcutStarResult.Failed
    }
    val exactTarget = exactPreference.target
    if (
        !exactTarget.isExactConversation ||
        exactTarget.packageName != shortcut.packageName ||
        exactTarget.userSerial != shortcut.userSerial
    ) {
        return FavoriteConversationShortcutStarResult.Failed
    }
    if (group && exactFavoriteId is FavoriteContactId.Android) {
        return FavoriteConversationShortcutStarResult.Failed
    }

    // A favorite is one provider-specific target. Never attach this shortcut to a favorite merely
    // because a caller correlated a label, phone number, or person. Reuse is allowed only when the
    // favorite already owns this exact provider/profile shortcut.
    val exactFavoriteIsVerified = when (exactFavoriteId) {
        null -> true
        is FavoriteContactId.Android ->
            preferences.routes(exactFavoriteId).message == exactPreference
        is FavoriteContactId.Integrated -> integratedContacts.contacts()
            .firstOrNull { it.id == exactFavoriteId }
            ?.endpoints
            ?.any { endpoint ->
                endpoint is IntegratedContactEndpoint.ConversationShortcut &&
                    endpoint.packageName == shortcut.packageName &&
                    endpoint.userSerial == shortcut.userSerial &&
                    endpoint.shortcutId == shortcut.shortcutId
            } == true
    }
    if (!exactFavoriteIsVerified) return FavoriteConversationShortcutStarResult.Failed

    var shortcutMutation: FavoriteShortcutMutationResult? = null
    val favoriteId = when (exactFavoriteId) {
        is FavoriteContactId.Android -> exactFavoriteId
        is FavoriteContactId.Integrated, null -> {
            val mutation = integratedContacts.addOrAttachShortcut(
                shortcut = shortcut,
                kind = if (group) {
                    FavoriteIntegratedContactKind.CONVERSATION_GROUP
                } else {
                    FavoriteIntegratedContactKind.PERSON
                },
                existingFavoriteId = exactFavoriteId,
            )
            shortcutMutation = mutation
            mutation.favoriteId ?: return FavoriteConversationShortcutStarResult.Failed
        }
    }
    val alreadyPreferred = preferences.routes(favoriteId).message == exactPreference
    if (!preferences.updateMessage(favoriteId, exactPreference)) {
        when (shortcutMutation) {
            is FavoriteShortcutMutationResult.Added ->
                integratedContacts.remove(favoriteId as FavoriteContactId.Integrated)
            is FavoriteShortcutMutationResult.Attached ->
                integratedContacts.detachShortcut(
                    favoriteId as FavoriteContactId.Integrated,
                    shortcut,
                )
            else -> Unit
        }
        return FavoriteConversationShortcutStarResult.Failed
    }

    return if (alreadyPreferred && (
        shortcutMutation == null ||
            shortcutMutation is FavoriteShortcutMutationResult.AlreadyAttached
        )
    ) {
        FavoriteConversationShortcutStarResult.AlreadyStarred(favoriteId)
    } else {
        FavoriteConversationShortcutStarResult.Starred(favoriteId)
    }
}
