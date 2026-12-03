package com.katoaapps.openminilaunch.ui.conversations

import com.katoaapps.openminilaunch.features.conversations.ConversationProviderKey
import com.katoaapps.openminilaunch.features.conversations.ConversationProviderThread
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreference
import com.katoaapps.openminilaunch.model.LauncherShortcutTarget
import com.katoaapps.openminilaunch.platform.DeviceActions

internal data class ConversationProviderCandidate(
    val key: ConversationProviderKey,
    val packageName: String,
    val exactPreference: SmartComposeRoutePreference.Integration?,
)

/**
 * Selects a provider only when the choice is deterministic. Ambiguous conversations wait for an
 * explicit chip tap rather than replying through whichever notification happened to arrive last.
 */
internal fun preferredConversationProvider(
    candidates: List<ConversationProviderCandidate>,
    favoritePreference: SmartComposeRoutePreference?,
    preferredMessagingPackage: String?,
    defaultMessagingPackage: String?,
): ConversationProviderKey? {
    if (candidates.size == 1) return candidates.single().key

    when (favoritePreference) {
        is SmartComposeRoutePreference.Integration -> {
            candidates.singleOrNull { it.exactPreference == favoritePreference }
                ?.let { return it.key }
            if (favoritePreference.target.isExactConversation) return null
            candidates.singleOrNull {
                it.packageName == favoritePreference.target.packageName
            }?.let { return it.key }
        }
        SmartComposeRoutePreference.SystemMessages -> defaultMessagingPackage?.let { packageName ->
            candidates.singleOrNull { it.packageName == packageName }?.let { return it.key }
        }
        SmartComposeRoutePreference.Inherit, null -> Unit
    }
    preferredMessagingPackage?.let { packageName ->
        candidates.singleOrNull { it.packageName == packageName }?.let { return it.key }
    }
    return null
}

/** Resolves the notification's shortcut to the current launcher target when one is available. */
internal fun ConversationProviderThread.launcherShortcutTarget(
    actions: DeviceActions,
): LauncherShortcutTarget? {
    val currentShortcutId = shortcutId?.takeIf(String::isNotBlank) ?: return null
    return actions.installedShortcuts().firstOrNull { shortcut ->
        shortcut.packageName == key.packageName &&
            shortcut.userSerial == key.userSerial &&
            shortcut.shortcutId == currentShortcutId
    } ?: LauncherShortcutTarget(
        label = latestNotification.conversationName,
        packageName = key.packageName,
        shortcutId = currentShortcutId,
        userSerial = key.userSerial,
        isWorkProfile = isWorkProfile,
        isAvailable = true,
    )
}
