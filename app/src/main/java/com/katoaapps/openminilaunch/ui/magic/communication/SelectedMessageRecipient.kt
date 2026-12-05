package com.katoaapps.openminilaunch.ui.magic.communication

import com.katoaapps.openminilaunch.model.CommunicationRecipient
import com.katoaapps.openminilaunch.model.LauncherShortcutTarget
import org.json.JSONObject

/** One mutually exclusive recipient selection retained while the user writes an @ message. */
internal sealed interface SelectedMessageRecipient {
    val recipient: CommunicationRecipient?
    val conversationShortcut: LauncherShortcutTarget?
    val providerPackage: String?
    val label: String

    data class AddressRecipient(
        override val recipient: CommunicationRecipient,
        override val providerPackage: String? = null,
        /** True when null deliberately means System Messages instead of launcher-wide behavior. */
        val providerRouteOverridden: Boolean = false,
    ) : SelectedMessageRecipient {
        override val conversationShortcut: LauncherShortcutTarget? = null
        override val label: String = recipient.displayName
    }

    data class ConversationRecipient(
        override val conversationShortcut: LauncherShortcutTarget,
        override val recipient: CommunicationRecipient? = null,
    ) : SelectedMessageRecipient {
        override val providerPackage: String = conversationShortcut.packageName
        override val label: String = conversationShortcut.label
    }

    /** One exact, currently visible thread selected from Mink's Conversations surface. */
    data class ActiveConversationRecipient(
        val conversationId: String,
        override val label: String,
        override val providerPackage: String,
        val userSerial: Long? = null,
    ) : SelectedMessageRecipient {
        override val recipient: CommunicationRecipient? = null
        override val conversationShortcut: LauncherShortcutTarget? = null
    }
}

internal fun SelectedMessageRecipient.detail(appLabel: (String) -> String): String? =
    providerPackage?.let(appLabel) ?: recipient?.detail

internal fun SelectedMessageRecipient.snapshot(): String = JSONObject().apply {
    when (this@snapshot) {
        is SelectedMessageRecipient.AddressRecipient -> {
            put("type", "address")
            put("address", recipient.address)
            put("name", recipient.displayName)
            put("detail", recipient.detail)
            put("entered", recipient.userEntered)
            put("lookupKey", recipient.contactLookupKey.orEmpty())
            put("favoriteEndpoint", recipient.favoriteEndpointFingerprint.orEmpty())
            put("package", providerPackage.orEmpty())
            put("providerRouteOverridden", providerRouteOverridden)
        }
        is SelectedMessageRecipient.ConversationRecipient -> {
            put("type", "conversation")
            put("label", conversationShortcut.label)
            put("package", conversationShortcut.packageName)
            put("id", conversationShortcut.shortcutId)
            put("serial", conversationShortcut.userSerial)
            put("work", conversationShortcut.isWorkProfile)
            put("available", conversationShortcut.isAvailable)
            put("key", conversationShortcut.selectionKey)
            recipient?.let { fallback ->
                put("fallbackAddress", fallback.address)
                put("fallbackName", fallback.displayName)
                put("fallbackDetail", fallback.detail)
                put("fallbackLookupKey", fallback.contactLookupKey.orEmpty())
                put("fallbackFavoriteEndpoint", fallback.favoriteEndpointFingerprint.orEmpty())
            }
        }
        is SelectedMessageRecipient.ActiveConversationRecipient -> {
            put("type", "active_conversation")
            put("conversationId", conversationId)
            put("label", label)
            put("package", providerPackage)
            userSerial?.let { put("serial", it) }
        }
    }
}.toString()

internal fun recipientFromSnapshot(snapshot: String): SelectedMessageRecipient? = runCatching {
    val json = JSONObject(snapshot)
    when (json.getString("type")) {
        "address" -> SelectedMessageRecipient.AddressRecipient(
            recipient = CommunicationRecipient(
                address = json.getString("address"),
                displayName = json.getString("name"),
                detail = json.getString("detail"),
                userEntered = json.optBoolean("entered"),
                contactLookupKey = json.optString("lookupKey").takeIf(String::isNotBlank),
                favoriteEndpointFingerprint = json.optString("favoriteEndpoint")
                    .takeIf(String::isNotBlank),
            ),
            providerPackage = json.optString("package").takeIf(String::isNotBlank),
            providerRouteOverridden = json.optBoolean("providerRouteOverridden"),
        )
        "conversation" -> SelectedMessageRecipient.ConversationRecipient(
            conversationShortcut = LauncherShortcutTarget(
                label = json.getString("label"),
                packageName = json.getString("package"),
                shortcutId = json.getString("id"),
                userSerial = json.getLong("serial"),
                isWorkProfile = json.getBoolean("work"),
                isAvailable = json.optBoolean("available", true),
                selectionKey = json.getString("key"),
            ),
            recipient = json.optString("fallbackAddress")
                .takeIf(String::isNotBlank)
                ?.let { address ->
                    CommunicationRecipient(
                        address = address,
                        displayName = json.optString("fallbackName").ifBlank {
                            json.getString("label")
                        },
                        detail = json.optString("fallbackDetail"),
                        contactLookupKey = json.optString("fallbackLookupKey")
                            .takeIf(String::isNotBlank),
                        favoriteEndpointFingerprint = json.optString("fallbackFavoriteEndpoint")
                            .takeIf(String::isNotBlank),
                    )
                },
        )
        "active_conversation" -> SelectedMessageRecipient.ActiveConversationRecipient(
            conversationId = json.getString("conversationId"),
            label = json.getString("label"),
            providerPackage = json.getString("package"),
            userSerial = if (json.has("serial")) json.getLong("serial") else null,
        )
        else -> null
    }
}.getOrNull()
