package com.katoaapps.openminilaunch.ui.magic.communication

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.features.apps.launcherDiscoveryLabel
import com.katoaapps.openminilaunch.features.conversations.NotificationConversation
import com.katoaapps.openminilaunch.features.magic.MagicBoxRoute
import com.katoaapps.openminilaunch.features.messaging.filteredRecentConversations
import com.katoaapps.openminilaunch.model.LauncherShortcutTarget
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.ui.components.DrawableIcon
import com.katoaapps.openminilaunch.ui.conversations.ConversationSourceIcon
import com.katoaapps.openminilaunch.ui.theme.Dimens
import com.katoaapps.openminilaunch.ui.theme.Muted
import java.util.Locale

@Composable
internal fun rememberMessagingShortcutResults(
    route: MagicBoxRoute,
    query: String,
    hasSelectedRecipient: Boolean,
    launcherShortcutsRevision: Long,
    sendAutomatically: Boolean,
    preferredMessagingPackage: String?,
    demoModeEnabled: Boolean,
    actions: DeviceActions,
): List<LauncherShortcutTarget> {
    val defaultMessagingPackage = actions.defaultMessagingPackage()
    return remember(
        route,
        query,
        hasSelectedRecipient,
        launcherShortcutsRevision,
        sendAutomatically,
        preferredMessagingPackage,
        defaultMessagingPackage,
        demoModeEnabled,
    ) {
        if (route != MagicBoxRoute.MESSAGE || hasSelectedRecipient || demoModeEnabled) {
            return@remember emptyList()
        }
        filteredRecentConversations(
            shortcuts = actions.recentConversationShortcuts(
                sendAutomatically = sendAutomatically,
                preferredMessagingPackage = preferredMessagingPackage,
            ),
            query = query,
            appLabel = actions::appLabel,
            prioritizedPackage = preferredMessagingPackage ?: defaultMessagingPackage,
        )
    }
}

internal data class MagicActiveConversationTarget(
    val conversationId: String,
    val name: String,
    val packageName: String,
    val userSerial: Long,
    val appName: String,
    val postedAt: Long,
) {
    val selectionKey: String get() = "$conversationId|$userSerial|$packageName"
}

/** Keeps each provider/profile thread explicit when building the Magic Box recents rail. */
internal fun conversationCenterTargets(
    conversations: List<NotificationConversation>,
    query: String,
): List<MagicActiveConversationTarget> {
    val normalizedQuery = query.trim().lowercase(Locale.ROOT)
    return conversations.flatMap { conversation ->
        conversation.notifications
            .filter { notification ->
                notification.canReply && (
                    normalizedQuery.isEmpty() ||
                        conversation.name.lowercase(Locale.ROOT).contains(normalizedQuery) ||
                        notification.appName.lowercase(Locale.ROOT).contains(normalizedQuery)
                    )
            }
            .groupBy { it.packageName to it.userSerial }
            .map { (providerIdentity, notifications) ->
                val newest = notifications.maxBy { it.postedAt }
                MagicActiveConversationTarget(
                    conversationId = conversation.id,
                    name = conversation.name,
                    packageName = providerIdentity.first,
                    userSerial = providerIdentity.second,
                    appName = newest.appName,
                    postedAt = newest.postedAt,
                )
            }
    }.sortedByDescending(MagicActiveConversationTarget::postedAt)
}

internal fun List<MagicActiveConversationTarget>.filterVisibleProviders(
    isVisible: (packageName: String, userSerial: Long) -> Boolean,
): List<MagicActiveConversationTarget> = filter { target ->
    isVisible(target.packageName, target.userSerial)
}

@Composable
internal fun MagicResultSectionTitle(text: String) {
    Text(
        text = text,
        color = Muted,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = Dimens.dp4, top = Dimens.dp4),
    )
}

@Composable
internal fun MagicMessageRecipientRails(
    activeConversations: List<MagicActiveConversationTarget>,
    shortcuts: List<LauncherShortcutTarget>,
    actions: DeviceActions,
    appsRevision: Long,
    shortcutsRevision: Long,
    groupByProvider: Boolean,
    contentColor: Color,
    onOpenConversation: (MagicActiveConversationTarget) -> Unit,
    onOpenShortcut: (LauncherShortcutTarget) -> Unit,
) {
    if (activeConversations.isNotEmpty()) {
        MagicRecipientRail(
            title = stringResource(R.string.recent_conversations),
            contentColor = contentColor,
        ) {
            items(
                activeConversations,
                key = MagicActiveConversationTarget::selectionKey,
            ) { conversation ->
                MagicRecipientTile(
                    label = conversation.name,
                    accessibilityLabel = stringResource(
                        R.string.two_part_label,
                        conversation.name,
                        conversation.appName,
                    ),
                    contentColor = contentColor,
                    onClick = { onOpenConversation(conversation) },
                    artwork = {
                        ConversationSourceIcon(
                            packageName = conversation.packageName,
                            actions = actions,
                            size = Dimens.dp42,
                        )
                    },
                )
            }
        }
    }

    if (shortcuts.isEmpty()) return

    if (!groupByProvider) {
        MagicRecipientRail(
            title = stringResource(R.string.mink_shortcuts),
            contentColor = contentColor,
        ) {
            items(shortcuts, key = LauncherShortcutTarget::selectionKey) { shortcut ->
                MessagingShortcutTile(
                    shortcut = shortcut,
                    actions = actions,
                    appsRevision = appsRevision,
                    shortcutsRevision = shortcutsRevision,
                    contentColor = contentColor,
                    onOpen = onOpenShortcut,
                )
            }
        }
        return
    }

    shortcuts.groupBy(LauncherShortcutTarget::packageName).forEach { (packageName, appShortcuts) ->
        MagicRecipientRail(
            title = stringResource(R.string.app_name_shortcuts, actions.appLabel(packageName)),
            contentColor = contentColor,
        ) {
            items(appShortcuts, key = LauncherShortcutTarget::selectionKey) { shortcut ->
                MessagingShortcutTile(
                    shortcut = shortcut,
                    actions = actions,
                    appsRevision = appsRevision,
                    shortcutsRevision = shortcutsRevision,
                    contentColor = contentColor,
                    onOpen = onOpenShortcut,
                )
            }
        }
    }
}

@Composable
private fun MessagingShortcutTile(
    shortcut: LauncherShortcutTarget,
    actions: DeviceActions,
    appsRevision: Long,
    shortcutsRevision: Long,
    contentColor: Color,
    onOpen: (LauncherShortcutTarget) -> Unit,
) {
    MagicRecipientTile(
        label = shortcut.label,
        accessibilityLabel = launcherDiscoveryLabel(shortcut, actions::appLabel),
        contentColor = contentColor,
        onClick = { onOpen(shortcut) },
        supportingText = stringResource(
            R.string.app_name_shortcut,
            actions.appLabel(shortcut.packageName),
        ),
        artwork = {
            MessagingShortcutIcon(
                conversation = shortcut,
                actions = actions,
                shortcutsRevision = shortcutsRevision,
                appsRevision = appsRevision,
            )
        },
    )
}

@Composable
internal fun MessagingShortcutIcon(
    conversation: LauncherShortcutTarget,
    actions: DeviceActions,
    shortcutsRevision: Long,
    appsRevision: Long,
    modifier: Modifier = Modifier,
    size: Dp = Dimens.dp42,
) {
    Box(modifier.size(size)) {
        DrawableIcon(
            drawable = actions.launcherTargetIcon(conversation)
                ?: actions.appIcon(conversation.packageName),
            iconKey = "conversation:${conversation.selectionKey}:$shortcutsRevision",
            size = size * .9f,
        )
        Surface(
            modifier = Modifier.align(Alignment.BottomEnd).size(size * .4f),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Box(contentAlignment = Alignment.Center) {
                DrawableIcon(
                    drawable = actions.appIcon(conversation.packageName),
                    iconKey = "conversation-app:${conversation.packageName}:$appsRevision",
                    size = size * .28f,
                )
            }
        }
    }
}
