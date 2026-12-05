package com.katoaapps.openminilaunch.ui.conversations

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.features.apps.launcherDiscoveryLabel
import com.katoaapps.openminilaunch.model.LauncherShortcutTarget
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.ui.magic.communication.MessagingShortcutIcon
import com.katoaapps.openminilaunch.ui.theme.Dimens

@Composable
internal fun ConversationShortcutTile(
    shortcut: LauncherShortcutTarget,
    actions: DeviceActions,
    shortcutsRevision: Long,
    linkedToFavorite: Boolean,
    onOpen: () -> Unit,
    onLinkToFavorite: () -> Unit,
) {
    val primaryDescription = launcherDiscoveryLabel(shortcut, actions::appLabel)
    val linkDescription = stringResource(
        if (linkedToFavorite) {
            R.string.open_linked_favorite_contact
        } else {
            R.string.link_to_favorite_contact
        },
    )
    Column(
        modifier = Modifier.width(Dimens.dp88).padding(vertical = Dimens.dp6),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Dimens.dp6),
    ) {
        Box(Modifier.size(Dimens.dp70)) {
            Box(
                modifier = Modifier
                    .size(Dimens.dp58)
                    .align(Alignment.BottomStart)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onOpen)
                    .semantics {
                        contentDescription = primaryDescription
                        role = Role.Button
                    },
                contentAlignment = Alignment.Center,
            ) {
                MessagingShortcutIcon(
                    conversation = shortcut,
                    actions = actions,
                    shortcutsRevision = shortcutsRevision,
                    appsRevision = 0L,
                    modifier = Modifier.scale(1.28f),
                )
            }
            ConversationContactLinkButton(
                linked = linkedToFavorite,
                label = linkDescription,
                onClick = onLinkToFavorite,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(Dimens.dp32),
            )
        }
        Text(
            text = shortcut.label,
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
/** Shared contact-link treatment for shortcut tiles, Messages rows, and Message windows. */
@Composable
internal fun ConversationContactLinkButton(
    linked: Boolean,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .semantics { contentDescription = label },
        shape = CircleShape,
        color = if (linked) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        },
        contentColor = if (linked) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Default.Link,
                contentDescription = null,
                modifier = Modifier.size(Dimens.dp19),
            )
        }
    }
}
