package com.katoaapps.openminilaunch.ui.magic.communication

import com.katoaapps.openminilaunch.features.contacts.preferredMessageEndpoint
import com.katoaapps.openminilaunch.features.messaging.smartcompose.resolvePackage
import com.katoaapps.openminilaunch.model.AndroidContactPhone
import com.katoaapps.openminilaunch.model.AndroidPhoneSelection
import com.katoaapps.openminilaunch.model.CommunicationRecipient
import com.katoaapps.openminilaunch.model.FavoriteAndroidContact
import com.katoaapps.openminilaunch.model.FavoriteContact
import com.katoaapps.openminilaunch.model.FavoriteContactActionRoutes
import com.katoaapps.openminilaunch.model.FavoriteIntegratedContact
import com.katoaapps.openminilaunch.model.IntegratedContactEndpoint
import com.katoaapps.openminilaunch.model.LauncherShortcutTarget
import com.katoaapps.openminilaunch.model.phoneSelection
import com.katoaapps.openminilaunch.model.preferredPhone
import com.katoaapps.openminilaunch.model.favoritePhoneFingerprint
import com.katoaapps.openminilaunch.model.messagePreference

/** Safe recipient result produced when a user taps the Magic Box Favorites strip. */
internal sealed interface MagicFavoriteContactSelection {
    data class Address(
        val recipient: CommunicationRecipient,
        val providerPackage: String? = null,
        val providerRouteOverridden: Boolean = false,
    ) : MagicFavoriteContactSelection

    data class Conversation(
        val shortcut: LauncherShortcutTarget,
    ) : MagicFavoriteContactSelection

    data class ChoosePhone(
        val contact: FavoriteAndroidContact,
        val phones: List<AndroidContactPhone>,
    ) : MagicFavoriteContactSelection

    data object Unavailable : MagicFavoriteContactSelection
}

internal fun FavoriteContact.canComposeMagicMessage(): Boolean = when (this) {
    is FavoriteAndroidContact -> phones.isNotEmpty()
    is FavoriteIntegratedContact -> endpoints.isNotEmpty()
}

/** The app whose logo best represents the route this favorite will use from Magic Box. */
internal fun FavoriteContact.magicMessageAppPackage(
    routes: FavoriteContactActionRoutes,
    inheritedPackage: String?,
    systemMessagingPackage: String?,
): String? = when (this) {
    is FavoriteAndroidContact -> {
        val endpointFingerprint = when (
            val selection = phoneSelection(preferredPhone(id, routes.preferredPhoneFingerprint))
        ) {
            is AndroidPhoneSelection.Resolved -> favoritePhoneFingerprint(
                id,
                selection.phone.normalizedNumber,
            )
            AndroidPhoneSelection.None,
            is AndroidPhoneSelection.Choose,
            -> null
        }
        routes.messagePreference(endpointFingerprint).resolvePackage(inheritedPackage)
            ?: systemMessagingPackage
    }
    is FavoriteIntegratedContact -> preferredMessageEndpoint(routes.message)?.packageName
}

internal fun resolveMagicFavoriteContact(
    favorite: FavoriteContact,
    routes: FavoriteContactActionRoutes,
    resolveShortcut: (IntegratedContactEndpoint.ConversationShortcut) -> LauncherShortcutTarget?,
    providerInstalled: (String) -> Boolean,
    appLabel: (String) -> String,
): MagicFavoriteContactSelection = when (favorite) {
    is FavoriteAndroidContact -> when (
        val selection = favorite.phoneSelection(
            favorite.preferredPhone(favorite.id, routes.preferredPhoneFingerprint),
        )
    ) {
        AndroidPhoneSelection.None -> MagicFavoriteContactSelection.Unavailable
        is AndroidPhoneSelection.Choose -> MagicFavoriteContactSelection.ChoosePhone(
            contact = favorite,
            phones = selection.phones,
        )
        is AndroidPhoneSelection.Resolved -> selection.phone.toMagicSelection(favorite)
    }
    is FavoriteIntegratedContact -> when (
        val endpoint = favorite.preferredMessageEndpoint(routes.message)
    ) {
        is IntegratedContactEndpoint.ConversationShortcut -> resolveShortcut(endpoint)
            ?.let(MagicFavoriteContactSelection::Conversation)
            ?: MagicFavoriteContactSelection.Unavailable
        is IntegratedContactEndpoint.ProviderAddress -> if (providerInstalled(endpoint.packageName)) {
            MagicFavoriteContactSelection.Address(
                recipient = CommunicationRecipient(
                    address = endpoint.address,
                    displayName = favorite.displayName,
                    detail = appLabel(endpoint.packageName),
                    userEntered = true,
                ),
                providerPackage = endpoint.packageName,
                providerRouteOverridden = true,
            )
        } else {
            MagicFavoriteContactSelection.Unavailable
        }
        null -> MagicFavoriteContactSelection.Unavailable
    }
}

internal fun AndroidContactPhone.toMagicSelection(
    contact: FavoriteAndroidContact,
): MagicFavoriteContactSelection.Address = MagicFavoriteContactSelection.Address(
    recipient = CommunicationRecipient(
        address = rawNumber,
        displayName = contact.displayName,
        detail = label,
        contactLookupKey = contact.id.lookupKey,
        favoriteEndpointFingerprint = favoritePhoneFingerprint(
            contactId = contact.id,
            normalizedNumber = normalizedNumber,
        ),
    ),
)
