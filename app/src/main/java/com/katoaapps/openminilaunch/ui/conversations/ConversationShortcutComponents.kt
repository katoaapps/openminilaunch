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
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.features.apps.launcherDiscoveryLabel
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreference
import com.katoaapps.openminilaunch.model.FavoriteContact
import com.katoaapps.openminilaunch.model.FavoriteContactId
import com.katoaapps.openminilaunch.model.FavoriteIntegratedContact
import com.katoaapps.openminilaunch.model.IntegratedContactEndpoint
import com.katoaapps.openminilaunch.model.LauncherShortcutTarget
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.ui.magic.communication.MessagingShortcutIcon
import com.katoaapps.openminilaunch.ui.theme.Dimens

@Composable
internal fun ConversationShortcutTile(
    shortcut: LauncherShortcutTarget,
    actions: DeviceActions,
    shortcutsRevision: Long,
    favorite: Boolean,
    pending: Boolean,
    onOpen: () -> Unit,
    onFavorite: (Offset) -> Unit,
) {
    val primaryDescription = launcherDiscoveryLabel(shortcut, actions::appLabel)
    val favoriteDescription = stringResource(
        R.string.two_part_label,
        if (favorite) stringResource(R.string.favorites) else stringResource(R.string.add_person),
        shortcut.label,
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
            ConversationFavoriteButton(
                favorite = favorite,
                pending = pending,
                label = favoriteDescription,
                onFavorite = onFavorite,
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

/** Shared star treatment for shortcut tiles, active conversation rows, and conversation windows. */
@Composable
internal fun ConversationFavoriteButton(
    favorite: Boolean,
    pending: Boolean,
    label: String,
    onFavorite: (Offset) -> Unit,
    modifier: Modifier = Modifier,
    available: Boolean = true,
) {
    var center by remember { mutableStateOf(Offset.Zero) }
    Surface(
        onClick = { onFavorite(center) },
        enabled = available && !favorite && !pending,
        modifier = modifier
            .onGloballyPositioned { coordinates ->
                val position = coordinates.positionInRoot()
                center = position + Offset(
                    coordinates.size.width / 2f,
                    coordinates.size.height / 2f,
                )
            }
            .semantics { contentDescription = label },
        shape = CircleShape,
        color = if (favorite) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        },
        contentColor = if (favorite) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = if (favorite) Icons.Filled.Star else Icons.Outlined.Star,
                contentDescription = null,
                modifier = Modifier.size(Dimens.dp19),
            )
        }
    }
}

/** Exact shortcut identity wins; labels are never used to guess that two people are the same. */
internal fun matchingFavoriteId(
    shortcut: LauncherShortcutTarget,
    exactPreference: SmartComposeRoutePreference.Integration,
    favorites: List<FavoriteContact>,
    preferenceForFavorite: (FavoriteContactId) -> SmartComposeRoutePreference,
): FavoriteContactId? {
    favorites.filterIsInstance<FavoriteIntegratedContact>().firstOrNull { favorite ->
        favorite.endpoints.any { endpoint ->
            endpoint is IntegratedContactEndpoint.ConversationShortcut &&
                endpoint.packageName == shortcut.packageName &&
                endpoint.userSerial == shortcut.userSerial &&
                endpoint.shortcutId == shortcut.shortcutId
        }
    }?.let { return it.id }

    return favorites.firstOrNull { favorite ->
        preferenceForFavorite(favorite.id) == exactPreference
    }?.id
}
