@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.katoaapps.openminilaunch.ui.conversations

import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.features.contacts.FavoriteContactRouteStore
import com.katoaapps.openminilaunch.features.contacts.FavoriteConversationShortcutLinkResult
import com.katoaapps.openminilaunch.features.contacts.FavoriteConversationShortcutLinker
import com.katoaapps.openminilaunch.features.contacts.conversationShortcutSelectionKeys
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreference
import com.katoaapps.openminilaunch.model.AndroidContactPhone
import com.katoaapps.openminilaunch.model.AndroidPhoneSelection
import com.katoaapps.openminilaunch.model.FavoriteAndroidContact
import com.katoaapps.openminilaunch.model.FavoriteContact
import com.katoaapps.openminilaunch.model.FavoriteContactId
import com.katoaapps.openminilaunch.model.FavoriteIntegratedContact
import com.katoaapps.openminilaunch.model.FavoriteMessagingClient
import com.katoaapps.openminilaunch.model.LauncherShortcutTarget
import com.katoaapps.openminilaunch.model.phoneSelection
import com.katoaapps.openminilaunch.model.preferredPhone
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.smartComposeRouteRuntime
import com.katoaapps.openminilaunch.ui.magic.communication.MessagingShortcutIcon
import com.katoaapps.openminilaunch.ui.theme.Dimens
import com.katoaapps.openminilaunch.ui.theme.Muted
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class PendingShortcutReplacement(
    val contact: FavoriteAndroidContact,
    val phone: AndroidContactPhone,
    val existingClient: FavoriteMessagingClient.Shortcut,
)

/** Reverse entry point for the same contact-owned chat mapping edited from Favorites. */
@Composable
internal fun ConversationContactLinkSheet(
    shortcut: LauncherShortcutTarget,
    favorites: List<FavoriteContact>,
    actions: DeviceActions,
    shortcutsRevision: Long,
    onLinked: (FavoriteContactId.Android) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val routeStore = remember(context) { FavoriteContactRouteStore(context.applicationContext) }
    val linker = remember(routeStore) { FavoriteConversationShortcutLinker(routeStore) }
    val routeRuntime = remember(context) { context.smartComposeRouteRuntime }
    val exactPreference = remember(shortcut) {
        routeRuntime.preferenceForConversation(shortcut)
            as? SmartComposeRoutePreference.Integration
    }
    val androidFavorites = remember(favorites) {
        favorites.filterIsInstance<FavoriteAndroidContact>()
    }
    val reservedShortcutKeys = remember(favorites) {
        favorites.filterIsInstance<FavoriteIntegratedContact>()
            .conversationShortcutSelectionKeys()
    }
    var phoneChoice by remember(shortcut) {
        mutableStateOf<Pair<FavoriteAndroidContact, List<AndroidContactPhone>>?>(null)
    }
    var pendingReplacement by remember(shortcut) {
        mutableStateOf<PendingShortcutReplacement?>(null)
    }
    var saving by remember(shortcut) { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { target -> target != SheetValue.Hidden },
    )

    fun finishLink(contact: FavoriteAndroidContact) {
        Toast.makeText(
            context,
            context.getString(R.string.chat_linked_to_contact, contact.displayName),
            Toast.LENGTH_SHORT,
        ).show()
        onLinked(contact.id)
    }

    fun persistLink(
        contact: FavoriteAndroidContact,
        phone: AndroidContactPhone,
        replaceExisting: Boolean = false,
    ) {
        if (saving) return
        val preference = exactPreference
        if (preference == null) {
            Log.w(LINK_CHAT_LOG_TAG, "Conversation shortcut link rejected: INVALID_ROUTE")
            Toast.makeText(context, R.string.could_not_link_chat, Toast.LENGTH_SHORT).show()
            return
        }
        saving = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                linker.link(
                    contact = contact,
                    phone = phone,
                    shortcut = shortcut,
                    exactPreference = preference,
                    reservedShortcutKeys = reservedShortcutKeys,
                    replaceExistingAppShortcut = replaceExisting,
                )
            }
            saving = false
            when (result) {
                is FavoriteConversationShortcutLinkResult.Linked -> finishLink(result.contact)
                is FavoriteConversationShortcutLinkResult.AlreadyLinked -> finishLink(result.contact)
                is FavoriteConversationShortcutLinkResult.NeedsReplacement -> {
                    pendingReplacement = PendingShortcutReplacement(
                        contact = contact,
                        phone = phone,
                        existingClient = result.existingClient,
                    )
                }
                is FavoriteConversationShortcutLinkResult.Unavailable -> {
                    Log.w(
                        LINK_CHAT_LOG_TAG,
                        "Conversation shortcut link rejected: ${result.reason}",
                    )
                    Toast.makeText(
                        context,
                        R.string.could_not_link_chat,
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = {},
        sheetState = sheetState,
        dragHandle = null,
        containerColor = MaterialTheme.colorScheme.background,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = false),
    ) {
        Column(Modifier.fillMaxHeight(.88f).padding(horizontal = Dimens.dp16)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MessagingShortcutIcon(
                    conversation = shortcut,
                    actions = actions,
                    shortcutsRevision = shortcutsRevision,
                    appsRevision = 0L,
                    modifier = Modifier.size(Dimens.dp44),
                )
                Column(Modifier.weight(1f).padding(horizontal = Dimens.dp12)) {
                    Text(
                        stringResource(R.string.link_to_favorite_contact),
                        fontWeight = FontWeight.Black,
                        fontSize = Dimens.sp20,
                    )
                    Text(
                        stringResource(R.string.link_chat_to_favorite_description, shortcut.label),
                        color = Muted,
                        fontSize = Dimens.sp12,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, stringResource(R.string.close))
                }
            }
            if (androidFavorites.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        stringResource(R.string.no_android_favorites_to_link),
                        color = Muted,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f).padding(top = Dimens.dp14),
                    verticalArrangement = Arrangement.spacedBy(Dimens.dp8),
                ) {
                    items(androidFavorites, key = { it.id.storageKey }) { contact ->
                        val routes = routeStore.routes(contact.id)
                        val preferredPhone = contact.preferredPhone(
                            contact.id,
                            routes.preferredPhoneFingerprint,
                        )
                        val selection = contact.phoneSelection(preferredPhone)
                        FavoriteContactLinkRow(
                            contact = contact,
                            selection = selection,
                            enabled = !saving && exactPreference != null,
                            onClick = {
                                when (selection) {
                                    AndroidPhoneSelection.None -> Unit
                                    is AndroidPhoneSelection.Resolved -> persistLink(
                                        contact,
                                        selection.phone,
                                    )
                                    is AndroidPhoneSelection.Choose -> {
                                        phoneChoice = contact to selection.phones
                                    }
                                }
                            },
                        )
                    }
                }
            }
            Button(
                onClick = onDismiss,
                enabled = !saving,
                modifier = Modifier.fillMaxWidth().padding(vertical = Dimens.dp12),
            ) {
                Text(stringResource(R.string.close))
            }
        }
    }

    phoneChoice?.let { (contact, phones) ->
        FavoritePhonePickerDialog(
            contact = contact,
            phones = phones,
            action = FavoriteContactAction.MESSAGE,
            onPhone = { phone ->
                phoneChoice = null
                persistLink(contact, phone)
            },
            onDismiss = { phoneChoice = null },
        )
    }

    pendingReplacement?.let { pending ->
        AlertDialog(
            onDismissRequest = { pendingReplacement = null },
            title = { Text(stringResource(R.string.replace_linked_chat)) },
            text = {
                Text(
                    stringResource(
                        R.string.replace_linked_chat_description,
                        pending.existingClient.label,
                        pending.contact.displayName,
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingReplacement = null
                        persistLink(
                            contact = pending.contact,
                            phone = pending.phone,
                            replaceExisting = true,
                        )
                    },
                ) {
                    Text(stringResource(R.string.replace_linked_chat_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingReplacement = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

private const val LINK_CHAT_LOG_TAG = "MinkConversationLink"

@Composable
private fun FavoriteContactLinkRow(
    contact: FavoriteAndroidContact,
    selection: AndroidPhoneSelection,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val canLink = selection !is AndroidPhoneSelection.None
    Surface(
        onClick = onClick,
        enabled = enabled && canLink,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Dimens.dp18),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(Dimens.dp14),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FavoriteContactAvatar(
                displayName = contact.displayName,
                photoUri = contact.photoUri,
                size = Dimens.dp44,
            )
            Column(Modifier.weight(1f).padding(start = Dimens.dp12)) {
                Text(contact.displayName, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(
                    when (selection) {
                        AndroidPhoneSelection.None -> stringResource(R.string.no_phone_numbers)
                        is AndroidPhoneSelection.Resolved -> selection.phone.label
                        is AndroidPhoneSelection.Choose -> stringResource(
                            R.string.numbers_available,
                            selection.phones.size,
                        )
                    },
                    color = Muted,
                    fontSize = Dimens.sp12,
                    maxLines = 1,
                )
            }
        }
    }
}
