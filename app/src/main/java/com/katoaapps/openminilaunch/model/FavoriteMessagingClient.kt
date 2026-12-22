package com.katoaapps.openminilaunch.model

import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreference
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreferenceTarget

/** One exact messaging destination that an Android favorite may link to an endpoint. */
internal sealed interface FavoriteMessagingClient {
    val key: String
    val label: String
    val packageName: String
    val userSerial: Long
    val workProfile: Boolean
    val preference: SmartComposeRoutePreference

    /** An installed messaging app addressed through the contact endpoint. */
    data class App(
        val integrationId: String,
        override val packageName: String,
        override val label: String,
        override val userSerial: Long,
        override val workProfile: Boolean = false,
    ) : FavoriteMessagingClient {
        init {
            require(integrationId.isNotBlank())
            require(packageName.isNotBlank())
            require(label.isNotBlank())
            require(userSerial >= 0L)
        }

        override val key: String = buildString {
            append("app:")
            append(integrationId)
            append(':')
            append(userSerial)
            append(':')
            append(packageName)
        }
        override val preference: SmartComposeRoutePreference =
            SmartComposeRoutePreference.Integration(
                SmartComposeRoutePreferenceTarget(
                    integrationId = integrationId,
                    packageName = packageName,
                    userSerial = userSerial,
                ),
            )
    }

    /** One app-published conversation shortcut in one exact Android profile. */
    data class Shortcut(
        override val packageName: String,
        val shortcutId: String,
        override val userSerial: Long,
        override val workProfile: Boolean,
        override val label: String,
        val preferenceTarget: SmartComposeRoutePreferenceTarget,
    ) : FavoriteMessagingClient {
        init {
            require(packageName.isNotBlank())
            require(shortcutId.isNotBlank())
            require(userSerial >= 0L)
            require(label.isNotBlank())
            require(preferenceTarget.packageName == packageName)
            require(preferenceTarget.userSerial == userSerial)
            require(preferenceTarget.isExactConversation)
        }

        override val key: String = launcherShortcutSelectionKey(
            userSerial = userSerial,
            packageName = packageName,
            shortcutId = shortcutId,
        )
        override val preference: SmartComposeRoutePreference =
            SmartComposeRoutePreference.Integration(preferenceTarget)

        fun toLauncherTarget(): LauncherShortcutTarget = LauncherShortcutTarget(
            label = label,
            packageName = packageName,
            shortcutId = shortcutId,
            userSerial = userSerial,
            isWorkProfile = workProfile,
        )
    }
}

/** User-owned client mapping for one contact endpoint. */
internal data class FavoriteMessagingClientMapping(
    val linkedClients: List<FavoriteMessagingClient> = emptyList(),
    val preferredClientKey: String? = null,
) {
    init {
        require(linkedClients.map(FavoriteMessagingClient::key).distinct().size == linkedClients.size)
        require(linkedClients.count { it is FavoriteMessagingClient.App } <= 1) {
            "Only one messaging app provider may be linked"
        }
        require(
            linkedClients.filterIsInstance<FavoriteMessagingClient.Shortcut>()
                .groupBy { it.packageName to it.userSerial }
                .values
                .none { it.size > 1 },
        ) { "Only one shortcut may be linked per app/profile" }
        require(preferredClientKey == null || linkedClients.any { it.key == preferredClientKey })
    }

    val preferredClient: FavoriteMessagingClient?
        get() = linkedClients.firstOrNull { it.key == preferredClientKey }

    val linkedShortcutClients: List<FavoriteMessagingClient.Shortcut>
        get() = linkedClients.filterIsInstance<FavoriteMessagingClient.Shortcut>()

    val linkedShortcutKeys: Set<String>
        get() = linkedShortcutClients.mapTo(mutableSetOf(), FavoriteMessagingClient::key)

    fun toggle(client: FavoriteMessagingClient): FavoriteMessagingClientMapping {
        val existing = linkedClients.firstOrNull { it.key == client.key }
        if (existing != null) return replaceClients(linkedClients - existing)

        val replacedClient = when (client) {
            is FavoriteMessagingClient.App ->
                linkedClients.filterIsInstance<FavoriteMessagingClient.App>().singleOrNull()
            is FavoriteMessagingClient.Shortcut ->
                linkedClients.filterIsInstance<FavoriteMessagingClient.Shortcut>().firstOrNull {
                    it.packageName == client.packageName && it.userSerial == client.userSerial
                }
        }
        val next = linkedClients.filterNot { it.key == replacedClient?.key } + client
        val nextPreferred = if (replacedClient?.key == preferredClientKey) {
            client.key
        } else {
            preferredClientKey
        }
        return replaceClients(next, nextPreferred)
    }

    companion object {
        /**
         * Reads the earlier multi-app draft format without discarding the contact's other routes.
         * The preferred app wins; otherwise the first stored app is retained deterministically.
         */
        fun fromPersisted(
            clients: List<FavoriteMessagingClient>,
            preferredClientKey: String?,
        ): FavoriteMessagingClientMapping {
            val preferredAppKey = clients.firstOrNull {
                it.key == preferredClientKey && it is FavoriteMessagingClient.App
            }?.key
            val retainedAppKey = preferredAppKey
                ?: clients.firstOrNull { it is FavoriteMessagingClient.App }?.key
            val normalizedClients = clients.filter { client ->
                client !is FavoriteMessagingClient.App || client.key == retainedAppKey
            }
            return FavoriteMessagingClientMapping(
                linkedClients = normalizedClients,
                preferredClientKey = preferredClientKey?.takeIf { preferred ->
                    normalizedClients.any { it.key == preferred }
                },
            ).normalized()
        }
    }

    fun prefer(clientKey: String): FavoriteMessagingClientMapping = copy(
        preferredClientKey = clientKey.takeIf { key -> linkedClients.any { it.key == key } },
    ).normalized()

    /** Adds or replaces one client as needed, then makes that exact client authoritative. */
    fun selectPreferred(client: FavoriteMessagingClient): FavoriteMessagingClientMapping {
        if (linkedClients.any { it.key == client.key }) return prefer(client.key)
        val conflictingClient = when (client) {
            is FavoriteMessagingClient.App ->
                linkedClients.filterIsInstance<FavoriteMessagingClient.App>().singleOrNull()
            is FavoriteMessagingClient.Shortcut ->
                linkedClients.filterIsInstance<FavoriteMessagingClient.Shortcut>().firstOrNull {
                    it.packageName == client.packageName && it.userSerial == client.userSerial
                }
        }
        val clients = linkedClients.filterNot { it.key == conflictingClient?.key } + client
        return FavoriteMessagingClientMapping(
            linkedClients = clients,
            preferredClientKey = client.key,
        )
    }

    /** Keeps every linked client while requiring an explicit choice at compose time. */
    fun askEveryTime(): FavoriteMessagingClientMapping = if (linkedClients.size > 1) {
        copy(preferredClientKey = null)
    } else {
        this
    }

    /** Removes only the app-level override; exact linked chats remain user-owned. */
    fun withoutAppClient(): FavoriteMessagingClientMapping = replaceClients(
        clients = linkedClients.filterNot { it is FavoriteMessagingClient.App },
        requestedPreferredKey = preferredClientKey?.takeUnless { preferred ->
            linkedClients.any { it.key == preferred && it is FavoriteMessagingClient.App }
        },
    )

    private fun replaceClients(
        clients: List<FavoriteMessagingClient>,
        requestedPreferredKey: String? = preferredClientKey,
    ): FavoriteMessagingClientMapping {
        val retainedPreference = requestedPreferredKey?.takeIf { key ->
            clients.any { it.key == key }
        }
        return FavoriteMessagingClientMapping(
            linkedClients = clients,
            preferredClientKey = retainedPreference ?: clients.singleOrNull()?.key,
        )
    }

    private fun normalized(): FavoriteMessagingClientMapping = when {
        linkedClients.isEmpty() -> copy(preferredClientKey = null)
        linkedClients.size == 1 -> copy(preferredClientKey = linkedClients.single().key)
        else -> this
    }
}
