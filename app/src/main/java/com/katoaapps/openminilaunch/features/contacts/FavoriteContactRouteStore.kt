package com.katoaapps.openminilaunch.features.contacts

import android.content.Context
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreference
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreferenceTarget
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRouteProtectionSnapshot
import com.katoaapps.openminilaunch.model.ContactAppRoute
import com.katoaapps.openminilaunch.model.FavoriteContactActionRoutes
import com.katoaapps.openminilaunch.model.FavoriteContactId
import com.katoaapps.openminilaunch.model.FavoriteMessagingClient
import com.katoaapps.openminilaunch.model.FavoriteMessagingClientMapping
import com.katoaapps.openminilaunch.platform.storage.LocalDataLoadResult
import java.io.File
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Stores only encrypted, local action preferences for a person.
 *
 * Contact lookup keys and selected packages are sensitive relationship metadata. They are kept in
 * one authenticated ciphertext under no-backup storage; names, numbers, handles, photos, and
 * contact records are never copied into this store. Preferred phone routing uses only a one-way
 * fingerprint scoped to the person's opaque lookup identity.
 */
internal class FavoriteContactRouteStore internal constructor(
    private val persistence: EncryptedFavoriteContactRoutePersistence,
) {
    private var cachedRoutes: Map<String, FavoriteContactActionRoutes>? = null
    private var cachedRevision = -1L
    private var cachedRoutesAvailable = false
    val revision: StateFlow<Long> = sharedRevisionFlow.asStateFlow()

    constructor(context: Context) : this(createPersistence(context.applicationContext))

    @Synchronized
    fun clear(): Boolean {
        if (!persistence.save(emptyMap())) return false
        cachedRoutes = emptyMap()
        cachedRevision = bumpSharedRevision()
        cachedRoutesAvailable = true
        return true
    }

    @Synchronized
    fun routes(contactId: FavoriteContactId): FavoriteContactActionRoutes =
        allRoutes()[contactId.storageKey] ?: FavoriteContactActionRoutes()

    @Synchronized
    fun updateMessage(
        contactId: FavoriteContactId,
        preference: SmartComposeRoutePreference,
    ): Boolean = update(contactId) { it.copy(message = preference.normalized()) }

    @Synchronized
    fun updateCall(contactId: FavoriteContactId, route: ContactAppRoute) {
        update(contactId) { it.copy(call = route.normalized()) }
    }

    @Synchronized
    fun updatePreferredPhone(contactId: FavoriteContactId.Android, fingerprint: String?) {
        update(contactId) {
            it.copy(preferredPhoneFingerprint = fingerprint?.takeIf(String::isNotBlank))
        }
    }

    @Synchronized
    fun updateMessagingClients(
        contactId: FavoriteContactId.Android,
        endpointFingerprint: String,
        mapping: FavoriteMessagingClientMapping,
        reservedShortcutKeys: Set<String> = emptySet(),
    ): Boolean {
        if (endpointFingerprint.isBlank()) return false
        val existingKeys = routes(contactId).messagingClientsByEndpoint[endpointFingerprint]
            ?.linkedShortcutKeys
            .orEmpty()
        val unavailableKeys = reservedShortcutKeys + linkedMessagingShortcutKeys(
            excludingContactId = contactId,
        )
        if ((mapping.linkedShortcutKeys - existingKeys).any(unavailableKeys::contains)) {
            return false
        }
        return update(contactId) { current ->
            val clientsByEndpoint = current.messagingClientsByEndpoint.toMutableMap().apply {
                if (mapping.linkedClients.isEmpty()) remove(endpointFingerprint)
                else put(endpointFingerprint, mapping)
            }
            current.copy(
                // Android-contact routing now comes from its endpoint-scoped client mapping.
                message = SmartComposeRoutePreference.Inherit,
                messagingClientsByEndpoint = clientsByEndpoint,
            )
        }
    }

    /** Shortcuts claimed by Android-contact mappings, optionally excluding one contact owner. */
    @Synchronized
    fun linkedMessagingShortcutKeys(
        excludingContactId: FavoriteContactId.Android? = null,
    ): Set<String> = allRoutes().asSequence()
        .filterNot { (storageKey, _) -> storageKey == excludingContactId?.storageKey }
        .flatMap { (_, routes) ->
            routes.messagingClientsByEndpoint.values.asSequence()
        }
        .flatMap { mapping -> mapping.linkedShortcutKeys.asSequence() }
        .toSet()

    /**
     * Exact user-owned conversations that route maintenance must not age out.
     *
     * Package-only app choices deliberately stay out of this set: a launcher-wide or contact-level
     * provider choice does not make every conversation observed from that app a protected route.
     */
    @Synchronized
    fun smartComposeRouteProtection(): SmartComposeRouteProtectionSnapshot {
        val routesByContact = routesForProtection()
            ?: return SmartComposeRouteProtectionSnapshot.Unavailable
        return SmartComposeRouteProtectionSnapshot.Available(buildSet {
            routesByContact.values.forEach { routes ->
                (routes.message as? SmartComposeRoutePreference.Integration)
                    ?.target
                    ?.takeIf(SmartComposeRoutePreferenceTarget::isExactConversation)
                    ?.let(::add)
                routes.messagingClientsByEndpoint.values.forEach { mapping ->
                    mapping.linkedShortcutClients.forEach { shortcut ->
                        add(shortcut.preferenceTarget)
                    }
                }
            }
        })
    }

    /** Messaging-only Android Contact state used by the opaque portable transfer boundary. */
    @Synchronized
    fun androidMessagingRoutesForBackup(): Map<String, FavoriteContactActionRoutes> =
        allRoutes().mapNotNull { (storageKey, routes) ->
            storageKey.removePrefix(ANDROID_CONTACT_PREFIX)
                .takeIf { storageKey.startsWith(ANDROID_CONTACT_PREFIX) && it.isNotBlank() }
                ?.let { lookupKey -> lookupKey to routes }
        }.toMap()

    /**
     * Additively restores one exact Android Contact match.
     *
     * Existing local choices win field-by-field. A newly restored shortcut must still be
     * unclaimed by another Android Contact or top-level Favorite; otherwise the whole match stays
     * pending so a later reconciliation can retry without leaving a partial contact mapping.
     */
    @Synchronized
    fun mergeImportedAndroidMessaging(
        lookupKey: String,
        imported: FavoriteContactActionRoutes,
        reservedShortcutKeys: Set<String> = emptySet(),
    ): Boolean {
        if (lookupKey.isBlank()) return false
        val contactId = FavoriteContactId.Android(lookupKey)
        val current = allRoutes()
        val existing = current[contactId.storageKey] ?: FavoriteContactActionRoutes()
        val importedMappings = imported.messagingClientsByEndpoint.filterKeys { endpoint ->
            endpoint !in existing.messagingClientsByEndpoint
        }
        val importedShortcutKeys = importedMappings.values
            .flatMap(FavoriteMessagingClientMapping::linkedShortcutClients)
            .map(FavoriteMessagingClient::key)
        if (importedShortcutKeys.distinct().size != importedShortcutKeys.size) return false
        val unavailableShortcutKeys = reservedShortcutKeys + linkedMessagingShortcutKeys(
            excludingContactId = contactId,
        )
        if (importedShortcutKeys.any(unavailableShortcutKeys::contains)) return false

        val merged = existing.copy(
            message = existing.message.takeUnless {
                it == SmartComposeRoutePreference.Inherit
            } ?: imported.message,
            preferredPhoneFingerprint = existing.preferredPhoneFingerprint
                ?: imported.preferredPhoneFingerprint,
            messagingClientsByEndpoint = importedMappings + existing.messagingClientsByEndpoint,
        )
        if (merged == existing) return true
        val updated = current.toMutableMap().apply { put(contactId.storageKey, merged) }
        if (!persistence.save(updated)) return false
        cachedRoutes = updated
        cachedRevision = bumpSharedRevision()
        cachedRoutesAvailable = true
        return true
    }

    private fun update(
        contactId: FavoriteContactId,
        transform: (FavoriteContactActionRoutes) -> FavoriteContactActionRoutes,
    ): Boolean {
        val storageKey = contactId.storageKey
        if (storageKey.isBlank()) return false
        val current = allRoutes()
        val updatedRoutes = transform(current[storageKey] ?: FavoriteContactActionRoutes())
        val updated = current.toMutableMap().apply {
            if (updatedRoutes.isInherited()) remove(storageKey) else put(storageKey, updatedRoutes)
        }
        if (updated == current) return true

        if (!persistence.save(updated)) return false
        cachedRoutes = updated
        cachedRevision = bumpSharedRevision()
        cachedRoutesAvailable = true
        return true
    }

    private fun allRoutes(): Map<String, FavoriteContactActionRoutes> {
        val currentRevision = sharedRevision.get()
        return cachedRoutes
            ?.takeIf { cachedRevision == currentRevision }
            ?: when (val result = persistence.loadResult()) {
                is LocalDataLoadResult.Loaded -> result.value.also {
                    cachedRoutes = it
                    cachedRevision = currentRevision
                    cachedRoutesAvailable = true
                }
                LocalDataLoadResult.Unavailable -> emptyMap<String, FavoriteContactActionRoutes>()
                    .also {
                        cachedRoutes = it
                        cachedRevision = currentRevision
                        cachedRoutesAvailable = false
                    }
            }
    }

    private fun routesForProtection(): Map<String, FavoriteContactActionRoutes>? {
        val currentRevision = sharedRevision.get()
        cachedRoutes?.takeIf {
            cachedRevision == currentRevision && cachedRoutesAvailable
        }?.let { return it }
        return when (val result = persistence.loadResult()) {
            is LocalDataLoadResult.Loaded -> result.value.also {
                cachedRoutes = it
                cachedRevision = currentRevision
                cachedRoutesAvailable = true
            }
            LocalDataLoadResult.Unavailable -> {
                cachedRoutes = emptyMap()
                cachedRevision = currentRevision
                cachedRoutesAvailable = false
                null
            }
        }
    }

    private companion object {
        // These persisted identifiers intentionally retain their pre-normalization names so an
        // existing install keeps its encrypted per-contact routes across the model rename.
        const val LEGACY_PREFERENCES_NAME = "favorite_person_action_routes_v1"
        const val ENCRYPTED_FILE_NAME = "favorite_person_action_routes_v1.enc"
        const val KEY_ALIAS = "mink.favorite-person-action-routes.aes-gcm.v1"
        const val ANDROID_CONTACT_PREFIX = "android-contact:"
        val sharedRevision = AtomicLong(0L)
        val sharedRevisionFlow = MutableStateFlow(0L)

        @Synchronized
        fun bumpSharedRevision(): Long = sharedRevision.incrementAndGet().also { revision ->
            sharedRevisionFlow.value = revision
        }

        fun createPersistence(context: Context): EncryptedFavoriteContactRoutePersistence {
            // The first development pass used plaintext SharedPreferences. Never leave that file
            // behind after the secure store exists, even on devices that installed a test build.
            context.deleteSharedPreferences(LEGACY_PREFERENCES_NAME)
            return EncryptedFavoriteContactRoutePersistence(
                storage = AtomicContactDataBlobStorage(
                    File(context.noBackupFilesDir, ENCRYPTED_FILE_NAME),
                ),
                cipher = AesGcmContactDataCipher(
                    keyProvider = AndroidKeystoreContactDataKeyProvider(KEY_ALIAS),
                    envelopeMagic = 0x4D_52_54_45,
                    authenticatedContext =
                        "openmink:favorite-person-action-routes:v1".toByteArray(Charsets.UTF_8),
                ),
            )
        }
    }
}

private fun ContactAppRoute.normalized(): ContactAppRoute = when (this) {
    is ContactAppRoute.Package -> if (packageName.isBlank()) ContactAppRoute.Inherit else this
    else -> this
}

private fun SmartComposeRoutePreference.normalized(): SmartComposeRoutePreference =
    when (this) {
        is SmartComposeRoutePreference.Integration ->
            if (target.packageName.isBlank()) SmartComposeRoutePreference.Inherit else this
        else -> this
    }

private fun FavoriteContactActionRoutes.isInherited(): Boolean =
    message == SmartComposeRoutePreference.Inherit &&
        call == ContactAppRoute.Inherit &&
        preferredPhoneFingerprint == null &&
        messagingClientsByEndpoint.isEmpty()
