package com.katoaapps.openminilaunch.ui.conversations

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.features.conversations.DemoConversationData
import com.katoaapps.openminilaunch.features.conversations.NotificationConversation
import com.katoaapps.openminilaunch.model.FavoriteAndroidContact
import com.katoaapps.openminilaunch.model.FavoriteContact
import com.katoaapps.openminilaunch.model.FavoriteIntegratedContact
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.ui.components.AppIcon
import com.katoaapps.openminilaunch.ui.theme.Dimens
import com.katoaapps.openminilaunch.ui.theme.MinkWhite
import com.katoaapps.openminilaunch.ui.theme.Muted
import com.katoaapps.openminilaunch.ui.theme.MinkFeatureColors
import com.katoaapps.openminilaunch.ui.theme.readableContentColor
import java.text.DateFormat
import java.util.Date

internal data class MessageFavoriteRowStyle(
    val color: Color,
    val isUnread: Boolean,
)

/** One provider/profile/thread row in the Messages tab. */
@Composable
internal fun MessageCard(
    message: NotificationConversation,
    favoriteContact: FavoriteContact?,
    linkedAndroidClient: Boolean,
    actions: DeviceActions,
    favoriteStyle: MessageFavoriteRowStyle?,
    favorite: Boolean,
    favoritePending: Boolean,
    onFavorite: (Offset) -> Unit,
    onOpen: () -> Unit,
) {
    val favoriteAvailable = message.shortcutId != null
    val latest = message.latestMessage
    val unreadFavoriteColor = favoriteStyle?.color?.takeIf { favoriteStyle.isUnread }
    val containerColor = unreadFavoriteColor ?: MaterialTheme.colorScheme.surfaceContainerLow
    val contentColor = unreadFavoriteColor?.let { readableContentColor(it) }
        ?: MaterialTheme.colorScheme.onSurface
    val secondaryContentColor = contentColor.copy(alpha = .72f)
    val linkedAndroidContact = (favoriteContact as? FavoriteAndroidContact)
        ?.takeIf { linkedAndroidClient }
    val clientLabel = message.latestNotification.appName
        .takeIf(String::isNotBlank)
        ?: actions.appLabel(message.packageName)
    val favoriteDescription = stringResource(
        R.string.two_part_label,
        if (favorite) stringResource(R.string.favorites) else stringResource(R.string.add_person),
        favoriteContact?.displayName ?: message.name,
    )
    Card(
        Modifier.fillMaxWidth().clickable(onClick = onOpen),
        shape = RoundedCornerShape(Dimens.dp18),
        colors = CardDefaults.cardColors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
        border = favoriteStyle
            ?.takeUnless(MessageFavoriteRowStyle::isUnread)
            ?.let { BorderStroke(Dimens.dp2, it.color) },
    ) {
        Row(Modifier.fillMaxWidth().padding(Dimens.dp14), verticalAlignment = Alignment.CenterVertically) {
            ConversationParticipantIcon(
                packages = message.sourcePackages,
                favoriteContact = favoriteContact,
                actions = actions,
            )
            Column(Modifier.weight(1f).padding(horizontal = Dimens.dp12)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        if (linkedAndroidContact == null) {
                            Text(
                                favoriteContact?.displayName ?: message.name,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    message.name,
                                    Modifier.weight(1f),
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                                Text("\u203a", color = secondaryContentColor)
                                Spacer(Modifier.width(Dimens.dp4))
                                AppIcon(
                                    packageName = message.packageName,
                                    actions = actions,
                                    size = Dimens.dp14,
                                    contentDescription = clientLabel,
                                )
                                Spacer(Modifier.width(Dimens.dp4))
                                Text(
                                    clientLabel,
                                    color = secondaryContentColor,
                                    fontSize = Dimens.sp11,
                                    maxLines = 1,
                                )
                            }
                            Text(
                                stringResource(
                                    R.string.client_of_contact,
                                    linkedAndroidContact.displayName,
                                ),
                                color = secondaryContentColor,
                                fontSize = Dimens.sp12,
                                maxLines = 1,
                            )
                        }
                    }
                    Text(
                        DateFormat.getTimeInstance(DateFormat.SHORT).format(
                            Date(latest?.timestamp ?: message.latestNotification.postedAt),
                        ),
                        color = if (favoriteStyle?.isUnread == true) secondaryContentColor else Muted,
                        fontSize = Dimens.sp11,
                    )
                }
                Text(
                    latest?.text.orEmpty(),
                    color = secondaryContentColor,
                    maxLines = 2,
                    modifier = Modifier.padding(top = Dimens.dp4),
                )
                if (message.messages.size > 1) {
                    Text(
                        pluralStringResource(
                            R.plurals.message_count,
                            message.messages.size,
                            message.messages.size,
                        ),
                        color = if (favoriteStyle?.isUnread == true) {
                            contentColor.copy(alpha = .88f)
                        } else {
                            MinkFeatureColors.ConversationAttention
                        },
                        fontSize = Dimens.sp11,
                        modifier = Modifier.padding(top = Dimens.dp4),
                    )
                }
            }
            ConversationFavoriteButton(
                favorite = favorite,
                pending = favoritePending,
                available = favoriteAvailable,
                label = favoriteDescription,
                onFavorite = onFavorite,
                modifier = Modifier.size(Dimens.dp32),
            )
        }
    }
}

/**
 * A matched favorite uses its artwork. Every Messages row remains scoped to one provider/profile
 * thread, so an unmatched row uses that provider's app icon.
 */
@Composable
internal fun ConversationParticipantIcon(
    packages: List<String>,
    favoriteContact: FavoriteContact?,
    actions: DeviceActions,
) {
    if (favoriteContact == null || packages.size != 1) {
        ConversationSourceIcons(packages, actions)
        return
    }
    when (favoriteContact) {
        is FavoriteAndroidContact -> FavoriteContactAvatar(
            displayName = favoriteContact.displayName,
            photoUri = favoriteContact.photoUri,
            size = Dimens.dp38,
        )
        is FavoriteIntegratedContact -> {
            val availability = remember(favoriteContact, actions) {
                actions.integratedContactAvailability(favoriteContact)
            }
            FavoriteIntegratedContactAvatar(
                contact = favoriteContact,
                availability = availability,
                actions = actions,
                size = Dimens.dp38,
            )
        }
    }
}

@Composable
internal fun ConversationSourceIcons(packages: List<String>, actions: DeviceActions) {
    Box(Modifier.size(if (packages.size > 1) Dimens.dp46 else Dimens.dp38)) {
        packages.take(3).forEachIndexed { index, packageName ->
            Box(
                Modifier.align(
                    when (index) {
                        0 -> Alignment.TopStart
                        1 -> Alignment.Center
                        else -> Alignment.BottomEnd
                    },
                ).background(MaterialTheme.colorScheme.surface, CircleShape).padding(Dimens.dp2),
            ) {
                ConversationSourceIcon(packageName, actions, if (index == 0) Dimens.dp34 else Dimens.dp22)
            }
        }
    }
}

@Composable
internal fun ConversationSourceIcon(packageName: String, actions: DeviceActions, size: Dp) {
    val installedIconAvailable = remember(packageName, actions) { actions.appIcon(packageName) != null }
    if (installedIconAvailable) {
        AppIcon(packageName, actions, size)
        return
    }
    when (packageName) {
        DemoConversationData.SLACK_PACKAGE -> DemoSourceIcon(
            Icons.Default.Forum,
            MinkFeatureColors.Slack,
            size,
        )
        DemoConversationData.GMAIL_PACKAGE -> DemoSourceIcon(
            Icons.Default.Email,
            MinkFeatureColors.Gmail,
            size,
        )
        DemoConversationData.GOOGLE_MESSAGES_PACKAGE -> DemoSourceIcon(
            Icons.Default.Forum,
            MinkFeatureColors.GoogleMessages,
            size,
        )
        else -> AppIcon(packageName, actions, size)
    }
}

@Composable
private fun DemoSourceIcon(icon: ImageVector, background: Color, size: Dp) {
    Box(
        Modifier.size(size).background(background, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, Modifier.size(size * .56f), tint = MinkWhite)
    }
}
