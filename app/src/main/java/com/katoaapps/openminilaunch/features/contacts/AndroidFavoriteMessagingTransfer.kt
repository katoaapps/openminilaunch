package com.katoaapps.openminilaunch.features.contacts

import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreference
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreferenceTarget
import com.katoaapps.openminilaunch.model.FavoriteAndroidContact
import com.katoaapps.openminilaunch.model.FavoriteContactActionRoutes
import com.katoaapps.openminilaunch.model.FavoriteContactId
import com.katoaapps.openminilaunch.model.FavoriteMessagingClient
import com.katoaapps.openminilaunch.model.FavoriteMessagingClientMapping
import com.katoaapps.openminilaunch.model.favoritePhoneFingerprint
import com.katoaapps.openminilaunch.model.uniquePhones
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** Opaque, export-scoped user choices for Android Favorites. No learned route is included. */
internal data class AndroidFavoriteMessagingTransfer(
    val scopeKey: String,
    val entries: List<AndroidFavoriteMessagingTransferEntry>,
)

internal data class AndroidFavoriteMessagingTransferEntry(
    val contactTokens: List<String>,
    val preferredPhoneToken: String?,
    val providerPreference: PortableFavoriteProviderPreference?,
    val endpointMappings: List<PortableFavoriteEndpointMapping>,
)

internal sealed interface PortableFavoriteProviderPreference {
    data object SystemMessages : PortableFavoriteProviderPreference

    data class Integration(
        val integrationId: String,
        val packageName: String,
        /** Null is a package-level choice. A value retains the explicitly selected profile role. */
        val workProfile: Boolean?,
    ) : PortableFavoriteProviderPreference
}

internal data class PortableFavoriteEndpointMapping(
    val endpointToken: String,
    val clients: List<PortableFavoriteMessagingClient>,
    val preferredClientIndex: Int?,
)

internal sealed interface PortableFavoriteMessagingClient {
    val integrationId: String
    val packageName: String
    val workProfile: Boolean

    data class App(
        override val integrationId: String,
        override val packageName: String,
        override val workProfile: Boolean,
    ) : PortableFavoriteMessagingClient

    data class Shortcut(
        override val integrationId: String,
        override val packageName: String,
        val shortcutId: String,
        override val workProfile: Boolean,
    ) : PortableFavoriteMessagingClient
}

internal data class AndroidFavoriteMessagingMatch(
    val lookupKey: String,
    val routes: FavoriteContactActionRoutes,
    val sourceEntry: AndroidFavoriteMessagingTransferEntry,
)

internal data class AndroidFavoriteMessagingResolution(
    val matches: List<AndroidFavoriteMessagingMatch>,
    val unresolvedEntries: List<AndroidFavoriteMessagingTransferEntry>,
)

/** Resolves a declarative backup reference only when its current app/profile identity is exact. */
internal interface PortableFavoriteMessagingResolver {
    fun resolveProvider(
        preference: PortableFavoriteProviderPreference,
    ): SmartComposeRoutePreference?

    fun resolveClient(client: PortableFavoriteMessagingClient): FavoriteMessagingClient?
}

internal object AndroidFavoriteMessagingTransfers {
    fun create(
        routesByLookupKey: Map<String, FavoriteContactActionRoutes>,
        contactsByLookupKey: Map<String, FavoriteAndroidContact>,
        candidatesByLookupKey: Map<String, List<AndroidFavoriteIdentityCandidate>>,
        personalUserSerial: Long,
        scopeKeyBytes: ByteArray = ByteArray(SCOPE_KEY_BYTES).also(SecureRandom()::nextBytes),
    ): AndroidFavoriteMessagingTransfer? {
        if (scopeKeyBytes.size != SCOPE_KEY_BYTES) return null
        val proposed = routesByLookupKey.asSequence().mapNotNull { (lookupKey, routes) ->
            val contact = contactsByLookupKey[lookupKey] ?: return@mapNotNull null
            val contactTokens = candidatesByLookupKey[lookupKey].orEmpty()
                .asSequence()
                .filter(::isSafePortableContactCandidate)
                .map { contactToken(scopeKeyBytes, it) }
                .distinct()
                .sorted()
                .take(MAX_CONTACT_TOKENS_PER_ENTRY)
                .toList()
            if (contactTokens.isEmpty()) return@mapNotNull null

            val uniquePhones = contact.uniquePhones()
            val phonesByFingerprint = uniquePhones.associateBy { phone ->
                favoritePhoneFingerprint(contact.id, phone.normalizedNumber)
            }
            val preferredPhoneToken = routes.preferredPhoneFingerprint
                ?.let(phonesByFingerprint::get)
                ?.takeIf { uniquePhones.size == 1 }
                ?.let { SINGLE_ENDPOINT_TOKEN }
            val mappings = routes.messagingClientsByEndpoint.mapNotNull { (fingerprint, mapping) ->
                if (uniquePhones.size != 1 || fingerprint !in phonesByFingerprint) {
                    return@mapNotNull null
                }
                val clients = mapping.linkedClients.mapNotNull { client ->
                    client.toPortable(personalUserSerial)
                }
                if (clients.size != mapping.linkedClients.size || clients.isEmpty()) {
                    return@mapNotNull null
                }
                val preferredIndex = mapping.preferredClientKey?.let { preferred ->
                    mapping.linkedClients.indexOfFirst { it.key == preferred }
                        .takeIf { it >= 0 }
                }
                PortableFavoriteEndpointMapping(
                    endpointToken = SINGLE_ENDPOINT_TOKEN,
                    clients = clients,
                    preferredClientIndex = preferredIndex,
                )
            }.take(MAX_ENDPOINT_MAPPINGS_PER_ENTRY)
            val preference = routes.message.toPortable(personalUserSerial)
            if (preferredPhoneToken == null && preference == null && mappings.isEmpty()) {
                return@mapNotNull null
            }
            AndroidFavoriteMessagingTransferEntry(
                contactTokens = contactTokens,
                preferredPhoneToken = preferredPhoneToken,
                providerPreference = preference,
                endpointMappings = mappings,
            )
        }.take(MAX_TRANSFER_ENTRIES).toList()

        val ambiguousTokens = proposed.flatMap(AndroidFavoriteMessagingTransferEntry::contactTokens)
            .groupingBy { it }
            .eachCount()
            .filterValues { count -> count > 1 }
            .keys
        val entries = proposed.mapNotNull { entry ->
            entry.copy(contactTokens = entry.contactTokens.filterNot(ambiguousTokens::contains))
                .takeIf { it.contactTokens.isNotEmpty() }
        }
        if (entries.isEmpty()) return null
        return AndroidFavoriteMessagingTransfer(
            scopeKey = URL_ENCODER.encodeToString(scopeKeyBytes),
            entries = entries,
        )
    }

    fun resolve(
        transfer: AndroidFavoriteMessagingTransfer,
        contactsByLookupKey: Map<String, FavoriteAndroidContact>,
        candidatesByLookupKey: Map<String, List<AndroidFavoriteIdentityCandidate>>,
        resolver: PortableFavoriteMessagingResolver,
    ): AndroidFavoriteMessagingResolution {
        val scopeKey = decodeScopeKey(transfer.scopeKey)
            ?: return AndroidFavoriteMessagingResolution(emptyList(), transfer.entries)
        val lookupKeysByToken = mutableMapOf<String, MutableSet<String>>()
        candidatesByLookupKey.forEach { (lookupKey, candidates) ->
            if (lookupKey.isBlank() || lookupKey !in contactsByLookupKey) return@forEach
            candidates.asSequence()
                .filter(::isSafePortableContactCandidate)
                .map { contactToken(scopeKey, it) }
                .forEach { token -> lookupKeysByToken.getOrPut(token, ::mutableSetOf).add(lookupKey) }
        }

        val proposed = mutableListOf<IndexedMatch>()
        val unresolved = transfer.entries.indices.associateWithTo(mutableMapOf()) {
            transfer.entries[it]
        }
        transfer.entries.forEachIndexed { index, entry ->
            val matchingLookupKeys = entry.contactTokens.asSequence()
                .flatMap { token -> lookupKeysByToken[token].orEmpty().asSequence() }
                .toSet()
            if (matchingLookupKeys.size != 1) return@forEachIndexed
            val lookupKey = matchingLookupKeys.single()
            val contact = contactsByLookupKey[lookupKey] ?: return@forEachIndexed
            val resolved = resolveEntry(contact, entry, resolver)
            if (resolved.routes != null) {
                proposed += IndexedMatch(index, lookupKey, resolved.routes)
            }
            resolved.unresolvedEntry?.let { unresolved[index] = it } ?: unresolved.remove(index)
        }

        val duplicatedDestinations = proposed.groupBy(IndexedMatch::lookupKey)
            .filterValues { matches -> matches.size > 1 }
            .keys
        proposed.filter { it.lookupKey in duplicatedDestinations }.forEach { match ->
            unresolved[match.index] = transfer.entries[match.index]
        }
        val matches = proposed.mapNotNull { match ->
            if (match.lookupKey in duplicatedDestinations) return@mapNotNull null
            AndroidFavoriteMessagingMatch(
                lookupKey = match.lookupKey,
                routes = match.routes,
                sourceEntry = transfer.entries[match.index],
            )
        }
        return AndroidFavoriteMessagingResolution(
            matches = matches,
            unresolvedEntries = unresolved.toSortedMap().values.toList(),
        )
    }

    internal fun valid(transfer: AndroidFavoriteMessagingTransfer): Boolean =
        decodeScopeKey(transfer.scopeKey) != null &&
            transfer.entries.size in 1..MAX_TRANSFER_ENTRIES &&
            transfer.entries.all(::validEntry)

    private fun resolveEntry(
        contact: FavoriteAndroidContact,
        entry: AndroidFavoriteMessagingTransferEntry,
        resolver: PortableFavoriteMessagingResolver,
    ): EntryResolution {
        val portablePhone = contact.uniquePhones().singleOrNull()
        val preferredPhone = entry.preferredPhoneToken
            ?.takeIf { it == SINGLE_ENDPOINT_TOKEN }
            ?.let { portablePhone }
        val providerPreference = entry.providerPreference?.let(resolver::resolveProvider)
        val resolvedMappings = mutableMapOf<String, FavoriteMessagingClientMapping>()
        val unresolvedMappings = mutableListOf<PortableFavoriteEndpointMapping>()

        entry.endpointMappings.forEach { portable ->
            val phone = portablePhone.takeIf { portable.endpointToken == SINGLE_ENDPOINT_TOKEN }
            if (phone == null) {
                unresolvedMappings += portable
                return@forEach
            }
            val clients = portable.clients.map(resolver::resolveClient)
            if (clients.any { it == null }) {
                unresolvedMappings += portable
                return@forEach
            }
            val resolvedClients = clients.filterNotNull()
            val preferredKey = portable.preferredClientIndex?.let { preferredIndex ->
                resolvedClients.getOrNull(preferredIndex)?.key
            }
            val mapping = runCatching {
                FavoriteMessagingClientMapping.fromPersisted(resolvedClients, preferredKey)
            }.getOrNull()
            if (mapping == null || (portable.preferredClientIndex != null && preferredKey == null)) {
                unresolvedMappings += portable
                return@forEach
            }
            resolvedMappings[favoritePhoneFingerprint(contact.id, phone.normalizedNumber)] = mapping
        }

        val routes = FavoriteContactActionRoutes(
            message = providerPreference ?: SmartComposeRoutePreference.Inherit,
            preferredPhoneFingerprint = preferredPhone?.let { phone ->
                favoritePhoneFingerprint(contact.id, phone.normalizedNumber)
            },
            messagingClientsByEndpoint = resolvedMappings,
        ).takeUnless { routes -> routes.hasNoPortableMessagingData() }
        val unresolvedEntry = entry.copy(
            preferredPhoneToken = entry.preferredPhoneToken.takeIf { preferredPhone == null },
            providerPreference = entry.providerPreference.takeIf { providerPreference == null },
            endpointMappings = unresolvedMappings,
        ).takeUnless { pending -> pending.hasNoPortableMessagingData() }
        return EntryResolution(routes, unresolvedEntry)
    }

    private fun validEntry(entry: AndroidFavoriteMessagingTransferEntry): Boolean =
        entry.contactTokens.size in 1..MAX_CONTACT_TOKENS_PER_ENTRY &&
            entry.contactTokens.distinct().size == entry.contactTokens.size &&
            entry.contactTokens.all(::isValidToken) &&
            entry.preferredPhoneToken?.let { it == SINGLE_ENDPOINT_TOKEN } != false &&
            entry.providerPreference?.let(::validPreference) != false &&
            entry.endpointMappings.size <= MAX_ENDPOINT_MAPPINGS_PER_ENTRY &&
            entry.endpointMappings.map(PortableFavoriteEndpointMapping::endpointToken)
                .distinct().size == entry.endpointMappings.size &&
            entry.endpointMappings.all(::validMapping) &&
            !entry.hasNoPortableMessagingData()

    private fun validPreference(preference: PortableFavoriteProviderPreference): Boolean =
        when (preference) {
            PortableFavoriteProviderPreference.SystemMessages -> true
            is PortableFavoriteProviderPreference.Integration ->
                preference.integrationId.isSafeIdentifier(MAX_INTEGRATION_ID_LENGTH) &&
                    preference.packageName.isSafeIdentifier(MAX_PACKAGE_LENGTH)
        }

    private fun validMapping(mapping: PortableFavoriteEndpointMapping): Boolean =
        mapping.endpointToken == SINGLE_ENDPOINT_TOKEN &&
            mapping.clients.size in 1..MAX_CLIENTS_PER_ENDPOINT &&
            mapping.preferredClientIndex?.let { it in mapping.clients.indices } != false &&
            mapping.clients.all(::validClient) &&
            mapping.clients.distinctBy(::clientIdentity).size == mapping.clients.size

    private fun validClient(client: PortableFavoriteMessagingClient): Boolean =
        client.integrationId.isSafeIdentifier(MAX_INTEGRATION_ID_LENGTH) &&
            client.packageName.isSafeIdentifier(MAX_PACKAGE_LENGTH) &&
            when (client) {
                is PortableFavoriteMessagingClient.App -> true
                is PortableFavoriteMessagingClient.Shortcut ->
                    client.shortcutId.isSafeIdentifier(MAX_SHORTCUT_ID_LENGTH)
            }

    private fun clientIdentity(client: PortableFavoriteMessagingClient): String = when (client) {
        is PortableFavoriteMessagingClient.App ->
            "app\u0000${client.integrationId}\u0000${client.packageName}\u0000${client.workProfile}"
        is PortableFavoriteMessagingClient.Shortcut ->
            "shortcut\u0000${client.packageName}\u0000${client.shortcutId}\u0000${client.workProfile}"
    }

    private fun SmartComposeRoutePreference.toPortable(
        personalUserSerial: Long,
    ): PortableFavoriteProviderPreference? = when (this) {
        SmartComposeRoutePreference.Inherit -> null
        SmartComposeRoutePreference.SystemMessages ->
            PortableFavoriteProviderPreference.SystemMessages
        is SmartComposeRoutePreference.Integration ->
            PortableFavoriteProviderPreference.Integration(
                integrationId = target.integrationId,
                packageName = target.packageName,
                workProfile = target.userSerial?.let { serial -> serial != personalUserSerial },
            )
    }

    private fun FavoriteMessagingClient.toPortable(
        personalUserSerial: Long,
    ): PortableFavoriteMessagingClient? {
        return when (this) {
            is FavoriteMessagingClient.App -> PortableFavoriteMessagingClient.App(
                integrationId = integrationId,
                packageName = packageName,
                workProfile = workProfile || userSerial != personalUserSerial,
            )
            is FavoriteMessagingClient.Shortcut -> PortableFavoriteMessagingClient.Shortcut(
                integrationId = preferenceTarget.integrationId,
                packageName = packageName,
                shortcutId = shortcutId,
                workProfile = workProfile || userSerial != personalUserSerial,
            )
        }
    }

    private fun contactToken(
        scopeKey: ByteArray,
        candidate: AndroidFavoriteIdentityCandidate,
    ): String = scopedToken(
        scopeKey,
        CONTACT_TOKEN_DOMAIN,
        candidate.kind.name,
        candidate.accountType,
        candidate.dataSet.orEmpty(),
        candidate.value,
    )

    private fun scopedToken(scopeKey: ByteArray, vararg parts: String): String {
        val payload = ByteArrayOutputStream().use { bytes ->
            DataOutputStream(bytes).use { output ->
                parts.forEach { part -> output.writeTokenPart(part) }
            }
            bytes.toByteArray()
        }
        return try {
            val mac = Mac.getInstance(HMAC_ALGORITHM)
            mac.init(SecretKeySpec(scopeKey, HMAC_ALGORITHM))
            URL_ENCODER.encodeToString(mac.doFinal(payload))
        } finally {
            payload.fill(0)
        }
    }

    private fun DataOutputStream.writeTokenPart(value: String) {
        val encoded = value.toByteArray(Charsets.UTF_8)
        try {
            writeInt(encoded.size)
            write(encoded)
        } finally {
            encoded.fill(0)
        }
    }

    private fun decodeScopeKey(encoded: String): ByteArray? = runCatching {
        URL_DECODER.decode(encoded).takeIf { it.size == SCOPE_KEY_BYTES }
    }.getOrNull()

    private fun isValidToken(token: String): Boolean =
        token.length == SHA_256_TOKEN_LENGTH && token.all(URL_TOKEN_CHARACTERS::contains)

    private fun String.isSafeIdentifier(maxLength: Int): Boolean =
        length in 1..maxLength && trim() == this && none(Char::isISOControl)

    private fun FavoriteContactActionRoutes.hasNoPortableMessagingData(): Boolean =
        message == SmartComposeRoutePreference.Inherit &&
            preferredPhoneFingerprint == null &&
            messagingClientsByEndpoint.isEmpty()

    private fun AndroidFavoriteMessagingTransferEntry.hasNoPortableMessagingData(): Boolean =
        preferredPhoneToken == null && providerPreference == null && endpointMappings.isEmpty()

    private data class EntryResolution(
        val routes: FavoriteContactActionRoutes?,
        val unresolvedEntry: AndroidFavoriteMessagingTransferEntry?,
    )

    private data class IndexedMatch(
        val index: Int,
        val lookupKey: String,
        val routes: FavoriteContactActionRoutes,
    )

    private const val CONTACT_TOKEN_DOMAIN = "openmink:android-favorite-messaging-contact:v1"
    private const val SINGLE_ENDPOINT_TOKEN = "single"
    private const val HMAC_ALGORITHM = "HmacSHA256"
    private const val SCOPE_KEY_BYTES = 32
    private const val SHA_256_TOKEN_LENGTH = 43
    private const val MAX_INTEGRATION_ID_LENGTH = 128
    private const val MAX_PACKAGE_LENGTH = 255
    private const val MAX_SHORTCUT_ID_LENGTH = 2_048
    internal const val MAX_TRANSFER_ENTRIES = 512
    internal const val MAX_CONTACT_TOKENS_PER_ENTRY = 16
    internal const val MAX_ENDPOINT_MAPPINGS_PER_ENTRY = 16
    internal const val MAX_CLIENTS_PER_ENDPOINT = 32
    private const val URL_TOKEN_CHARACTERS =
        "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
    private val URL_ENCODER = Base64.getUrlEncoder().withoutPadding()
    private val URL_DECODER = Base64.getUrlDecoder()
}
