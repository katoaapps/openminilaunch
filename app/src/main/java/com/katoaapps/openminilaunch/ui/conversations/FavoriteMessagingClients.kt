@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.katoaapps.openminilaunch.ui.conversations

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.features.messaging.MessagingProviderOption
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreference
import com.katoaapps.openminilaunch.model.FavoriteMessagingClient
import com.katoaapps.openminilaunch.model.FavoriteMessagingClientMapping
import com.katoaapps.openminilaunch.model.LauncherShortcutTarget
import com.katoaapps.openminilaunch.model.LauncherAppTarget
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.ui.components.AppIcon
import com.katoaapps.openminilaunch.ui.magic.communication.MessagingShortcutIcon
import com.katoaapps.openminilaunch.ui.theme.Dimens
import com.katoaapps.openminilaunch.ui.theme.Muted

@Composable
internal fun FavoriteMessagingClientsSection(
    mapping: FavoriteMessagingClientMapping,
    appClients: List<FavoriteMessagingClient.App>,
    shortcutClients: List<FavoriteMessagingClient.Shortcut>,
    endpointReady: Boolean,
    actions: DeviceActions,
    shortcutsRevision: Long,
    onMappingChange: (FavoriteMessagingClientMapping) -> Unit,
    onOpenShortcut: (FavoriteMessagingClient.Shortcut) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showLinker by remember { mutableStateOf(false) }
    LaunchedEffect(showLinker) {
        if (showLinker) actions.refreshLauncherShortcuts()
    }
    Column(modifier) {
        Text(
            stringResource(R.string.linked_messaging_clients),
            fontWeight = FontWeight.Black,
            fontSize = Dimens.sp13,
            letterSpacing = Dimens.sp1,
        )
        LazyRow(
            modifier = Modifier.fillMaxWidth().padding(top = Dimens.dp8),
            horizontalArrangement = Arrangement.spacedBy(Dimens.dp8),
        ) {
            item(key = "link-clients") {
                LinkMessagingClientsTile(
                    enabled = endpointReady,
                    onClick = { showLinker = true },
                )
            }
            items(
                mapping.linkedShortcutClients,
                key = FavoriteMessagingClient::key,
            ) { client ->
                FavoriteMessagingClientTile(
                    client = client,
                    selected = client.key == mapping.preferredClientKey,
                    actions = actions,
                    shortcutsRevision = shortcutsRevision,
                    onClick = { onOpenShortcut(client) },
                )
            }
        }
        if (!endpointReady) {
            Text(
                stringResource(R.string.choose_number_before_linking_clients),
                modifier = Modifier.padding(top = Dimens.dp6),
                color = Muted,
                fontSize = Dimens.sp11,
            )
        }
    }

    if (showLinker) {
        FavoriteMessagingClientLinker(
            mapping = mapping,
            appClients = appClients,
            shortcutClients = shortcutClients,
            actions = actions,
            shortcutsRevision = shortcutsRevision,
            onToggle = { client -> onMappingChange(mapping.toggle(client)) },
            onDismiss = { showLinker = false },
        )
    }
}
@Composable
private fun LinkMessagingClientsTile(enabled: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.width(Dimens.dp88).height(Dimens.dp96).alpha(if (enabled) 1f else .45f),
        shape = RoundedCornerShape(Dimens.dp18),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(Dimens.dp1, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(Dimens.dp8),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary) {
                Box(Modifier.size(Dimens.dp42), contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Default.Add,
                        stringResource(R.string.link_messaging_clients),
                        tint = MaterialTheme.colorScheme.onPrimary,
                    )
                }
            }
            Text(
                stringResource(R.string.link_clients),
                modifier = Modifier.padding(top = Dimens.dp6),
                fontSize = Dimens.sp11,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun PreferredMessagingClientPicker(
    mapping: FavoriteMessagingClientMapping,
    appClients: List<FavoriteMessagingClient.App>,
    enabled: Boolean,
    appLabel: (String) -> String,
    onMappingChange: (FavoriteMessagingClientMapping) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val preferred = mapping.preferredClient
    val candidates = preferredMessagingClientCandidates(mapping, appClients)
    val canUseMessagingSetting = mapping.linkedShortcutClients.isEmpty()
    val canAskEveryTime = mapping.linkedClients.size > 1
    val hasSelectableChoice = enabled && (
        canAskEveryTime ||
            (canUseMessagingSetting && mapping.linkedClients.isNotEmpty()) ||
            candidates.any { client -> client.key != preferred?.key }
        )
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { if (hasSelectableChoice) expanded = it },
        modifier = modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            value = preferred?.let { client ->
                preferredMessagingClientLabel(client, appLabel)
            } ?: stringResource(
                    if (mapping.linkedClients.isEmpty()) {
                        R.string.use_messaging_setting
                    } else {
                        R.string.ask_every_time
                    },
                ),
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            enabled = enabled,
            label = { Text(stringResource(R.string.preferred_messenger)) },
            trailingIcon = {
                if (hasSelectableChoice) {
                    ExposedDropdownMenuDefaults.TrailingIcon(expanded)
                }
            },
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = hasSelectableChoice)
                .fillMaxWidth(),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            if (canUseMessagingSetting) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.use_messaging_setting)) },
                    onClick = {
                        onMappingChange(mapping.withoutAppClient())
                        expanded = false
                    },
                )
            }
            if (canAskEveryTime) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.ask_every_time)) },
                    onClick = {
                        onMappingChange(mapping.askEveryTime())
                        expanded = false
                    },
                )
            }
            candidates.forEach { client ->
                DropdownMenuItem(
                    text = {
                        val clientLabel = preferredMessagingClientLabel(client, appLabel)
                        Text(
                            if (client.workProfile) {
                                stringResource(
                                    R.string.two_part_label,
                                    clientLabel,
                                    stringResource(R.string.work_profile),
                                )
                            } else {
                                clientLabel
                            },
                        )
                    },
                    onClick = {
                        onMappingChange(mapping.selectPreferred(client))
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun preferredMessagingClientLabel(
    client: FavoriteMessagingClient,
    appLabel: (String) -> String,
): String = when (client) {
    is FavoriteMessagingClient.App -> client.label
    is FavoriteMessagingClient.Shortcut -> stringResource(
        R.string.linked_messaging_client_with_app,
        client.label,
        appLabel(client.packageName),
    )
}

/** User-linked choices first, then the remaining installed app/profile choices without repeats. */
internal fun preferredMessagingClientCandidates(
    mapping: FavoriteMessagingClientMapping,
    appClients: List<FavoriteMessagingClient.App>,
): List<FavoriteMessagingClient> = buildList {
    addAll(mapping.linkedClients)
    addAll(appClients)
}.distinctBy(FavoriteMessagingClient::key)

@Composable
private fun FavoriteMessagingClientLinker(
    mapping: FavoriteMessagingClientMapping,
    appClients: List<FavoriteMessagingClient.App>,
    shortcutClients: List<FavoriteMessagingClient.Shortcut>,
    actions: DeviceActions,
    shortcutsRevision: Long,
    onToggle: (FavoriteMessagingClient) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { target -> target != SheetValue.Hidden },
    )
    val presentedAppClients = (
        appClients + mapping.linkedClients.filterIsInstance<FavoriteMessagingClient.App>()
    ).distinctBy(FavoriteMessagingClient::key)
    val presentedShortcutClients = (
        shortcutClients + mapping.linkedClients.filterIsInstance<FavoriteMessagingClient.Shortcut>()
    ).distinctBy(FavoriteMessagingClient::key)
    val shortcutGroups = presentedShortcutClients.groupBy { it.packageName to it.userSerial }
    ModalBottomSheet(
        onDismissRequest = {},
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        dragHandle = null,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = false),
    ) {
        Column(Modifier.fillMaxHeight(.88f).padding(horizontal = Dimens.dp16)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.link_messaging_clients),
                        fontWeight = FontWeight.Black,
                        fontSize = Dimens.sp20,
                    )
                    Text(
                        stringResource(R.string.link_messaging_clients_description),
                        color = Muted,
                        fontSize = Dimens.sp12,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, stringResource(R.string.close))
                }
            }
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(Dimens.dp14),
            ) {
                item(key = "messaging-apps") {
                    ClientLinkerRail(
                        title = stringResource(R.string.main_messenger_app),
                        clients = presentedAppClients,
                        mapping = mapping,
                        actions = actions,
                        shortcutsRevision = shortcutsRevision,
                        onToggle = onToggle,
                    )
                }
                shortcutGroups.forEach { (identity, clients) ->
                    item(key = "${identity.first}:${identity.second}") {
                        val workProfile = clients.firstOrNull()?.workProfile == true
                        val appLabel = actions.appLabel(identity.first)
                        ClientLinkerRail(
                            title = stringResource(
                                R.string.choose_one_label,
                                if (workProfile) {
                                    stringResource(
                                        R.string.two_part_label,
                                        appLabel,
                                        stringResource(R.string.work_profile),
                                    )
                                } else {
                                    appLabel
                                },
                            ),
                            clients = clients,
                            mapping = mapping,
                            actions = actions,
                            shortcutsRevision = shortcutsRevision,
                            onToggle = onToggle,
                        )
                    }
                }
            }
            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth().padding(vertical = Dimens.dp12),
            ) {
                Text(stringResource(R.string.done))
            }
        }
    }
}

@Composable
private fun ClientLinkerRail(
    title: String,
    clients: List<FavoriteMessagingClient>,
    mapping: FavoriteMessagingClientMapping,
    actions: DeviceActions,
    shortcutsRevision: Long,
    onToggle: (FavoriteMessagingClient) -> Unit,
) {
    val selectedKeys = mapping.linkedClients.mapTo(mutableSetOf(), FavoriteMessagingClient::key)
    val orderedClients = clients.partition { client -> client.key in selectedKeys }
        .let { (selected, available) -> selected + available }
    Column {
        Text(title, fontWeight = FontWeight.Black, fontSize = Dimens.sp13)
        LazyRow(
            modifier = Modifier.fillMaxWidth().padding(top = Dimens.dp6),
            horizontalArrangement = Arrangement.spacedBy(Dimens.dp8),
        ) {
            items(orderedClients, key = FavoriteMessagingClient::key) { client ->
                FavoriteMessagingClientTile(
                    client = client,
                    selected = mapping.linkedClients.any { it.key == client.key },
                    actions = actions,
                    shortcutsRevision = shortcutsRevision,
                    onClick = { onToggle(client) },
                )
            }
        }
    }
}

@Composable
private fun FavoriteMessagingClientTile(
    client: FavoriteMessagingClient,
    selected: Boolean,
    actions: DeviceActions,
    shortcutsRevision: Long,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.width(Dimens.dp88).height(Dimens.dp96),
        shape = RoundedCornerShape(Dimens.dp18),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = if (selected) {
            BorderStroke(Dimens.dp2, MaterialTheme.colorScheme.primary)
        } else {
            null
        },
    ) {
        Box(Modifier.fillMaxSize().padding(Dimens.dp8)) {
            Column(
                modifier = Modifier.fillMaxWidth().align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Dimens.dp6),
            ) {
                when (client) {
                    is FavoriteMessagingClient.App -> AppIcon(
                        packageName = client.packageName,
                        actions = actions,
                        size = Dimens.dp42,
                        contentDescription = client.label,
                    )
                    is FavoriteMessagingClient.Shortcut -> MessagingShortcutIcon(
                        conversation = client.toLauncherTarget(),
                        actions = actions,
                        shortcutsRevision = shortcutsRevision,
                        appsRevision = 0L,
                    )
                }
                Text(
                    client.label,
                    fontSize = Dimens.sp11,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (client.workProfile) {
                    Text(
                        stringResource(R.string.work_profile),
                        fontSize = Dimens.sp10,
                        color = Muted,
                        maxLines = 1,
                    )
                }
            }
            if (selected) {
                Icon(
                    Icons.Default.CheckCircle,
                    stringResource(R.string.selected_label),
                    modifier = Modifier.size(Dimens.dp19).align(Alignment.TopEnd),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

internal fun MessagingProviderOption.toFavoriteMessagingAppClients(
    installedApps: List<LauncherAppTarget>,
): List<FavoriteMessagingClient.App> {
    val packageName = installedPackageName ?: preferencePackageName ?: return emptyList()
    if (!installed) return emptyList()
    return installedApps.asSequence()
        .filter { app -> app.isAvailable && app.packageName == packageName }
        .distinctBy { app -> app.userSerial }
        .map { app ->
            FavoriteMessagingClient.App(
                integrationId = id,
                packageName = packageName,
                label = label,
                userSerial = app.userSerial,
                workProfile = app.isWorkProfile,
            )
        }
        .toList()
}

internal fun LauncherShortcutTarget.toFavoriteMessagingShortcutClient(
    preference: SmartComposeRoutePreference,
): FavoriteMessagingClient.Shortcut? {
    val exactTarget = (preference as? SmartComposeRoutePreference.Integration)?.target
        ?.takeIf { it.isExactConversation }
        ?: return null
    return FavoriteMessagingClient.Shortcut(
        packageName = packageName,
        shortcutId = shortcutId,
        userSerial = userSerial,
        workProfile = isWorkProfile,
        label = label,
        preferenceTarget = exactTarget,
    )
}
