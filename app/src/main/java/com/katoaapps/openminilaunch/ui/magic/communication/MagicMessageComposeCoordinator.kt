package com.katoaapps.openminilaunch.ui.magic.communication

import android.content.Context
import android.widget.Toast
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.data.LauncherStore
import com.katoaapps.openminilaunch.features.conversations.ConversationNotificationStore
import com.katoaapps.openminilaunch.features.messaging.ConversationShortcutDraft
import com.katoaapps.openminilaunch.features.messaging.ConversationShortcutDraftHandoffResult
import com.katoaapps.openminilaunch.features.messaging.MessageDraft
import com.katoaapps.openminilaunch.features.messaging.MessagingProviderOption
import com.katoaapps.openminilaunch.features.messaging.MessagingSendRoute
import com.katoaapps.openminilaunch.features.messaging.PreferredMessageDraftResult
import com.katoaapps.openminilaunch.features.messaging.messagingSendRoute
import com.katoaapps.openminilaunch.features.messaging.resolvedMessageSendRoute
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRouteCandidate
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRouteDispatchResult
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreference
import com.katoaapps.openminilaunch.model.FavoriteMessagingClient
import com.katoaapps.openminilaunch.platform.DeviceActions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** UI operations that remain owned by the Magic Box host rather than message routing. */
internal interface MagicMessageComposeHost {
    fun refocus()
    fun prepareForChoice()
    fun hideKeyboard()
    fun collapseForDialog()
    fun requestDirectSms(draft: MessageDraft)
    fun prepareForHandoff()
}

/**
 * Coordinates one Magic Box message attempt above [SmartComposeController].
 *
 * The lower controller continues to own exact route resolution and dispatch tokens. This class
 * owns the user-visible state transitions and provider fallbacks that previously lived as local
 * functions inside the main Magic Box composable.
 */
internal class MagicMessageComposeCoordinator(
    private val context: Context,
    private val store: LauncherStore,
    private val actions: DeviceActions,
    private val routeController: SmartComposeController,
    private val state: MagicMessageComposeState,
    private val scope: CoroutineScope,
) {
    val providerPrompt: MagicMessageComposeSession.ProviderPrompt?
        get() = state.providerPrompt

    val routeChoice: PendingAutomaticMessageRouteChoice?
        get() = state.routeChoice

    val clientChoice: AutomaticMessageRouteStartResult.NeedsClientChoice?
        get() = state.clientChoice

    val handoffConfirmation: MessageHandoffConfirmation?
        get() = state.handoffConfirmation

    val submissionInFlight: Boolean
        get() = state.submissionInFlight

    fun reset() {
        state.reset()
        routeController.reset()
    }

    fun chooseMessagingApp(draft: MessageDraft, host: MagicMessageComposeHost) {
        val opened = actions.chooseMessagingApp(draft.body)
        if (!opened) {
            Toast.makeText(
                context,
                context.getString(R.string.no_compatible_messaging_app),
                Toast.LENGTH_LONG,
            ).show()
            host.refocus()
        }
    }

    fun openMessagingProvider(
        draft: MessageDraft,
        providerPackage: String?,
        host: MagicMessageComposeHost,
    ): PreferredMessageDraftResult {
        val providerLabel = providerPackage?.let(actions::appLabel)
            ?: context.getString(R.string.system_messages)
        val result = actions.openPreferredMessageDraft(
            draft.recipient,
            draft.body,
            providerPackage,
        )
        when (result) {
            PreferredMessageDraftResult.OPENED -> Unit
            PreferredMessageDraftResult.OPENED_WITH_RECIPIENT_PICKER -> Toast.makeText(
                context,
                context.getString(
                    R.string.choose_recipient_in_preferred_app,
                    draft.recipient.displayName,
                ),
                Toast.LENGTH_LONG,
            ).show()
            PreferredMessageDraftResult.FALLBACK_OPENED -> Toast.makeText(
                context,
                context.getString(
                    R.string.smart_compose_provider_fallback_opened,
                    providerLabel,
                ),
                Toast.LENGTH_LONG,
            ).show()
            PreferredMessageDraftResult.FAILED -> Unit
        }
        if (result == PreferredMessageDraftResult.FAILED) host.refocus()
        return result
    }

    fun showMessagingChooser(
        draft: MessageDraft,
        host: MagicMessageComposeHost,
        recoveryMessage: String? = null,
        suppressedRouteIds: Set<String> = emptySet(),
    ) {
        routeController.cancelChoice()
        state.showProviderChoice(
            draft = draft,
            recoveryMessage = recoveryMessage,
            suppressedRouteIds = suppressedRouteIds,
        )
        host.prepareForChoice()
    }

    fun confirmHandoff(
        providerLabel: String,
        destinationLabel: String,
        providerPackage: String?,
        host: MagicMessageComposeHost,
        sourceNotificationKey: String? = null,
        sentAsSms: Boolean,
    ) {
        host.prepareForHandoff()
        state.confirmHandoff(
            providerLabel = providerLabel,
            destinationLabel = destinationLabel,
            providerPackage = providerPackage,
            sourceNotificationKey = sourceNotificationKey,
            sentAsSms = sentAsSms,
        )
    }

    fun finishHandoff(openProvider: Boolean, onSessionComplete: () -> Unit) {
        val confirmation = state.consumeHandoff() ?: return
        if (openProvider) {
            val openedConversation = confirmation.sourceNotificationKey
                ?.let { key ->
                    ConversationNotificationStore.retainedNotifications
                        .firstOrNull { notification -> notification.key == key }
                }
                ?.let { notification ->
                    ConversationNotificationStore.openConversation(context, notification)
                } == true
            if (!openedConversation) {
                confirmation.providerPackage?.let(actions::launchPackage)
            }
        }
        onSessionComplete()
    }

    fun useExistingAddressMessageFlow(
        draft: MessageDraft,
        host: MagicMessageComposeHost,
    ) {
        val fallbackRoute = if (
            draft.conversationPackage != null || draft.providerRouteOverridden
        ) {
            MessagingSendRoute.PREFERRED_DRAFT
        } else {
            messagingSendRoute(
                sendAutomatically = store.sendMessagesAutomatically,
                preferredPackage = store.preferredMessagingPackage,
            )
        }
        when (
            resolvedMessageSendRoute(
                recipient = draft.recipient,
                selectedConversationPackage = draft.conversationPackage,
                defaultSmsPackage = actions.defaultMessagingPackage(),
                sendAutomatically = store.sendMessagesAutomatically,
                preferredPackage = store.preferredMessagingPackage,
                fallbackRoute = fallbackRoute,
            )
        ) {
            MessagingSendRoute.DIRECT_SMS -> {
                host.collapseForDialog()
                host.requestDirectSms(draft)
            }
            MessagingSendRoute.PREFERRED_DRAFT -> {
                host.hideKeyboard()
                val providerPackage = if (draft.providerRouteOverridden) {
                    draft.conversationPackage
                } else {
                    draft.conversationPackage ?: store.preferredMessagingPackage
                }
                if (
                    draft.conversationUserSerial != null &&
                    draft.conversationUserSerial != actions.personalUserSerial()
                ) {
                    showMessagingChooser(
                        draft = draft,
                        host = host,
                        recoveryMessage = context.getString(
                            R.string.smart_compose_provider_unavailable,
                            providerPackage?.let(actions::appLabel)
                                ?: context.getString(R.string.system_messages),
                        ),
                    )
                    return
                }
                val result = openMessagingProvider(draft, providerPackage, host)
                if (result == PreferredMessageDraftResult.FAILED) {
                    showMessagingChooser(
                        draft = draft,
                        host = host,
                        recoveryMessage = context.getString(
                            R.string.smart_compose_provider_unavailable,
                            providerPackage?.let(actions::appLabel)
                                ?: context.getString(R.string.system_messages),
                        ),
                    )
                } else {
                    state.reset()
                }
            }
            MessagingSendRoute.PROVIDER_PICKER -> showMessagingChooser(draft, host)
        }
    }

    fun useConversationShortcutDraft(
        draft: ConversationShortcutDraft,
        host: MagicMessageComposeHost,
    ): Boolean = when (handleRecentConversationDraftSend(draft, actions)) {
        ConversationShortcutDraftHandoffResult.EXACT_DRAFT_OPENED -> {
            state.reset()
            true
        }
        ConversationShortcutDraftHandoffResult.ADDRESS_DRAFT_REQUIRED -> {
            if (draft.shortcut.isWorkProfile) {
                Toast.makeText(
                    context,
                    context.getString(R.string.conversation_draft_unavailable_text_kept),
                    Toast.LENGTH_LONG,
                ).show()
                state.reset()
                host.refocus()
                false
            } else {
                useExistingAddressMessageFlow(
                    MessageDraft(
                        recipient = checkNotNull(draft.fallbackRecipient),
                        body = draft.body,
                        conversationPackage = draft.shortcut.packageName,
                        providerRouteOverridden = true,
                    ),
                    host,
                )
                true
            }
        }
        ConversationShortcutDraftHandoffResult.RECIPIENT_PICKER_OPENED -> {
            Toast.makeText(
                context,
                context.getString(
                    R.string.choose_recipient_in_preferred_app,
                    draft.shortcut.label,
                ),
                Toast.LENGTH_LONG,
            ).show()
            state.reset()
            true
        }
        ConversationShortcutDraftHandoffResult.UNAVAILABLE -> {
            Toast.makeText(
                context,
                context.getString(R.string.conversation_draft_unavailable_text_kept),
                Toast.LENGTH_LONG,
            ).show()
            state.reset()
            host.refocus()
            false
        }
    }

    fun beginManualConversationDraft(
        draft: ConversationShortcutDraft,
        host: MagicMessageComposeHost,
    ) {
        if (!state.startDispatch()) return
        useConversationShortcutDraft(draft, host)
        state.finishDispatch()
    }

    fun beginInlineReply(): Boolean = state.startDispatch()

    fun finishInlineReply() {
        state.finishDispatch()
    }

    fun beginAutomaticMessage(
        attempt: AutomaticMessageAttempt,
        host: MagicMessageComposeHost,
    ) {
        if (!state.startDispatch()) return
        scope.launch {
            when (
                val result = withContext(Dispatchers.IO) {
                    routeController.resolve(
                        attempt = attempt,
                        launcherPreferredPackage = store.preferredMessagingPackage,
                    )
                }
            ) {
                is AutomaticMessageRouteStartResult.Ready ->
                    dispatchSmartCompose(result.pending, result.candidate, host)
                is AutomaticMessageRouteStartResult.NeedsChoice -> {
                    state.showRouteChoice(result.pending)
                    host.prepareForChoice()
                }
                is AutomaticMessageRouteStartResult.NeedsClientChoice -> {
                    state.showClientChoice(result)
                    host.prepareForChoice()
                }
                is AutomaticMessageRouteStartResult.UseFallback -> {
                    if (!showAutomaticMessageRecovery(result, host)) {
                        useExistingMessageFlow(
                            attempt = result.attempt,
                            host = host,
                            resolvedPreference = result.resolvedPreference,
                        )
                    }
                }
                AutomaticMessageRouteStartResult.Abandoned -> state.finishDispatch()
                AutomaticMessageRouteStartResult.AlreadyInFlight -> Unit
            }
        }
    }

    fun dispatchManualSmartCompose(
        draft: MessageDraft,
        candidate: SmartComposeRouteCandidate,
        host: MagicMessageComposeHost,
    ) {
        val attempt = AutomaticMessageAttempt.Address(draft)
        if (!state.startDispatch(retainCurrentPrompt = true)) return
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                routeController.dispatchManual(attempt, candidate)
            }
            handleSmartComposeDispatchResult(attempt, result, host)
        }
    }

    fun selectProvider(
        draft: MessageDraft,
        option: MessagingProviderOption,
        host: MagicMessageComposeHost,
    ) {
        if (!state.startDispatch(retainCurrentPrompt = true)) return
        val result = openMessagingProvider(
            draft = draft,
            providerPackage = if (option.systemDefault) null else option.preferencePackageName,
            host = host,
        )
        if (result == PreferredMessageDraftResult.FAILED) {
            state.showProviderChoice(
                draft = draft,
                recoveryMessage = context.getString(
                    R.string.smart_compose_provider_unavailable,
                    option.label,
                ),
            )
        } else {
            state.reset()
        }
    }

    fun selectManualClient(
        draft: MessageDraft,
        client: FavoriteMessagingClient,
        host: MagicMessageComposeHost,
    ) {
        if (!state.startDispatch()) return
        when (client) {
            is FavoriteMessagingClient.App -> useExistingAddressMessageFlow(
                draft.copy(
                    conversationPackage = client.packageName,
                    providerRouteOverridden = true,
                    conversationUserSerial = client.userSerial,
                ),
                host,
            )
            is FavoriteMessagingClient.Shortcut -> {
                val handedOff = useConversationShortcutDraft(
                    ConversationShortcutDraft(
                        shortcut = client.toLauncherTarget(),
                        body = draft.body,
                        fallbackRecipient = draft.recipient,
                    ),
                    host,
                )
                if (!handedOff) state.showProviderChoice(draft)
            }
        }
        state.finishDispatch()
    }

    fun seeAllMessagingApps(draft: MessageDraft, host: MagicMessageComposeHost) {
        if (!state.startDispatch()) return
        state.reset()
        chooseMessagingApp(draft, host)
    }

    fun dismissProviderChoice(host: MagicMessageComposeHost) {
        state.reset()
        host.refocus()
    }

    fun updateProviderDraft(draft: MessageDraft) {
        state.updateProviderDraft(draft)
    }

    fun selectAutomaticRoute(
        candidate: SmartComposeRouteCandidate,
        host: MagicMessageComposeHost,
    ) {
        val pending = state.routeChoice ?: return
        if (!state.startDispatch(retainCurrentPrompt = true)) return
        scope.launch { dispatchSmartCompose(pending, candidate, host) }
    }

    fun dismissAutomaticRoutes(host: MagicMessageComposeHost) {
        state.reset()
        routeController.cancelChoice()
        host.refocus()
    }

    fun selectAutomaticClient(
        client: FavoriteMessagingClient,
        host: MagicMessageComposeHost,
    ) {
        val pending = state.clientChoice ?: return
        state.reset()
        beginAutomaticMessage(pending.attempt.forClient(client), host)
    }

    fun dismissAutomaticClients(host: MagicMessageComposeHost) {
        state.reset()
        routeController.cancelChoice()
        host.refocus()
    }

    private fun useExistingMessageFlow(
        attempt: AutomaticMessageAttempt,
        host: MagicMessageComposeHost,
        providerPackageOverride: String? = null,
        resolvedPreference: SmartComposeRoutePreference? = null,
    ) {
        state.reset()
        routeController.cancelChoice()
        when (attempt) {
            is AutomaticMessageAttempt.Address -> when (
                val fallback = automaticAddressMessageFallback(
                    draft = attempt.draft,
                    providerPackageOverride = providerPackageOverride,
                    resolvedPreference = resolvedPreference,
                    allowDirectSms = allowsDirectCarrierSms(
                        resolvedPreference = resolvedPreference,
                        defaultSmsPackage = actions.defaultMessagingPackage(),
                        personalUserSerial = actions.personalUserSerial(),
                        sendAutomatically = store.sendMessagesAutomatically,
                    ),
                )
            ) {
                AutomaticAddressMessageFallback.DirectSystemMessage -> {
                    host.collapseForDialog()
                    host.requestDirectSms(attempt.draft)
                }
                is AutomaticAddressMessageFallback.ProviderDraft ->
                    useExistingAddressMessageFlow(fallback.draft, host)
            }
            is AutomaticMessageAttempt.Conversation ->
                useConversationShortcutDraft(attempt.draft, host)
        }
    }

    private fun showAutomaticMessageRecovery(
        result: AutomaticMessageRouteStartResult.UseFallback,
        host: MagicMessageComposeHost,
    ): Boolean {
        val addressAttempt = result.attempt as? AutomaticMessageAttempt.Address ?: return false
        if (!shouldShowAutomaticMessageRecovery(
                reason = result.reason,
                draft = addressAttempt.draft,
                resolvedPreference = result.resolvedPreference,
                defaultSmsPackage = actions.defaultMessagingPackage(),
                personalUserSerial = actions.personalUserSerial(),
                sendAutomatically = store.sendMessagesAutomatically,
            )
        ) {
            return false
        }
        val providerLabel = when (val preference = result.resolvedPreference) {
            SmartComposeRoutePreference.SystemMessages ->
                context.getString(R.string.system_messages)
            is SmartComposeRoutePreference.Integration ->
                actions.appLabel(preference.target.packageName)
            SmartComposeRoutePreference.Inherit, null ->
                store.preferredMessagingPackage
                    ?.let(actions::appLabel)
                    ?: context.getString(R.string.system_messages)
        }
        val message = when (result.reason) {
            AutomaticMessageRouteFallbackReason.NO_SAVED_ROUTE -> return false
            AutomaticMessageRouteFallbackReason.SAVED_ROUTE_UNAVAILABLE,
            AutomaticMessageRouteFallbackReason.ROUTE_LOOKUP_FAILED,
            -> context.getString(R.string.smart_compose_continue_ready, providerLabel)
            AutomaticMessageRouteFallbackReason.INDISTINGUISHABLE_ROUTES ->
                context.getString(R.string.smart_compose_choose_safe_destination)
            AutomaticMessageRouteFallbackReason.PERMISSION_UNAVAILABLE ->
                context.getString(R.string.smart_compose_temporarily_unavailable)
            AutomaticMessageRouteFallbackReason.INVALID_RECIPIENT ->
                context.getString(R.string.smart_compose_choose_safe_destination)
        }
        val chooserDraft = when (
            val fallback = automaticAddressMessageFallback(
                draft = addressAttempt.draft,
                providerPackageOverride = null,
                resolvedPreference = result.resolvedPreference,
                allowDirectSms = allowsDirectCarrierSms(
                    resolvedPreference = result.resolvedPreference,
                    defaultSmsPackage = actions.defaultMessagingPackage(),
                    personalUserSerial = actions.personalUserSerial(),
                    sendAutomatically = store.sendMessagesAutomatically,
                ),
            )
        ) {
            AutomaticAddressMessageFallback.DirectSystemMessage -> addressAttempt.draft.copy(
                conversationPackage = null,
                providerRouteOverridden = true,
            )
            is AutomaticAddressMessageFallback.ProviderDraft -> fallback.draft
        }
        showMessagingChooser(chooserDraft, host, recoveryMessage = message)
        return true
    }

    private fun showSmartComposeDispatchRecovery(
        attempt: AutomaticMessageAttempt,
        candidate: SmartComposeRouteCandidate,
        host: MagicMessageComposeHost,
    ): Boolean {
        val addressAttempt = attempt as? AutomaticMessageAttempt.Address ?: return false
        val providerPackage = candidate.key.packageName
        showMessagingChooser(
            draft = addressAttempt.draft.copy(
                conversationPackage = providerPackage,
                providerRouteOverridden = true,
                conversationUserSerial = candidate.key.userSerial,
            ),
            host = host,
            recoveryMessage = context.getString(
                R.string.smart_compose_continue_ready,
                actions.appLabel(providerPackage),
            ),
            suppressedRouteIds = setOf(candidate.routeId.value),
        )
        return true
    }

    private fun handleSmartComposeDispatchResult(
        attempt: AutomaticMessageAttempt,
        result: SmartComposeRouteDispatchResult,
        host: MagicMessageComposeHost,
    ) {
        when (result) {
            is SmartComposeRouteDispatchResult.HandedOff -> confirmHandoff(
                providerLabel = actions.appLabel(result.candidate.key.packageName),
                destinationLabel = attempt.recipientLabel,
                providerPackage = result.candidate.key.packageName,
                sourceNotificationKey = result.candidate.sourceNotificationKey,
                sentAsSms = false,
                host = host,
            )
            is SmartComposeRouteDispatchResult.HandleChanged -> {
                state.finishDispatch()
                if (!showSmartComposeDispatchRecovery(attempt, result.candidate, host)) {
                    useExistingMessageFlow(
                        attempt = attempt,
                        host = host,
                        providerPackageOverride = result.candidate.key.packageName,
                    )
                }
            }
            is SmartComposeRouteDispatchResult.ReplyActionFailed -> {
                state.finishDispatch()
                if (!showSmartComposeDispatchRecovery(attempt, result.candidate, host)) {
                    useExistingMessageFlow(
                        attempt = attempt,
                        host = host,
                        providerPackageOverride = result.candidate.key.packageName,
                    )
                }
            }
            SmartComposeRouteDispatchResult.InvalidMessage,
            SmartComposeRouteDispatchResult.DuplicateSuppressed,
            -> {
                state.restoreProviderPromptAfterDispatch()
                routeController.cancelChoice()
                host.refocus()
            }
        }
    }

    private suspend fun dispatchSmartCompose(
        pending: PendingAutomaticMessageRouteChoice,
        candidate: SmartComposeRouteCandidate,
        host: MagicMessageComposeHost,
    ) {
        val result = withContext(Dispatchers.IO) {
            routeController.dispatch(pending = pending, candidate = candidate)
        }
        handleSmartComposeDispatchResult(pending.attempt, result, host)
    }
}
