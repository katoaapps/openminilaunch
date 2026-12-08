package com.katoaapps.openminilaunch.ui.conversations

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
    onActions: (Offset) -> Unit,
    keyboardSelected: Boolean = false,
    onCenterChanged: (Offset) -> Unit = {},
) {
    val primaryDescription = launcherDiscoveryLabel(shortcut, actions::appLabel)
    var center by remember { mutableStateOf(Offset.Zero) }
    val shape = RoundedCornerShape(Dimens.dp18)
    Column(
        modifier = Modifier
            .width(Dimens.dp88)
            .onGloballyPositioned { coordinates ->
                val position = coordinates.positionInRoot()
                center = position + Offset(
                    coordinates.size.width / 2f,
                    coordinates.size.height / 2f,
                )
                onCenterChanged(center)
            }
            .then(
                if (keyboardSelected) {
                    Modifier.border(Dimens.dp2, MaterialTheme.colorScheme.primary, shape)
                } else {
                    Modifier
                },
            )
            .clickable(role = Role.Button) { onActions(center) }
            .semantics {
                contentDescription = primaryDescription
                role = Role.Button
                selected = keyboardSelected
            }
            .padding(vertical = Dimens.dp6),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Dimens.dp6),
    ) {
        Box(
            modifier = Modifier.size(Dimens.dp58),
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
        Text(
            text = shortcut.label,
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.dp4),
        )
    }
}
