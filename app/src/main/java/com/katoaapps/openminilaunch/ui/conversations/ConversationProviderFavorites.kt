package com.katoaapps.openminilaunch.ui.conversations

import android.widget.Toast
import androidx.compose.runtime.Composable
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
import com.katoaapps.openminilaunch.features.contacts.starFavoriteConversationShortcut
import com.katoaapps.openminilaunch.features.conversations.ConversationProviderKey
import com.katoaapps.openminilaunch.features.conversations.ConversationProviderThread
import com.katoaapps.openminilaunch.features.conversations.NotificationConversation
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreference
import com.katoaapps.openminilaunch.model.FavoriteContact
import com.katoaapps.openminilaunch.model.LauncherShortcutTarget
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.smartComposeRouteRuntime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class ConversationProviderFavoriteState(
    val favoriteKeys: Set<String>,
    val pendingKeys: Set<String>,
    val initialProviderKey: (NotificationConversation) -> ConversationProviderKey?,
    val star: (NotificationConversation, ConversationProviderThread, Offset) -> Unit,
)

/** Owns provider-specific favorite state without making the Conversations screen a data layer. */
@Composable
internal fun rememberConversationProviderFavorites(
    store: LauncherStore,
    actions: DeviceActions,
    conversations: List<NotificationConversation>,
    favorites: List<FavoriteContact>,
    favoriteByConversation: Map<String, FavoriteContact>,
    selectedProviderKeys: Map<String, String>,
    refreshKey: Any?,
    onFavoritesChanged: () -> Unit,
    onShortcutFavorited: (LauncherShortcutTarget, Offset) -> Unit,
): ConversationProviderFavoriteState {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val routeRuntime = remember(context) { context.smartComposeRouteRuntime }
    val favoriteRoutes = remember(context) { FavoriteContactRouteStore(context) }
    val providers = remember(conversations) {
        conversations.flatMap(NotificationConversation::providerThreads)
    }
    var pendingKeys by remember { mutableStateOf(emptySet<String>()) }
    var locallyStarredKeys by remember { mutableStateOf(emptySet<String>()) }
    val persistedFavoriteKeys by produceState(
        initialValue = emptySet(),
        providers,
        favorites,
        refreshKey,
    ) {
        value = withContext(Dispatchers.IO) {
            providers.mapNotNull { provider ->
                val shortcut = provider.launcherShortcutTarget(actions) ?: return@mapNotNull null
                val exactPreference = routeRuntime.preferenceForConversation(shortcut)
                    as? SmartComposeRoutePreference.Integration
                    ?: return@mapNotNull null
                provider.key.storageKey.takeIf {
                    matchingFavoriteId(
                        shortcut = shortcut,
                        exactPreference = exactPreference,
                        favorites = favorites,
                        preferenceForFavorite = { favoriteId ->
                            favoriteRoutes.routes(favoriteId).message
                        },
                    ) != null
                }
            }.toSet()
        }
    }

    fun initialProviderKey(conversation: NotificationConversation): ConversationProviderKey? {
        selectedProviderKeys[conversation.id]?.let { selectedKey ->
            conversation.providerThreads.firstOrNull { it.key.storageKey == selectedKey }
                ?.let { return it.key }
        }
        val favoritePreference = favoriteByConversation[conversation.id]?.let { favorite ->
            favoriteRoutes.routes(favorite.id).message
        }
        val candidates = conversation.providerThreads.map { provider ->
            val shortcut = provider.launcherShortcutTarget(actions)
            ConversationProviderCandidate(
                key = provider.key,
                packageName = provider.key.packageName,
                exactPreference = shortcut?.let(routeRuntime::preferenceForConversation)
                    as? SmartComposeRoutePreference.Integration,
            )
        }
        return preferredConversationProvider(
            candidates = candidates,
            favoritePreference = favoritePreference,
            preferredMessagingPackage = store.preferredMessagingPackage,
            defaultMessagingPackage = actions.defaultMessagingPackage(),
        )
    }

    fun starProvider(
        conversation: NotificationConversation,
        provider: ConversationProviderThread,
        sourceCenter: Offset,
    ) {
        if (provider.key.storageKey in pendingKeys) return
        val shortcut = provider.launcherShortcutTarget(actions)
        if (shortcut == null) {
            Toast.makeText(context, R.string.could_not_add_favorite, Toast.LENGTH_SHORT).show()
            return
        }
        pendingKeys += provider.key.storageKey
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                val exactPreference = routeRuntime.preferenceForConversation(shortcut)
                    as? SmartComposeRoutePreference.Integration
                    ?: return@withContext FavoriteConversationShortcutStarResult.Failed
                val exactFavoriteId = matchingFavoriteId(
                    shortcut = shortcut,
                    exactPreference = exactPreference,
                    favorites = favorites,
                    preferenceForFavorite = { favoriteId ->
                        favoriteRoutes.routes(favoriteId).message
                    },
                )
                val matchedFavoriteId = exactFavoriteId
                    ?: favoriteByConversation[conversation.id]
                        ?.takeUnless { provider.isGroupConversation }
                        ?.id
                starFavoriteConversationShortcut(
                    integratedContacts = store.favoriteIntegratedContactStore,
                    preferences = favoriteRoutes,
                    shortcut = shortcut,
                    exactPreference = exactPreference,
                    matchedFavoriteId = matchedFavoriteId,
                    group = provider.isGroupConversation,
                )
            }
            pendingKeys -= provider.key.storageKey
            when (result) {
                is FavoriteConversationShortcutStarResult.Starred,
                is FavoriteConversationShortcutStarResult.AlreadyStarred -> {
                    locallyStarredKeys += provider.key.storageKey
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
                FavoriteConversationShortcutStarResult.Failed -> Toast.makeText(
                    context,
                    R.string.could_not_add_favorite,
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    return ConversationProviderFavoriteState(
        favoriteKeys = persistedFavoriteKeys + locallyStarredKeys,
        pendingKeys = pendingKeys,
        initialProviderKey = ::initialProviderKey,
        star = ::starProvider,
    )
}
