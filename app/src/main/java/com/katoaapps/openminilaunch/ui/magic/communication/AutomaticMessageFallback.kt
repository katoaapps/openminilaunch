package com.katoaapps.openminilaunch.ui.magic.communication

import com.katoaapps.openminilaunch.features.messaging.MessageDraft
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreference

internal sealed interface AutomaticAddressMessageFallback {
    data object DirectSystemMessage : AutomaticAddressMessageFallback
    data class ProviderDraft(val draft: MessageDraft) : AutomaticAddressMessageFallback
}

/**
 * Preserves the provider that won preference resolution when an executable notification route is
 * unavailable. Falling back must not run launcher-global preference resolution a second time.
 */
internal fun automaticAddressMessageFallback(
    draft: MessageDraft,
    providerPackageOverride: String?,
    resolvedPreference: SmartComposeRoutePreference?,
): AutomaticAddressMessageFallback = when {
    providerPackageOverride != null -> AutomaticAddressMessageFallback.ProviderDraft(
        draft.forProvider(providerPackageOverride),
    )
    resolvedPreference == SmartComposeRoutePreference.SystemMessages ->
        AutomaticAddressMessageFallback.DirectSystemMessage
    resolvedPreference is SmartComposeRoutePreference.Integration ->
        AutomaticAddressMessageFallback.ProviderDraft(
            draft.forProvider(resolvedPreference.target.packageName),
        )
    else -> AutomaticAddressMessageFallback.ProviderDraft(draft)
}

private fun MessageDraft.forProvider(packageName: String): MessageDraft = copy(
    conversationPackage = packageName,
    providerRouteOverridden = true,
)
