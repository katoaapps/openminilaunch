package com.katoaapps.openminilaunch.features.backup

import com.katoaapps.openminilaunch.features.contacts.AndroidFavoriteMessagingTransfer
import com.katoaapps.openminilaunch.features.contacts.AndroidFavoriteMessagingTransferEntry
import com.katoaapps.openminilaunch.features.contacts.AndroidFavoriteMessagingTransfers
import com.katoaapps.openminilaunch.features.contacts.PortableFavoriteEndpointMapping
import com.katoaapps.openminilaunch.features.contacts.PortableFavoriteMessagingClient
import com.katoaapps.openminilaunch.features.contacts.PortableFavoriteProviderPreference
import org.json.JSONArray
import org.json.JSONObject

/** Strict JSON boundary for declarative Favorite choices; learned Smart Compose state is absent. */
internal object FavoriteMessagingBackupCodec {
    fun encode(transfer: AndroidFavoriteMessagingTransfer): JSONObject {
        require(AndroidFavoriteMessagingTransfers.valid(transfer)) {
            "Invalid Android Favorite messaging transfer"
        }
        return JSONObject().apply {
            put("scopeKey", transfer.scopeKey)
            put("entries", JSONArray().apply {
                transfer.entries.forEach { entry -> put(entry.toJson()) }
            })
        }
    }

    fun decode(json: JSONObject?): AndroidFavoriteMessagingTransfer? {
        val source = json ?: return null
        val entriesJson = source.optJSONArray("entries") ?: return null
        if (entriesJson.length() !in 1..AndroidFavoriteMessagingTransfers.MAX_TRANSFER_ENTRIES) {
            return null
        }
        val transfer = runCatching {
            AndroidFavoriteMessagingTransfer(
                scopeKey = source.getString("scopeKey"),
                entries = List(entriesJson.length()) { index ->
                    entriesJson.getJSONObject(index).decodeEntry()
                },
            )
        }.getOrNull() ?: return null
        return transfer.takeIf(AndroidFavoriteMessagingTransfers::valid)
    }

    private fun AndroidFavoriteMessagingTransferEntry.toJson() = JSONObject().apply {
        put("contactTokens", JSONArray().apply { contactTokens.forEach(::put) })
        preferredPhoneToken?.let { put("preferredPhoneToken", it) }
        providerPreference?.let { put("providerPreference", it.toJson()) }
        put("endpointMappings", JSONArray().apply {
            endpointMappings.forEach { mapping -> put(mapping.toJson()) }
        })
    }

    private fun PortableFavoriteProviderPreference.toJson() = JSONObject().apply {
        when (this@toJson) {
            PortableFavoriteProviderPreference.SystemMessages -> put("type", "systemMessages")
            is PortableFavoriteProviderPreference.Integration -> {
                put("type", "integration")
                put("integrationId", integrationId)
                put("packageName", packageName)
                workProfile?.let { put("workProfile", it) }
            }
        }
    }

    private fun PortableFavoriteEndpointMapping.toJson() = JSONObject().apply {
        put("endpointToken", endpointToken)
        put("clients", JSONArray().apply { clients.forEach { client -> put(client.toJson()) } })
        preferredClientIndex?.let { put("preferredClientIndex", it) }
    }

    private fun PortableFavoriteMessagingClient.toJson() = JSONObject().apply {
        when (this@toJson) {
            is PortableFavoriteMessagingClient.App -> put("type", "app")
            is PortableFavoriteMessagingClient.Shortcut -> {
                put("type", "shortcut")
                put("shortcutId", shortcutId)
            }
        }
        put("integrationId", integrationId)
        put("packageName", packageName)
        put("workProfile", workProfile)
    }

    private fun JSONObject.decodeEntry(): AndroidFavoriteMessagingTransferEntry =
        AndroidFavoriteMessagingTransferEntry(
            contactTokens = getJSONArray("contactTokens").strings(),
            preferredPhoneToken = optNullableString("preferredPhoneToken"),
            providerPreference = optJSONObject("providerPreference")?.decodePreference(),
            endpointMappings = getJSONArray("endpointMappings").objects { decodeMapping() },
        )

    private fun JSONObject.decodePreference(): PortableFavoriteProviderPreference =
        when (getString("type")) {
            "systemMessages" -> PortableFavoriteProviderPreference.SystemMessages
            "integration" -> PortableFavoriteProviderPreference.Integration(
                integrationId = getString("integrationId"),
                packageName = getString("packageName"),
                workProfile = if (has("workProfile")) getBoolean("workProfile") else null,
            )
            else -> error("Unknown Favorite provider preference")
        }

    private fun JSONObject.decodeMapping(): PortableFavoriteEndpointMapping =
        PortableFavoriteEndpointMapping(
            endpointToken = getString("endpointToken"),
            clients = getJSONArray("clients").objects { decodeClient() },
            preferredClientIndex = if (has("preferredClientIndex")) {
                getInt("preferredClientIndex")
            } else {
                null
            },
        )

    private fun JSONObject.decodeClient(): PortableFavoriteMessagingClient {
        val integrationId = getString("integrationId")
        val packageName = getString("packageName")
        val workProfile = getBoolean("workProfile")
        return when (getString("type")) {
            "app" -> PortableFavoriteMessagingClient.App(
                integrationId = integrationId,
                packageName = packageName,
                workProfile = workProfile,
            )
            "shortcut" -> PortableFavoriteMessagingClient.Shortcut(
                integrationId = integrationId,
                packageName = packageName,
                shortcutId = getString("shortcutId"),
                workProfile = workProfile,
            )
            else -> error("Unknown Favorite messaging client")
        }
    }

    private fun JSONArray.strings(): List<String> = List(length()) { index -> getString(index) }

    private inline fun <T> JSONArray.objects(block: JSONObject.() -> T): List<T> =
        List(length()) { index -> getJSONObject(index).block() }

    private fun JSONObject.optNullableString(key: String): String? =
        if (!has(key) || isNull(key)) null else getString(key)
}
