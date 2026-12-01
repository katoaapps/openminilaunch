package com.katoaapps.openminilaunch.features.contacts

import com.katoaapps.openminilaunch.features.messaging.integratedroutes.IntegratedMessageRoutePreference
import com.katoaapps.openminilaunch.features.messaging.integratedroutes.IntegratedMessageRoutePreferenceTarget
import com.katoaapps.openminilaunch.features.messaging.integratedroutes.IntegratedMessageRouteIdentityFingerprinter
import com.katoaapps.openminilaunch.features.messaging.integratedroutes.IntegratedMessageRouteKind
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
    private val identityFingerprinter: IntegratedMessageRouteIdentityFingerprinter,
) {
    fun star(
        shortcut: LauncherShortcutTarget,
        integrationId: String,
        matchedFavoriteId: FavoriteContactId?,
        group: Boolean,
    ): FavoriteConversationShortcutStarResult {
        val exactTarget = runCatching {
            IntegratedMessageRoutePreferenceTarget.fromConversationShortcut(
                integrationId = integrationId,
                shortcut = shortcut,
                kind = if (group) {
                    IntegratedMessageRouteKind.GROUP
                } else {
                    IntegratedMessageRouteKind.DIRECT
                },
                identityFingerprinter = identityFingerprinter,
            )
        }.getOrNull() ?: return FavoriteConversationShortcutStarResult.Failed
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
        val desiredPreference = IntegratedMessageRoutePreference.Integration(exactTarget)
        val alreadyPreferred = preferences.routes(favoriteId).message == desiredPreference
        if (!preferences.updateMessage(favoriteId, desiredPreference)) {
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

    fun unstar(
        shortcut: LauncherShortcutTarget,
        integrationId: String,
        favoriteId: FavoriteContactId,
        group: Boolean,
    ): FavoriteConversationShortcutUnstarResult {
        val exactTarget = runCatching {
            IntegratedMessageRoutePreferenceTarget.fromConversationShortcut(
                integrationId = integrationId,
                shortcut = shortcut,
                kind = if (group) {
                    IntegratedMessageRouteKind.GROUP
                } else {
                    IntegratedMessageRouteKind.DIRECT
                },
                identityFingerprinter = identityFingerprinter,
            )
        }.getOrNull() ?: return FavoriteConversationShortcutUnstarResult.Failed
        val exactPreference = IntegratedMessageRoutePreference.Integration(exactTarget)
        val clearsDefault = preferences.routes(favoriteId).message == exactPreference

        if (favoriteId is FavoriteContactId.Android) {
            if (group || !clearsDefault) return FavoriteConversationShortcutUnstarResult.Failed
            return if (
                preferences.updateMessage(favoriteId, IntegratedMessageRoutePreference.Inherit)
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
                        IntegratedMessageRoutePreference.Inherit,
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
