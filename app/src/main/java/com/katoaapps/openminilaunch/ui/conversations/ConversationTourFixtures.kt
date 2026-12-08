package com.katoaapps.openminilaunch.ui.conversations

internal enum class ConversationTourScene {
    MESSAGE_LIST,
    MESSAGE_DETAIL,
    MESSAGE_ACTIONS,
    CONTACT_LINKER,
    FAVORITES_LIST,
    FAVORITE_QUICK_SETTINGS,
    FAVORITE_ACTIONS,
    FAVORITE_CLIENTS,
    CLIENT_LINKER,
    SHORTCUTS_LIST,
    SHORTCUT_ACTIONS,
}

/** Stable fake content used only by the Conversation Center walkthrough. */
internal object ConversationTourFixtures {
    const val CONTACT_NAME = "May Wong"
    const val MESSAGE = "Did you order the photos?"
    const val PREVIOUS_MESSAGE = "I sent the final gallery yesterday."
    const val PHONE_NUMBER = "(415) 555-0142"
    const val GOOGLE_MESSAGES = "Google Messages"
    const val WHATSAPP = "WhatsApp"
    const val TELEGRAM = "Telegram"
    const val DISCORD = "Discord"
}
