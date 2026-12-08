package com.katoaapps.openminilaunch.ui.conversations

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned

internal enum class ConversationTourTarget {
    MESSAGE_CARD,
    MESSAGE_ACTION_BUTTON,
    ACTION_OPEN_CHAT,
    ACTION_ADD_FAVORITE,
    ACTION_LINK_CONTACT,
    CONTACT_LIST,
    FAVORITE_CARD,
    PREFERRED_MESSENGER,
    CALL_WITH,
    ATTENTION_COLOR,
    OPEN_CONTACTS,
    OPEN_PREFERRED_APP,
    MESSAGE_BUTTON,
    CALL_BUTTON,
    EXAMPLE_CLIENT,
    LINKED_CHATS,
    MAIN_MESSENGER_APP,
    LINKED_APP_CHATS,
    SHORTCUT_CARD,
    SHORTCUT_ACTIONS,
}

/** Geometry published by deterministic fake walkthrough content. */
@Stable
internal class ConversationTourTargetRegistry {
    private val targetBounds = mutableStateMapOf<ConversationTourTarget, Rect>()

    operator fun get(target: ConversationTourTarget): Rect? = targetBounds[target]

    fun update(target: ConversationTourTarget, bounds: Rect) {
        targetBounds[target] = bounds
    }

    fun remove(target: ConversationTourTarget) {
        targetBounds.remove(target)
    }
}

@Composable
internal fun rememberConversationTourTargetRegistry(): ConversationTourTargetRegistry = remember {
    ConversationTourTargetRegistry()
}

internal fun Modifier.conversationTourTarget(
    registry: ConversationTourTargetRegistry,
    target: ConversationTourTarget,
): Modifier = composed {
    DisposableEffect(registry, target) {
        onDispose { registry.remove(target) }
    }
    onGloballyPositioned { coordinates ->
        registry.update(target, coordinates.boundsInRoot())
    }
}
