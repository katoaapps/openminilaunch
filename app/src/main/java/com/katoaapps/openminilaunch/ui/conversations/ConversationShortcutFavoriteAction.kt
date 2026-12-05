package com.katoaapps.openminilaunch.ui.conversations

import com.katoaapps.openminilaunch.data.LauncherStore
import com.katoaapps.openminilaunch.features.contacts.FavoriteContactRouteStore
import com.katoaapps.openminilaunch.features.contacts.FavoriteConversationShortcutStarResult
import com.katoaapps.openminilaunch.features.contacts.findExactConversationShortcutFavoriteId
import com.katoaapps.openminilaunch.features.contacts.starFavoriteConversationShortcut
import com.katoaapps.openminilaunch.features.messaging.smartcompose.AndroidSmartComposeRouteRuntime
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreference
import com.katoaapps.openminilaunch.model.FavoriteContact
import com.katoaapps.openminilaunch.model.LauncherShortcutTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Keeps the Messages and Shortcuts tabs on the same exact-route favorite mutation path. */
internal suspend fun addConversationShortcutToFavorites(
    store: LauncherStore,
    routeRuntime: AndroidSmartComposeRouteRuntime,
    favoriteRoutes: FavoriteContactRouteStore,
    favorites: List<FavoriteContact>,
    shortcut: LauncherShortcutTarget,
): FavoriteConversationShortcutStarResult = withContext(Dispatchers.IO) {
    val exactPreference = routeRuntime.preferenceForConversation(shortcut)
        as? SmartComposeRoutePreference.Integration
        ?: return@withContext FavoriteConversationShortcutStarResult.Failed
    val exactFavoriteId = findExactConversationShortcutFavoriteId(
        shortcut = shortcut,
        exactPreference = exactPreference,
        favorites = favorites,
        preferenceForFavorite = { favoriteId -> favoriteRoutes.routes(favoriteId).message },
    )
    val isGroup = routeRuntime.knownConversationGroupStatus(shortcut) ?: false
    starFavoriteConversationShortcut(
        integratedContacts = store.favoriteIntegratedContactStore,
        preferences = favoriteRoutes,
        shortcut = shortcut,
        exactPreference = exactPreference,
        exactFavoriteId = exactFavoriteId,
        group = isGroup,
    )
}
