package com.katoaapps.openminilaunch.features.contacts

import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreference
import com.katoaapps.openminilaunch.model.AndroidContactPhone
import com.katoaapps.openminilaunch.model.FavoriteAndroidContact
import com.katoaapps.openminilaunch.model.FavoriteMessagingClient
import com.katoaapps.openminilaunch.model.LauncherShortcutTarget
import com.katoaapps.openminilaunch.model.favoritePhoneFingerprint
import com.katoaapps.openminilaunch.model.messagingClients

internal sealed interface FavoriteConversationShortcutLinkResult {
    data class Linked(val contact: FavoriteAndroidContact) :
        FavoriteConversationShortcutLinkResult

    data class AlreadyLinked(val contact: FavoriteAndroidContact) :
        FavoriteConversationShortcutLinkResult

    data class NeedsReplacement(val existingClient: FavoriteMessagingClient.Shortcut) :
        FavoriteConversationShortcutLinkResult

    data class Unavailable(val reason: Failure) : FavoriteConversationShortcutLinkResult

    enum class Failure {
        INVALID_ROUTE,
        RESERVED_SHORTCUT,
        INVALID_ENDPOINT,
        SHORTCUT_UNAVAILABLE,
        STORE_UNAVAILABLE,
        PERSISTENCE_FAILED,
    }
}

/**
 * Links one exact app/profile conversation shortcut to one Android favorite endpoint.
 *
 * Messages stay provider-specific. This relationship only gives the shortcut an explicit Android
 * favorite owner and makes it available to that favorite's Smart Compose routing.
 */
internal class FavoriteConversationShortcutLinker(
    private val routes: FavoriteContactRouteStore,
) {
    fun link(
        contact: FavoriteAndroidContact,
        phone: AndroidContactPhone,
        shortcut: LauncherShortcutTarget,
        exactPreference: SmartComposeRoutePreference.Integration,
        reservedShortcutKeys: Set<String>,
        replaceExistingAppShortcut: Boolean = false,
    ): FavoriteConversationShortcutLinkResult {
        val target = exactPreference.target
        if (
            !target.isExactConversation ||
            target.packageName != shortcut.packageName ||
            target.userSerial != shortcut.userSerial
        ) {
            return FavoriteConversationShortcutLinkResult.Unavailable(
                FavoriteConversationShortcutLinkResult.Failure.INVALID_ROUTE,
            )
        }
        if (shortcut.selectionKey in reservedShortcutKeys) {
            return FavoriteConversationShortcutLinkResult.Unavailable(
                FavoriteConversationShortcutLinkResult.Failure.RESERVED_SHORTCUT,
            )
        }

        val endpointFingerprint = favoritePhoneFingerprint(
            contact.id,
            phone.normalizedNumber,
        )
        val contactRoutes = routes.routes(contact.id)
        val existingOwnerMapping = contactRoutes.messagingClientsByEndpoint.values.firstOrNull {
            shortcut.selectionKey in it.linkedShortcutKeys
        }
        if (existingOwnerMapping != null) {
            return FavoriteConversationShortcutLinkResult.AlreadyLinked(contact)
        }

        val mapping = contactRoutes.messagingClients(endpointFingerprint)
        val existingAppShortcut = mapping.linkedShortcutClients.firstOrNull { client ->
            client.packageName == shortcut.packageName &&
                client.userSerial == shortcut.userSerial
        }
        if (existingAppShortcut != null && !replaceExistingAppShortcut) {
            return FavoriteConversationShortcutLinkResult.NeedsReplacement(existingAppShortcut)
        }

        val client = FavoriteMessagingClient.Shortcut(
            packageName = shortcut.packageName,
            shortcutId = shortcut.shortcutId,
            userSerial = shortcut.userSerial,
            workProfile = shortcut.isWorkProfile,
            label = shortcut.label,
            preferenceTarget = target,
        )
        val nextMapping = mapping.toggle(client)
        return when (
            val result = routes.updateMessagingClientsResult(
                contactId = contact.id,
                endpointFingerprint = endpointFingerprint,
                mapping = nextMapping,
                reservedShortcutKeys = reservedShortcutKeys,
            )
        ) {
            FavoriteContactRouteMutationResult.Saved ->
                FavoriteConversationShortcutLinkResult.Linked(contact)
            is FavoriteContactRouteMutationResult.Failed ->
                FavoriteConversationShortcutLinkResult.Unavailable(
                    when (result.reason) {
                        FavoriteContactRouteMutationFailure.INVALID_ENDPOINT ->
                            FavoriteConversationShortcutLinkResult.Failure.INVALID_ENDPOINT
                        FavoriteContactRouteMutationFailure.SHORTCUT_UNAVAILABLE ->
                            FavoriteConversationShortcutLinkResult.Failure.SHORTCUT_UNAVAILABLE
                        FavoriteContactRouteMutationFailure.STORE_UNAVAILABLE ->
                            FavoriteConversationShortcutLinkResult.Failure.STORE_UNAVAILABLE
                        FavoriteContactRouteMutationFailure.PERSISTENCE_FAILED ->
                            FavoriteConversationShortcutLinkResult.Failure.PERSISTENCE_FAILED
                    },
                )
        }
    }
}
