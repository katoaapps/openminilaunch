package com.katoaapps.openminilaunch.ui.magic.communication

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRouteCandidate
import com.katoaapps.openminilaunch.ui.components.MinkDialogDefaults
import com.katoaapps.openminilaunch.ui.components.minkDialogWidth
import com.katoaapps.openminilaunch.ui.theme.Dimens
import com.katoaapps.openminilaunch.ui.theme.MagicTextColor

/** Exact-choice gate used when automatic mode cannot safely select a profile or account. */
@Composable
internal fun AutomaticMessageRouteChoiceDialog(
    candidates: List<SmartComposeRouteCandidate>,
    fallbackTitle: String,
    submitting: Boolean,
    appLabel: (String) -> String,
    appIcon: (String) -> android.graphics.drawable.Drawable?,
    isWorkProfile: (SmartComposeRouteCandidate) -> Boolean,
    onSelect: (SmartComposeRouteCandidate) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        modifier = Modifier.minkDialogWidth(),
        onDismissRequest = { if (!submitting) onDismiss() },
        properties = MinkDialogDefaults.properties,
        icon = { Icon(Icons.AutoMirrored.Filled.Send, null, tint = MagicTextColor) },
        title = { Text(stringResource(R.string.smart_compose_choose_where_to_send)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.dp10)) {
                Text(stringResource(R.string.smart_compose_sends_after_choice))
                candidates.forEach { candidate ->
                    SmartComposeRouteChoiceCard(
                        candidate = candidate,
                        selected = false,
                        fallbackTitle = fallbackTitle,
                        enabled = !submitting,
                        appLabel = appLabel,
                        appIcon = appIcon,
                        isWorkProfile = isWorkProfile,
                        modifier = Modifier.fillMaxWidth(),
                        onSelect = onSelect,
                    )
                }
                if (submitting) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(Dimens.dp24),
                            strokeWidth = 2.dp,
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !submitting) {
                Text(stringResource(R.string.smart_compose_keep_editing))
            }
        },
    )
}
