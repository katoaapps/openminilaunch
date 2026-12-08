package com.katoaapps.openminilaunch.ui.conversations

import android.provider.Telephony
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.katoaapps.openminilaunch.features.contacts.FavoriteContactRouteStore
import com.katoaapps.openminilaunch.features.contacts.findExactConversationShortcutFavoriteId
import com.katoaapps.openminilaunch.features.contacts.findLinkedConversationShortcutAndroidFavoriteId
import com.katoaapps.openminilaunch.features.conversations.NotificationConversation
import com.katoaapps.openminilaunch.features.conversations.matchingProviderScopedAndroidFavoriteId
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreference
import com.katoaapps.openminilaunch.model.FavoriteContact
import com.katoaapps.openminilaunch.model.FavoriteContactId
import com.katoaapps.openminilaunch.model.LauncherShortcutTarget
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.smartComposeRouteRuntime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class MessageContactAssociationState(
    val favoriteIdByMessageId: Map<String, FavoriteContactId>,
    val linkedAndroidFavoriteIdByMessageId: Map<String, FavoriteContactId.Android>,
)

private data class PersistedMessageFavoriteResolution(
    val favoriteId: FavoriteContactId,
    val linkedAndroidClient: Boolean,
)

/** Resolves favorite ownership without crossing app or profile provider boundaries. */
@Composable
internal fun rememberMessageFavoriteIds(
    messages: List<NotificationConversation>,
    favorites: List<FavoriteContact>,
    refreshKey: Any?,
): Map<String, FavoriteContactId> = rememberMessageFavoriteResolutions(
    messages = messages,
    favorites = favorites,
    refreshKey = refreshKey,
).mapValues { (_, resolution) -> resolution.favoriteId }

@Composable
private fun rememberMessageFavoriteResolutions(
    messages: List<NotificationConversation>,
    favorites: List<FavoriteContact>,
    refreshKey: Any?,
): Map<String, PersistedMessageFavoriteResolution> {
    val context = LocalContext.current
    val routeRuntime = remember(context) { context.smartComposeRouteRuntime }
    val favoriteRoutes = remember(context) { FavoriteContactRouteStore(context) }
    val routeRevision by favoriteRoutes.revision.collectAsState()
    val defaultSmsPackage = Telephony.Sms.getDefaultSmsPackage(context)
    val matches by produceState(
        initialValue = emptyMap(),
        messages,
        favorites,
        refreshKey,
        routeRevision,
        defaultSmsPackage,
    ) {
        value = withContext(Dispatchers.IO) {
            messages.mapNotNull { message ->
                val shortcut = message.exactMessageShortcut()
                val linkedAndroidFavoriteId = shortcut?.let { exactShortcut ->
                    findLinkedConversationShortcutAndroidFavoriteId(
                        shortcut = exactShortcut,
                        favorites = favorites,
                        mappingsForFavorite = { favoriteId ->
                            favoriteRoutes.routes(favoriteId).messagingClientsByEndpoint.values
                        },
                    )
                }
                val exactFavoriteId = linkedAndroidFavoriteId ?: shortcut?.let { exactShortcut ->
                    findExactConversationShortcutFavoriteId(
                        shortcut = exactShortcut,
                        exactPreference = routeRuntime.preferenceForConversation(exactShortcut)
                            as? SmartComposeRoutePreference.Integration,
                        favorites = favorites,
                        preferenceForFavorite = { favoriteId ->
                            favoriteRoutes.routes(favoriteId).message
                        },
                    )
                }
                val favoriteId = exactFavoriteId ?: matchingProviderScopedAndroidFavoriteId(
                    message = message,
                    orderedFavorites = favorites,
                    defaultSmsPackage = defaultSmsPackage,
                    preferenceForFavorite = { candidateId ->
                        favoriteRoutes.routes(candidateId).message
                    },
                )
                favoriteId?.let {
                    message.id to PersistedMessageFavoriteResolution(
                        favoriteId = it,
                        linkedAndroidClient = linkedAndroidFavoriteId != null,
                    )
                }
            }.toMap()
        }
    }
    return matches
}

/** Messages keep exact provider rows while exposing explicit Android-favorite chat ownership. */
@Composable
internal fun rememberMessageContactAssociationState(
    messages: List<NotificationConversation>,
    favorites: List<FavoriteContact>,
    refreshKey: Any?,
): MessageContactAssociationState {
    val resolutions = rememberMessageFavoriteResolutions(
        messages = messages,
        favorites = favorites,
        refreshKey = refreshKey,
    )
    val favoriteIds = remember(resolutions) {
        resolutions.mapValues { (_, resolution) -> resolution.favoriteId }
    }
    val linkedAndroidFavoriteIds = remember(resolutions) {
        resolutions.asSequence()
            .filter { (_, resolution) -> resolution.linkedAndroidClient }
            .mapNotNull { (messageId, resolution) ->
                (resolution.favoriteId as? FavoriteContactId.Android)?.let { messageId to it }
            }
            .toMap()
    }
    return MessageContactAssociationState(
        favoriteIdByMessageId = favoriteIds,
        linkedAndroidFavoriteIdByMessageId = linkedAndroidFavoriteIds,
    )
}

/** Resolves only the shortcut owned by this exact provider/profile message thread. */
internal fun NotificationConversation.launcherShortcutTarget(
    actions: DeviceActions,
): LauncherShortcutTarget? {
    val fallback = exactMessageShortcut() ?: return null
    return actions.installedShortcuts().firstOrNull { shortcut ->
        shortcut.packageName == packageName &&
            shortcut.userSerial == userSerial &&
            shortcut.shortcutId == fallback.shortcutId
    } ?: fallback
}

private fun NotificationConversation.exactMessageShortcut(): LauncherShortcutTarget? =
    shortcutId?.takeIf(String::isNotBlank)?.let { currentShortcutId ->
        LauncherShortcutTarget(
            label = name,
            packageName = packageName,
            shortcutId = currentShortcutId,
            userSerial = userSerial,
            isWorkProfile = isWorkProfile,
            isAvailable = true,
        )
    }
