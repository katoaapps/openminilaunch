package com.katoaapps.openminilaunch.ui.magic

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.features.ai.AiProviderOption
import com.katoaapps.openminilaunch.features.messaging.MessageDraft
import com.katoaapps.openminilaunch.features.messaging.MessagingProviderCatalog
import com.katoaapps.openminilaunch.features.messaging.MessagingProviderOption
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRouteCandidate
import com.katoaapps.openminilaunch.model.CommunicationRecipient
import com.katoaapps.openminilaunch.model.FavoriteMessagingClient
import com.katoaapps.openminilaunch.model.LaunchableApp
import com.katoaapps.openminilaunch.ui.magic.communication.AutomaticMessageRouteChoiceDialog
import com.katoaapps.openminilaunch.ui.magic.communication.AutomaticMessagingClientChoiceDialog
import com.katoaapps.openminilaunch.ui.magic.communication.ManualMessageRouteChoices
import com.katoaapps.openminilaunch.ui.magic.communication.NewMessageChooserDialog
import com.katoaapps.openminilaunch.ui.onboarding.FileSearchScopeDialog
import com.katoaapps.openminilaunch.ui.settings.AiProviderPickerDialog
import com.katoaapps.openminilaunch.ui.settings.AppPickerDialog
import com.katoaapps.openminilaunch.ui.settings.AssistantDisclosureDialog

@Composable
internal fun MagicDraftDialogHost(
    showNoteDelete: Boolean,
    showMessageDiscard: Boolean,
    showCommandDiscard: Boolean,
    showFileScopeChoice: Boolean,
    showSmsAssistantDisclosure: Boolean,
    onDeleteNote: () -> Unit,
    onKeepNote: () -> Unit,
    onDiscardMessage: () -> Unit,
    onKeepMessage: () -> Unit,
    onDiscardCommand: () -> Unit,
    onKeepCommand: () -> Unit,
    onChooseFolder: () -> Unit,
    onSkipFolder: () -> Unit,
    onAssistantContinue: () -> Unit,
    onAssistantDismiss: () -> Unit,
) {
    if (showNoteDelete) {
        MagicDiscardDialog(
            title = stringResource(R.string.delete_note_draft_title),
            description = stringResource(R.string.delete_note_draft_description),
            confirmLabel = stringResource(R.string.delete),
            onConfirm = onDeleteNote,
            onDismiss = onKeepNote,
        )
    }
    if (showMessageDiscard) {
        MagicDiscardDialog(
            title = stringResource(R.string.discard_message_draft_title),
            description = stringResource(R.string.discard_message_draft_description),
            confirmLabel = stringResource(R.string.discard),
            onConfirm = onDiscardMessage,
            onDismiss = onKeepMessage,
        )
    }
    if (showCommandDiscard) {
        MagicDiscardDialog(
            title = stringResource(R.string.discard_magic_input_title),
            description = stringResource(R.string.discard_magic_input_description),
            confirmLabel = stringResource(R.string.discard),
            onConfirm = onDiscardCommand,
            onDismiss = onKeepCommand,
        )
    }
    if (showFileScopeChoice) {
        FileSearchScopeDialog(onChooseFolder = onChooseFolder, onSkip = onSkipFolder)
    }
    if (showSmsAssistantDisclosure) {
        AssistantDisclosureDialog(
            active = false,
            onContinue = onAssistantContinue,
            onDismiss = onAssistantDismiss,
        )
    }
}

@Composable
internal fun MagicPickerDialogHost(
    messageDraft: MessageDraft?,
    automaticRouteCandidates: List<SmartComposeRouteCandidate>?,
    automaticClientChoices: List<FavoriteMessagingClient>?,
    messagingOptions: List<MessagingProviderOption>,
    messagingOptionsLoaded: Boolean,
    manualSmartComposeRoutes: ManualMessageRouteChoices,
    manualSmartComposeRoutesLoading: Boolean,
    messagingSubmissionInFlight: Boolean,
    messagingRecoveryMessage: String?,
    preferredMessagingPackage: String?,
    showAiPicker: Boolean,
    showAllAiApps: Boolean,
    aiProviders: List<AiProviderOption>,
    aiProvidersLoaded: Boolean,
    allAiApps: List<LaunchableApp>,
    allAiAppsLoaded: Boolean,
    preferredAiPackage: String?,
    onMessagingProvider: (MessageDraft, MessagingProviderOption) -> Unit,
    onManualMessagingClient: (MessageDraft, FavoriteMessagingClient) -> Unit,
    onManualSmartComposeRoute: (MessageDraft, SmartComposeRouteCandidate) -> Unit,
    onMessagingDraftChange: (MessageDraft) -> Unit,
    onInstallMessagingProvider: (MessagingProviderOption) -> Unit,
    onSeeAllMessagingApps: (MessageDraft) -> Unit,
    onDismissMessaging: () -> Unit,
    automaticRouteAppLabel: (String) -> String,
    automaticRouteAppIcon: (String) -> android.graphics.drawable.Drawable?,
    automaticRouteIsWorkProfile: (SmartComposeRouteCandidate) -> Boolean,
    automaticRouteFallbackTitle: String?,
    onAutomaticRoute: (SmartComposeRouteCandidate) -> Unit,
    onDismissAutomaticRoutes: () -> Unit,
    onAutomaticClient: (FavoriteMessagingClient) -> Unit,
    onDismissAutomaticClients: () -> Unit,
    onSeeAllAiApps: () -> Unit,
    onAiProvider: (AiProviderOption) -> Unit,
    onInstallAiProvider: (AiProviderOption) -> Unit,
    onDismissCuratedAi: () -> Unit,
    onAllAiApp: (LaunchableApp) -> Unit,
    onDismissAllAi: () -> Unit,
) {
    automaticClientChoices?.let { clients ->
        AutomaticMessagingClientChoiceDialog(
            clients = clients,
            appLabel = automaticRouteAppLabel,
            appIcon = automaticRouteAppIcon,
            onSelect = onAutomaticClient,
            onDismiss = onDismissAutomaticClients,
        )
    }
    automaticRouteCandidates?.let { candidates ->
        AutomaticMessageRouteChoiceDialog(
            candidates = candidates,
            fallbackTitle = automaticRouteFallbackTitle.orEmpty(),
            submitting = messagingSubmissionInFlight,
            appLabel = automaticRouteAppLabel,
            appIcon = automaticRouteAppIcon,
            isWorkProfile = automaticRouteIsWorkProfile,
            onSelect = onAutomaticRoute,
            onDismiss = onDismissAutomaticRoutes,
        )
    }
    messageDraft?.let { draft ->
        val initialProviderId = when {
            draft.providerRouteOverridden && draft.conversationPackage == null ->
                MessagingProviderCatalog.SYSTEM_DEFAULT_PROVIDER_ID
            draft.conversationPackage != null -> MessagingProviderCatalog.providerForPackage(
                draft.conversationPackage,
            )?.id
            else -> MessagingProviderCatalog.providerForPackage(preferredMessagingPackage)?.id
        } ?: MessagingProviderCatalog.SYSTEM_DEFAULT_PROVIDER_ID
        NewMessageChooserDialog(
            draft = draft,
            options = messagingOptions,
            loading = !messagingOptionsLoaded,
            initialProviderId = initialProviderId,
            linkedClients = manualSmartComposeRoutes.linkedClients,
            preferredClientKey = manualSmartComposeRoutes.preferredClientKey,
            smartComposeCandidates = manualSmartComposeRoutes.candidates,
            preferredSmartComposeRouteId = manualSmartComposeRoutes.preferredRouteId?.value,
            smartComposeRoutesLoading = manualSmartComposeRoutesLoading,
            submitting = messagingSubmissionInFlight,
            recoveryMessage = messagingRecoveryMessage,
            smartComposeAppLabel = automaticRouteAppLabel,
            smartComposeAppIcon = automaticRouteAppIcon,
            smartComposeIsWorkProfile = automaticRouteIsWorkProfile,
            onMessageChange = onMessagingDraftChange,
            onProvider = onMessagingProvider,
            onLinkedClient = onManualMessagingClient,
            onSmartComposeRoute = onManualSmartComposeRoute,
            onInstall = onInstallMessagingProvider,
            onSeeAllApps = onSeeAllMessagingApps,
            onDismiss = onDismissMessaging,
        )
    }
    if (showAiPicker) {
        AiProviderPickerDialog(
            title = stringResource(R.string.choose_ai_app),
            options = aiProviders,
            selectedPackage = preferredAiPackage,
            loading = !aiProvidersLoaded,
            showUnavailable = true,
            onProvider = onAiProvider,
            onInstall = onInstallAiProvider,
            onSeeAllApps = onSeeAllAiApps,
            onDismiss = onDismissCuratedAi,
        )
    }
    if (showAllAiApps) {
        AppPickerDialog(
            title = stringResource(R.string.other_compatible_apps),
            apps = allAiApps,
            selected = setOfNotNull(preferredAiPackage),
            loading = !allAiAppsLoaded,
            emptyMessage = stringResource(R.string.no_other_text_apps),
            onApp = onAllAiApp,
            onDismiss = onDismissAllAi,
        )
    }
}

@Composable
internal fun MagicCommunicationDialogHost(
    callRecipient: CommunicationRecipient?,
    callAutomatically: Boolean,
    smsDraft: MessageDraft?,
    assistantActive: Boolean,
    smsSending: Boolean,
    onCallNow: (CommunicationRecipient) -> Unit,
    onChooseCallingApp: (CommunicationRecipient) -> Unit,
    onDismissCall: () -> Unit,
    onSendSms: (MessageDraft) -> Unit,
    onChooseMessagingApp: (MessageDraft) -> Unit,
    onDismissSms: () -> Unit,
) {
    callRecipient?.let { recipient ->
        CallConfirmationDialog(
            recipient = recipient,
            callAutomatically = callAutomatically,
            onCallNow = { onCallNow(recipient) },
            onChooseCallingApp = { onChooseCallingApp(recipient) },
            onDismiss = onDismissCall,
        )
    }
    smsDraft?.let { draft ->
        DirectSmsConfirmationDialog(
            draft = draft,
            assistantActive = assistantActive,
            sending = smsSending,
            onSend = { onSendSms(draft) },
            onChooseMessagingApp = { onChooseMessagingApp(draft) },
            onDismiss = onDismissSms,
        )
    }
}

internal data class MessagingOptionsLoadState(
    val options: List<MessagingProviderOption> = emptyList(),
    val loaded: Boolean = false,
)

internal data class ManualMessageRoutesLoadState(
    val choices: ManualMessageRouteChoices = ManualMessageRouteChoices(),
    val loading: Boolean = false,
)
