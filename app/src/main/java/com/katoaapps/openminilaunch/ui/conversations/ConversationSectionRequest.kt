package com.katoaapps.openminilaunch.ui.conversations

/** One-shot navigation to a tab, with a token preserved when the workspace is recreated. */
internal data class ConversationSectionRequest(
    val section: ConversationSection,
    val token: Long,
) {
    companion object {
        fun parse(sectionName: String?, token: Long): ConversationSectionRequest? {
            if (token <= 0L) return null
            val section = ConversationSection.entries.firstOrNull { it.name == sectionName }
                ?: return null
            return ConversationSectionRequest(section, token)
        }
    }
}
