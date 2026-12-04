package com.katoaapps.openminilaunch.ui.conversations

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.data.LauncherStore
import com.katoaapps.openminilaunch.data.conversationShortcutProviderKey
import com.katoaapps.openminilaunch.features.contacts.FavoriteContactRouteStore
import com.katoaapps.openminilaunch.features.contacts.FavoriteConversationShortcutStarResult
import com.katoaapps.openminilaunch.features.contacts.conversationShortcutSelectionKeys
import com.katoaapps.openminilaunch.features.contacts.findExactConversationShortcutFavoriteId
import com.katoaapps.openminilaunch.features.contacts.starFavoriteConversationShortcut
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreference
import com.katoaapps.openminilaunch.model.FavoriteContact
import com.katoaapps.openminilaunch.model.FavoriteIntegratedContact
import com.katoaapps.openminilaunch.model.LauncherShortcutTarget
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.smartComposeRouteRuntime
import com.katoaapps.openminilaunch.ui.magic.communication.MagicRecipientRail
import com.katoaapps.openminilaunch.ui.theme.Dimens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class ConversationShortcutPublisher(
    val packageName: String,
    val userSerial: Long,
    val workProfile: Boolean,
    val shortcuts: List<LauncherShortcutTarget>,
) {
    val providerKey: String = conversationShortcutProviderKey(packageName, userSerial)
}

internal fun List<ConversationShortcutPublisher>.withoutClaimedShortcuts(
    claimedShortcutKeys: Set<String>,
): List<ConversationShortcutPublisher> = mapNotNull { publisher ->
    publisher.copy(
        shortcuts = publisher.shortcuts.filterNot { shortcut ->
            shortcut.selectionKey in claimedShortcutKeys
        },
    ).takeIf { it.shortcuts.isNotEmpty() }
}

/** Available integrated conversation shortcuts, grouped and filtered by app/profile provider. */
@Composable
internal fun ConversationShortcutsPane(
    store: LauncherStore,
    actions: DeviceActions,
    favorites: List<FavoriteContact>,
    shortcutsRevision: Long,
    onFavoritesChanged: () -> Unit,
    onShortcutFavorited: (LauncherShortcutTarget, Offset) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showAppPicker by remember { mutableStateOf(false) }
    val routeRuntime = remember(context) { context.smartComposeRouteRuntime }
    val favoriteRoutes = remember(context) { FavoriteContactRouteStore(context) }
    val favoriteRouteRevision by favoriteRoutes.revision.collectAsState()
    val shortcuts = remember(shortcutsRevision) {
        actions.recentConversationShortcuts(
            sendAutomatically = false,
            preferredMessagingPackage = null,
        )
    }
    val publishers = remember(shortcuts) {
        shortcuts
            .groupBy { shortcut -> shortcut.packageName to shortcut.userSerial }
            .map { (identity, providerShortcuts) ->
                ConversationShortcutPublisher(
                    packageName = identity.first,
                    userSerial = identity.second,
                    workProfile = providerShortcuts.first().isWorkProfile,
                    shortcuts = providerShortcuts,
                )
            }
    }
    val favoriteShortcutKeys by produceState(
        initialValue = emptySet(),
        shortcuts,
        favorites,
        favoriteRouteRevision,
    ) {
        value = withContext(Dispatchers.IO) {
            shortcuts.mapNotNull { shortcut ->
                val preference = routeRuntime.preferenceForConversation(shortcut)
                    as? SmartComposeRoutePreference.Integration
                    ?: return@mapNotNull null
                shortcut.selectionKey.takeIf {
                    findExactConversationShortcutFavoriteId(
                        shortcut = shortcut,
                        exactPreference = preference,
                        favorites = favorites,
                        preferenceForFavorite = { favoriteId ->
                            favoriteRoutes.routes(favoriteId).message
                        },
                    ) != null
                }
            }.toSet()
        }
    }
    var pendingShortcutKeys by remember { mutableStateOf(emptySet<String>()) }
    var locallyStarredShortcutKeys by remember { mutableStateOf(emptySet<String>()) }
    val linkedShortcutKeys by produceState<Set<String>?>(
        initialValue = null,
        key1 = favoriteRouteRevision,
    ) {
        value = withContext(Dispatchers.IO) {
            favoriteRoutes.linkedMessagingShortcutKeys()
        }
    }
    val topLevelFavoriteShortcutKeys = remember(favorites) {
        favorites.filterIsInstance<FavoriteIntegratedContact>()
            .conversationShortcutSelectionKeys()
    }

    LaunchedEffect(shortcuts, favoriteShortcutKeys) {
        val availableShortcutKeys = shortcuts.mapTo(
            mutableSetOf(),
            LauncherShortcutTarget::selectionKey,
        )
        locallyStarredShortcutKeys = locallyStarredShortcutKeys.filter { shortcutKey ->
            shortcutKey in availableShortcutKeys && shortcutKey !in favoriteShortcutKeys
        }.toSet()
    }
    val claimedShortcutKeys = remember(
        favoriteShortcutKeys,
        topLevelFavoriteShortcutKeys,
        linkedShortcutKeys,
        locallyStarredShortcutKeys,
    ) {
        favoriteShortcutKeys + topLevelFavoriteShortcutKeys +
            linkedShortcutKeys.orEmpty() + locallyStarredShortcutKeys
    }
    val availablePublishers = remember(publishers, claimedShortcutKeys, linkedShortcutKeys) {
        if (linkedShortcutKeys == null) {
            emptyList()
        } else {
            publishers.withoutClaimedShortcuts(claimedShortcutKeys)
        }
    }
    val visiblePublishers = availablePublishers.filter { publisher ->
        store.isConversationShortcutProviderVisible(
            packageName = publisher.packageName,
            userSerial = publisher.userSerial,
        )
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Dimens.dp18, vertical = Dimens.dp4),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.apps),
                Modifier.weight(1f),
                letterSpacing = Dimens.sp1,
                fontWeight = FontWeight.Black,
                fontSize = Dimens.sp12,
            )
            IconButton(onClick = { showAppPicker = true }) {
                Icon(Icons.Default.Tune, stringResource(R.string.choose_apps))
            }
        }
        when {
            linkedShortcutKeys == null -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
            publishers.isEmpty() -> ShortcutEmptyState(
                message = stringResource(R.string.no_app_shortcuts_found),
            )
            availablePublishers.isEmpty() -> ShortcutEmptyState(
                message = stringResource(R.string.no_app_shortcuts_found),
            )
            visiblePublishers.isEmpty() -> ShortcutEmptyState(
                onChooseApps = { showAppPicker = true },
            )
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(Dimens.dp8),
            ) {
                items(
                    items = visiblePublishers,
                    key = ConversationShortcutPublisher::providerKey,
                ) { publisher ->
                    val appLabel = actions.appLabel(publisher.packageName)
                    val publisherLabel = if (publisher.workProfile) {
                        stringResource(
                            R.string.two_part_label,
                            appLabel,
                            stringResource(R.string.work_profile),
                        )
                    } else {
                        appLabel
                    }
                    MagicRecipientRail(
                        title = stringResource(R.string.app_name_shortcuts, publisherLabel),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = Dimens.dp14),
                    ) {
                        items(
                            items = publisher.shortcuts,
                            key = LauncherShortcutTarget::selectionKey,
                        ) { shortcut ->
                            ConversationShortcutTile(
                                shortcut = shortcut,
                                actions = actions,
                                shortcutsRevision = shortcutsRevision,
                                favorite = shortcut.selectionKey in favoriteShortcutKeys ||
                                    shortcut.selectionKey in locallyStarredShortcutKeys,
                                pending = shortcut.selectionKey in pendingShortcutKeys,
                                onOpen = {
                                    if (!actions.launchLauncherTarget(shortcut)) {
                                        showConversationShortcutUnavailable(
                                            context = context,
                                            actions = actions,
                                            providerLabel = appLabel,
                                        )
                                    }
                                },
                                onFavorite = { sourceCenter ->
                                    if (
                                        shortcut.selectionKey in favoriteShortcutKeys ||
                                        shortcut.selectionKey in locallyStarredShortcutKeys ||
                                        shortcut.selectionKey in pendingShortcutKeys
                                    ) {
                                        return@ConversationShortcutTile
                                    }
                                    pendingShortcutKeys += shortcut.selectionKey
                                    scope.launch {
                                        val result = withContext(Dispatchers.IO) {
                                            val exactPreference = routeRuntime
                                                .preferenceForConversation(shortcut)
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
                                            val isGroup = routeRuntime
                                                .knownConversationGroupStatus(shortcut)
                                                ?: false
                                            starFavoriteConversationShortcut(
                                                integratedContacts = store.favoriteIntegratedContactStore,
                                                preferences = favoriteRoutes,
                                                shortcut = shortcut,
                                                exactPreference = exactPreference,
                                                exactFavoriteId = exactFavoriteId,
                                                group = isGroup,
                                            )
                                        }
                                        pendingShortcutKeys -= shortcut.selectionKey
                                        when (result) {
                                            is FavoriteConversationShortcutStarResult.Starred,
                                            is FavoriteConversationShortcutStarResult.AlreadyStarred -> {
                                                locallyStarredShortcutKeys += shortcut.selectionKey
                                                onFavoritesChanged()
                                                onShortcutFavorited(shortcut, sourceCenter)
                                                Toast.makeText(
                                                    context,
                                                    context.getString(
                                                        R.string.two_part_label,
                                                        context.getString(R.string.favorites),
                                                        appLabel,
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
                                },
                            )
                        }
                    }
                }
                item { Spacer(Modifier.height(Dimens.dp28)) }
            }
        }
    }

    if (showAppPicker) {
        ConversationShortcutAppsDialog(
            store = store,
            actions = actions,
            publishers = publishers,
            onDismiss = { showAppPicker = false },
        )
    }
}

@Composable
private fun ShortcutEmptyState(
    message: String? = null,
    onChooseApps: (() -> Unit)? = null,
) {
    Box(
        modifier = Modifier.fillMaxSize().padding(Dimens.dp28),
        contentAlignment = Alignment.Center,
    ) {
        if (onChooseApps != null) {
            Button(onClick = onChooseApps) { Text(stringResource(R.string.choose_apps)) }
        } else {
            Text(
                text = message.orEmpty(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
