package com.katoaapps.openminilaunch

import android.app.Notification
import com.katoaapps.openminilaunch.features.conversations.ConversationMessage
import com.katoaapps.openminilaunch.features.conversations.ConversationNotification
import com.katoaapps.openminilaunch.features.conversations.ConversationNotificationReconciler
import com.katoaapps.openminilaunch.features.conversations.ConversationNotificationStore
import com.katoaapps.openminilaunch.features.conversations.DemoConversationData
import com.katoaapps.openminilaunch.features.demo.DemoConversationState
import com.katoaapps.openminilaunch.features.demo.DemoScenario
import com.katoaapps.openminilaunch.features.conversations.NotificationConversation
import com.katoaapps.openminilaunch.features.conversations.conversationActivityAt
import com.katoaapps.openminilaunch.features.conversations.isConversationNotification
import com.katoaapps.openminilaunch.features.conversations.isDismissibleNotification
import com.katoaapps.openminilaunch.features.conversations.latestConversationActivityAt
import com.katoaapps.openminilaunch.features.conversations.messageThreadId
import com.katoaapps.openminilaunch.features.conversations.resolvesConversationNotification
import com.katoaapps.openminilaunch.features.conversations.shouldShowConversationAttention
import com.katoaapps.openminilaunch.features.conversations.shouldExposeConversationAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConversationNotificationStoreTest {
    @Test
    fun demoConversationFixturesFollowScenarioAndInboxState() {
        assertTrue(
            DemoConversationData.notifications(
                now = 1_000_000L,
                state = DemoConversationState.QUIET,
            ).isEmpty(),
        )
        val petMinkFavorite = DemoConversationData.notifications(
            now = 1_000_000L,
            scenario = DemoScenario.PET_MINK,
            state = DemoConversationState.ONE_FAVORITE,
        )
        assertEquals(listOf("May Wong"), petMinkFavorite.map { it.conversationName })
        val workday = DemoConversationData.notifications(
            now = 1_000_000L,
            scenario = DemoScenario.WORKDAY,
        )
        assertTrue(workday.isNotEmpty())
        assertTrue(workday.none { it.conversationName == "May Wong" })
    }

    @Test
    fun acceptsStructuredMessagesAndConversationCategories() {
        assertTrue(isConversationNotification(category = null, hasStructuredMessages = true))
        assertTrue(isConversationNotification(Notification.CATEGORY_MESSAGE, hasStructuredMessages = false))
        assertTrue(isConversationNotification(Notification.CATEGORY_EMAIL, hasStructuredMessages = false))
    }

    @Test
    fun rejectsUnrelatedNotificationCategories() {
        assertFalse(isConversationNotification(Notification.CATEGORY_PROMO, hasStructuredMessages = false))
        assertFalse(isConversationNotification(Notification.CATEGORY_REMINDER, hasStructuredMessages = false))
        assertFalse(isConversationNotification(category = null, hasStructuredMessages = false))
    }

    @Test
    fun dismissesOnlyClearableNotifications() {
        assertTrue(isDismissibleNotification(flags = 0))
        assertFalse(isDismissibleNotification(Notification.FLAG_ONGOING_EVENT))
        assertFalse(isDismissibleNotification(Notification.FLAG_NO_CLEAR))
        assertFalse(
            isDismissibleNotification(
                Notification.FLAG_ONGOING_EVENT or Notification.FLAG_NO_CLEAR,
            ),
        )
    }

    @Test
    fun exposesOnlyNamedActionsThatDoNotRequireInput() {
        assertTrue(
            shouldExposeConversationAction(
                title = "Mark as read",
                requiresRemoteInput = false,
            ),
        )
        assertFalse(
            shouldExposeConversationAction(
                title = "Reply",
                requiresRemoteInput = true,
            ),
        )
        assertTrue(
            shouldExposeConversationAction(
                title = "Reply",
                requiresRemoteInput = false,
            ),
        )
        assertFalse(
            shouldExposeConversationAction(
                title = "",
                requiresRemoteInput = false,
            ),
        )
    }

    @Test
    fun demoFeedKeepsMessagesSlackAndGmailThreadsEasyToRead() {
        val conversations = ConversationNotificationStore.groupConversations(
            sourceNotifications = DemoConversationData.notifications(now = 1_000_000L),
            replies = emptyList(),
        )

        assertEquals(6, conversations.size)
        val may = conversations.firstOrNull { it.name == "May Wong" }
        val maya = conversations.firstOrNull { it.name == "Maya Diaz" }
        val priya = conversations.firstOrNull { it.name == "Priya Shah" }
        val noah = conversations.firstOrNull { it.name == "Noah Williams" }
        assertNotNull(may)
        assertNotNull(maya)
        assertNotNull(priya)
        assertNotNull(noah)
        assertEquals(listOf(DemoConversationData.GOOGLE_MESSAGES_PACKAGE), may!!.sourcePackages)
        assertEquals(listOf(DemoConversationData.SLACK_PACKAGE), maya!!.sourcePackages)
        assertEquals(listOf(DemoConversationData.GMAIL_PACKAGE), priya!!.sourcePackages)
        assertEquals(listOf(DemoConversationData.GOOGLE_MESSAGES_PACKAGE), noah!!.sourcePackages)
        assertEquals("You can't have Minks as pets in LA", may.messages.single().text)
        assertEquals(1, maya.messages.size)
        assertTrue(maya.replyTarget?.isDemo == true)
    }

    @Test
    fun conversationAttentionTracksNewerActivityWithoutPersistingMessageData() {
        val conversations = ConversationNotificationStore.groupConversations(
            sourceNotifications = DemoConversationData.notifications(now = 1_000_000L),
            replies = emptyList(),
        )
        val latest = latestConversationActivityAt(conversations)

        assertNotNull(latest)
        assertTrue(shouldShowConversationAttention(latest, acknowledgedThrough = 0L))
        assertFalse(shouldShowConversationAttention(latest, acknowledgedThrough = latest!!))
        assertFalse(shouldShowConversationAttention(null, acknowledgedThrough = 0L))
    }

    @Test
    fun conversationAttentionUsesIncomingMessageTimeInsteadOfRepostTime() {
        val conversation = conversation(
            notification = notification(
                postedAt = 9_000L,
                messages = listOf(message(id = "incoming", timestamp = 200L)),
            ),
        )

        assertEquals(200L, conversationActivityAt(conversation))
        assertFalse(shouldShowConversationAttention(conversationActivityAt(conversation), 200L))
    }

    @Test
    fun outgoingRepliesDoNotCreateConversationAttention() {
        val conversation = conversation(
            notification = notification(
                postedAt = 9_000L,
                messages = listOf(
                    message(id = "incoming", timestamp = 200L),
                    message(id = "outgoing", timestamp = 8_000L, isOutgoing = true),
                ),
            ),
        )

        assertEquals(200L, conversationActivityAt(conversation))
    }

    @Test
    fun reconcilerRejectsOlderPayloadForReusedNotificationKey() {
        val reconciler = ConversationNotificationReconciler()
        val current = notification(
            postedAt = 500L,
            messages = listOf(message(id = "newer", timestamp = 400L)),
        )
        val staleRepost = notification(
            postedAt = 900L,
            messages = listOf(message(id = "older", timestamp = 200L)),
        )

        assertTrue(reconciler.shouldDisplay(current))
        assertFalse(reconciler.shouldDisplay(staleRepost))
    }

    @Test
    fun reconcilerKeepsSuppressedContentHiddenButAcceptsANewMessage() {
        val reconciler = ConversationNotificationReconciler()
        val dismissed = notification(
            postedAt = 500L,
            messages = listOf(message(id = "first", timestamp = 400L)),
        )
        val staleRepost = dismissed.copy(
            postedAt = 900L,
            messages = listOf(message(id = "older-history", timestamp = 200L)) + dismissed.messages,
        )
        val genuinelyNew = notification(
            postedAt = 1_000L,
            messages = dismissed.messages + message(id = "second", timestamp = 950L),
        )

        reconciler.suppress(dismissed)

        assertFalse(reconciler.shouldDisplay(staleRepost))
        assertTrue(reconciler.shouldDisplay(genuinelyNew))
    }

    @Test
    fun reconcilerAcceptsDifferentContentWhenProviderTimestampsMatch() {
        val reconciler = ConversationNotificationReconciler()
        val first = notification(
            postedAt = 500L,
            messages = listOf(message(id = "first", timestamp = 400L)),
        )
        val second = notification(
            postedAt = 600L,
            messages = listOf(message(id = "second", timestamp = 400L)),
        )

        reconciler.suppress(first)

        assertTrue(reconciler.shouldDisplay(second))
    }

    @Test
    fun clearingReconcilerAllowsPreviouslySuppressedContentAgain() {
        val reconciler = ConversationNotificationReconciler()
        val dismissed = notification(
            postedAt = 500L,
            messages = listOf(message(id = "first", timestamp = 400L)),
        )
        reconciler.suppress(dismissed)
        assertFalse(reconciler.shouldDisplay(dismissed))

        reconciler.clear()

        assertTrue(reconciler.shouldDisplay(dismissed))
    }

    @Test
    fun onlyReadDeleteAndArchiveActionsResolveNotifications() {
        assertTrue(
            resolvesConversationNotification(Notification.Action.SEMANTIC_ACTION_MARK_AS_READ),
        )
        assertTrue(resolvesConversationNotification(Notification.Action.SEMANTIC_ACTION_DELETE))
        assertTrue(resolvesConversationNotification(Notification.Action.SEMANTIC_ACTION_ARCHIVE))
        assertFalse(resolvesConversationNotification(Notification.Action.SEMANTIC_ACTION_MUTE))
        assertFalse(resolvesConversationNotification(Notification.Action.SEMANTIC_ACTION_REPLY))
    }

    @Test
    fun samePersonInDifferentMessagingAppsRemainsSeparateMessages() {
        val messagesConversationId = messageThreadId(
            packageName = "com.google.android.apps.messaging",
            userSerial = 0L,
            isGroup = false,
            providerIdentity = "kelsey",
        )
        val whatsappConversationId = messageThreadId(
            packageName = "com.whatsapp",
            userSerial = 0L,
            isGroup = false,
            providerIdentity = "kelsey",
        )
        val messages = notification(
            key = "messages-key",
            conversationId = messagesConversationId,
            packageName = "com.google.android.apps.messaging",
            shortcutId = "kelsey-messages",
            postedAt = 200L,
            messages = listOf(
                message(
                    id = "messages-text",
                    timestamp = 200L,
                    conversationId = messagesConversationId,
                    notificationKey = "messages-key",
                    packageName = "com.google.android.apps.messaging",
                ),
            ),
            isDemo = true,
        )
        val whatsapp = notification(
            key = "whatsapp-key",
            conversationId = whatsappConversationId,
            packageName = "com.whatsapp",
            shortcutId = "kelsey-whatsapp",
            postedAt = 300L,
            messages = listOf(
                message(
                    id = "whatsapp-text",
                    timestamp = 300L,
                    conversationId = whatsappConversationId,
                    notificationKey = "whatsapp-key",
                    packageName = "com.whatsapp",
                ),
            ),
            isDemo = true,
        )

        val conversations = ConversationNotificationStore.groupConversations(
            sourceNotifications = listOf(messages, whatsapp),
            replies = emptyList(),
        )

        assertEquals(
            setOf(messagesConversationId, whatsappConversationId),
            conversations.map(NotificationConversation::id).toSet(),
        )
        assertEquals(2, conversations.size)
        assertTrue(conversations.all { it.replyTarget != null })
    }

    @Test
    fun sameProviderShortcutStaysSeparateAcrossAndroidProfiles() {
        val personal = notification(
            key = "personal-key",
            conversationId = messageThreadId("chat.app", 0L, false, "shared-shortcut"),
            packageName = "chat.app",
            userSerial = 0L,
            shortcutId = "shared-shortcut",
            postedAt = 200L,
            messages = listOf(
                message(
                    "personal",
                    200L,
                    conversationId = messageThreadId("chat.app", 0L, false, "shared-shortcut"),
                    notificationKey = "personal-key",
                ),
            ),
        )
        val work = notification(
            key = "work-key",
            conversationId = messageThreadId("chat.app", 10L, false, "shared-shortcut"),
            packageName = "chat.app",
            userSerial = 10L,
            isWorkProfile = true,
            shortcutId = "shared-shortcut",
            postedAt = 300L,
            messages = listOf(
                message(
                    "work",
                    300L,
                    conversationId = messageThreadId("chat.app", 10L, false, "shared-shortcut"),
                    notificationKey = "work-key",
                ),
            ),
        )

        val conversations = ConversationNotificationStore.groupConversations(
            sourceNotifications = listOf(personal, work),
            replies = emptyList(),
        )

        assertEquals(setOf(0L, 10L), conversations.map { it.userSerial }.toSet())
        assertTrue(conversations.single { it.userSerial == 10L }.isWorkProfile)
    }

    @Test
    fun messageRetainsGroupIdentityForFavoriteSafety() {
        val group = notification(
            key = "group-key",
            conversationId = messageThreadId("chat.app", 0L, true, "team-room"),
            packageName = "chat.app",
            shortcutId = "team-room",
            postedAt = 200L,
            messages = listOf(
                message(
                    "group",
                    200L,
                    conversationId = messageThreadId("chat.app", 0L, true, "team-room"),
                    notificationKey = "group-key",
                ),
            ),
            isGroupConversation = true,
        )

        val message = ConversationNotificationStore.groupConversations(
            sourceNotifications = listOf(group),
            replies = emptyList(),
        ).single()

        assertTrue(message.isGroupConversation)
    }

    @Test
    fun laterAndroidSnapshotKeepsOnlyFavoriteMessageOutsideSystemDrawer() {
        val first = notification(
            key = "first-key",
            conversationId = "first-conversation",
            postedAt = 200L,
            messages = listOf(
                message(
                    id = "first-message",
                    timestamp = 200L,
                    conversationId = "first-conversation",
                    notificationKey = "first-key",
                ),
            ),
        )
        val second = notification(
            key = "second-key",
            conversationId = "second-conversation",
            postedAt = 300L,
            messages = listOf(
                message(
                    id = "second-message",
                    timestamp = 300L,
                    conversationId = "second-conversation",
                    notificationKey = "second-key",
                ),
            ),
        )

        try {
            ConversationNotificationStore.clearLocalData()
            ConversationNotificationStore.replaceActiveNotifications(listOf(first))
            ConversationNotificationStore.updateFavoriteConversationIds(
                setOf("first-conversation"),
            )
            ConversationNotificationStore.replaceActiveNotifications(listOf(second))

            assertEquals(
                setOf("first-conversation", "second-conversation"),
                ConversationNotificationStore.currentConversations().map { it.id }.toSet(),
            )
        } finally {
            ConversationNotificationStore.clearLocalData()
        }
    }

    @Test
    fun systemRemovalClearsOrdinaryMessageButRetainsFavoriteMessage() {
        val ordinary = notification(
            key = "ordinary-key",
            conversationId = "ordinary-conversation",
            postedAt = 200L,
            messages = listOf(
                message(
                    id = "ordinary-message",
                    timestamp = 200L,
                    conversationId = "ordinary-conversation",
                    notificationKey = "ordinary-key",
                ),
            ),
        )
        val favorite = notification(
            key = "favorite-key",
            conversationId = "favorite-conversation",
            postedAt = 300L,
            messages = listOf(
                message(
                    id = "favorite-message",
                    timestamp = 300L,
                    conversationId = "favorite-conversation",
                    notificationKey = "favorite-key",
                ),
            ),
        )

        try {
            ConversationNotificationStore.clearLocalData()
            ConversationNotificationStore.replaceActiveNotifications(listOf(ordinary, favorite))
            ConversationNotificationStore.updateFavoriteConversationIds(
                setOf("favorite-conversation"),
            )

            ConversationNotificationStore.systemNotificationRemoved("ordinary-key")
            ConversationNotificationStore.systemNotificationRemoved("favorite-key")

            assertEquals(
                listOf("favorite-conversation"),
                ConversationNotificationStore.currentConversations().map { it.id },
            )
        } finally {
            ConversationNotificationStore.clearLocalData()
        }
    }

    @Test
    fun unresolvedRemovalDefersUntilFavoriteMembershipFinishes() {
        val ordinary = notification(
            key = "ordinary-key",
            conversationId = "ordinary-conversation",
            postedAt = 200L,
            messages = listOf(
                message(
                    id = "ordinary-message",
                    timestamp = 200L,
                    conversationId = "ordinary-conversation",
                    notificationKey = "ordinary-key",
                ),
            ),
        )

        try {
            ConversationNotificationStore.clearLocalData()
            ConversationNotificationStore.upsertNotification(ordinary)
            ConversationNotificationStore.systemNotificationRemoved("ordinary-key")

            assertEquals(1, ConversationNotificationStore.currentConversations().size)

            ConversationNotificationStore.updateFavoriteConversationIds(emptySet())

            assertTrue(ConversationNotificationStore.currentConversations().isEmpty())
        } finally {
            ConversationNotificationStore.clearLocalData()
        }
    }

    @Test
    fun explicitMessagesDismissClearsRetainedCopyWithoutListenerConnection() {
        val retained = notification(
            key = "retained-key",
            conversationId = "retained-conversation",
            postedAt = 200L,
            messages = listOf(
                message(
                    id = "retained-message",
                    timestamp = 200L,
                    conversationId = "retained-conversation",
                    notificationKey = "retained-key",
                ),
            ),
        )

        try {
            ConversationNotificationStore.clearLocalData()
            ConversationNotificationStore.replaceActiveNotifications(listOf(retained))
            ConversationNotificationStore.updateFavoriteConversationIds(
                setOf("retained-conversation"),
            )
            ConversationNotificationStore.systemNotificationRemoved("retained-key")
            val conversation = ConversationNotificationStore.currentConversations().single()

            assertTrue(ConversationNotificationStore.dismissConversation(conversation))
            assertTrue(ConversationNotificationStore.currentConversations().isEmpty())
        } finally {
            ConversationNotificationStore.clearLocalData()
        }
    }

    private fun conversation(notification: ConversationNotification) = NotificationConversation(
        id = notification.conversationId,
        name = notification.conversationName,
        notifications = listOf(notification),
        messages = notification.messages,
    )

    private fun notification(
        key: String = "notification-key",
        conversationId: String = "conversation-id",
        packageName: String = "message.app",
        userSerial: Long = 0L,
        isWorkProfile: Boolean = false,
        shortcutId: String? = null,
        postedAt: Long,
        messages: List<ConversationMessage>,
        isGroupConversation: Boolean = false,
        isDemo: Boolean = false,
    ) = ConversationNotification(
        key = key,
        conversationId = conversationId,
        conversationName = "Conversation",
        packageName = packageName,
        appName = "Messages",
        postedAt = postedAt,
        isDismissible = true,
        messages = messages,
        contentIntent = null,
        replyAction = null,
        userSerial = userSerial,
        isWorkProfile = isWorkProfile,
        shortcutId = shortcutId,
        isGroupConversation = isGroupConversation,
        isDemo = isDemo,
    )

    private fun message(
        id: String,
        timestamp: Long,
        isOutgoing: Boolean = false,
        conversationId: String = "conversation-id",
        notificationKey: String = "notification-key",
        packageName: String = "message.app",
    ) = ConversationMessage(
        id = id,
        conversationId = conversationId,
        notificationKey = notificationKey,
        packageName = packageName,
        appName = "Messages",
        text = id,
        timestamp = timestamp,
        senderName = if (isOutgoing) null else "Sender",
        isOutgoing = isOutgoing,
    )
}
