package com.katoaapps.openminilaunch.ui.magic.communication

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.model.FavoriteAndroidContact
import com.katoaapps.openminilaunch.model.FavoriteContact
import com.katoaapps.openminilaunch.model.FavoriteContactId
import com.katoaapps.openminilaunch.model.FavoriteIntegratedContact
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.ui.conversations.ConversationSourceIcon
import com.katoaapps.openminilaunch.ui.conversations.FavoriteContactAvatar
import com.katoaapps.openminilaunch.ui.conversations.FavoriteIntegratedContactAvatar
import com.katoaapps.openminilaunch.ui.conversations.integratedContactAvailability
import com.katoaapps.openminilaunch.ui.theme.Dimens
import com.katoaapps.openminilaunch.ui.theme.MinkFeatureColors

/** A compact recipient strip immediately above an active @ Magic Box. */
@Composable
internal fun MagicFavoriteContactsRow(
    favorites: List<FavoriteContact>,
    actions: DeviceActions,
    launcherAppsRevision: Long,
    launcherShortcutsRevision: Long,
    messageAppPackageFor: (FavoriteContact) -> String?,
    attentionColorFor: (FavoriteContactId) -> Int?,
    contentColor: Color,
    onSelect: (FavoriteContact) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (favorites.isEmpty()) return

    MagicRecipientRail(
        title = stringResource(R.string.mink_favorites),
        contentColor = contentColor,
        modifier = modifier,
    ) {
        items(favorites, key = { it.id.storageKey }) { favorite ->
            val messageAppPackage = messageAppPackageFor(favorite)
            val integratedFavorite = favorite as? FavoriteIntegratedContact
            val integratedAvailability = integratedFavorite?.let { contact ->
                remember(contact, launcherAppsRevision, launcherShortcutsRevision) {
                    actions.integratedContactAvailability(contact)
                }
            }
            val shortcutDetail = integratedAvailability
                ?.takeIf { integratedFavorite?.endpoints?.isNotEmpty() == true }
                ?.providerLabel
                ?.let { providerLabel ->
                    stringResource(R.string.app_name_shortcut, providerLabel)
                }
            val accessibilityLabel = messageAppPackage?.let { packageName ->
                stringResource(
                    R.string.two_part_label,
                    favorite.displayName,
                    actions.appLabel(packageName),
                )
            } ?: favorite.displayName
            MagicRecipientTile(
                label = favorite.displayName,
                accessibilityLabel = accessibilityLabel,
                contentColor = contentColor,
                onClick = { onSelect(favorite) },
                artwork = {
                    val attentionColor = attentionColorFor(favorite.id)
                        ?.let(::Color)
                        ?: MinkFeatureColors.ConversationAttention
                    Box(
                        modifier = Modifier
                            .border(
                                width = Dimens.dp2,
                                color = attentionColor,
                                shape = RoundedCornerShape(Dimens.dp14),
                            )
                            .padding(Dimens.dp2),
                    ) {
                        when (favorite) {
                            is FavoriteAndroidContact -> FavoriteContactAvatar(
                                displayName = favorite.displayName,
                                photoUri = favorite.photoUri,
                                size = Dimens.dp40,
                            )
                            is FavoriteIntegratedContact -> {
                                FavoriteIntegratedContactAvatar(
                                    contact = favorite,
                                    availability = integratedAvailability,
                                    actions = actions,
                                    size = Dimens.dp40,
                                )
                            }
                        }
                    }
                },
                labelLeadingContent = messageAppPackage
                    ?.takeIf { favorite is FavoriteAndroidContact }
                    ?.let { packageName ->
                    {
                        ConversationSourceIcon(
                            packageName = packageName,
                            actions = actions,
                            size = Dimens.dp10,
                        )
                    }
                },
                supportingText = shortcutDetail,
            )
        }
    }
}
