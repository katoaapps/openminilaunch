package com.katoaapps.openminilaunch.ui.conversations

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import com.katoaapps.openminilaunch.R

internal const val CONVERSATION_FEATURE_TOUR_ID = "conversation_center_walkthrough_v1"

internal data class ConversationTourStep(
    val scene: ConversationTourScene,
    val section: ConversationSection,
    val target: ConversationTourTarget,
    val titleRes: Int,
    val descriptionRes: Int,
)

internal val conversationTourSteps = listOf(
    ConversationTourStep(
        ConversationTourScene.MESSAGE_LIST,
        ConversationSection.MESSAGES,
        ConversationTourTarget.MESSAGE_CARD,
        R.string.messages,
        R.string.conversation_walkthrough_message_card,
    ),
    ConversationTourStep(
        ConversationTourScene.MESSAGE_DETAIL,
        ConversationSection.MESSAGES,
        ConversationTourTarget.MESSAGE_ACTION_BUTTON,
        R.string.chat_actions,
        R.string.conversation_walkthrough_message_actions,
    ),
    ConversationTourStep(
        ConversationTourScene.MESSAGE_ACTIONS,
        ConversationSection.MESSAGES,
        ConversationTourTarget.ACTION_OPEN_CHAT,
        R.string.open_conversation,
        R.string.conversation_walkthrough_open_conversation,
    ),
    ConversationTourStep(
        ConversationTourScene.MESSAGE_ACTIONS,
        ConversationSection.MESSAGES,
        ConversationTourTarget.ACTION_ADD_FAVORITE,
        R.string.add_to_favorites,
        R.string.conversation_walkthrough_add_favorite,
    ),
    ConversationTourStep(
        ConversationTourScene.MESSAGE_ACTIONS,
        ConversationSection.MESSAGES,
        ConversationTourTarget.ACTION_LINK_CONTACT,
        R.string.link_to_contact,
        R.string.conversation_walkthrough_link_contact,
    ),
    ConversationTourStep(
        ConversationTourScene.CONTACT_LINKER,
        ConversationSection.MESSAGES,
        ConversationTourTarget.CONTACT_LIST,
        R.string.contacts,
        R.string.conversation_walkthrough_contact_list,
    ),
    ConversationTourStep(
        ConversationTourScene.FAVORITES_LIST,
        ConversationSection.FAVORITES,
        ConversationTourTarget.FAVORITE_CARD,
        R.string.favorites,
        R.string.conversation_walkthrough_favorite_card,
    ),
    ConversationTourStep(
        ConversationTourScene.FAVORITE_QUICK_SETTINGS,
        ConversationSection.FAVORITES,
        ConversationTourTarget.PREFERRED_MESSENGER,
        R.string.preferred_messenger,
        R.string.conversation_walkthrough_preferred_messenger,
    ),
    ConversationTourStep(
        ConversationTourScene.FAVORITE_QUICK_SETTINGS,
        ConversationSection.FAVORITES,
        ConversationTourTarget.CALL_WITH,
        R.string.call_with,
        R.string.conversation_walkthrough_call_with,
    ),
    ConversationTourStep(
        ConversationTourScene.FAVORITE_QUICK_SETTINGS,
        ConversationSection.FAVORITES,
        ConversationTourTarget.ATTENTION_COLOR,
        R.string.favorite_attention_color,
        R.string.conversation_walkthrough_attention_color,
    ),
    ConversationTourStep(
        ConversationTourScene.FAVORITE_ACTIONS,
        ConversationSection.FAVORITES,
        ConversationTourTarget.OPEN_CONTACTS,
        R.string.open_in_contacts,
        R.string.conversation_walkthrough_open_contacts,
    ),
    ConversationTourStep(
        ConversationTourScene.FAVORITE_ACTIONS,
        ConversationSection.FAVORITES,
        ConversationTourTarget.OPEN_PREFERRED_APP,
        R.string.open_chat,
        R.string.conversation_walkthrough_open_preferred_app,
    ),
    ConversationTourStep(
        ConversationTourScene.FAVORITE_ACTIONS,
        ConversationSection.FAVORITES,
        ConversationTourTarget.MESSAGE_BUTTON,
        R.string.message,
        R.string.conversation_walkthrough_message_contact,
    ),
    ConversationTourStep(
        ConversationTourScene.FAVORITE_ACTIONS,
        ConversationSection.FAVORITES,
        ConversationTourTarget.CALL_BUTTON,
        R.string.call,
        R.string.conversation_walkthrough_call_contact,
    ),
    ConversationTourStep(
        ConversationTourScene.FAVORITE_CLIENTS,
        ConversationSection.FAVORITES,
        ConversationTourTarget.EXAMPLE_CLIENT,
        R.string.app_shortcuts,
        R.string.conversation_walkthrough_example_client,
    ),
    ConversationTourStep(
        ConversationTourScene.FAVORITE_CLIENTS,
        ConversationSection.FAVORITES,
        ConversationTourTarget.LINKED_CHATS,
        R.string.linked_messaging_clients,
        R.string.conversation_walkthrough_linked_chats,
    ),
    ConversationTourStep(
        ConversationTourScene.CLIENT_LINKER,
        ConversationSection.FAVORITES,
        ConversationTourTarget.MAIN_MESSENGER_APP,
        R.string.main_messenger_app,
        R.string.conversation_walkthrough_main_messenger,
    ),
    ConversationTourStep(
        ConversationTourScene.CLIENT_LINKER,
        ConversationSection.FAVORITES,
        ConversationTourTarget.LINKED_APP_CHATS,
        R.string.link_messaging_clients,
        R.string.conversation_walkthrough_app_chats,
    ),
    ConversationTourStep(
        ConversationTourScene.SHORTCUTS_LIST,
        ConversationSection.SHORTCUTS,
        ConversationTourTarget.SHORTCUT_CARD,
        R.string.app_shortcuts,
        R.string.conversation_walkthrough_shortcut_card,
    ),
    ConversationTourStep(
        ConversationTourScene.SHORTCUT_ACTIONS,
        ConversationSection.SHORTCUTS,
        ConversationTourTarget.SHORTCUT_ACTIONS,
        R.string.app_shortcuts,
        R.string.conversation_walkthrough_shortcut_actions,
    ),
)

@Composable
internal fun ConversationFeatureTour(
    registry: ConversationTourTargetRegistry,
    currentIndex: Int,
    onCurrentIndexChanged: (Int) -> Unit,
    onComplete: () -> Unit,
) {
    val step = conversationTourSteps[currentIndex]
    val targetBounds = registry[step.target]

    BackHandler {
        if (currentIndex > 0) onCurrentIndexChanged(currentIndex - 1)
    }

    ConversationSpotlightOverlay(
        step = step,
        index = currentIndex,
        count = conversationTourSteps.size,
        targetBoundsInRoot = targetBounds,
        onPrevious = {
            if (currentIndex > 0) onCurrentIndexChanged(currentIndex - 1)
        },
        onNext = {
            if (currentIndex < conversationTourSteps.lastIndex) {
                onCurrentIndexChanged(currentIndex + 1)
            } else {
                onComplete()
            }
        },
    )
}
