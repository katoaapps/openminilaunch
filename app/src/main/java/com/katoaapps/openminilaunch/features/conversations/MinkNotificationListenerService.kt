package com.katoaapps.openminilaunch.features.conversations

import android.app.Notification
import android.app.RemoteInput
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.os.UserManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.katoaapps.openminilaunch.features.notifications.SystemNotificationCountStore
import com.katoaapps.openminilaunch.features.notifications.isCountedSystemNotification
import com.katoaapps.openminilaunch.smartComposeRouteRuntime
import com.katoaapps.openminilaunch.model.ProviderAddressType

/** Messages remain separate by provider, Android profile, and provider-owned thread identity. */
internal fun messageThreadId(
    packageName: String,
    userSerial: Long,
    isGroup: Boolean,
    providerIdentity: String,
): String = listOf(
    userSerial.toString(),
    packageName,
    if (isGroup) "group" else "direct",
    providerIdentity,
).joinToString("\u0000")

/** Converts supported notification payloads into the local conversation model. */
class MinkNotificationListenerService : NotificationListenerService() {
    override fun onListenerConnected() {
        super.onListenerConnected()
        connectedService = this
        val active = runCatching { activeNotifications.orEmpty().toList() }.getOrDefault(emptyList())
        val snoozed = runCatching { snoozedNotifications.orEmpty().toList() }.getOrDefault(emptyList())
        replaceSystemNotificationCount(active)
        replaceActiveConversations(active)
        smartComposeRouteRuntime.prime(active = active, snoozed = snoozed)
    }

    override fun onListenerDisconnected() {
        if (connectedService === this) connectedService = null
        SystemNotificationCountStore.clear()
        ConversationNotificationStore.replaceNotifications(emptyList())
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (isCountedSystemNotification(sbn.notification.flags)) {
            SystemNotificationCountStore.upsert(sbn.key)
        } else {
            SystemNotificationCountStore.remove(sbn.key)
        }
        smartComposeRouteRuntime.notificationPosted(sbn)
        toConversationNotification(sbn)?.let(ConversationNotificationStore::upsertNotification)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        SystemNotificationCountStore.remove(sbn.key)
        smartComposeRouteRuntime.notificationRemoved(sbn)
        ConversationNotificationStore.removeNotification(sbn.key)
    }

    /** Reconciles Mink's in-memory view with Android's authoritative active notification set. */
    internal fun refreshActiveNotifications(): Boolean = runCatching {
        val active = activeNotifications.orEmpty().toList()
        replaceSystemNotificationCount(active)
        replaceActiveConversations(active)
    }.isSuccess

    private fun replaceSystemNotificationCount(active: List<StatusBarNotification>) {
        SystemNotificationCountStore.replace(
            active.filter { isCountedSystemNotification(it.notification.flags) }.map { it.key },
        )
    }

    private fun replaceActiveConversations(active: List<StatusBarNotification>) {
        ConversationNotificationStore.replaceNotifications(
            active.mapNotNull(::toConversationNotification),
        )
    }

    @Suppress("DEPRECATION")
    private fun toConversationNotification(sbn: StatusBarNotification): ConversationNotification? {
        if (sbn.packageName == packageName) return null
        val notification = sbn.notification ?: return null
        if (notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return null
        val extras = notification.extras ?: Bundle.EMPTY
        val style = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                Notification.Builder.recoverBuilder(this, notification).style as? Notification.MessagingStyle
            }.getOrNull()
        } else {
            null
        }
        val replyAction = notification.actions?.firstOrNull { action ->
            action.remoteInputs?.any(RemoteInput::getAllowFreeFormInput) == true
        }
        val appName = runCatching {
            val appInfo = packageManager.getApplicationInfo(sbn.packageName, 0)
            packageManager.getApplicationLabel(appInfo).toString()
        }.getOrDefault(sbn.packageName)
        val userManager = getSystemService(UserManager::class.java)
        val userSerial = userManager?.getSerialNumberForUser(sbn.user)
            ?.takeIf { it >= 0L }
            ?: 0L
        val personalUserSerial = userManager?.getSerialNumberForUser(Process.myUserHandle())
            ?.takeIf { it >= 0L }
            ?: 0L
        val conversationActions = extractConversationActions(sbn, notification, appName)
        val rawTitle = style?.conversationTitle
            ?: extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)
            ?: extras.getCharSequence(Notification.EXTRA_TITLE)
            ?: extras.getCharSequence(Notification.EXTRA_TITLE_BIG)
        val styleMessages = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && style != null) {
            (style.historicMessages + style.messages).mapNotNull { message ->
                val body = message.text?.toString()?.takeIf(String::isNotBlank) ?: return@mapNotNull null
                val person = message.senderPerson
                val sender = person?.name?.toString() ?: message.sender?.toString()
                ExtractedMessage(
                    text = body,
                    timestamp = message.timestamp,
                    senderName = sender,
                    personUri = person?.uri,
                    isOutgoing = sender == null,
                )
            }
        } else {
            extractLegacyMessages(extras, Notification.EXTRA_HISTORIC_MESSAGES) +
                extractLegacyMessages(extras, Notification.EXTRA_MESSAGES)
        }
        if (!isConversationNotification(notification.category, styleMessages.isNotEmpty())) return null
        val latestIncoming = styleMessages.lastOrNull { !it.isOutgoing }
        val identityHints = buildSet {
            styleMessages.asSequence()
                .filterNot(ExtractedMessage::isOutgoing)
                .mapNotNull(ExtractedMessage::personUri)
                .flatMap { providerIdentityHints(it).asSequence() }
                .forEach(::add)
            conversationShortcutIdentityHint(
                packageName = sbn.packageName,
                shortcutId = notification.shortcutId,
                userSerial = userSerial,
            )
                ?.let(::add)
        }
        val senderName = latestIncoming?.senderName
        val isGroup = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            style?.isGroupConversation == true
        } else {
            extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE) != null
        }
        val conversationName = when {
            isGroup && !rawTitle.isNullOrBlank() -> rawTitle.toString()
            !senderName.isNullOrBlank() -> senderName
            !rawTitle.isNullOrBlank() -> rawTitle.toString()
            else -> appName
        }
        val providerIdentity = notification.shortcutId
            ?.takeIf(String::isNotBlank)
            // Without a provider-owned shortcut, use Android's exact notification thread key.
            // Display names are presentation data and must never merge two Messages entries.
            ?: sbn.key
        val conversationId = messageThreadId(
            packageName = sbn.packageName,
            userSerial = userSerial,
            isGroup = isGroup,
            providerIdentity = providerIdentity,
        )
        val messages = styleMessages.mapNotNull { message ->
            val body = message.text.takeIf(String::isNotBlank) ?: return@mapNotNull null
            val sender = message.senderName
            val timestamp = message.timestamp.takeIf { it > 0 } ?: sbn.postTime
            ConversationMessage(
                id = "${sbn.packageName}|$timestamp|${sender.orEmpty()}|$body",
                conversationId = conversationId,
                notificationKey = sbn.key,
                packageName = sbn.packageName,
                appName = appName,
                text = body,
                timestamp = timestamp,
                senderName = sender,
                isOutgoing = message.isOutgoing,
            )
        }.ifEmpty {
            val body = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
                ?: extras.getCharSequence(Notification.EXTRA_TEXT)
                ?: extras.getCharSequence(Notification.EXTRA_SUMMARY_TEXT)
            listOfNotNull(body?.toString()?.takeIf(String::isNotBlank)?.let {
                ConversationMessage(
                    id = "${sbn.packageName}|${sbn.postTime}|$it",
                    conversationId = conversationId,
                    notificationKey = sbn.key,
                    packageName = sbn.packageName,
                    appName = appName,
                    text = it,
                    timestamp = sbn.postTime,
                    senderName = conversationName,
                    isOutgoing = false,
                )
            })
        }
        if (messages.isEmpty()) return null

        return ConversationNotification(
            key = sbn.key,
            conversationId = conversationId,
            conversationName = conversationName,
            packageName = sbn.packageName,
            appName = appName,
            postedAt = sbn.postTime,
            isDismissible = isDismissibleNotification(notification.flags),
            messages = messages,
            contentIntent = notification.contentIntent,
            replyAction = replyAction,
            actions = conversationActions,
            identityHints = identityHints,
            userSerial = userSerial,
            isWorkProfile = userSerial != personalUserSerial,
            shortcutId = notification.shortcutId,
            isGroupConversation = isGroup,
        )
    }

    private fun providerIdentityHints(personUri: String?): Set<String> {
        val uri = personUri?.let { runCatching { Uri.parse(it) }.getOrNull() } ?: return emptySet()
        val value = uri.schemeSpecificPart.orEmpty()
            .substringBefore('?')
            .substringBefore(';')
        val type = when {
            uri.scheme.equals("tel", ignoreCase = true) -> ProviderAddressType.PHONE
            uri.scheme.equals("mailto", ignoreCase = true) ||
                uri.scheme.equals("sip", ignoreCase = true) -> ProviderAddressType.USERNAME
            else -> return emptySet()
        }
        return setOfNotNull(providerAddressIdentityHint(type, value))
    }

    private fun extractConversationActions(
        sbn: StatusBarNotification,
        notification: Notification,
        appName: String,
    ): List<ConversationNotificationAction> =
        notification.actions.orEmpty().mapIndexedNotNull { index, action ->
            val title = action.title?.toString()?.trim().orEmpty()
            val requiresRemoteInput = !action.remoteInputs.isNullOrEmpty()
            if (!shouldExposeConversationAction(title, requiresRemoteInput)) {
                return@mapIndexedNotNull null
            }
            ConversationNotificationAction(
                id = "${sbn.key}|$index|$title",
                title = title,
                packageName = sbn.packageName,
                appName = appName,
                notificationKey = sbn.key,
                resolvesNotification = resolvesConversationNotification(
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        action.semanticAction
                    } else {
                        Notification.Action.SEMANTIC_ACTION_NONE
                    },
                ),
                actionIntent = action.actionIntent,
            )
        }

    @Suppress("DEPRECATION")
    private fun extractLegacyMessages(extras: Bundle, key: String): List<ExtractedMessage> =
        extras.getParcelableArray(key).orEmpty().mapNotNull { it as? Bundle }.mapNotNull { bundle ->
            val body = bundle.getCharSequence("text")?.toString()?.takeIf(String::isNotBlank)
                ?: return@mapNotNull null
            val sender = bundle.getCharSequence("sender")?.toString()
            ExtractedMessage(
                text = body,
                timestamp = bundle.getLong("time"),
                senderName = sender,
                personUri = null,
                isOutgoing = sender == null,
            )
        }

    companion object {
        @Volatile internal var connectedService: MinkNotificationListenerService? = null
    }
}

internal fun isDismissibleNotification(flags: Int): Boolean =
    flags and (Notification.FLAG_ONGOING_EVENT or Notification.FLAG_NO_CLEAR) == 0

private data class ExtractedMessage(
    val text: String,
    val timestamp: Long,
    val senderName: String?,
    val personUri: String?,
    val isOutgoing: Boolean,
)
