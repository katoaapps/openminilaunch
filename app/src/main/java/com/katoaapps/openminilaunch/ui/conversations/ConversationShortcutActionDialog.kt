package com.katoaapps.openminilaunch.ui.conversations

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.Dialog
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.model.LauncherShortcutTarget
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.ui.components.MinkDialogDefaults
import com.katoaapps.openminilaunch.ui.components.minkDialogWidth
import com.katoaapps.openminilaunch.ui.magic.communication.MessagingShortcutIcon
import com.katoaapps.openminilaunch.ui.theme.Dimens

/** Shared action menu for a provider chat or notification-backed Messages thread. */
@Composable
internal fun ConversationShortcutActionDialog(
    title: String,
    shortcut: LauncherShortcutTarget?,
    actions: DeviceActions,
    shortcutsRevision: Long,
    linkedFavoriteName: String? = null,
    showAddToFavorites: Boolean,
    addToFavoritesPending: Boolean,
    showLinkToContact: Boolean,
    onOpenChat: () -> Unit,
    onAddToFavorites: () -> Unit,
    onLinkToContact: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = MinkDialogDefaults.properties) {
        Surface(
            modifier = Modifier.minkDialogWidth(),
            shape = RoundedCornerShape(Dimens.dp24),
            tonalElevation = Dimens.dp6,
        ) {
            Column(
                modifier = Modifier.padding(Dimens.dp18),
                verticalArrangement = Arrangement.spacedBy(Dimens.dp10),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (shortcut != null) {
                        MessagingShortcutIcon(
                            conversation = shortcut,
                            actions = actions,
                            shortcutsRevision = shortcutsRevision,
                            appsRevision = 0L,
                            modifier = Modifier.size(Dimens.dp46),
                        )
                    }
                    Text(
                        text = title,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = if (shortcut == null) Dimens.dp0 else Dimens.dp12),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, stringResource(R.string.close))
                    }
                }
                if (linkedFavoriteName != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.dp8),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.Link, contentDescription = null)
                        Text(
                            text = stringResource(
                                R.string.shortcut_linked_to_favorite,
                                linkedFavoriteName,
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                ConversationShortcutActionRow(
                    label = stringResource(R.string.open_conversation),
                    icon = {
                        Icon(
                            Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                        )
                    },
                    onClick = onOpenChat,
                )
                if (showAddToFavorites) {
                    ConversationShortcutActionRow(
                        label = stringResource(R.string.add_to_favorites),
                        icon = { Icon(Icons.Default.Star, contentDescription = null) },
                        enabled = !addToFavoritesPending,
                        onClick = onAddToFavorites,
                    )
                }
                if (showLinkToContact) {
                    ConversationShortcutActionRow(
                        label = stringResource(R.string.link_to_contact),
                        icon = { Icon(Icons.Default.Link, contentDescription = null) },
                        onClick = onLinkToContact,
                    )
                }
            }
        }
    }
}

@Composable
private fun ConversationShortcutActionRow(
    label: String,
    icon: @Composable () -> Unit,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Dimens.dp16),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Dimens.dp16, vertical = Dimens.dp14),
            horizontalArrangement = Arrangement.spacedBy(Dimens.dp12),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            icon()
            Text(label, fontWeight = FontWeight.Bold)
        }
    }
}
