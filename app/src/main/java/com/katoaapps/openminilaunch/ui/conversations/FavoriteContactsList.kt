package com.katoaapps.openminilaunch.ui.conversations

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContactPage
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.model.FavoriteAndroidContact
import com.katoaapps.openminilaunch.model.FavoriteContact
import com.katoaapps.openminilaunch.model.FavoriteContactId
import com.katoaapps.openminilaunch.model.FavoriteIntegratedContact
import com.katoaapps.openminilaunch.model.FavoriteMessagingClient
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.ui.components.AppIcon
import com.katoaapps.openminilaunch.ui.components.moveItem
import com.katoaapps.openminilaunch.ui.theme.Dimens
import com.katoaapps.openminilaunch.ui.theme.MinkFeatureColors
import com.katoaapps.openminilaunch.ui.theme.Muted
import com.katoaapps.openminilaunch.ui.theme.Rust
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyGridState

@Composable
internal fun FavoriteContactsList(
    contacts: List<FavoriteContact>,
    actions: DeviceActions,
    attentionColorFor: (FavoriteContactId) -> Int?,
    integratedAvailability: Map<FavoriteContactId.Integrated, FavoriteIntegratedContactAvailability>,
    integratedCallAvailability: Map<FavoriteContactId.Integrated, FavoriteIntegratedCallAvailability?>,
    linkedMessagingClients: Map<FavoriteContactId.Android, List<FavoriteMessagingClient>>,
    onOpen: (FavoriteContact) -> Unit,
    onAddPerson: () -> Unit,
    onReorder: (List<FavoriteContactId>) -> Unit,
    keyboardNavigationEnabled: Boolean = true,
    editable: Boolean = true,
) {
    val visibleContacts = remember { mutableStateListOf<FavoriteContact>() }
    var draggedContact by remember { mutableStateOf<FavoriteContactId?>(null) }
    val keyboardSelectedId = remember { mutableStateOf<FavoriteContactId?>(null) }
    val gridState = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    val hapticFeedback = LocalHapticFeedback.current
    val reorderableState = rememberReorderableLazyGridState(gridState) { from, to ->
        if (visibleContacts.moveItem(from.index, to.index)) {
            hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    LaunchedEffect(contacts, draggedContact) {
        if (draggedContact == null && visibleContacts.toList() != contacts) {
            visibleContacts.clear()
            visibleContacts.addAll(contacts)
        }
        if (
            keyboardSelectedId.value != null &&
            contacts.none { it.id == keyboardSelectedId.value }
        ) {
            keyboardSelectedId.value = null
        }
    }

    Column(
        Modifier.fillMaxSize().conversationKeyboardNavigation(
            enabled = keyboardNavigationEnabled,
            allowedCommands = ConversationKeyboardCommands.grid,
            onCommand = { command ->
                val selectedIndex = visibleContacts.indexOfFirst { contact ->
                    contact.id == keyboardSelectedId.value
                }
                when (command) {
                    ConversationKeyboardCommand.Open -> visibleContacts
                        .getOrNull(selectedIndex)
                        ?.let(onOpen)
                    else -> {
                        val next = moveConversationGridSelection(
                            rowSizes = fixedConversationGridRowSizes(
                                itemCount = visibleContacts.size,
                                columns = FAVORITES_GRID_COLUMNS,
                            ),
                            current = selectedIndex.takeIf { it >= 0 }?.let { index ->
                                ConversationGridSelection(
                                    row = index / FAVORITES_GRID_COLUMNS,
                                    column = index % FAVORITES_GRID_COLUMNS,
                                )
                            },
                            command = command,
                        )
                        val nextIndex = next?.let { selection ->
                            selection.row * FAVORITES_GRID_COLUMNS + selection.column
                        }
                        keyboardSelectedId.value = nextIndex
                            ?.let(visibleContacts::getOrNull)
                            ?.id
                        if (
                            nextIndex != null &&
                            gridState.layoutInfo.visibleItemsInfo.none { item ->
                                item.index == nextIndex
                            }
                        ) {
                            scope.launch { gridState.animateScrollToItem(nextIndex) }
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
                stringResource(R.string.starred_contacts),
                Modifier.weight(1f),
                letterSpacing = Dimens.sp1,
                fontWeight = FontWeight.Black,
                fontSize = Dimens.sp12,
            )
            if (editable) {
                IconButton(onClick = onAddPerson) {
                    Icon(Icons.Default.Add, stringResource(R.string.add_person))
                }
            }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            state = gridState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = Dimens.dp18,
                end = Dimens.dp18,
                bottom = Dimens.dp28,
            ),
            horizontalArrangement = Arrangement.spacedBy(Dimens.dp8),
            verticalArrangement = Arrangement.spacedBy(Dimens.dp8),
        ) {
            items(visibleContacts, key = { it.id.storageKey }) { contact ->
                val keyboardSelected by remember(contact.id) {
                    derivedStateOf { keyboardSelectedId.value == contact.id }
                }
                ReorderableItem(reorderableState, key = contact.id.storageKey) { isDragging ->
                    val interactionSource = remember { MutableInteractionSource() }
                    val scale by animateFloatAsState(
                        targetValue = if (isDragging) 1.04f else 1f,
                        label = "favorite contact drag scale",
                    )
                    val elevation by animateFloatAsState(
                        targetValue = if (isDragging) 12f else 0f,
                        label = "favorite contact drag elevation",
                    )
                    val dragHandle: @Composable () -> Unit = {
                        if (editable) {
                            Icon(
                                Icons.Default.DragHandle,
                                stringResource(R.string.drag_to_reorder),
                                Modifier
                                    .size(Dimens.dp28)
                                    .draggableHandle(
                                        interactionSource = interactionSource,
                                        onDragStarted = {
                                            draggedContact = contact.id
                                            hapticFeedback.performHapticFeedback(
                                                HapticFeedbackType.LongPress,
                                            )
                                        },
                                        onDragStopped = {
                                            onReorder(visibleContacts.map(FavoriteContact::id))
                                            draggedContact = null
                                        },
                                    )
                                    .padding(Dimens.dp4),
                                tint = if (isDragging) MaterialTheme.colorScheme.primary else Muted,
                            )
                        }
                    }
                    val cardModifier = Modifier
                        .fillMaxWidth()
                        .zIndex(if (isDragging) 1f else 0f)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            shadowElevation = elevation
                        }

                    when (contact) {
                        is FavoriteAndroidContact -> FavoriteAndroidContactCard(
                            contact = contact,
                            actions = actions,
                            attentionColorArgb = attentionColorFor(contact.id),
                            linkedMessagingClients = linkedMessagingClients[contact.id].orEmpty(),
                            modifier = cardModifier,
                            dragHandle = dragHandle,
                            keyboardSelected = keyboardSelected,
                            onOpen = onOpen,
                        )
                        is FavoriteIntegratedContact -> FavoriteIntegratedContactCard(
                            contact = contact,
                            actions = actions,
                            attentionColorArgb = attentionColorFor(contact.id),
                            availability = integratedAvailability[contact.id],
                            callAvailability = integratedCallAvailability[contact.id],
                            modifier = cardModifier,
                            dragHandle = dragHandle,
                            keyboardSelected = keyboardSelected,
                            onOpen = onOpen,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FavoriteAndroidContactCard(
    contact: FavoriteAndroidContact,
    actions: DeviceActions,
    attentionColorArgb: Int?,
    linkedMessagingClients: List<FavoriteMessagingClient>,
    modifier: Modifier,
    dragHandle: @Composable () -> Unit,
    keyboardSelected: Boolean,
    onOpen: (FavoriteContact) -> Unit,
) {
    FavoriteContactGridCard(
        contact = contact,
        attentionColorArgb = attentionColorArgb,
        modifier = modifier,
        dragHandle = dragHandle,
        avatar = {
            FavoriteContactAvatar(contact.displayName, contact.photoUri, size = Dimens.dp40)
        },
        linkedClients = {
            LinkedMessagingClientIcons(
                clients = linkedMessagingClients,
                actions = actions,
            )
        },
        detail = contact.organization
            ?: contact.phones.firstOrNull()?.label
            ?: stringResource(R.string.no_phone_numbers),
        error = false,
        keyboardSelected = keyboardSelected,
        onOpen = onOpen,
    )
}

@Composable
private fun FavoriteIntegratedContactCard(
    contact: FavoriteIntegratedContact,
    actions: DeviceActions,
    attentionColorArgb: Int?,
    availability: FavoriteIntegratedContactAvailability?,
    callAvailability: FavoriteIntegratedCallAvailability?,
    modifier: Modifier,
    dragHandle: @Composable () -> Unit,
    keyboardSelected: Boolean,
    onOpen: (FavoriteContact) -> Unit,
) {
    val hasMessage = contact.endpoints.isNotEmpty()
    val resolvedAvailability = availability
        ?: FavoriteIntegratedContactAvailability.ConversationUnavailable(
            stringResource(R.string.integrated_contact),
        )
    val providerLabel = if (hasMessage) {
        resolvedAvailability.providerLabel
    } else {
        callAvailability?.appLabel ?: stringResource(R.string.use_system_calling_app)
    }
    val unavailable = if (hasMessage) {
        resolvedAvailability !is FavoriteIntegratedContactAvailability.Available
    } else {
        callAvailability?.available == false
    }
    val detail = if (!hasMessage) {
        if (unavailable) {
            stringResource(R.string.calling_app_unavailable, providerLabel)
        } else {
            providerLabel
        }
    } else when (resolvedAvailability) {
        is FavoriteIntegratedContactAvailability.Available ->
            stringResource(R.string.app_name_shortcut, providerLabel)
        is FavoriteIntegratedContactAvailability.AppNotInstalled ->
            stringResource(R.string.provider_not_installed, providerLabel)
        is FavoriteIntegratedContactAvailability.ConversationUnavailable ->
            stringResource(R.string.provider_conversation_unavailable, providerLabel)
    }

    FavoriteContactGridCard(
        contact = contact,
        attentionColorArgb = attentionColorArgb,
        modifier = modifier,
        dragHandle = dragHandle,
        avatar = {
            FavoriteIntegratedContactAvatar(
                contact = contact,
                availability = resolvedAvailability,
                actions = actions,
                size = Dimens.dp40,
            )
        },
        linkedClients = {},
        detail = detail,
        error = unavailable,
        keyboardSelected = keyboardSelected,
        onOpen = onOpen,
    )
}

@Composable
private fun FavoriteContactGridCard(
    contact: FavoriteContact,
    attentionColorArgb: Int?,
    modifier: Modifier,
    dragHandle: @Composable () -> Unit,
    avatar: @Composable () -> Unit,
    linkedClients: @Composable () -> Unit,
    detail: String,
    error: Boolean,
    keyboardSelected: Boolean,
    onOpen: (FavoriteContact) -> Unit,
) {
    val shape = RoundedCornerShape(Dimens.dp18)
    val customAttentionColor = attentionColorArgb
        ?.let(::Color)
        ?.takeUnless { it == MinkFeatureColors.ConversationAttention }
    Card(
        modifier = modifier
            .then(
                when {
                    keyboardSelected -> Modifier.border(
                        Dimens.dp2,
                        MaterialTheme.colorScheme.primary,
                        shape,
                    )
                    customAttentionColor != null ->
                        Modifier.border(Dimens.dp2, customAttentionColor, shape)
                    else -> Modifier
                },
            )
            .clickable { onOpen(contact) },
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            Modifier.fillMaxWidth().heightIn(min = 124.dp).padding(Dimens.dp8),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.fillMaxWidth()) {
                Box(Modifier.align(Alignment.CenterStart)) { dragHandle() }
                Box(Modifier.align(Alignment.Center)) { avatar() }
            }
            Text(
                contact.displayName,
                modifier = Modifier.fillMaxWidth().padding(top = Dimens.dp8),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            linkedClients()
            Text(
                detail,
                modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.dp30),
                color = if (error) MaterialTheme.colorScheme.error else Muted,
                fontSize = Dimens.sp11,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private const val FAVORITES_GRID_COLUMNS = 3

@Composable
private fun LinkedMessagingClientIcons(
    clients: List<FavoriteMessagingClient>,
    actions: DeviceActions,
) {
    val visibleApps = remember(clients) {
        clients.distinctBy { client -> client.packageName to client.userSerial }
    }
    if (visibleApps.isEmpty()) return

    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.dp20),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        visibleApps.take(5).forEach { client ->
            AppIcon(
                packageName = client.packageName,
                actions = actions,
                size = Dimens.dp14,
                contentDescription = client.label,
            )
        }
        if (visibleApps.size > 5) {
            Text(
                text = "\u2026",
                modifier = Modifier.width(Dimens.dp14),
                fontSize = Dimens.sp12,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
internal fun FavoriteContactsEmptyState(
    openContacts: () -> Unit,
    onAddPerson: () -> Unit,
    contactsPermissionGranted: Boolean,
    onRequestContacts: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Dimens.dp28),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Default.ContactPage, null, Modifier.size(Dimens.dp54), tint = Rust)
        Text(
            stringResource(R.string.no_favorite_contacts),
            modifier = Modifier.padding(top = Dimens.dp18),
            fontSize = Dimens.sp22,
            fontWeight = FontWeight.Black,
        )
        Text(
            stringResource(R.string.no_favorite_contacts_description),
            modifier = Modifier.padding(vertical = Dimens.dp14),
            color = Muted,
            textAlign = TextAlign.Center,
        )
        Button(onClick = onAddPerson) { Text(stringResource(R.string.add_person)) }
        TextButton(
            onClick = if (contactsPermissionGranted) openContacts else onRequestContacts,
        ) {
            Text(
                stringResource(
                    if (contactsPermissionGranted) {
                        R.string.open_contacts
                    } else {
                        R.string.allow_contact_access
                    },
                ),
            )
        }
    }
}

@Composable
internal fun FavoriteContactsLoadingState() {
    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator()
        Text(
            stringResource(R.string.loading_favorite_contacts),
            modifier = Modifier.padding(top = Dimens.dp12),
            color = Muted,
        )
    }
}
