package com.katoaapps.openminilaunch.ui.magic.communication

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.features.messaging.MessageDraft
import com.katoaapps.openminilaunch.platform.DirectSmsSentResult
import com.katoaapps.openminilaunch.platform.DirectSmsResult
import com.katoaapps.openminilaunch.features.messaging.PreferredMessageDraftResult
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.platform.isPermanentlyDenied
import com.katoaapps.openminilaunch.platform.supportsDirectSms

@Stable
internal class MagicSmsFlow internal constructor() {
    var draftToConfirm by mutableStateOf<MessageDraft?>(null)
        internal set
    var assistantDisclosureVisible by mutableStateOf(false)
        internal set
    var sending by mutableStateOf(false)
        internal set

    internal var pendingPermissionDraft: MessageDraft? = null
    internal var pendingAssistantDraft: MessageDraft? = null
    internal var requestDirectAction: (MessageDraft) -> Unit = {}
    internal var continueAssistantAction: () -> Unit = {}
    internal var dismissAssistantAction: () -> Unit = {}

    fun requestDirect(draft: MessageDraft) = requestDirectAction(draft)

    fun confirmDraft() {
        draftToConfirm?.let { draft ->
            draftToConfirm = null
            requestDirect(draft)
        }
    }

    fun chooseMessagingApp(onDraft: (MessageDraft) -> Unit) {
        draftToConfirm?.let { draft ->
            draftToConfirm = null
            sending = false
            onDraft(draft)
        }
    }

    fun dismissDraft(onSessionComplete: () -> Unit) {
        draftToConfirm = null
        sending = false
        onSessionComplete()
    }

    fun continueAssistantSelection() = continueAssistantAction()

    fun dismissAssistantDisclosure() = dismissAssistantAction()
}

/** Owns the direct-SMS permission and Assistant-role handoff state machine. */
@Composable
internal fun rememberMagicSmsFlow(
    actions: DeviceActions,
    onSessionComplete: () -> Unit,
    onHandedOff: (MessageDraft) -> Unit,
): MagicSmsFlow {
    val context = LocalContext.current
    val currentOnSessionComplete by rememberUpdatedState(onSessionComplete)
    val currentOnHandedOff by rememberUpdatedState(onHandedOff)
    val flow = remember { MagicSmsFlow() }

    fun completeSmsAttempt(draft: MessageDraft) {
        fun openComposerFallback(message: String) {
            val result = actions.openPreferredMessageDraft(
                draft.recipient,
                draft.body,
                preferredPackage = null,
            )
            Toast.makeText(
                context,
                if (result != PreferredMessageDraftResult.FAILED) {
                    message
                } else {
                    context.getString(R.string.sms_no_compatible_fallback)
                },
                Toast.LENGTH_LONG,
            ).show()
        }

        when (
            actions.sendSmsDirect(draft.recipient.address, draft.body) { sentResult ->
                when (sentResult) {
                    DirectSmsSentResult.SENT -> {
                        flow.sending = false
                        currentOnHandedOff(draft)
                    }
                    DirectSmsSentResult.FAILED -> {
                        flow.sending = false
                        openComposerFallback(context.getString(R.string.direct_sms_unavailable))
                        currentOnSessionComplete()
                    }
                    DirectSmsSentResult.UNCONFIRMED -> {
                        flow.sending = false
                        Toast.makeText(
                            context,
                            context.getString(R.string.direct_sms_unconfirmed),
                            Toast.LENGTH_LONG,
                        ).show()
                        currentOnSessionComplete()
                    }
                }
            }
        ) {
            DirectSmsResult.SUBMITTED -> {
                // The platform accepted the request. Keep the send locked until Android reports
                // the sent-result; submission alone is not proof that an SMS was sent.
            }
            DirectSmsResult.NO_DEFAULT_SUBSCRIPTION -> {
                flow.sending = false
                openComposerFallback(context.getString(R.string.choose_sim_in_messaging_app))
                currentOnSessionComplete()
            }
            DirectSmsResult.NOT_AUTHORIZED,
            DirectSmsResult.UNSUPPORTED,
            DirectSmsResult.FAILED,
            -> {
                flow.sending = false
                openComposerFallback(context.getString(R.string.direct_sms_unavailable))
                currentOnSessionComplete()
            }
        }
    }

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val draft = flow.pendingPermissionDraft
        flow.pendingPermissionDraft = null
        if (granted && draft != null) {
            completeSmsAttempt(draft)
        } else {
            flow.sending = false
            if (!granted && isPermanentlyDenied(context, Manifest.permission.SEND_SMS)) {
                actions.openAppPermissionSettings()
            }
            currentOnSessionComplete()
        }
    }
    val assistantSettingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        val draft = flow.pendingAssistantDraft
        flow.pendingAssistantDraft = null
        if (draft != null && actions.isAssistantRoleHeld()) {
            if (
                ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) ==
                PackageManager.PERMISSION_GRANTED
            ) {
                completeSmsAttempt(draft)
            } else {
                flow.pendingPermissionDraft = draft
                smsPermissionLauncher.launch(Manifest.permission.SEND_SMS)
            }
        } else if (draft != null) {
            flow.sending = false
            flow.draftToConfirm = draft
            Toast.makeText(
                context,
                context.getString(R.string.choose_assistant_for_sms),
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    flow.requestDirectAction = requestDirectAction@{ draft ->
        if (!flow.sending) {
            flow.sending = true
        } else {
            return@requestDirectAction
        }
        when {
            !supportsDirectSms(context) -> completeSmsAttempt(draft)
            !actions.isAssistantRoleHeld() -> {
                flow.pendingAssistantDraft = draft
                flow.assistantDisclosureVisible = true
            }
            ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) ==
                PackageManager.PERMISSION_GRANTED -> completeSmsAttempt(draft)
            else -> {
                flow.pendingPermissionDraft = draft
                smsPermissionLauncher.launch(Manifest.permission.SEND_SMS)
            }
        }
    }
    flow.continueAssistantAction = {
        flow.assistantDisclosureVisible = false
        assistantSettingsLauncher.launch(actions.assistantRoleSelectionIntent())
    }
    flow.dismissAssistantAction = {
        flow.assistantDisclosureVisible = false
        flow.pendingAssistantDraft?.let { draft ->
            flow.pendingAssistantDraft = null
            flow.sending = false
            flow.draftToConfirm = draft
        } ?: run {
            flow.sending = false
            currentOnSessionComplete()
        }
    }
    return flow
}
