package com.katoaapps.openminilaunch.ui.magic.communication

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.stringResource
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.model.FavoriteAndroidContact
import com.katoaapps.openminilaunch.model.FavoriteContact
import com.katoaapps.openminilaunch.model.FavoriteContactId
import com.katoaapps.openminilaunch.model.FavoriteIntegratedContact
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.ui.conversations.FavoriteContactAvatar
import com.katoaapps.openminilaunch.ui.conversations.FavoriteIntegratedContactAvatar
import com.katoaapps.openminilaunch.ui.conversations.integratedContactAvailability
import com.katoaapps.openminilaunch.ui.theme.Dimens
import com.katoaapps.openminilaunch.ui.theme.MinkFeatureColors
import com.katoaapps.openminilaunch.ui.theme.Muted

/** A compact recipient strip immediately above an active @ Magic Box. */
@Composable
internal fun MagicFavoriteContactsRow(
    favorites: List<FavoriteContact>,
    actions: DeviceActions,
    launcherAppsRevision: Long,
    launcherShortcutsRevision: Long,
    attentionColorFor: (FavoriteContactId) -> Int?,
    onSelect: (FavoriteContact) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (favorites.isEmpty()) return

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Dimens.dp4),
    ) {
        Text(
            text = stringResource(R.string.mink_favorites),
            color = Muted,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = Dimens.dp4),
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(Dimens.dp8),
            contentPadding = PaddingValues(horizontal = Dimens.dp4),
        ) {
            items(favorites, key = { it.id.storageKey }) { favorite ->
                Column(
                    modifier = Modifier
                        .width(Dimens.dp64)
                        .clickable(role = Role.Button) { onSelect(favorite) }
                        .padding(vertical = Dimens.dp4),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Dimens.dp4),
                ) {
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
                                val availability = remember(
                                    favorite,
                                    launcherAppsRevision,
                                    launcherShortcutsRevision,
                                ) {
                                    actions.integratedContactAvailability(favorite)
                                }
                                FavoriteIntegratedContactAvatar(
                                    contact = favorite,
                                    availability = availability,
                                    actions = actions,
                                    size = Dimens.dp40,
                                )
                            }
                        }
                    }
                    Text(
                        text = favorite.displayName,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontSize = Dimens.sp11,
                    )
                }
            }
        }
    }
}
