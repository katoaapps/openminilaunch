package com.katoaapps.openminilaunch.ui.magic.communication

import android.content.Context
import android.provider.Telephony
import android.widget.Toast
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.features.apps.launcherDiscoveryLabel
import com.katoaapps.openminilaunch.features.messaging.ConversationShortcutDraft
import com.katoaapps.openminilaunch.features.messaging.ConversationShortcutDraftHandoffResult
import com.katoaapps.openminilaunch.features.messaging.MessagingProviderCatalog
import com.katoaapps.openminilaunch.features.messaging.RecentConversationSelection
import com.katoaapps.openminilaunch.features.messaging.resolveRecentConversationSelection
import com.katoaapps.openminilaunch.model.ContactResult
import com.katoaapps.openminilaunch.model.LauncherShortcutTarget
import com.katoaapps.openminilaunch.platform.DeviceActions

/** Applies a recent-conversation tap without leaking its branching rules into MagicBox. */
internal fun handleRecentConversationTap(
    context: Context,
    shortcut: LauncherShortcutTarget,
    canSearchContacts: Boolean,
    actions: DeviceActions,
    onShortcutDraft: (LauncherShortcutTarget) -> Unit,
    onDraftRecipient: (ContactResult, String) -> Unit,
    onDirectOpen: () -> Unit,
) {
    if (
        shouldPreserveIntegratedConversationShortcut(
            packageName = shortcut.packageName,
            defaultSmsPackage = Telephony.Sms.getDefaultSmsPackage(context),
        )
    ) {
        // Preserve exact provider/profile/shortcut identity for notification-route resolution.
        // Provider draft capability is a later fallback concern, not a reason to discard identity.
        onShortcutDraft(shortcut)
        return
    }
    when (val selection = resolveRecentConversationSelection(
        shortcut = shortcut,
        canSearchContacts = canSearchContacts,
        canDraftToShortcut = actions::canDraftToConversationShortcut,
        canAddressDraft = actions::canAddressConversationDraft,
        searchContacts = { actions.searchContacts(it) },
    )) {
        is RecentConversationSelection.ShortcutDraft -> onShortcutDraft(selection.shortcut)
        is RecentConversationSelection.DraftRecipient -> onDraftRecipient(
            selection.contact,
            selection.packageName,
        )
        is RecentConversationSelection.DirectOpen -> {
            if (actions.launchLauncherTarget(selection.shortcut)) {
                onDirectOpen()
            } else {
                val displayLabel = launcherDiscoveryLabel(selection.shortcut, actions::appLabel)
                Toast.makeText(
                    context,
                    context.getString(R.string.launcher_app_unavailable, displayLabel),
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }
}

internal fun shouldPreserveIntegratedConversationShortcut(
    packageName: String,
    defaultSmsPackage: String?,
): Boolean = MessagingProviderCatalog.providerForPackage(packageName) != null ||
    packageName == defaultSmsPackage

/** Reports whether the provider accepted both the exact conversation and the draft body. */
internal fun handleRecentConversationDraftSend(
    draft: ConversationShortcutDraft,
    actions: DeviceActions,
): ConversationShortcutDraftHandoffResult = resolveConversationShortcutDraftHandoff(
    draft = draft,
    openExactDraft = {
        actions.openConversationShortcutDraft(draft.shortcut, draft.body)
    },
    openProviderRecipientPicker = {
        actions.openConversationProviderPickerDraft(draft.shortcut, draft.body)
    },
)

/**
 * Preserves the safest fallback order for app-published conversations. A known address remains
 * ahead of a provider picker because it can retain both the intended recipient and the body.
 */
internal inline fun resolveConversationShortcutDraftHandoff(
    draft: ConversationShortcutDraft,
    openExactDraft: () -> Boolean,
    openProviderRecipientPicker: () -> Boolean,
): ConversationShortcutDraftHandoffResult {
    if (openExactDraft()) {
        return ConversationShortcutDraftHandoffResult.EXACT_DRAFT_OPENED
    }
    if (draft.fallbackRecipient != null) {
        return ConversationShortcutDraftHandoffResult.ADDRESS_DRAFT_REQUIRED
    }
    return if (openProviderRecipientPicker()) {
        ConversationShortcutDraftHandoffResult.RECIPIENT_PICKER_OPENED
    } else {
        ConversationShortcutDraftHandoffResult.UNAVAILABLE
    }
}
