package com.katoaapps.openminilaunch.ui.magic.communication

import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.features.messaging.MessageDraft
import com.katoaapps.openminilaunch.features.messaging.MessagingProviderOption
import com.katoaapps.openminilaunch.ui.components.MinkDialogDefaults
import com.katoaapps.openminilaunch.ui.components.minkDialogWidth
import com.katoaapps.openminilaunch.ui.theme.Dimens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.Dialog

/** Message-first chooser used only for one-time Magic Box drafts. */
@Composable
internal fun NewMessageChooserDialog(
    draft: MessageDraft,
    options: List<MessagingProviderOption>,
    loading: Boolean,
    initialProviderId: String?,
    onMessageChange: (MessageDraft) -> Unit,
    onProvider: (MessageDraft, MessagingProviderOption) -> Unit,
    onInstall: (MessagingProviderOption) -> Unit,
    onSeeAllApps: (MessageDraft) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedProviderId by rememberSaveable(
        draft.recipient.address,
        initialProviderId,
    ) {
        mutableStateOf(initialProviderId)
    }
    val selectedProvider = options.firstOrNull { option ->
        option.id == selectedProviderId && option.installed
    }

    LaunchedEffect(loading, options, initialProviderId) {
        if (!loading && selectedProvider == null) {
            selectedProviderId = availableMessageChooserProviderId(
                options = options,
                requestedProviderId = initialProviderId,
            )
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = MinkDialogDefaults.properties) {
        Surface(
            modifier = Modifier
                .minkDialogWidth()
                .fillMaxHeight(.96f)
                .imePadding(),
            shape = RoundedCornerShape(Dimens.dp24),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(Modifier.padding(Dimens.dp14)) {
                MessageChooserHeader(onDismiss)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(Dimens.dp10),
                ) {
                    MessageChooserRecipient(draft.recipient)
                    OutlinedTextField(
                        value = draft.body,
                        onValueChange = { body -> onMessageChange(draft.copy(body = body)) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.message)) },
                        minLines = 3,
                        maxLines = 5,
                    )
                    Text(
                        text = stringResource(R.string.send_with),
                        fontWeight = FontWeight.Black,
                        fontSize = Dimens.sp17,
                    )
                    MessageChooserProviderRail(
                        options = options,
                        loading = loading,
                        selectedProviderId = selectedProviderId,
                        onSelect = { selectedProviderId = it.id },
                        onInstall = onInstall,
                    )
                    selectedProvider?.let { MessageChooserSelectedProvider(it) }
                    Spacer(Modifier.height(Dimens.dp4))
                }
                MessageChooserActions(
                    draft = draft,
                    selectedProvider = selectedProvider,
                    onProvider = onProvider,
                    onSeeAllApps = onSeeAllApps,
                )
            }
        }
    }
}

@Composable
private fun MessageChooserHeader(onDismiss: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(R.string.start_message),
            modifier = Modifier.weight(1f),
            fontWeight = FontWeight.Black,
            fontSize = Dimens.sp18,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        IconButton(onClick = onDismiss) {
            Icon(Icons.Default.Close, stringResource(R.string.close))
        }
    }
}

@Composable
private fun MessageChooserActions(
    draft: MessageDraft,
    selectedProvider: MessagingProviderOption?,
    onProvider: (MessageDraft, MessagingProviderOption) -> Unit,
    onSeeAllApps: (MessageDraft) -> Unit,
) {
    Button(
        onClick = {
            selectedProvider?.let { provider -> onProvider(draft, provider) }
        },
        enabled = selectedProvider != null && draft.body.isNotBlank(),
        modifier = Modifier.fillMaxWidth().padding(top = Dimens.dp10),
    ) {
        Icon(Icons.AutoMirrored.Filled.OpenInNew, null)
        Text(
            stringResource(R.string.open_message_draft),
            modifier = Modifier.padding(start = Dimens.dp8),
        )
    }
    TextButton(
        onClick = { onSeeAllApps(draft) },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(stringResource(R.string.see_more_messaging_options))
    }
}
