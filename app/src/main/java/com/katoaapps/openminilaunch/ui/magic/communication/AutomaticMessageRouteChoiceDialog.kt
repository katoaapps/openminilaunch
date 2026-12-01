package com.katoaapps.openminilaunch.ui.magic.communication

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.features.messaging.integratedroutes.IntegratedMessageRouteCandidate
import com.katoaapps.openminilaunch.ui.components.MinkDialogDefaults
import com.katoaapps.openminilaunch.ui.components.minkDialogWidth
import com.katoaapps.openminilaunch.ui.theme.Dimens
import com.katoaapps.openminilaunch.ui.theme.MagicTextColor

/** Minimal Phase 5 chooser used only when automatic mode cannot safely select a profile. */
@Composable
internal fun AutomaticMessageRouteChoiceDialog(
    candidates: List<IntegratedMessageRouteCandidate>,
    appLabel: (String) -> String,
    isWorkProfile: (IntegratedMessageRouteCandidate) -> Boolean,
    onSelect: (IntegratedMessageRouteCandidate) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        modifier = Modifier.minkDialogWidth(),
        onDismissRequest = onDismiss,
        properties = MinkDialogDefaults.properties,
        icon = { Icon(Icons.AutoMirrored.Filled.Send, null, tint = MagicTextColor) },
        title = { Text(stringResource(R.string.choose_messaging_app)) },
        text = {
            Column {
                candidates.forEachIndexed { index, candidate ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(candidate) }
                            .padding(vertical = Dimens.dp12),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.dp10),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = appLabel(candidate.key.packageName),
                                fontWeight = FontWeight.Bold,
                            )
                            if (isWorkProfile(candidate)) {
                                Text(
                                    text = stringResource(R.string.work_profile),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.send_messages_automatically),
                            color = MagicTextColor,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                    if (index < candidates.lastIndex) HorizontalDivider()
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}
