package com.katoaapps.openminilaunch.ui.conversations

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.ui.theme.Dimens
import com.katoaapps.openminilaunch.ui.theme.MinkFeatureColors
import com.katoaapps.openminilaunch.ui.theme.Muted

@Composable
internal fun TourFavoritesList(registry: ConversationTourTargetRegistry) {
    Column(Modifier.fillMaxSize().padding(Dimens.dp16)) {
        Surface(
            modifier = Modifier.width(128.dp)
                .conversationTourTarget(registry, ConversationTourTarget.FAVORITE_CARD),
            shape = RoundedCornerShape(Dimens.dp18),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(Modifier.padding(Dimens.dp14), horizontalAlignment = Alignment.CenterHorizontally) {
                TourAvatar(ConversationTourFixtures.CONTACT_NAME, Dimens.dp56, ring = true)
                Text(
                    ConversationTourFixtures.CONTACT_NAME,
                    modifier = Modifier.padding(top = Dimens.dp8),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(stringResource(R.string.contacts), color = Muted, fontSize = Dimens.sp11)
            }
        }
    }
}
internal enum class TourFavoriteDialogPage { QUICK_SETTINGS, ACTIONS, CLIENTS }

@Composable
internal fun TourFavoriteDialog(
    page: TourFavoriteDialogPage,
    registry: ConversationTourTargetRegistry,
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Surface(
            modifier = Modifier.padding(Dimens.dp14).widthIn(max = 520.dp).fillMaxWidth(),
            shape = RoundedCornerShape(Dimens.dp24),
            color = MaterialTheme.colorScheme.background,
            shadowElevation = Dimens.dp16,
        ) {
            Column(Modifier.padding(Dimens.dp16)) {
                TourFavoriteHeader()
                when (page) {
                    TourFavoriteDialogPage.QUICK_SETTINGS -> TourQuickSettings(registry)
                    TourFavoriteDialogPage.ACTIONS -> TourFavoriteActions(registry)
                    TourFavoriteDialogPage.CLIENTS -> TourFavoriteClients(registry)
                }
            }
        }
    }
}

@Composable
private fun TourFavoriteHeader() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        TourAvatar(ConversationTourFixtures.CONTACT_NAME, Dimens.dp52, ring = true)
        Column(Modifier.weight(1f).padding(horizontal = Dimens.dp12)) {
            Text(ConversationTourFixtures.CONTACT_NAME, fontWeight = FontWeight.Black)
            Text(ConversationTourFixtures.PHONE_NUMBER, color = Muted, fontSize = Dimens.sp12)
        }
        Icon(Icons.Default.Close, stringResource(R.string.close))
    }
}

@Composable
private fun TourQuickSettings(registry: ConversationTourTargetRegistry) {
    Text(
        stringResource(R.string.contact_action_apps),
        modifier = Modifier.padding(top = Dimens.dp14, bottom = Dimens.dp8),
        fontWeight = FontWeight.Black,
        fontSize = Dimens.sp13,
    )
    TourSettingField(
        label = stringResource(R.string.preferred_messenger),
        value = ConversationTourFixtures.GOOGLE_MESSAGES,
        modifier = Modifier.conversationTourTarget(
            registry,
            ConversationTourTarget.PREFERRED_MESSENGER,
        ),
    )
    TourSettingField(
        label = stringResource(R.string.call_with),
        value = stringResource(R.string.use_system_calling_app),
        modifier = Modifier.padding(top = Dimens.dp8).conversationTourTarget(
            registry,
            ConversationTourTarget.CALL_WITH,
        ),
    )
    Surface(
        modifier = Modifier.fillMaxWidth().padding(top = Dimens.dp8).conversationTourTarget(
            registry,
            ConversationTourTarget.ATTENTION_COLOR,
        ),
        shape = RoundedCornerShape(Dimens.dp14),
        border = BorderStroke(Dimens.dp1, MaterialTheme.colorScheme.outlineVariant),
        color = Color.Transparent,
    ) {
        Row(Modifier.padding(Dimens.dp12), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(Dimens.dp30).background(Color(0xFFCA4E78), CircleShape))
            Column(Modifier.padding(start = Dimens.dp10)) {
                Text(stringResource(R.string.favorite_attention_color), fontWeight = FontWeight.SemiBold)
                Text(
                    stringResource(R.string.favorite_attention_color_description),
                    color = Muted,
                    fontSize = Dimens.sp11,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun TourSettingField(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Dimens.dp14),
        border = BorderStroke(Dimens.dp1, MaterialTheme.colorScheme.outlineVariant),
        color = Color.Transparent,
    ) {
        Column(Modifier.padding(horizontal = Dimens.dp12, vertical = Dimens.dp9)) {
            Text(label, color = Muted, fontSize = Dimens.sp11)
            Text(value, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun TourFavoriteActions(registry: ConversationTourTargetRegistry) {
    Spacer(Modifier.height(Dimens.dp14))
    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.dp8)) {
        TourOutlinedAction(
            label = stringResource(R.string.open_in_contacts),
            icon = Icons.Default.Contacts,
            target = ConversationTourTarget.OPEN_CONTACTS,
            registry = registry,
            modifier = Modifier.weight(1f),
        )
        TourOutlinedAction(
            label = stringResource(R.string.open_app, ConversationTourFixtures.GOOGLE_MESSAGES),
            icon = Icons.AutoMirrored.Filled.OpenInNew,
            target = ConversationTourTarget.OPEN_PREFERRED_APP,
            registry = registry,
            modifier = Modifier.weight(1f),
        )
    }
    Row(
        Modifier.padding(top = Dimens.dp8),
        horizontalArrangement = Arrangement.spacedBy(Dimens.dp8),
    ) {
        Button(
            onClick = {},
            modifier = Modifier.weight(1f).conversationTourTarget(
                registry,
                ConversationTourTarget.MESSAGE_BUTTON,
            ),
        ) {
            Icon(Icons.AutoMirrored.Filled.Message, null)
            Text(stringResource(R.string.message), Modifier.padding(start = Dimens.dp6))
        }
        OutlinedButton(
            onClick = {},
            modifier = Modifier.weight(1f).conversationTourTarget(
                registry,
                ConversationTourTarget.CALL_BUTTON,
            ),
        ) {
            Icon(Icons.Default.Call, null)
            Text(stringResource(R.string.call), Modifier.padding(start = Dimens.dp6))
        }
    }
}

@Composable
private fun TourOutlinedAction(
    label: String,
    icon: ImageVector,
    target: ConversationTourTarget,
    registry: ConversationTourTargetRegistry,
    modifier: Modifier,
) {
    OutlinedButton(
        onClick = {},
        modifier = modifier.conversationTourTarget(registry, target),
    ) {
        Icon(icon, null)
        Text(
            label,
            Modifier.padding(start = Dimens.dp4),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            fontSize = Dimens.sp11,
        )
    }
}

@Composable
private fun TourFavoriteClients(registry: ConversationTourTargetRegistry) {
    Row(
        Modifier.fillMaxWidth().padding(top = Dimens.dp14).conversationTourTarget(
            registry,
            ConversationTourTarget.LINKED_CHATS,
        ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.linked_messaging_clients),
            Modifier.weight(1f),
            fontWeight = FontWeight.Black,
        )
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary) {
            Icon(
                Icons.Default.Add,
                stringResource(R.string.link_clients),
                Modifier.padding(Dimens.dp8),
                tint = MaterialTheme.colorScheme.onPrimary,
            )
        }
    }
    Row(
        Modifier.fillMaxWidth().padding(top = Dimens.dp10),
        horizontalArrangement = Arrangement.spacedBy(Dimens.dp10),
    ) {
        TourClientTile(
            app = ConversationTourFixtures.GOOGLE_MESSAGES,
            chat = ConversationTourFixtures.CONTACT_NAME,
            color = MinkFeatureColors.GoogleMessages,
            modifier = Modifier.conversationTourTarget(
                registry,
                ConversationTourTarget.EXAMPLE_CLIENT,
            ),
        )
        TourClientTile(
            app = ConversationTourFixtures.WHATSAPP,
            chat = "Photo group",
            color = Color(0xFF1FA855),
        )
    }
}
