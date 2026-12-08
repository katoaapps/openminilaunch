package com.katoaapps.openminilaunch.ui.magic.communication

import com.katoaapps.openminilaunch.features.messaging.MessageDraft
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreference
import com.katoaapps.openminilaunch.model.looksLikePhoneRecipient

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
    allowDirectSms: Boolean,
): AutomaticAddressMessageFallback = when {
    providerPackageOverride != null -> AutomaticAddressMessageFallback.ProviderDraft(
        draft.forProvider(providerPackageOverride),
    )
    allowDirectSms && resolvedPreference != null &&
        resolvedPreference != SmartComposeRoutePreference.Inherit ->
        AutomaticAddressMessageFallback.DirectSystemMessage
    resolvedPreference == SmartComposeRoutePreference.SystemMessages ->
        AutomaticAddressMessageFallback.ProviderDraft(
            draft.copy(conversationPackage = null, providerRouteOverridden = true),
        )
    resolvedPreference is SmartComposeRoutePreference.Integration ->
        AutomaticAddressMessageFallback.ProviderDraft(
            draft.forProvider(
                packageName = resolvedPreference.target.packageName,
                userSerial = resolvedPreference.target.userSerial,
            ),
        )
    else -> AutomaticAddressMessageFallback.ProviderDraft(draft)
}

/**
 * Direct carrier SMS is available only when automatic sending is enabled and the resolved client
 * is Android's current default SMS package. A linked app never follows a later default-app change;
 * its exact package is compared again for every send.
 */
internal fun allowsDirectCarrierSms(
    resolvedPreference: SmartComposeRoutePreference?,
    defaultSmsPackage: String?,
    personalUserSerial: Long,
    sendAutomatically: Boolean,
): Boolean {
    if (!sendAutomatically || defaultSmsPackage.isNullOrBlank()) return false
    return when (resolvedPreference) {
        SmartComposeRoutePreference.SystemMessages -> true
        is SmartComposeRoutePreference.Integration ->
            resolvedPreference.target.packageName == defaultSmsPackage &&
                (resolvedPreference.target.userSerial == null ||
                    resolvedPreference.target.userSerial == personalUserSerial)
        SmartComposeRoutePreference.Inherit, null -> false
    }
}

/**
 * Keeps an optional Smart Compose route failure from overriding an explicit automatic-SMS policy.
 * Invalid recipients still need review; every other recoverable route state can fall through to
 * carrier SMS when the selected System Messages client is allowed to send directly.
 */
internal fun shouldShowAutomaticMessageRecovery(
    reason: AutomaticMessageRouteFallbackReason,
    draft: MessageDraft,
    resolvedPreference: SmartComposeRoutePreference?,
    defaultSmsPackage: String?,
    personalUserSerial: Long,
    sendAutomatically: Boolean,
): Boolean {
    if (reason == AutomaticMessageRouteFallbackReason.NO_SAVED_ROUTE) return false
    if (reason == AutomaticMessageRouteFallbackReason.INVALID_RECIPIENT) return true
    val canUseDirectSms = draft.recipient.address.looksLikePhoneRecipient() &&
        allowsDirectCarrierSms(
            resolvedPreference = resolvedPreference,
            defaultSmsPackage = defaultSmsPackage,
            personalUserSerial = personalUserSerial,
            sendAutomatically = sendAutomatically,
        )
    return !canUseDirectSms
}

private fun MessageDraft.forProvider(
    packageName: String,
    userSerial: Long? = null,
): MessageDraft = copy(
    conversationPackage = packageName,
    providerRouteOverridden = true,
    conversationUserSerial = userSerial,
)
