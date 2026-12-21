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
    val resolved: Boolean,
)

internal data class MessageFavoriteIdState(
    val favoriteIdByMessageId: Map<String, FavoriteContactId>,
    val resolved: Boolean,
)

private data class PersistedMessageFavoriteResolution(
    val favoriteId: FavoriteContactId,
    val linkedAndroidClient: Boolean,
)

private data class PersistedMessageFavoriteResolutionState(
    val resolutions: Map<String, PersistedMessageFavoriteResolution> = emptyMap(),
    val resolved: Boolean = false,
)

/** Resolves favorite ownership without crossing app or profile provider boundaries. */
@Composable
internal fun rememberMessageFavoriteIds(
    messages: List<NotificationConversation>,
    favorites: List<FavoriteContact>,
    refreshKey: Any?,
): MessageFavoriteIdState {
    val state = rememberMessageFavoriteResolutions(
        messages = messages,
        favorites = favorites,
        refreshKey = refreshKey,
    )
    return MessageFavoriteIdState(
        favoriteIdByMessageId = state.resolutions.mapValues { (_, resolution) ->
            resolution.favoriteId
        },
        resolved = state.resolved,
    )
}

@Composable
private fun rememberMessageFavoriteResolutions(
    messages: List<NotificationConversation>,
    favorites: List<FavoriteContact>,
    refreshKey: Any?,
): PersistedMessageFavoriteResolutionState {
    val context = LocalContext.current
    val routeRuntime = remember(context) { context.smartComposeRouteRuntime }
    val favoriteRoutes = remember(context) { FavoriteContactRouteStore(context) }
    val routeRevision by favoriteRoutes.revision.collectAsState()
    val defaultSmsPackage = Telephony.Sms.getDefaultSmsPackage(context)
    val matches by produceState(
        initialValue = PersistedMessageFavoriteResolutionState(),
        messages,
        favorites,
        refreshKey,
        routeRevision,
        defaultSmsPackage,
    ) {
        val resolutions = withContext(Dispatchers.IO) {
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
        value = PersistedMessageFavoriteResolutionState(
            resolutions = resolutions,
            resolved = true,
        )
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
    val favoriteIds = remember(resolutions.resolutions) {
        resolutions.resolutions.mapValues { (_, resolution) -> resolution.favoriteId }
    }
    val linkedAndroidFavoriteIds = remember(resolutions.resolutions) {
        resolutions.resolutions.asSequence()
            .filter { (_, resolution) -> resolution.linkedAndroidClient }
            .mapNotNull { (messageId, resolution) ->
                (resolution.favoriteId as? FavoriteContactId.Android)?.let { messageId to it }
            }
            .toMap()
    }
    return MessageContactAssociationState(
        favoriteIdByMessageId = favoriteIds,
        linkedAndroidFavoriteIdByMessageId = linkedAndroidFavoriteIds,
        resolved = resolutions.resolved,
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
