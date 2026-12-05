package com.katoaapps.openminilaunch.features.contacts

import com.katoaapps.openminilaunch.model.FavoriteContactId
import com.katoaapps.openminilaunch.model.FavoriteAndroidContact
import com.katoaapps.openminilaunch.model.FavoriteIntegratedContact
import com.katoaapps.openminilaunch.model.FavoriteIntegratedContactKind
import com.katoaapps.openminilaunch.model.FavoriteIntegratedContactNameSource
import com.katoaapps.openminilaunch.model.FavoriteMessagingClient
import com.katoaapps.openminilaunch.model.FavoriteMessagingClientMapping
import com.katoaapps.openminilaunch.model.IntegratedContactCallEndpoint
import com.katoaapps.openminilaunch.model.IntegratedContactEndpoint
import com.katoaapps.openminilaunch.model.LauncherShortcutTarget
import com.katoaapps.openminilaunch.model.ProviderAddressType
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.util.Locale
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRouteFingerprintPurpose
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRouteIdentityFingerprinter
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreference
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreferenceTarget
import javax.crypto.KeyGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class FavoriteIntegratedContactStoreTest {
    private val may = FavoriteIntegratedContact(
        id = FavoriteContactId.Integrated("local-may"),
        displayName = "May Wong",
        endpoints = listOf(
            IntegratedContactEndpoint.ConversationShortcut(
                packageName = "com.example.chat",
                shortcutId = "conversation-42",
                userSerial = 0L,
                label = "May",
            ),
        ),
    )

    @Test fun codecRoundTripPreservesOwnedContactData() {
        assertEquals(listOf(may), FavoriteIntegratedContactCodec.decode(
            FavoriteIntegratedContactCodec.encode(listOf(may)),
        ))
    }

    @Test fun codecRoundTripPreservesProviderManagedName() {
        val providerManaged = may.copy(
            displayName = "May",
            nameSource = FavoriteIntegratedContactNameSource.PROVIDER,
        )

        assertEquals(
            listOf(providerManaged),
            FavoriteIntegratedContactCodec.decode(
                FavoriteIntegratedContactCodec.encode(listOf(providerManaged)),
            ),
        )
    }

    @Test fun codecRoundTripPreservesProviderAddress() {
        val telegram = FavoriteIntegratedContact(
            id = FavoriteContactId.Integrated("local-telegram"),
            displayName = "Mink Tester",
            endpoints = listOf(
                IntegratedContactEndpoint.ProviderAddress(
                    providerId = "telegram",
                    packageName = "org.telegram.messenger",
                    addressType = ProviderAddressType.USERNAME,
                    address = "minktester",
                ),
            ),
        )

        assertEquals(
            listOf(telegram),
            FavoriteIntegratedContactCodec.decode(
                FavoriteIntegratedContactCodec.encode(listOf(telegram)),
            ),
        )
    }

    @Test fun codecRoundTripPreservesCallOnlyFavorite() {
        val caller = FavoriteIntegratedContact(
            id = FavoriteContactId.Integrated("local-caller"),
            displayName = "Mink Support",
            endpoints = emptyList(),
            callEndpoint = IntegratedContactCallEndpoint.PhoneNumber(
                number = "+1 555 0100",
                packageName = "us.zoom.videomeetings",
            ),
        )

        assertEquals(
            listOf(caller),
            FavoriteIntegratedContactCodec.decode(
                FavoriteIntegratedContactCodec.encode(listOf(caller)),
            ),
        )
    }

    @Test fun addingTheSameCompatibleCallTwiceIsRejected() {
        val persistence = EncryptedFavoriteIntegratedContactPersistence(
            MemoryContactDataStorage(),
            testCipher(),
        )
        val store = FavoriteIntegratedContactStore(persistence)

        assertEquals(
            FavoriteIntegratedContactAddResult.ADDED,
            store.addCall("us.zoom.videomeetings", "+1 555 0100", "Mink Support"),
        )
        assertEquals(
            FavoriteIntegratedContactAddResult.DUPLICATE,
            store.addCall("us.zoom.videomeetings", "+15550100", "Duplicate"),
        )
    }

    @Test fun untouchedShortcutNameRemainsProviderManaged() {
        val store = FavoriteIntegratedContactStore(
            EncryptedFavoriteIntegratedContactPersistence(
                MemoryContactDataStorage(),
                testCipher(),
            ),
        )

        assertEquals(
            FavoriteIntegratedContactAddResult.ADDED,
            store.add(shortcut("may", "May")),
        )

        val saved = store.contacts().single()
        assertEquals("May", saved.displayName)
        assertEquals(FavoriteIntegratedContactNameSource.PROVIDER, saved.nameSource)
    }

    @Test fun editedShortcutNameBecomesUserManaged() {
        val store = FavoriteIntegratedContactStore(
            EncryptedFavoriteIntegratedContactPersistence(
                MemoryContactDataStorage(),
                testCipher(),
            ),
        )

        assertEquals(
            FavoriteIntegratedContactAddResult.ADDED,
            store.add(shortcut("may", "May"), displayName = "May from Signal"),
        )

        assertEquals(
            FavoriteIntegratedContactNameSource.USER,
            store.contacts().single().nameSource,
        )
    }

    @Test fun deliberateRenamePinsProviderManagedName() {
        val store = FavoriteIntegratedContactStore(
            EncryptedFavoriteIntegratedContactPersistence(
                MemoryContactDataStorage(),
                testCipher(),
            ),
        )
        assertEquals(
            FavoriteIntegratedContactAddResult.ADDED,
            store.add(shortcut("may", "May")),
        )
        val id = store.contacts().single().id

        assertTrue(store.rename(id, "My May"))

        val renamed = store.contacts().single()
        assertEquals("My May", renamed.displayName)
        assertEquals(FavoriteIntegratedContactNameSource.USER, renamed.nameSource)
    }

    @Test fun reconnectRefreshesProviderManagedName() {
        val persistence = EncryptedFavoriteIntegratedContactPersistence(
            MemoryContactDataStorage(),
            testCipher(),
        )
        val providerManaged = may.copy(
            displayName = "May",
            nameSource = FavoriteIntegratedContactNameSource.PROVIDER,
        )
        assertTrue(persistence.save(listOf(providerManaged)))
        val store = FavoriteIntegratedContactStore(persistence)

        assertTrue(store.replaceEndpoint(may.id, shortcut("new-conversation", "May W.")))

        val reconnected = store.contacts().single()
        assertEquals("May W.", reconnected.displayName)
        assertEquals(FavoriteIntegratedContactNameSource.PROVIDER, reconnected.nameSource)
    }

    @Test fun backupMergeAddsNewFavoritesWithoutReplacingExistingOnes() {
        val persistence = EncryptedFavoriteIntegratedContactPersistence(
            MemoryContactDataStorage(),
            testCipher(),
        )
        assertTrue(persistence.save(listOf(may)))
        val store = FavoriteIntegratedContactStore(persistence)
        val caller = FavoriteIntegratedContact(
            id = FavoriteContactId.Integrated("local-caller"),
            displayName = "Mink Support",
            endpoints = emptyList(),
            callEndpoint = IntegratedContactCallEndpoint.PhoneNumber(
                number = "+15550100",
                packageName = null,
            ),
        )

        assertEquals(1, store.mergeFromBackup(listOf(may, caller)))
        assertEquals(setOf(may, caller), store.contacts().toSet())
        assertEquals(0, store.mergeFromBackup(listOf(caller)))
        assertEquals(setOf(may, caller), store.contacts().toSet())
    }

    @Test fun versionOneShortcutPayloadStillImports() {
        assertEquals(listOf(may), FavoriteIntegratedContactCodec.decode(versionOnePayload(may)))
    }

    @Test fun legacyUntouchedShortcutNameBecomesProviderManaged() {
        val untouched = may.copy(displayName = "May")

        assertEquals(
            FavoriteIntegratedContactNameSource.PROVIDER,
            FavoriteIntegratedContactCodec.decode(versionOnePayload(untouched)).single().nameSource,
        )
    }

    @Test fun encryptedStoreDoesNotExposeNamesOrProviderIdentity() {
        val storage = MemoryContactDataStorage()
        val persistence = EncryptedFavoriteIntegratedContactPersistence(storage, testCipher())

        assertTrue(persistence.save(listOf(may)))

        val encrypted = checkNotNull(storage.bytes)
        assertFalse(encrypted.containsBytes("May Wong".toByteArray()))
        assertFalse(encrypted.containsBytes("com.example.chat".toByteArray()))
        assertFalse(encrypted.containsBytes("conversation-42".toByteArray()))
        assertEquals(listOf(may), persistence.load())
    }

    @Test fun duplicateEndpointIdentityIsRejected() {
        val duplicate = may.copy(
            id = FavoriteContactId.Integrated("different-local-id"),
            displayName = "Duplicate May",
        )
        assertThrows(IllegalArgumentException::class.java) {
            FavoriteIntegratedContactCodec.encode(listOf(may, duplicate))
        }
    }

    @Test fun tamperedStoreIsPreservedAndCannotBeOverwritten() {
        val storage = MemoryContactDataStorage()
        val persistence = EncryptedFavoriteIntegratedContactPersistence(storage, testCipher())
        assertTrue(persistence.save(listOf(may)))
        storage.bytes!![storage.bytes!!.lastIndex] =
            (storage.bytes!!.last().toInt() xor 1).toByte()

        assertEquals(emptyList<FavoriteIntegratedContact>(), persistence.load())
        assertTrue(storage.bytes != null)
        assertFalse(persistence.save(emptyList()))
    }

    @Test fun catalogNeverMergesMatchingDisplayNames() {
        val androidMay = FavoriteAndroidContact(
            id = FavoriteContactId.Android("android-may"),
            contactUri = "content://contacts/may",
            displayName = "May Wong",
            photoUri = null,
            organization = null,
            phones = emptyList(),
        )

        val combined = FavoriteContactCatalog.combine(
            androidContacts = listOf(androidMay),
            integratedContacts = listOf(may),
            locale = Locale.US,
        )

        assertEquals(2, combined.size)
        assertEquals(setOf(androidMay.id, may.id), combined.map { it.id }.toSet())
    }

    @Test fun reconnectReplacesEndpointWithoutChangingContactIdentityOrName() {
        val persistence = EncryptedFavoriteIntegratedContactPersistence(
            MemoryContactDataStorage(),
            testCipher(),
        )
        assertTrue(persistence.save(listOf(may)))
        val store = FavoriteIntegratedContactStore(persistence)

        assertTrue(store.replaceEndpoint(may.id, shortcut("new-conversation", "May W.")))

        val reconnected = FavoriteIntegratedContactStore(persistence).contacts().single()
        assertEquals(may.id, reconnected.id)
        assertEquals(may.displayName, reconnected.displayName)
        assertEquals(FavoriteIntegratedContactNameSource.USER, reconnected.nameSource)
        val endpoint = reconnected.endpoints.single() as IntegratedContactEndpoint.ConversationShortcut
        assertEquals("new-conversation", endpoint.shortcutId)
        assertEquals("May W.", endpoint.label)
    }

    @Test fun reconnectDoesNotStealAnEndpointFromAnotherFavorite() {
        val other = FavoriteIntegratedContact(
            id = FavoriteContactId.Integrated("local-gary"),
            displayName = "Gary",
            endpoints = listOf(
                IntegratedContactEndpoint.ConversationShortcut(
                    packageName = "com.example.chat",
                    shortcutId = "gary-conversation",
                    userSerial = 0L,
                    label = "Gary",
                ),
            ),
        )
        val persistence = EncryptedFavoriteIntegratedContactPersistence(
            MemoryContactDataStorage(),
            testCipher(),
        )
        assertTrue(persistence.save(listOf(may, other)))
        val store = FavoriteIntegratedContactStore(persistence)

        assertFalse(store.replaceEndpoint(may.id, shortcut("gary-conversation", "Gary")))
        assertEquals(setOf(may, other), store.contacts().toSet())
    }

    @Test fun reconnectCanReplaceShortcutWithProviderAddress() {
        val persistence = EncryptedFavoriteIntegratedContactPersistence(
            MemoryContactDataStorage(),
            testCipher(),
        )
        assertTrue(persistence.save(listOf(may)))
        val store = FavoriteIntegratedContactStore(persistence)

        assertTrue(
            store.replaceProviderAddress(
                id = may.id,
                providerId = "telegram",
                packageName = "org.telegram.messenger",
                addressType = ProviderAddressType.USERNAME,
                address = "@maywong",
            ),
        )

        val reconnected = store.contacts().single()
        assertEquals(may.id, reconnected.id)
        assertEquals(may.displayName, reconnected.displayName)
        assertEquals(
            IntegratedContactEndpoint.ProviderAddress(
                providerId = "telegram",
                packageName = "org.telegram.messenger",
                addressType = ProviderAddressType.USERNAME,
                address = "maywong",
            ),
            reconnected.endpoints.single(),
        )
    }

    @Test fun providerAddressRejectsEquivalentDuplicateUsername() {
        val persistence = EncryptedFavoriteIntegratedContactPersistence(
            MemoryContactDataStorage(),
            testCipher(),
        )
        val store = FavoriteIntegratedContactStore(persistence)

        assertEquals(
            FavoriteIntegratedContactAddResult.ADDED,
            store.addProviderAddress(
                providerId = "telegram",
                packageName = "org.telegram.messenger",
                addressType = ProviderAddressType.USERNAME,
                address = "MinkTester",
                displayName = "Mink Tester",
            ),
        )
        assertEquals(
            FavoriteIntegratedContactAddResult.DUPLICATE,
            store.addProviderAddress(
                providerId = "telegram",
                packageName = "org.telegram.messenger",
                addressType = ProviderAddressType.USERNAME,
                address = "@minktester",
                displayName = "Duplicate",
            ),
        )
    }

    @Test fun failedWriteIsReportedWithoutChangingCachedContacts() {
        val storage = MemoryContactDataStorage()
        val persistence = EncryptedFavoriteIntegratedContactPersistence(storage, testCipher())
        val store = FavoriteIntegratedContactStore(persistence)
        storage.failWrites = true

        assertEquals(
            FavoriteIntegratedContactAddResult.FAILED,
            store.add(shortcut("may", "May")),
        )
        assertEquals(emptyList<FavoriteIntegratedContact>(), store.contacts())
    }

    @Test fun groupShortcutCreatesAnExplicitGroupFavorite() {
        val store = FavoriteIntegratedContactStore(
            EncryptedFavoriteIntegratedContactPersistence(
                MemoryContactDataStorage(),
                testCipher(),
            ),
        )

        val result = store.addOrAttachShortcut(
            shortcut = shortcut("family", "Family chat"),
            kind = FavoriteIntegratedContactKind.CONVERSATION_GROUP,
        )

        assertTrue(result is FavoriteShortcutMutationResult.Added)
        assertEquals(
            FavoriteIntegratedContactKind.CONVERSATION_GROUP,
            store.contacts().single().kind,
        )
    }

    @Test fun directShortcutCanEnrichAnExistingFavoriteWithoutReplacingMetadata() {
        val persistence = EncryptedFavoriteIntegratedContactPersistence(
            MemoryContactDataStorage(),
            testCipher(),
        )
        assertTrue(persistence.save(listOf(may)))
        val store = FavoriteIntegratedContactStore(persistence)

        val result = store.addOrAttachShortcut(
            shortcut = shortcut("may-whatsapp", "Provider May"),
            displayName = "Ignored replacement",
            kind = FavoriteIntegratedContactKind.PERSON,
            existingFavoriteId = may.id,
        )

        assertTrue(result is FavoriteShortcutMutationResult.Attached)
        val enriched = store.contacts().single()
        assertEquals("May Wong", enriched.displayName)
        assertEquals(FavoriteIntegratedContactNameSource.USER, enriched.nameSource)
        assertEquals(2, enriched.endpoints.size)
    }

    @Test fun unstarringSoleShortcutRequiresConfirmationInsteadOfDeletingFavorite() {
        val persistence = EncryptedFavoriteIntegratedContactPersistence(
            MemoryContactDataStorage(),
            testCipher(),
        )
        assertTrue(persistence.save(listOf(may)))
        val store = FavoriteIntegratedContactStore(persistence)

        assertEquals(
            FavoriteShortcutMutationResult.NeedsRemovalConfirmation(may.id),
            store.detachShortcut(may.id, shortcut("conversation-42", "May")),
        )
        assertEquals(listOf(may), store.contacts())
    }

    @Test fun shortcutCoordinatorDeduplicatesAndSavesExactProviderPreference() {
        val contactStore = FavoriteIntegratedContactStore(
            EncryptedFavoriteIntegratedContactPersistence(
                MemoryContactDataStorage(),
                testCipher(),
            ),
        )
        val routeStore = FavoriteContactRouteStore(
            EncryptedFavoriteContactRoutePersistence(
                CoordinatorRouteStorage(),
                testRouteCipher(),
            ),
        )
        val coordinator = FavoriteConversationShortcutCoordinator(
            integratedContacts = contactStore,
            preferences = routeStore,
            identityFingerprinter = TestIdentityFingerprinter,
        )
        val shortcut = shortcut("family", "Family chat")

        val first = coordinator.star(
            shortcut = shortcut,
            integrationId = "example-chat",
            exactFavoriteId = null,
            group = true,
        )
        val favoriteId = (first as FavoriteConversationShortcutStarResult.Starred).favoriteId
        assertEquals(1, contactStore.contacts().size)
        assertEquals(
            FavoriteIntegratedContactKind.CONVERSATION_GROUP,
            contactStore.contacts().single().kind,
        )
        val preference = routeStore.routes(favoriteId).message
            as SmartComposeRoutePreference.Integration
        assertTrue(preference.target.isExactConversation)
        assertEquals("example-chat", preference.target.integrationId)

        assertEquals(
            FavoriteConversationShortcutStarResult.AlreadyStarred(favoriteId),
            coordinator.star(
                shortcut = shortcut,
                integrationId = "example-chat",
                exactFavoriteId = favoriteId,
                group = true,
            ),
        )
        assertEquals(1, contactStore.contacts().size)

        assertEquals(
            FavoriteConversationShortcutStarResult.Failed,
            coordinator.star(
                shortcut = shortcut("different-thread", "Another chat"),
                integrationId = "example-chat",
                exactFavoriteId = favoriteId,
                group = true,
            ),
        )
        assertEquals(1, contactStore.contacts().single().endpoints.size)
    }

    @Test fun shortcutLinkedToAndroidContactCannotBecomeTopLevelFavorite() {
        val contactStore = FavoriteIntegratedContactStore(
            EncryptedFavoriteIntegratedContactPersistence(
                MemoryContactDataStorage(),
                testCipher(),
            ),
        )
        val routeStore = FavoriteContactRouteStore(
            EncryptedFavoriteContactRoutePersistence(
                CoordinatorRouteStorage(),
                testRouteCipher(),
            ),
        )
        val coordinator = FavoriteConversationShortcutCoordinator(
            integratedContacts = contactStore,
            preferences = routeStore,
            identityFingerprinter = TestIdentityFingerprinter,
        )
        val shortcut = shortcut("family", "Family chat")
        val preferenceTarget = SmartComposeRoutePreferenceTarget.fromConversationShortcut(
            integrationId = "example-chat",
            shortcut = shortcut,
            identityFingerprinter = TestIdentityFingerprinter,
        )
        val client = FavoriteMessagingClient.Shortcut(
            packageName = shortcut.packageName,
            shortcutId = shortcut.shortcutId,
            userSerial = shortcut.userSerial,
            workProfile = shortcut.isWorkProfile,
            label = shortcut.label,
            preferenceTarget = preferenceTarget,
        )
        assertTrue(
            routeStore.updateMessagingClients(
                contactId = FavoriteContactId.Android("android-owner"),
                endpointFingerprint = "endpoint",
                mapping = FavoriteMessagingClientMapping(listOf(client), client.key),
            ),
        )

        assertEquals(
            FavoriteConversationShortcutStarResult.Failed,
            coordinator.star(
                shortcut = shortcut,
                integrationId = "example-chat",
                exactFavoriteId = null,
                group = true,
            ),
        )
        assertTrue(contactStore.contacts().isEmpty())
    }

    @Test fun callerCannotAttachShortcutToAnUnrelatedAndroidFavorite() {
        val contactStore = FavoriteIntegratedContactStore(
            EncryptedFavoriteIntegratedContactPersistence(
                MemoryContactDataStorage(),
                testCipher(),
            ),
        )
        val routeStore = FavoriteContactRouteStore(
            EncryptedFavoriteContactRoutePersistence(
                CoordinatorRouteStorage(),
                testRouteCipher(),
            ),
        )
        val coordinator = FavoriteConversationShortcutCoordinator(
            integratedContacts = contactStore,
            preferences = routeStore,
            identityFingerprinter = TestIdentityFingerprinter,
        )
        val androidFavoriteId = FavoriteContactId.Android("lookup-may")

        assertEquals(
            FavoriteConversationShortcutStarResult.Failed,
            coordinator.star(
                shortcut = shortcut("may-whatsapp", "May"),
                integrationId = "whatsapp",
                exactFavoriteId = androidFavoriteId,
                group = false,
            ),
        )
        assertTrue(contactStore.contacts().isEmpty())
        assertEquals(
            SmartComposeRoutePreference.Inherit,
            routeStore.routes(androidFavoriteId).message,
        )
    }

    @Test fun exactSavedAndroidFavoritePreferenceIsAlreadyStarred() {
        val contactStore = FavoriteIntegratedContactStore(
            EncryptedFavoriteIntegratedContactPersistence(
                MemoryContactDataStorage(),
                testCipher(),
            ),
        )
        val routeStore = FavoriteContactRouteStore(
            EncryptedFavoriteContactRoutePersistence(
                CoordinatorRouteStorage(),
                testRouteCipher(),
            ),
        )
        val coordinator = FavoriteConversationShortcutCoordinator(
            integratedContacts = contactStore,
            preferences = routeStore,
            identityFingerprinter = TestIdentityFingerprinter,
        )
        val androidFavoriteId = FavoriteContactId.Android("lookup-may")
        val shortcut = shortcut("may-whatsapp", "May")
        val preference = SmartComposeRoutePreference.Integration(
            SmartComposeRoutePreferenceTarget.fromConversationShortcut(
                integrationId = "whatsapp",
                shortcut = shortcut,
                identityFingerprinter = TestIdentityFingerprinter,
            ),
        )
        assertTrue(routeStore.updateMessage(androidFavoriteId, preference))

        assertEquals(
            FavoriteConversationShortcutStarResult.AlreadyStarred(androidFavoriteId),
            coordinator.star(
                shortcut = shortcut,
                integrationId = "whatsapp",
                exactFavoriteId = androidFavoriteId,
                group = false,
            ),
        )
        assertTrue(contactStore.contacts().isEmpty())

        assertEquals(
            FavoriteConversationShortcutUnstarResult.Unstarred(androidFavoriteId),
            coordinator.unstar(
                shortcut = shortcut,
                integrationId = "whatsapp",
                favoriteId = androidFavoriteId,
                group = false,
            ),
        )
        assertEquals(
            SmartComposeRoutePreference.Inherit,
            routeStore.routes(androidFavoriteId).message,
        )
    }

    private fun testCipher(): AesGcmContactDataCipher {
        val generator = KeyGenerator.getInstance("AES")
        generator.init(256)
        val key = generator.generateKey()
        return AesGcmContactDataCipher(
            keyProvider = { key },
            envelopeMagic = 0x4D_49_43_45,
            authenticatedContext =
                "openmink:favorite-integrated-contacts:v1".toByteArray(Charsets.UTF_8),
        )
    }

    private fun testRouteCipher(): AesGcmContactDataCipher {
        val generator = KeyGenerator.getInstance("AES")
        generator.init(256)
        val key = generator.generateKey()
        return AesGcmContactDataCipher(
            keyProvider = { key },
            envelopeMagic = 0x4D_52_54_45,
            authenticatedContext =
                "openmink:favorite-person-action-routes:v1".toByteArray(Charsets.UTF_8),
        )
    }

    private fun shortcut(id: String, label: String) = LauncherShortcutTarget(
        label = label,
        packageName = "com.example.chat",
        shortcutId = id,
        userSerial = 0L,
        isWorkProfile = false,
    )
}

private object TestIdentityFingerprinter : SmartComposeRouteIdentityFingerprinter {
    override fun fingerprint(
        purpose: SmartComposeRouteFingerprintPurpose,
        canonicalValue: String,
    ): String = "${purpose.domain}:$canonicalValue"
}

private class CoordinatorRouteStorage : ContactDataBlobStorage {
    private var bytes: ByteArray? = null

    override fun read(): ByteArray? = bytes?.copyOf()

    override fun write(bytes: ByteArray) {
        this.bytes = bytes.copyOf()
    }

    override fun clear() {
        bytes = null
    }
}

private fun versionOnePayload(contact: FavoriteIntegratedContact): ByteArray =
    ByteArrayOutputStream().use { bytes ->
        DataOutputStream(bytes).use { output ->
            val endpoint = contact.endpoints.single()
                as IntegratedContactEndpoint.ConversationShortcut
            output.writeInt(0x4D_49_43_50)
            output.writeInt(1)
            output.writeInt(1)
            output.writeTestString(contact.id.localId)
            output.writeTestString(contact.displayName)
            output.writeInt(1)
            output.writeTestString(endpoint.packageName)
            output.writeTestString(endpoint.shortcutId)
            output.writeLong(endpoint.userSerial)
            output.writeBoolean(endpoint.label != null)
            endpoint.label?.let(output::writeTestString)
        }
        bytes.toByteArray()
    }

private fun DataOutputStream.writeTestString(value: String) {
    val encoded = value.toByteArray(Charsets.UTF_8)
    writeInt(encoded.size)
    write(encoded)
}

private class MemoryContactDataStorage : ContactDataBlobStorage {
    var bytes: ByteArray? = null
    var failWrites: Boolean = false

    override fun read(): ByteArray? = bytes?.copyOf()

    override fun write(bytes: ByteArray) {
        if (failWrites) error("Test write failure")
        this.bytes = bytes.copyOf()
    }

    override fun clear() {
        bytes = null
    }
}

private fun ByteArray.containsBytes(candidate: ByteArray): Boolean {
    if (candidate.isEmpty() || candidate.size > size) return false
    return indices.any { start ->
        start + candidate.size <= size && candidate.indices.all { offset ->
            this[start + offset] == candidate[offset]
        }
    }
}
