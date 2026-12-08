package com.katoaapps.openminilaunch.ui.magic.communication

import com.katoaapps.openminilaunch.features.conversations.ConversationNotification
import com.katoaapps.openminilaunch.features.conversations.NotificationConversation
import org.junit.Assert.assertEquals
import org.junit.Test

class ConversationCenterTargetsTest {
    @Test fun conversationCenterResultsFilterByPersonOrProvider() {
        val kelsey = conversation("kelsey", "Kelsey", "Messages")
        val lunch = conversation("lunch", "Lunch", "Slack")
        val conversations = listOf(kelsey, lunch)

        assertEquals(listOf("kelsey"), conversationCenterTargets(conversations, "kel").map { it.conversationId })
        assertEquals(listOf("lunch"), conversationCenterTargets(conversations, "slack").map { it.conversationId })
        assertEquals(
            listOf("kelsey", "lunch"),
            conversationCenterTargets(conversations, "").map { it.conversationId },
        )
    }

    @Test fun conversationCenterResultsKeepProvidersDistinctAndUseNewestRoute() {
        val conversation = NotificationConversation(
            id = "kelsey",
            name = "Kelsey",
            notifications = listOf(
                notification("old-messages", "kelsey", "Messages", "com.google.messages", 1L),
                notification("whatsapp", "kelsey", "WhatsApp", "com.whatsapp", 2L),
                notification("new-messages", "kelsey", "Messages", "com.google.messages", 3L),
            ),
            messages = emptyList(),
        )

        val targets = conversationCenterTargets(listOf(conversation), "")

        assertEquals(listOf("com.google.messages", "com.whatsapp"), targets.map { it.packageName })
        assertEquals(listOf(3L, 2L), targets.map { it.postedAt })
    }

    @Test fun recentConversationVisibilityHonorsEachAppProfile() {
        val conversation = NotificationConversation(
            id = "team",
            name = "Team",
            notifications = listOf(
                notification(
                    "personal",
                    "team",
                    "Slack",
                    "com.slack",
                    1L,
                    userSerial = 10L,
                ),
                notification(
                    "work",
                    "team",
                    "Slack",
                    "com.slack",
                    2L,
                    userSerial = 20L,
                ),
            ),
            messages = emptyList(),
        )

        val targets = conversationCenterTargets(listOf(conversation), "")
        val visibleTargets = targets.filterVisibleProviders { packageName, userSerial ->
            packageName == "com.slack" && userSerial == 10L
        }

        assertEquals(listOf(20L, 10L), targets.map { it.userSerial })
        assertEquals(listOf(10L), visibleTargets.map { it.userSerial })
    }

    private fun conversation(
        id: String,
        name: String,
        appName: String,
    ): NotificationConversation {
        val notification = notification(
            key = "key:$id",
            conversationId = id,
            appName = appName,
            packageName = "com.example.${appName.lowercase()}",
            postedAt = 1L,
        )
        return NotificationConversation(
            id = id,
            name = name,
            notifications = listOf(notification),
            messages = emptyList(),
        )
    }

    private fun notification(
        key: String,
        conversationId: String,
        appName: String,
        packageName: String,
        postedAt: Long,
        userSerial: Long = 0L,
    ) = ConversationNotification(
        key = key,
        conversationId = conversationId,
        conversationName = conversationId,
        packageName = packageName,
        appName = appName,
        postedAt = postedAt,
        isDismissible = true,
        messages = emptyList(),
        contentIntent = null,
        replyAction = null,
        userSerial = userSerial,
        isDemo = true,
    )
}
