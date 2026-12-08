package com.katoaapps.openminilaunch.data

import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf

/**
 * Controls which app/profile sections are discoverable in Conversation Center > Shortcuts.
 *
 * A missing preference means every current and future provider is visible. An explicit empty set is
 * valid and hides every provider section without deleting favorites or Smart Compose routes.
 */
internal class ConversationShortcutPreferenceStore(private val prefs: SharedPreferences) {
    val visibleProviderKeys = mutableStateListOf<String>().apply {
        addAll(prefs.getStringSet(VISIBLE_PROVIDER_KEYS, emptySet()).orEmpty().sorted())
    }
    val usesAllProviders = mutableStateOf(!prefs.contains(VISIBLE_PROVIDER_KEYS))

    fun isVisible(providerKey: String): Boolean =
        isConversationShortcutProviderVisible(
            usesAllProviders = usesAllProviders.value,
            visibleProviderKeys = visibleProviderKeys,
            providerKey = providerKey,
        )

    fun replaceVisibleProviders(providerKeys: Set<String>) {
        usesAllProviders.value = false
        visibleProviderKeys.clear()
        visibleProviderKeys.addAll(providerKeys.sorted())
        prefs.edit().putStringSet(VISIBLE_PROVIDER_KEYS, providerKeys).apply()
    }

    fun useAllProviders() {
        usesAllProviders.value = true
        visibleProviderKeys.clear()
        prefs.edit().remove(VISIBLE_PROVIDER_KEYS).apply()
    }

    private companion object {
        const val VISIBLE_PROVIDER_KEYS = "conversation_shortcut_visible_provider_keys"
    }
}

internal fun conversationShortcutProviderKey(packageName: String, userSerial: Long): String =
    "$userSerial:$packageName"

internal fun isConversationShortcutProviderVisible(
    usesAllProviders: Boolean,
    visibleProviderKeys: Collection<String>,
    providerKey: String,
): Boolean = usesAllProviders || providerKey in visibleProviderKeys
