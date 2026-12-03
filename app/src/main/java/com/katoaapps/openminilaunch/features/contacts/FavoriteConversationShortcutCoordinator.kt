package com.katoaapps.openminilaunch.features.contacts

import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreference
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreferenceTarget
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRouteIdentityFingerprinter
import com.katoaapps.openminilaunch.model.FavoriteContactId
import com.katoaapps.openminilaunch.model.FavoriteIntegratedContactKind
import com.katoaapps.openminilaunch.model.LauncherShortcutTarget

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
 * Phase-4 favorite mutation boundary used later by Conversations and the Shortcuts tab.
 *
 * Correlation is intentionally supplied by the caller. This class never joins by display name and
 * therefore cannot silently bind two people who happen to share a label.
 */
internal class FavoriteConversationShortcutCoordinator(
    private val integratedContacts: FavoriteIntegratedContactStore,
    private val preferences: FavoriteContactRouteStore,
    private val identityFingerprinter: SmartComposeRouteIdentityFingerprinter,
) {
    fun star(
        shortcut: LauncherShortcutTarget,
        integrationId: String,
        matchedFavoriteId: FavoriteContactId?,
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
            matchedFavoriteId = matchedFavoriteId,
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
 * the Conversations UI. The runtime creates [exactPreference]; this boundary owns favorite
 * mutation and rollback if the preference cannot be persisted.
 */
internal fun starFavoriteConversationShortcut(
    integratedContacts: FavoriteIntegratedContactStore,
    preferences: FavoriteContactRouteStore,
    shortcut: LauncherShortcutTarget,
    exactPreference: SmartComposeRoutePreference.Integration,
    matchedFavoriteId: FavoriteContactId?,
    group: Boolean,
): FavoriteConversationShortcutStarResult {
    val exactTarget = exactPreference.target
    if (
        !exactTarget.isExactConversation ||
        exactTarget.packageName != shortcut.packageName ||
        exactTarget.userSerial != shortcut.userSerial
    ) {
        return FavoriteConversationShortcutStarResult.Failed
    }
    if (group && matchedFavoriteId is FavoriteContactId.Android) {
        return FavoriteConversationShortcutStarResult.Failed
    }

    var shortcutMutation: FavoriteShortcutMutationResult? = null
    val favoriteId = when (matchedFavoriteId) {
        is FavoriteContactId.Android -> matchedFavoriteId
        is FavoriteContactId.Integrated, null -> {
            val mutation = integratedContacts.addOrAttachShortcut(
                shortcut = shortcut,
                kind = if (group) {
                    FavoriteIntegratedContactKind.CONVERSATION_GROUP
                } else {
                    FavoriteIntegratedContactKind.PERSON
                },
                existingFavoriteId = matchedFavoriteId,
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
