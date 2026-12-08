package com.katoaapps.openminilaunch.ui.conversations

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.ui.theme.Dimens
import com.katoaapps.openminilaunch.ui.theme.MinkFeatureColors
import com.katoaapps.openminilaunch.ui.theme.Muted

@Composable
internal fun BoxScope.TourClientLinker(registry: ConversationTourTargetRegistry) {
    Surface(
        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(.88f),
        shape = RoundedCornerShape(topStart = Dimens.dp28, topEnd = Dimens.dp28),
        color = MaterialTheme.colorScheme.background,
        shadowElevation = Dimens.dp16,
    ) {
        Column(Modifier.padding(Dimens.dp16)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.link_messaging_clients), fontWeight = FontWeight.Black)
                    Text(ConversationTourFixtures.CONTACT_NAME, color = Muted, fontSize = Dimens.sp12)
                }
                Icon(Icons.Default.Close, stringResource(R.string.close))
            }
            TourClientRail(
                title = stringResource(R.string.main_messenger_app),
                clients = listOf(
                    TourClientData("Google Messages", "G", MinkFeatureColors.GoogleMessages),
                    TourClientData("WhatsApp", "W", Color(0xFF1FA855)),
                    TourClientData("Telegram", "T", Color(0xFF229ED9)),
                ),
                modifier = Modifier.padding(top = Dimens.dp14).conversationTourTarget(
                    registry,
                    ConversationTourTarget.MAIN_MESSENGER_APP,
                ),
            )
            Column(
                Modifier.padding(top = Dimens.dp14).conversationTourTarget(
                    registry,
                    ConversationTourTarget.LINKED_APP_CHATS,
                ),
                verticalArrangement = Arrangement.spacedBy(Dimens.dp12),
            ) {
                TourClientRail(
                    title = ConversationTourFixtures.WHATSAPP,
                    clients = listOf(
                        TourClientData("May W.", "M", Color(0xFF1FA855)),
                        TourClientData("Photo group", "P", Color(0xFF1FA855)),
                    ),
                )
                TourClientRail(
                    title = ConversationTourFixtures.DISCORD,
                    clients = listOf(
                        TourClientData("#photos", "#", Color(0xFF5865F2)),
                        TourClientData("Family", "F", Color(0xFF5865F2)),
                    ),
                )
            }
        }
    }
}

private data class TourClientData(val label: String, val glyph: String, val color: Color)

@Composable
private fun TourClientRail(
    title: String,
    clients: List<TourClientData>,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Text(title, fontWeight = FontWeight.Black, fontSize = Dimens.sp13)
        Row(
            Modifier.fillMaxWidth().padding(top = Dimens.dp6),
            horizontalArrangement = Arrangement.spacedBy(Dimens.dp8),
        ) {
            clients.forEachIndexed { index, client ->
                Surface(
                    modifier = Modifier.width(88.dp),
                    shape = RoundedCornerShape(Dimens.dp14),
                    color = if (index == 0) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    border = if (index == 0) {
                        BorderStroke(Dimens.dp2, MaterialTheme.colorScheme.primary)
                    } else null,
                ) {
                    Column(
                        Modifier.padding(Dimens.dp8),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        TourProviderIcon(client.glyph, client.color, Dimens.dp34)
                        Text(
                            client.label,
                            Modifier.padding(top = Dimens.dp4),
                            fontSize = Dimens.sp10,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
