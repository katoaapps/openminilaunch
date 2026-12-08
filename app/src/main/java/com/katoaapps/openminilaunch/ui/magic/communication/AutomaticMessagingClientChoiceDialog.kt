package com.katoaapps.openminilaunch.ui.magic.communication

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.model.FavoriteMessagingClient
import com.katoaapps.openminilaunch.ui.components.DrawableIcon
import com.katoaapps.openminilaunch.ui.components.MinkDialogDefaults
import com.katoaapps.openminilaunch.ui.components.minkDialogWidth
import com.katoaapps.openminilaunch.ui.theme.Dimens
import com.katoaapps.openminilaunch.ui.theme.Muted

/** User-owned linked-client gate. Selection may send through Smart Compose or open a draft. */
@Composable
internal fun AutomaticMessagingClientChoiceDialog(
    clients: List<FavoriteMessagingClient>,
    appLabel: (String) -> String,
    appIcon: (String) -> android.graphics.drawable.Drawable?,
    onSelect: (FavoriteMessagingClient) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        modifier = Modifier.minkDialogWidth(),
        onDismissRequest = onDismiss,
        properties = MinkDialogDefaults.properties,
        icon = { Icon(Icons.AutoMirrored.Filled.Send, null) },
        title = { Text(stringResource(R.string.choose_messaging_client)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.dp12)) {
                Text(
                    stringResource(R.string.choose_messaging_client_description),
                    color = Muted,
                )
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.dp8),
                ) {
                    items(clients, key = FavoriteMessagingClient::key) { client ->
                        Surface(
                            onClick = { onSelect(client) },
                            modifier = Modifier.width(Dimens.dp116),
                            shape = RoundedCornerShape(Dimens.dp16),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            Column(
                                modifier = Modifier.padding(Dimens.dp12),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(Dimens.dp8),
                            ) {
                                DrawableIcon(
                                    drawable = appIcon(client.packageName),
                                    iconKey = "linked-client:${client.key}",
                                    size = Dimens.dp38,
                                    contentDescription = client.label,
                                )
                                Text(
                                    client.label,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    appLabel(client.packageName),
                                    color = Muted,
                                    fontSize = Dimens.sp11,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.smart_compose_keep_editing))
            }
        },
    )
}
