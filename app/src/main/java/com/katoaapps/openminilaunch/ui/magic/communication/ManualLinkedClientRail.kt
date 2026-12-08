package com.katoaapps.openminilaunch.ui.magic.communication

import android.graphics.drawable.Drawable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.model.FavoriteMessagingClient
import com.katoaapps.openminilaunch.ui.components.DrawableIcon
import com.katoaapps.openminilaunch.ui.theme.Dimens

@Composable
internal fun ManualLinkedClientRail(
    clients: List<FavoriteMessagingClient>,
    selectedClientKey: String?,
    enabled: Boolean,
    appIcon: (String) -> Drawable?,
    onSelect: (FavoriteMessagingClient) -> Unit,
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Dimens.dp8),
    ) {
        items(clients, key = FavoriteMessagingClient::key) { client ->
            val selected = client.key == selectedClientKey
            Surface(
                onClick = { onSelect(client) },
                enabled = enabled,
                modifier = Modifier.width(Dimens.dp96).height(Dimens.dp116),
                shape = RoundedCornerShape(Dimens.dp18),
                color = if (selected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
                border = if (selected) {
                    BorderStroke(Dimens.dp2, MaterialTheme.colorScheme.primary)
                } else {
                    null
                },
            ) {
                Column(
                    modifier = Modifier.padding(Dimens.dp8),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    DrawableIcon(
                        drawable = appIcon(client.packageName),
                        iconKey = "manual-linked-client:${client.key}",
                        size = Dimens.dp38,
                        contentDescription = client.label,
                    )
                    Text(
                        client.label,
                        fontSize = Dimens.sp11,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (client.workProfile) {
                        Text(
                            stringResource(R.string.work_profile),
                            fontSize = Dimens.sp10,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
