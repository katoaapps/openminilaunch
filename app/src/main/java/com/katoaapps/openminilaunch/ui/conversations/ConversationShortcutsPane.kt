package com.katoaapps.openminilaunch.ui.conversations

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
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import com.katoaapps.openminilaunch.features.contacts.findExactConversationShortcutFavoriteId
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreference
import com.katoaapps.openminilaunch.model.FavoriteContact
import com.katoaapps.openminilaunch.model.FavoriteContactId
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

private data class ConversationShortcutActionTarget(
    val shortcut: LauncherShortcutTarget,
    val appLabel: String,
    val sourceCenter: Offset,
)

internal data class ConversationShortcutFavoriteOwner(
    val favoriteId: FavoriteContactId,
    val displayName: String?,
)

internal fun resolveConversationShortcutFavoriteOwner(
    shortcutKey: String,
    favoritesById: Map<FavoriteContactId, FavoriteContact>,
    linkedOwnerIds: Map<String, FavoriteContactId.Android>,
    exactOwnerId: FavoriteContactId?,
): ConversationShortcutFavoriteOwner? {
    val favoriteId = linkedOwnerIds[shortcutKey] ?: exactOwnerId ?: return null
    return ConversationShortcutFavoriteOwner(
        favoriteId = favoriteId,
        displayName = favoritesById[favoriteId]?.displayName,
    )
}

/** Available integrated conversation shortcuts, grouped and filtered by app/profile provider. */
@Composable
internal fun ConversationShortcutsPane(
    store: LauncherStore,
    actions: DeviceActions,
    favorites: List<FavoriteContact>,
    shortcutsRevision: Long,
    pendingFavoriteShortcutKeys: Set<String>,
    onAddToFavorites: (LauncherShortcutTarget, Offset) -> Unit,
    onLinkToFavorite: (LauncherShortcutTarget) -> Unit,
) {
    val context = LocalContext.current
    var showAppPicker by remember { mutableStateOf(false) }
    var actionTarget by remember { mutableStateOf<ConversationShortcutActionTarget?>(null) }
    val keyboardSelectedShortcutKey = remember { mutableStateOf<String?>(null) }
    val shortcutCenters = remember { mutableStateMapOf<String, Offset>() }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val routeRuntime = remember(context) { context.smartComposeRouteRuntime }
    val favoriteRoutes = remember(context) { FavoriteContactRouteStore(context) }
    val favoriteRouteRevision by favoriteRoutes.revision.collectAsState()
    LaunchedEffect(Unit) {
        // Some providers update Direct Share targets without reliably notifying launcher hosts.
        // Refresh once whenever the tab enters composition so app search, linking, and this list
        // all resolve against the same current LauncherApps snapshot.
        actions.refreshLauncherShortcuts()
    }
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
    val shortcutFavoriteOwners by produceState<Map<String, ConversationShortcutFavoriteOwner>?>(
        initialValue = null,
        shortcuts,
        favorites,
        favoriteRouteRevision,
    ) {
        value = withContext(Dispatchers.IO) {
            val favoritesById = favorites.associateBy(FavoriteContact::id)
            val linkedOwnerIds = favoriteRoutes.linkedMessagingShortcutOwnerIds()
            shortcuts.mapNotNull { shortcut ->
                val preference = routeRuntime.preferenceForConversation(shortcut)
                    as? SmartComposeRoutePreference.Integration
                val exactOwnerId = findExactConversationShortcutFavoriteId(
                    shortcut = shortcut,
                    exactPreference = preference,
                    favorites = favorites,
                    preferenceForFavorite = { favoriteId ->
                        favoriteRoutes.routes(favoriteId).message
                    },
                )
                resolveConversationShortcutFavoriteOwner(
                    shortcutKey = shortcut.selectionKey,
                    favoritesById = favoritesById,
                    linkedOwnerIds = linkedOwnerIds,
                    exactOwnerId = exactOwnerId,
                )?.let { owner -> shortcut.selectionKey to owner }
            }.toMap()
        }
    }
    val visiblePublishers = publishers.filter { publisher ->
        store.isConversationShortcutProviderVisible(
            packageName = publisher.packageName,
            userSerial = publisher.userSerial,
        )
    }
    LaunchedEffect(visiblePublishers) {
        if (
            keyboardSelectedShortcutKey.value != null &&
            visiblePublishers.none { publisher ->
                publisher.shortcuts.any { shortcut ->
                    shortcut.selectionKey == keyboardSelectedShortcutKey.value
                }
            }
        ) {
            keyboardSelectedShortcutKey.value = null
        }
    }

    Column(
        Modifier.fillMaxSize().conversationKeyboardNavigation(
            enabled = !showAppPicker && actionTarget == null,
            allowedCommands = ConversationKeyboardCommands.grid,
            onCommand = { command ->
                val keyboardSelection = visiblePublishers.mapIndexedNotNull { row, publisher ->
                    val column = publisher.shortcuts.indexOfFirst { shortcut ->
                        shortcut.selectionKey == keyboardSelectedShortcutKey.value
                    }
                    ConversationGridSelection(row, column).takeIf { column >= 0 }
                }.firstOrNull()
                when (command) {
                    ConversationKeyboardCommand.Open -> keyboardSelection?.let { selection ->
                        val publisher = visiblePublishers[selection.row]
                        val shortcut = publisher.shortcuts[selection.column]
                        actionTarget = ConversationShortcutActionTarget(
                            shortcut = shortcut,
                            appLabel = actions.appLabel(publisher.packageName),
                            sourceCenter = shortcutCenters[shortcut.selectionKey] ?: Offset.Zero,
                        )
                    }
                    else -> {
                        val next = moveConversationGridSelection(
                            rowSizes = visiblePublishers.map { publisher ->
                                publisher.shortcuts.size
                            },
                            current = keyboardSelection,
                            command = command,
                        )
                        keyboardSelectedShortcutKey.value = next?.let { selection ->
                            visiblePublishers[selection.row]
                                .shortcuts[selection.column]
                                .selectionKey
                        }
                        if (
                            next != null &&
                            listState.layoutInfo.visibleItemsInfo.none { item ->
                                item.index == next.row
                            }
                        ) {
                            scope.launch { listState.animateScrollToItem(next.row) }
                        }
                    }
                }
            },
        ),
    ) {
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
            shortcutFavoriteOwners == null -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
            publishers.isEmpty() -> ShortcutEmptyState(
                message = stringResource(R.string.no_app_shortcuts_found),
            )
            visiblePublishers.isEmpty() -> ShortcutEmptyState(
                onChooseApps = { showAppPicker = true },
            )
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = listState,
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
                    val rowState = rememberLazyListState()
                    val selectedColumn by remember(publisher.shortcuts) {
                        derivedStateOf {
                            publisher.shortcuts.indexOfFirst { shortcut ->
                                shortcut.selectionKey == keyboardSelectedShortcutKey.value
                            }
                        }
                    }
                    LaunchedEffect(selectedColumn) {
                        if (
                            selectedColumn >= 0 &&
                            rowState.layoutInfo.visibleItemsInfo.none { item ->
                                item.index == selectedColumn
                            }
                        ) {
                            rowState.animateScrollToItem(selectedColumn)
                        }
                    }
                    MagicRecipientRail(
                        title = stringResource(R.string.app_name_shortcuts, publisherLabel),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = Dimens.dp14),
                        state = rowState,
                    ) {
                        items(
                            items = publisher.shortcuts,
                            key = LauncherShortcutTarget::selectionKey,
                        ) { shortcut ->
                            val keyboardSelected by remember(shortcut.selectionKey) {
                                derivedStateOf {
                                    shortcut.selectionKey == keyboardSelectedShortcutKey.value
                                }
                            }
                            ConversationShortcutTile(
                                shortcut = shortcut,
                                actions = actions,
                                shortcutsRevision = shortcutsRevision,
                                linkedFavoriteName = shortcutFavoriteOwners
                                    ?.get(shortcut.selectionKey)
                                    ?.displayName,
                                linkedToFavorite = shortcut.selectionKey in
                                    shortcutFavoriteOwners.orEmpty(),
                                keyboardSelected = keyboardSelected,
                                onCenterChanged = { center ->
                                    shortcutCenters[shortcut.selectionKey] = center
                                },
                                onActions = { sourceCenter ->
                                    actionTarget = ConversationShortcutActionTarget(
                                        shortcut = shortcut,
                                        appLabel = appLabel,
                                        sourceCenter = sourceCenter,
                                    )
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

    actionTarget?.let { target ->
        val favoriteOwner = shortcutFavoriteOwners?.get(target.shortcut.selectionKey)
        val favoriteOwnerLabel = favoriteOwner?.let { owner ->
            owner.displayName ?: stringResource(R.string.favorites)
        }
        ConversationShortcutActionDialog(
            title = target.shortcut.label,
            shortcut = target.shortcut,
            actions = actions,
            shortcutsRevision = shortcutsRevision,
            linkedFavoriteName = favoriteOwnerLabel,
            showAddToFavorites = favoriteOwner == null,
            addToFavoritesPending =
                target.shortcut.selectionKey in pendingFavoriteShortcutKeys,
            showLinkToContact = favoriteOwner == null,
            onOpenChat = {
                actionTarget = null
                if (!actions.launchLauncherTarget(target.shortcut)) {
                    showConversationShortcutUnavailable(
                        context = context,
                        actions = actions,
                        providerLabel = target.appLabel,
                    )
                }
            },
            onAddToFavorites = {
                actionTarget = null
                onAddToFavorites(target.shortcut, target.sourceCenter)
            },
            onLinkToContact = {
                actionTarget = null
                onLinkToFavorite(target.shortcut)
            },
            onDismiss = { actionTarget = null },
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
