package com.katoaapps.openminilaunch.ui.conversations

import android.provider.Telephony
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.data.LauncherStore
import com.katoaapps.openminilaunch.features.contacts.FavoriteContactRouteStore
import com.katoaapps.openminilaunch.features.contacts.FavoriteConversationShortcutStarResult
import com.katoaapps.openminilaunch.features.contacts.findExactConversationShortcutFavoriteId
import com.katoaapps.openminilaunch.features.contacts.findLinkedConversationShortcutAndroidFavoriteId
import com.katoaapps.openminilaunch.features.contacts.starFavoriteConversationShortcut
import com.katoaapps.openminilaunch.features.conversations.NotificationConversation
import com.katoaapps.openminilaunch.features.conversations.matchingProviderScopedAndroidFavoriteId
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreference
import com.katoaapps.openminilaunch.model.FavoriteContact
import com.katoaapps.openminilaunch.model.FavoriteContactId
import com.katoaapps.openminilaunch.model.LauncherShortcutTarget
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.smartComposeRouteRuntime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class MessageFavoriteState(
    val favoriteIdByMessageId: Map<String, FavoriteContactId>,
    val linkedAndroidClientMessageIds: Set<String>,
    val pendingMessageIds: Set<String>,
    val star: (NotificationConversation, Offset) -> Unit,
) {
    val favoriteMessageIds: Set<String> get() = favoriteIdByMessageId.keys
}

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

/**
 * Stars one exact provider/profile/message thread. The Messages tab never joins routes by contact,
 * number, or display name; cross-provider selection belongs exclusively to Smart Compose.
 */
@Composable
internal fun rememberMessageFavoriteState(
    store: LauncherStore,
    actions: DeviceActions,
    messages: List<NotificationConversation>,
    favorites: List<FavoriteContact>,
    refreshKey: Any?,
    onFavoritesChanged: () -> Unit,
    onShortcutFavorited: (LauncherShortcutTarget, Offset) -> Unit,
): MessageFavoriteState {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val routeRuntime = remember(context) { context.smartComposeRouteRuntime }
    val favoriteRoutes = remember(context) { FavoriteContactRouteStore(context) }
    var pendingMessageIds by remember { mutableStateOf(emptySet<String>()) }
    var locallyStarredFavoriteIds by remember {
        mutableStateOf(emptyMap<String, FavoriteContactId>())
    }
    val persistedFavoriteResolutions = rememberMessageFavoriteResolutions(
        messages = messages,
        favorites = favorites,
        refreshKey = refreshKey,
    )
    val persistedFavoriteIds = remember(persistedFavoriteResolutions) {
        persistedFavoriteResolutions.mapValues { (_, resolution) -> resolution.favoriteId }
    }
    val linkedAndroidClientMessageIds = remember(persistedFavoriteResolutions) {
        persistedFavoriteResolutions.asSequence()
            .filter { (_, resolution) -> resolution.linkedAndroidClient }
            .mapTo(mutableSetOf()) { (messageId, _) -> messageId }
    }

    LaunchedEffect(messages, persistedFavoriteIds) {
        val activeMessageIds = messages.mapTo(mutableSetOf(), NotificationConversation::id)
        locallyStarredFavoriteIds = locallyStarredFavoriteIds.filterKeys { messageId ->
            messageId in activeMessageIds && messageId !in persistedFavoriteIds
        }
    }

    fun starMessage(message: NotificationConversation, sourceCenter: Offset) {
        if (message.id in pendingMessageIds) return
        val shortcut = message.launcherShortcutTarget(actions)
        if (shortcut == null) {
            Toast.makeText(context, R.string.could_not_add_favorite, Toast.LENGTH_SHORT).show()
            return
        }
        pendingMessageIds += message.id
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                val exactPreference = routeRuntime.preferenceForConversation(shortcut)
                    as? SmartComposeRoutePreference.Integration
                    ?: return@withContext FavoriteConversationShortcutStarResult.Failed
                val exactFavoriteId = findExactConversationShortcutFavoriteId(
                    shortcut = shortcut,
                    exactPreference = exactPreference,
                    favorites = favorites,
                    preferenceForFavorite = { favoriteId ->
                        favoriteRoutes.routes(favoriteId).message
                    },
                )
                starFavoriteConversationShortcut(
                    integratedContacts = store.favoriteIntegratedContactStore,
                    preferences = favoriteRoutes,
                    shortcut = shortcut,
                    exactPreference = exactPreference,
                    exactFavoriteId = exactFavoriteId,
                    group = message.isGroupConversation,
                )
            }
            pendingMessageIds -= message.id
            val favoriteId = when (result) {
                is FavoriteConversationShortcutStarResult.Starred -> result.favoriteId
                is FavoriteConversationShortcutStarResult.AlreadyStarred -> result.favoriteId
                FavoriteConversationShortcutStarResult.Failed -> null
            }
            if (favoriteId == null) {
                Toast.makeText(
                    context,
                    R.string.could_not_add_favorite,
                    Toast.LENGTH_SHORT,
                ).show()
            } else {
                locallyStarredFavoriteIds += message.id to favoriteId
                onFavoritesChanged()
                onShortcutFavorited(shortcut, sourceCenter)
                Toast.makeText(
                    context,
                    context.getString(
                        R.string.two_part_label,
                        context.getString(R.string.favorites),
                        actions.appLabel(shortcut.packageName),
                    ),
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    return MessageFavoriteState(
        favoriteIdByMessageId = persistedFavoriteIds + locallyStarredFavoriteIds,
        linkedAndroidClientMessageIds = linkedAndroidClientMessageIds,
        pendingMessageIds = pendingMessageIds,
        star = ::starMessage,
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
