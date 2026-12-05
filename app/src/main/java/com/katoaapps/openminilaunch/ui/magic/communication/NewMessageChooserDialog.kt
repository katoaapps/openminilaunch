package com.katoaapps.openminilaunch.ui.magic.communication

import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.features.messaging.MessageDraft
import com.katoaapps.openminilaunch.features.messaging.MessagingProviderOption
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRouteCandidate
import com.katoaapps.openminilaunch.model.FavoriteMessagingClient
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog

/** Message-first chooser used only for one-time Magic Box drafts. */
@Composable
internal fun NewMessageChooserDialog(
    draft: MessageDraft,
    options: List<MessagingProviderOption>,
    loading: Boolean,
    initialProviderId: String?,
    linkedClients: List<FavoriteMessagingClient>,
    preferredClientKey: String?,
    smartComposeCandidates: List<SmartComposeRouteCandidate>,
    preferredSmartComposeRouteId: String?,
    smartComposeRoutesLoading: Boolean,
    submitting: Boolean,
    recoveryMessage: String?,
    smartComposeAppLabel: (String) -> String,
    smartComposeAppIcon: (String) -> android.graphics.drawable.Drawable?,
    smartComposeIsWorkProfile: (SmartComposeRouteCandidate) -> Boolean,
    onMessageChange: (MessageDraft) -> Unit,
    onProvider: (MessageDraft, MessagingProviderOption) -> Unit,
    onLinkedClient: (MessageDraft, FavoriteMessagingClient) -> Unit,
    onSmartComposeRoute: (MessageDraft, SmartComposeRouteCandidate) -> Unit,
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
    var selectedClientKey by rememberSaveable(draft.recipient.address) {
        mutableStateOf(preferredClientKey)
    }
    val selectedClient = linkedClients.firstOrNull { client ->
        client.key == selectedClientKey
    }
    var selectedSmartComposeRouteId by rememberSaveable(draft.recipient.address) {
        mutableStateOf<String?>(null)
    }
    var userSelectedDestination by rememberSaveable(draft.recipient.address) {
        mutableStateOf(false)
    }
    val selectedSmartComposeRoute = smartComposeCandidates.firstOrNull {
        it.routeId.value == selectedSmartComposeRouteId
    }

    LaunchedEffect(loading, options, initialProviderId, linkedClients) {
        if (!loading && selectedProvider == null && linkedClients.isEmpty()) {
            selectedProviderId = availableMessageChooserProviderId(
                options = options,
                requestedProviderId = initialProviderId,
            )
        }
    }

    LaunchedEffect(linkedClients, preferredClientKey) {
        if (!userSelectedDestination) {
            selectedClientKey = preferredClientKey?.takeIf { key ->
                linkedClients.any { client -> client.key == key }
            }
            if (linkedClients.isNotEmpty()) {
                selectedProviderId = null
                selectedSmartComposeRouteId = null
            }
        }
        if (selectedClientKey != null && linkedClients.none { it.key == selectedClientKey }) {
            selectedClientKey = null
        }
    }

    LaunchedEffect(
        smartComposeRoutesLoading,
        preferredSmartComposeRouteId,
        smartComposeCandidates,
        linkedClients,
    ) {
        if (
            !smartComposeRoutesLoading &&
            !userSelectedDestination &&
            linkedClients.isEmpty() &&
            preferredSmartComposeRouteId != null &&
            smartComposeCandidates.any { it.routeId.value == preferredSmartComposeRouteId }
        ) {
            selectedSmartComposeRouteId = preferredSmartComposeRouteId
        }
        if (
            selectedSmartComposeRouteId != null &&
            smartComposeCandidates.none { it.routeId.value == selectedSmartComposeRouteId }
        ) {
            selectedSmartComposeRouteId = null
        }
    }

    Dialog(
        onDismissRequest = { if (!submitting) onDismiss() },
        properties = MinkDialogDefaults.properties,
    ) {
        Surface(
            modifier = Modifier
                .minkDialogWidth()
                .fillMaxHeight(.96f)
                .imePadding(),
            shape = RoundedCornerShape(Dimens.dp24),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(Modifier.padding(Dimens.dp14)) {
                MessageChooserHeader(enabled = !submitting, onDismiss = onDismiss)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(Dimens.dp10),
                ) {
                    MessageChooserRecipient(draft.recipient)
                    recoveryMessage?.let { message ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(Dimens.dp14),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ) {
                            Row(
                                modifier = Modifier.padding(Dimens.dp12),
                                horizontalArrangement = Arrangement.spacedBy(Dimens.dp10),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Default.Info, contentDescription = null)
                                Text(message, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = draft.body,
                        onValueChange = { body -> onMessageChange(draft.copy(body = body)) },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !submitting,
                        label = { Text(stringResource(R.string.message)) },
                        minLines = 3,
                        maxLines = 5,
                    )
                    if (linkedClients.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.linked_messaging_clients),
                            fontWeight = FontWeight.Black,
                            fontSize = Dimens.sp17,
                        )
                        ManualLinkedClientRail(
                            clients = linkedClients,
                            selectedClientKey = selectedClientKey,
                            enabled = !submitting,
                            appIcon = smartComposeAppIcon,
                            onSelect = { client ->
                                userSelectedDestination = true
                                selectedClientKey = client.key
                                selectedSmartComposeRouteId = null
                            },
                        )
                    }
                    if (smartComposeRoutesLoading || smartComposeCandidates.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.smart_compose_send_now),
                            fontWeight = FontWeight.Black,
                            fontSize = Dimens.sp17,
                        )
                        if (smartComposeRoutesLoading) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(Dimens.dp24),
                                    strokeWidth = 2.dp,
                                )
                            }
                        } else {
                            SmartComposeRouteChoiceRail(
                                candidates = smartComposeCandidates,
                                selectedRouteId = selectedSmartComposeRouteId,
                                fallbackTitle = draft.recipient.displayName,
                                enabled = !submitting,
                                appLabel = smartComposeAppLabel,
                                appIcon = smartComposeAppIcon,
                                isWorkProfile = smartComposeIsWorkProfile,
                                onSelect = { candidate ->
                                    userSelectedDestination = true
                                    selectedClientKey = null
                                    selectedSmartComposeRouteId = candidate.routeId.value
                                },
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.smart_compose_continue_in_app),
                        fontWeight = FontWeight.Black,
                        fontSize = Dimens.sp17,
                    )
                    MessageChooserProviderRail(
                        options = options,
                        loading = loading,
                        selectedProviderId = selectedProviderId.takeIf {
                            selectedSmartComposeRouteId == null
                        },
                        enabled = !submitting,
                        onSelect = {
                            userSelectedDestination = true
                            selectedClientKey = null
                            selectedSmartComposeRouteId = null
                            selectedProviderId = it.id
                        },
                        onInstall = onInstall,
                    )
                    Spacer(Modifier.height(Dimens.dp4))
                }
                MessageChooserActions(
                    draft = draft,
                    selectedProvider = selectedProvider.takeIf {
                        selectedSmartComposeRouteId == null && selectedClient == null
                    },
                    selectedSmartComposeRoute = selectedSmartComposeRoute,
                    selectedClient = selectedClient,
                    submitting = submitting,
                    smartComposeAppLabel = smartComposeAppLabel,
                    onProvider = onProvider,
                    onLinkedClient = onLinkedClient,
                    onSmartComposeRoute = onSmartComposeRoute,
                    onSeeAllApps = onSeeAllApps,
                )
            }
        }
    }
}

@Composable
private fun MessageChooserHeader(enabled: Boolean, onDismiss: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(R.string.start_message),
            modifier = Modifier.weight(1f),
            fontWeight = FontWeight.Black,
            fontSize = Dimens.sp18,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        IconButton(onClick = onDismiss, enabled = enabled) {
            Icon(Icons.Default.Close, stringResource(R.string.close))
        }
    }
}

@Composable
private fun MessageChooserActions(
    draft: MessageDraft,
    selectedProvider: MessagingProviderOption?,
    selectedSmartComposeRoute: SmartComposeRouteCandidate?,
    selectedClient: FavoriteMessagingClient?,
    submitting: Boolean,
    smartComposeAppLabel: (String) -> String,
    onProvider: (MessageDraft, MessagingProviderOption) -> Unit,
    onLinkedClient: (MessageDraft, FavoriteMessagingClient) -> Unit,
    onSmartComposeRoute: (MessageDraft, SmartComposeRouteCandidate) -> Unit,
    onSeeAllApps: (MessageDraft) -> Unit,
) {
    Button(
        onClick = {
            selectedClient?.let { client ->
                onLinkedClient(draft, client)
            } ?: selectedSmartComposeRoute?.let { route ->
                onSmartComposeRoute(draft, route)
            } ?: selectedProvider?.let { provider ->
                onProvider(draft, provider)
            }
        },
        enabled = !submitting &&
            (selectedClient != null || selectedSmartComposeRoute != null ||
                selectedProvider != null) &&
            draft.body.isNotBlank(),
        modifier = Modifier.fillMaxWidth().padding(top = Dimens.dp10),
    ) {
        if (submitting) {
            CircularProgressIndicator(
                modifier = Modifier.size(Dimens.dp20),
                strokeWidth = 2.dp,
            )
        } else {
            Icon(
                imageVector = if (selectedSmartComposeRoute != null) {
                    Icons.AutoMirrored.Filled.Send
                } else {
                    Icons.AutoMirrored.Filled.OpenInNew
                },
                contentDescription = null,
            )
        }
        Text(
            when {
                submitting -> stringResource(R.string.smart_compose_sending)
                selectedClient != null -> stringResource(
                    R.string.smart_compose_continue_in_provider,
                    selectedClient.label,
                )
                selectedSmartComposeRoute != null -> stringResource(
                    R.string.smart_compose_send_with_provider,
                    smartComposeAppLabel(selectedSmartComposeRoute.key.packageName),
                )
                selectedProvider != null -> stringResource(
                    R.string.smart_compose_continue_in_provider,
                    selectedProvider.label,
                )
                else -> stringResource(R.string.open_message_draft)
            },
            modifier = Modifier.padding(start = Dimens.dp8),
        )
    }
    TextButton(
        onClick = { onSeeAllApps(draft) },
        enabled = !submitting,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(stringResource(R.string.see_more_messaging_options))
    }
}
