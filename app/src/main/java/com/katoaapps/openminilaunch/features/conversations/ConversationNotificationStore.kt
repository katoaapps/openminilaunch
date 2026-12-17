package com.katoaapps.openminilaunch.features.conversations

import android.app.Activity
import android.app.ActivityOptions
import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.service.notification.NotificationListenerService
import androidx.compose.runtime.mutableStateListOf
import androidx.core.app.NotificationManagerCompat
import java.util.Locale
import com.katoaapps.openminilaunch.features.demo.DemoConversationState
import com.katoaapps.openminilaunch.features.demo.DemoScenario

data class ConversationMessage(
    val id: String,
    val conversationId: String,
    val notificationKey: String,
    val packageName: String,
    val appName: String,
    val text: String,
    val timestamp: Long,
    val senderName: String?,
    val isOutgoing: Boolean,
)

internal fun isConversationNotification(category: String?, hasStructuredMessages: Boolean): Boolean =
    hasStructuredMessages ||
        category == Notification.CATEGORY_MESSAGE ||
        category == Notification.CATEGORY_EMAIL

data class ConversationNotification(
    val key: String,
    val conversationId: String,
    val conversationName: String,
    val packageName: String,
    val appName: String,
    val postedAt: Long,
    val isDismissible: Boolean,
    val messages: List<ConversationMessage>,
    internal val contentIntent: PendingIntent?,
    internal val replyAction: Notification.Action?,
    val actions: List<ConversationNotificationAction> = emptyList(),
    val identityHints: Set<String> = emptySet(),
    val userSerial: Long = 0L,
    val isWorkProfile: Boolean = false,
    val shortcutId: String? = null,
    val isGroupConversation: Boolean = false,
    val isDemo: Boolean = false,
) {
    val canReply: Boolean get() = isDemo || replyAction != null
}

data class NotificationConversation(
    val id: String,
    val name: String,
    val notifications: List<ConversationNotification>,
    val messages: List<ConversationMessage>,
) {
    val latestNotification: ConversationNotification get() =
        notifications.maxBy(ConversationNotification::postedAt)
    val openTarget: ConversationNotification get() =
        notifications.firstOrNull { it.contentIntent != null } ?: latestNotification
    val latestMessage: ConversationMessage? get() = messages.maxByOrNull(ConversationMessage::timestamp)
    val replyTarget: ConversationNotification? get() = notifications
        .filter(ConversationNotification::canReply)
        .maxByOrNull(ConversationNotification::postedAt)
    val sourcePackages: List<String> get() = notifications
        .sortedByDescending(ConversationNotification::postedAt)
        .map(ConversationNotification::packageName)
        .distinct()
    val identityHints: Set<String> get() = notifications
        .flatMapTo(linkedSetOf(), ConversationNotification::identityHints)
    val actions: List<ConversationNotificationAction> get() = notifications
        .sortedByDescending(ConversationNotification::postedAt)
        .flatMap(ConversationNotification::actions)
        .distinctBy { action ->
            action.packageName to action.title.lowercase(Locale.ROOT)
        }
    val canDismiss: Boolean get() = notifications.any(ConversationNotification::isDismissible)
    val packageName: String get() = latestNotification.packageName
    val userSerial: Long get() = latestNotification.userSerial
    val isWorkProfile: Boolean get() = latestNotification.isWorkProfile
    val shortcutId: String? get() = latestNotification.shortcutId
    val isGroupConversation: Boolean get() = latestNotification.isGroupConversation
}

internal fun latestConversationActivityAt(
    conversations: List<NotificationConversation>,
): Long? = conversations.maxOfOrNull(::conversationActivityAt)

internal fun conversationActivityAt(conversation: NotificationConversation): Long =
    conversation.messages.asSequence()
        .filterNot(ConversationMessage::isOutgoing)
        .maxOfOrNull(ConversationMessage::timestamp)
        ?: 0L

internal fun shouldShowConversationAttention(
    latestActivityAt: Long?,
    acknowledgedThrough: Long,
): Boolean = latestActivityAt != null && latestActivityAt > acknowledgedThrough

object ConversationNotificationStore {
    val retainedNotifications = mutableStateListOf<ConversationNotification>()
    private val sentReplies = mutableStateListOf<ConversationMessage>()
    private val demoReplies = mutableStateListOf<ConversationMessage>()
    private val notificationReconciler = ConversationNotificationReconciler()
    private val systemActiveNotificationKeys = mutableSetOf<String>()
    private var favoriteConversationIds = emptySet<String>()
    private var favoriteMembershipResolved = false

    /** Clears Mink's process-local conversation projection without touching Android notifications. */
    fun clearLocalData() {
        retainedNotifications.clear()
        sentReplies.clear()
        demoReplies.clear()
        notificationReconciler.clear()
        systemActiveNotificationKeys.clear()
        favoriteConversationIds = emptySet()
        favoriteMembershipResolved = false
    }

    /** Approximate logical payload size; Android owns the source notifications themselves. */
    internal fun estimatedLocalDataSizeBytes(): Long = sequenceOf(
        retainedNotifications,
        sentReplies,
        demoReplies,
    ).sumOf { values -> values.joinToString(separator = "\u0000").toByteArray().size.toLong() }

    fun hasNotificationAccess(context: Context): Boolean =
        context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)

    fun notificationAccessSettingsIntent(): Intent =
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)

    internal fun currentConversations(
        useDemoData: Boolean = false,
        demoScenario: DemoScenario = DemoScenario.PRODUCT_TOUR,
        demoConversationState: DemoConversationState = DemoConversationState.ACTIVE_INBOX,
        demoSessionStartedAt: Long = System.currentTimeMillis(),
    ): List<NotificationConversation> =
        groupConversations(
            sourceNotifications = if (useDemoData) {
                DemoConversationData.notifications(
                    now = demoSessionStartedAt,
                    scenario = demoScenario,
                    state = demoConversationState,
                )
            } else {
                retainedNotifications
            },
            replies = if (useDemoData) demoReplies else sentReplies,
        )

    internal fun groupConversations(
        sourceNotifications: List<ConversationNotification>,
        replies: List<ConversationMessage>,
    ): List<NotificationConversation> = sourceNotifications
        .groupBy(ConversationNotification::conversationId)
        .map { (id, grouped) ->
            val orderedNotifications = grouped.sortedByDescending(ConversationNotification::postedAt)
            val providerMessages = grouped.flatMap(ConversationNotification::messages)
            val localReplies = replies.filter { it.conversationId == id }.filterNot { local ->
                providerMessages.any { provider ->
                    provider.isOutgoing && provider.text == local.text &&
                        kotlin.math.abs(provider.timestamp - local.timestamp) < 120_000L
                }
            }
            val messages = (providerMessages + localReplies)
                .distinctBy(ConversationMessage::id)
                .sortedBy(ConversationMessage::timestamp)
            NotificationConversation(
                id = id,
                name = orderedNotifications.first().conversationName,
                notifications = orderedNotifications,
                messages = messages,
            )
        }
        .sortedByDescending { it.latestMessage?.timestamp ?: it.latestNotification.postedAt }

    /** Replaces Android-owned rows while retaining only Messages associated with a Mink Favorite. */
    internal fun replaceActiveNotifications(items: List<ConversationNotification>) {
        val nextActiveKeys = items.mapTo(mutableSetOf(), ConversationNotification::key)
        val retainedByKey = retainedNotifications.associateBy(ConversationNotification::key)
        val activeSnapshotChanged = nextActiveKeys != systemActiveNotificationKeys ||
            items.any { item -> retainedByKey[item.key] != item }
        val retainedFavorites = retainedNotifications.filter { notification ->
            notification.key !in nextActiveKeys && shouldRetainAfterSystemRemoval(notification)
        }
        systemActiveNotificationKeys.clear()
        systemActiveNotificationKeys += nextActiveKeys
        if (activeSnapshotChanged) favoriteMembershipResolved = false
        val activeItems = notificationReconciler.reconcile(items)
        retainedNotifications.clear()
        retainedNotifications.addAll(
            (retainedFavorites + activeItems)
                .distinctBy(ConversationNotification::key)
                .sortedByDescending(ConversationNotification::postedAt),
        )
        removeRepliesWithoutConversation()
    }

    internal fun upsertNotification(item: ConversationNotification) {
        if (!notificationReconciler.shouldDisplay(item)) return
        systemActiveNotificationKeys += item.key
        favoriteMembershipResolved = false
        upsertReconciledNotification(item)
    }

    /** Applies the existing exact Favorite association result to notification lifetime. */
    internal fun updateFavoriteConversationIds(conversationIds: Set<String>) {
        favoriteConversationIds = conversationIds
        favoriteMembershipResolved = true
        retainedNotifications.removeAll { notification ->
            notification.key !in systemActiveNotificationKeys &&
                notification.conversationId !in favoriteConversationIds
        }
        removeRepliesWithoutConversation()
    }

    /** Android removal controls ordinary Messages but not rows associated with a Mink Favorite. */
    internal fun systemNotificationRemoved(key: String) {
        systemActiveNotificationKeys -= key
        val notification = retainedNotifications.firstOrNull { it.key == key } ?: return
        if (!shouldRetainAfterSystemRemoval(notification)) {
            removeRetainedNotification(key)
        }
    }

    private fun upsertReconciledNotification(item: ConversationNotification) {
        retainedNotifications.removeAll { it.key == item.key }
        retainedNotifications += item
        retainedNotifications.sortByDescending(ConversationNotification::postedAt)
    }

    private fun removeRetainedNotification(key: String) {
        val conversationId = retainedNotifications.firstOrNull { it.key == key }?.conversationId
        retainedNotifications.removeAll { it.key == key }
        if (conversationId != null && retainedNotifications.none { it.conversationId == conversationId }) {
            sentReplies.removeAll { it.conversationId == conversationId }
        }
    }

    private fun shouldRetainAfterSystemRemoval(notification: ConversationNotification): Boolean =
        !favoriteMembershipResolved || notification.conversationId in favoriteConversationIds

    private fun removeRepliesWithoutConversation() {
        val retainedConversationIds = retainedNotifications
            .mapTo(mutableSetOf(), ConversationNotification::conversationId)
        sentReplies.removeAll { it.conversationId !in retainedConversationIds }
    }

    fun openConversation(context: Context, item: ConversationNotification): Boolean {
        val pendingIntent = item.contentIntent ?: return false
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val options = ActivityOptions.makeBasic()
                    .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                    .toBundle()
                pendingIntent.send(context, 0, null, null, null, null, options)
            } else if (context is Activity) {
                context.startIntentSender(pendingIntent.intentSender, null, 0, 0, 0)
            } else {
                pendingIntent.send()
            }
            true
        }.getOrDefault(false)
    }

    fun sendReply(item: ConversationNotification, reply: String): Boolean {
        val clean = reply.trim()
        if (clean.isEmpty()) return false
        if (item.isDemo) {
            val now = System.currentTimeMillis()
            demoReplies += ConversationMessage(
                id = "demo-local|${item.conversationId}|$now|${System.nanoTime()}",
                conversationId = item.conversationId,
                notificationKey = item.key,
                packageName = item.packageName,
                appName = item.appName,
                text = clean,
                timestamp = now,
                senderName = null,
                isOutgoing = true,
            )
            return true
        }
        val action = item.replyAction ?: return false
        val inputs = action.remoteInputs
            ?.filter(RemoteInput::getAllowFreeFormInput)
            ?.toTypedArray()
            .orEmpty()
        if (inputs.isEmpty()) return false
        return runCatching {
            val results = Bundle().apply { inputs.forEach { putCharSequence(it.resultKey, clean) } }
            val fillIn = Intent()
            RemoteInput.addResultsToIntent(inputs, fillIn, results)
            action.actionIntent.send(MinkNotificationListenerService.connectedService, 0, fillIn)
            val now = System.currentTimeMillis()
            sentReplies += ConversationMessage(
                id = "local|${item.conversationId}|$now|${System.nanoTime()}",
                conversationId = item.conversationId,
                notificationKey = item.key,
                packageName = item.packageName,
                appName = item.appName,
                text = clean,
                timestamp = now,
                senderName = null,
                isOutgoing = true,
            )
            true
        }.getOrDefault(false)
    }

    fun performAction(context: Context, action: ConversationNotificationAction): Boolean = runCatching {
        val resolvedNotification = if (action.resolvesNotification) {
            retainedNotifications.firstOrNull { it.key == action.notificationKey }
        } else {
            null
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val options = ActivityOptions.makeBasic()
                .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                .toBundle()
            action.actionIntent.send(context, 0, null, null, null, null, options)
        } else {
            action.actionIntent.send(context, 0, null)
        }
        resolvedNotification?.let { notification ->
            notificationReconciler.suppress(notification)
            systemNotificationRemoved(notification.key)
        }
        true
    }.getOrDefault(false)

    fun dismissConversation(conversation: NotificationConversation): Boolean {
        val service = MinkNotificationListenerService.connectedService
        var dismissedAny = false
        conversation.notifications
            .filter(ConversationNotification::isDismissible)
            .forEach { notification ->
                if (retainedNotifications.any { it.key == notification.key }) {
                    service?.let { connectedService ->
                        runCatching { connectedService.cancelNotification(notification.key) }
                    }
                    notificationReconciler.suppress(notification)
                    systemActiveNotificationKeys -= notification.key
                    removeRetainedNotification(notification.key)
                    dismissedAny = true
                }
            }
        return dismissedAny
    }

    fun clearDemoReplyHistory() {
        demoReplies.clear()
    }

    fun requestListenerReconnect(context: Context) {
        runCatching {
            NotificationListenerService.requestRebind(
                ComponentName(context, MinkNotificationListenerService::class.java),
            )
        }
    }

    fun refreshActiveNotifications(context: Context) {
        val refreshed = MinkNotificationListenerService.connectedService
            ?.refreshActiveNotifications() == true
        if (!refreshed) requestListenerReconnect(context)
    }
}
