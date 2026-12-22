package com.katoaapps.openminilaunch.features.contacts

import com.katoaapps.openminilaunch.model.ContactAppRoute
import com.katoaapps.openminilaunch.model.AndroidContactPhone
import com.katoaapps.openminilaunch.model.FavoriteAndroidContact
import com.katoaapps.openminilaunch.model.FavoriteContactActionRoutes
import com.katoaapps.openminilaunch.model.FavoriteContactId
import com.katoaapps.openminilaunch.model.FavoriteMessagingClient
import com.katoaapps.openminilaunch.model.FavoriteMessagingClientMapping
import com.katoaapps.openminilaunch.model.LauncherShortcutTarget
import com.katoaapps.openminilaunch.model.favoritePhoneFingerprint
import com.katoaapps.openminilaunch.model.resolvePackage
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreference
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreferenceTarget
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRouteProtectionSnapshot
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.IOException
import javax.crypto.KeyGenerator
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class FavoriteContactRouteTest {
    @Test fun callRoutesKeepInheritAndSystemDefaultDistinct() {
        assertEquals(
            "com.example.phone",
            ContactAppRoute.Inherit.resolvePackage("com.example.phone"),
        )
        assertNull(ContactAppRoute.SystemDefault.resolvePackage("com.example.phone"))
        assertEquals(
            "com.example.other",
            ContactAppRoute.Package("com.example.other").resolvePackage("com.example.phone"),
        )
    }

    @Test fun encryptedRoutesRestoreWithoutPlaintextIdentifiersOnDisk() {
        val contactKey = "android-contact:opaque-contact-key"
        val phoneNumber = "+15551234567"
        val routes = mapOf(
            contactKey to FavoriteContactActionRoutes(
                message = SmartComposeRoutePreference.fromLegacyPackage(
                    "com.example.messages",
                ),
                call = ContactAppRoute.SystemDefault,
                preferredPhoneFingerprint = favoritePhoneFingerprint(
                    FavoriteContactId.Android("opaque-contact-key"),
                    phoneNumber,
                ),
            ),
        )
        val plaintext = FavoriteContactRouteCodec.encode(routes)
        val cipher = testCipher()

        val encrypted = cipher.encrypt(plaintext)

        assertFalse(encrypted.containsBytes("opaque-contact-key".toByteArray()))
        assertFalse(encrypted.containsBytes("com.example.messages".toByteArray()))
        assertFalse(plaintext.containsBytes(phoneNumber.toByteArray()))
        assertFalse(encrypted.containsBytes(phoneNumber.toByteArray()))
        assertEquals(routes, FavoriteContactRouteCodec.decode(cipher.decrypt(encrypted)))
    }

    @Test fun legacyVersionOneRoutesRestoreWithoutAPreferredPhone() {
        val contactKey = "android-contact:legacy"
        val packageName = "com.example.messages"
        val payload = ByteArrayOutputStream().use { bytes ->
            DataOutputStream(bytes).use { output ->
                output.writeInt(0x4D_52_54_50)
                output.writeInt(1)
                output.writeInt(1)
                output.writeTestString(contactKey)
                output.writeByte(2)
                output.writeTestString(packageName)
                output.writeByte(0)
            }
            bytes.toByteArray()
        }

        assertEquals(
            mapOf(
                contactKey to FavoriteContactActionRoutes(
                    message = SmartComposeRoutePreference.fromLegacyPackage(packageName),
                ),
            ),
            FavoriteContactRouteCodec.decode(payload),
        )
    }

    @Test fun identicalRouteSnapshotsProduceDifferentCiphertext() {
        val plaintext = FavoriteContactRouteCodec.encode(
            mapOf(
                "android-contact:key" to FavoriteContactActionRoutes(
                    message = SmartComposeRoutePreference.SystemMessages,
                ),
            ),
        )
        val cipher = testCipher()

        val first = cipher.encrypt(plaintext)
        val second = cipher.encrypt(plaintext)

        assertFalse(first.contentEquals(second))
        assertArrayEquals(plaintext, cipher.decrypt(first))
        assertArrayEquals(plaintext, cipher.decrypt(second))
    }

    @Test fun tamperedCiphertextCannotBeRestored() {
        val cipher = testCipher()
        val encrypted = cipher.encrypt(FavoriteContactRouteCodec.encode(emptyMap()))
        encrypted[encrypted.lastIndex] = (encrypted.last().toInt() xor 1).toByte()

        assertThrows(Exception::class.java) { cipher.decrypt(encrypted) }
    }

    @Test fun persistencePreservesTamperedDataAndPreventsOverwrite() {
        val storage = MemoryRouteStorage()
        val persistence = EncryptedFavoriteContactRoutePersistence(storage, testCipher())
        val routes = mapOf(
            "android-contact:key" to FavoriteContactActionRoutes(
                message = SmartComposeRoutePreference.fromLegacyPackage(
                    "org.example.messages",
                ),
            ),
        )
        assertTrue(persistence.save(routes))
        storage.bytes!![storage.bytes!!.lastIndex] =
            (storage.bytes!!.last().toInt() xor 1).toByte()

        assertEquals(emptyMap<String, FavoriteContactActionRoutes>(), persistence.load())
        assertTrue(storage.bytes != null)
        assertFalse(persistence.save(emptyMap()))
    }

    @Test fun malformedPayloadIsRejected() {
        assertThrows(IOException::class.java) {
            FavoriteContactRouteCodec.decode(byteArrayOf(0, 1, 2, 3))
        }
    }

    @Test fun invalidatedKeyIsNotRotatedOrOverwritten() {
        val storage = MemoryRouteStorage().apply { bytes = byteArrayOf(1, 2, 3) }
        val cipher = ResetTrackingCipher()
        val persistence = EncryptedFavoriteContactRoutePersistence(storage, cipher)

        assertEquals(emptyMap<String, FavoriteContactActionRoutes>(), persistence.load())
        assertEquals(0, cipher.resetCount)
        assertFalse(
            persistence.save(
                mapOf(
                    "android-contact:key" to FavoriteContactActionRoutes(
                        message = SmartComposeRoutePreference.SystemMessages,
                    ),
                ),
            ),
        )
    }

    @Test fun exactMessagePreferenceRoundTripsWithoutReadableAddressData() {
        val preference = SmartComposeRoutePreference.Integration(
            SmartComposeRoutePreferenceTarget(
                integrationId = "whatsapp",
                packageName = "com.whatsapp",
                userSerial = 10L,
                providerAccountFingerprint = "account-fingerprint",
                providerConversationFingerprint = "conversation-fingerprint",
                endpointFingerprint = "endpoint-fingerprint",
            ),
        )
        val routes = mapOf(
            "integrated-contact:family" to FavoriteContactActionRoutes(message = preference),
        )

        assertEquals(routes, FavoriteContactRouteCodec.decode(FavoriteContactRouteCodec.encode(routes)))
    }

    @Test fun endpointClientMappingRoundTripsInsideEncryptedRoutePayload() {
        val shortcutTarget = SmartComposeRoutePreferenceTarget(
            integrationId = "whatsapp",
            packageName = "com.whatsapp",
            userSerial = 10L,
            providerConversationFingerprint = "conversation-fingerprint",
        )
        val app = FavoriteMessagingClient.App(
            integrationId = "system_sms",
            packageName = "com.example.messages",
            label = "Messages",
            userSerial = 0L,
        )
        val shortcut = FavoriteMessagingClient.Shortcut(
            packageName = "com.whatsapp",
            shortcutId = "sparda",
            userSerial = 10L,
            workProfile = false,
            label = "Sparda",
            preferenceTarget = shortcutTarget,
        )
        val endpointFingerprint = "endpoint-fingerprint"
        val routes = mapOf(
            "android-contact:desmond" to FavoriteContactActionRoutes(
                messagingClientsByEndpoint = mapOf(
                    endpointFingerprint to FavoriteMessagingClientMapping(
                        linkedClients = listOf(app, shortcut),
                        preferredClientKey = shortcut.key,
                    ),
                ),
            ),
        )

        assertEquals(routes, FavoriteContactRouteCodec.decode(FavoriteContactRouteCodec.encode(routes)))
    }

    @Test fun shortcutCannotBeLinkedToTwoAndroidContacts() {
        val store = FavoriteContactRouteStore(
            EncryptedFavoriteContactRoutePersistence(MemoryRouteStorage(), testCipher()),
        )
        val firstContact = FavoriteContactId.Android("first")
        val secondContact = FavoriteContactId.Android("second")
        val shortcut = shortcutClient("family")
        val mapping = FavoriteMessagingClientMapping(listOf(shortcut), shortcut.key)

        assertTrue(store.updateMessagingClients(firstContact, "first-endpoint", mapping))
        assertEquals(
            FavoriteContactRouteMutationResult.Failed(
                FavoriteContactRouteMutationFailure.SHORTCUT_UNAVAILABLE,
            ),
            store.updateMessagingClientsResult(secondContact, "second-endpoint", mapping),
        )
        assertEquals(setOf(shortcut.key), store.linkedMessagingShortcutKeys())
        assertEquals(
            mapOf(shortcut.key to firstContact),
            store.linkedMessagingShortcutOwnerIds(),
        )
        assertEquals(
            setOf(shortcut.key),
            store.linkedMessagingShortcutKeys(excludingContactId = secondContact),
        )
        assertTrue(
            store.linkedMessagingShortcutKeys(excludingContactId = firstContact).isEmpty(),
        )
    }

    @Test fun removedAndroidFavoriteReleasesItsLinkedShortcuts() {
        val store = FavoriteContactRouteStore(
            EncryptedFavoriteContactRoutePersistence(MemoryRouteStorage(), testCipher()),
        )
        val removedContact = FavoriteContactId.Android("removed")
        val remainingContact = FavoriteContactId.Android("remaining")
        val shortcut = shortcutClient("released")
        val mapping = FavoriteMessagingClientMapping(listOf(shortcut), shortcut.key)
        assertTrue(store.updateMessagingClients(removedContact, "old-endpoint", mapping))

        assertEquals(
            FavoriteContactRouteMutationResult.Saved,
            store.reconcileAndroidFavoriteOwners(setOf(remainingContact)),
        )
        assertTrue(store.linkedMessagingShortcutKeys().isEmpty())
        assertTrue(store.linkedMessagingShortcutOwnerIds().isEmpty())
        assertEquals(
            FavoriteContactRouteMutationResult.Saved,
            store.updateMessagingClientsResult(remainingContact, "new-endpoint", mapping),
        )
        assertEquals(setOf(shortcut.key), store.linkedMessagingShortcutKeys())
    }

    @Test fun androidFavoriteReconciliationPreservesActiveAndIntegratedRoutes() {
        val store = FavoriteContactRouteStore(
            EncryptedFavoriteContactRoutePersistence(MemoryRouteStorage(), testCipher()),
        )
        val activeContact = FavoriteContactId.Android("active")
        val removedContact = FavoriteContactId.Android("removed")
        val integratedContact = FavoriteContactId.Integrated("integrated")
        assertTrue(store.updateMessage(activeContact, SmartComposeRoutePreference.SystemMessages))
        assertTrue(store.updateMessage(removedContact, SmartComposeRoutePreference.SystemMessages))
        assertTrue(
            store.updateMessage(integratedContact, SmartComposeRoutePreference.SystemMessages),
        )

        assertEquals(
            FavoriteContactRouteMutationResult.Saved,
            store.reconcileAndroidFavoriteOwners(setOf(activeContact)),
        )
        assertEquals(SmartComposeRoutePreference.SystemMessages, store.routes(activeContact).message)
        assertEquals(
            SmartComposeRoutePreference.SystemMessages,
            store.routes(integratedContact).message,
        )
        assertEquals(
            SmartComposeRoutePreference.Inherit,
            store.routes(removedContact).message,
        )
    }

    @Test fun failedAndroidFavoriteReconciliationKeepsShortcutClaimed() {
        val storage = MemoryRouteStorage()
        val store = FavoriteContactRouteStore(
            EncryptedFavoriteContactRoutePersistence(storage, testCipher()),
        )
        val removedContact = FavoriteContactId.Android("removed")
        val shortcut = shortcutClient("still-claimed")
        assertTrue(
            store.updateMessagingClients(
                removedContact,
                "endpoint",
                FavoriteMessagingClientMapping(listOf(shortcut), shortcut.key),
            ),
        )
        storage.failWrite = true

        assertEquals(
            FavoriteContactRouteMutationResult.Failed(
                FavoriteContactRouteMutationFailure.PERSISTENCE_FAILED,
            ),
            store.reconcileAndroidFavoriteOwners(emptySet()),
        )
        assertEquals(setOf(shortcut.key), store.linkedMessagingShortcutKeys())
    }

    @Test fun topLevelFavoriteReservationPreventsNewAndroidContactLink() {
        val store = FavoriteContactRouteStore(
            EncryptedFavoriteContactRoutePersistence(MemoryRouteStorage(), testCipher()),
        )
        val shortcut = shortcutClient("already-favorite")
        val mapping = FavoriteMessagingClientMapping(listOf(shortcut), shortcut.key)

        assertFalse(
            store.updateMessagingClients(
                contactId = FavoriteContactId.Android("contact"),
                endpointFingerprint = "endpoint",
                mapping = mapping,
                reservedShortcutKeys = setOf(shortcut.key),
            ),
        )
    }

    @Test fun existingConflictingLinkRemainsRemovableForRecovery() {
        val store = FavoriteContactRouteStore(
            EncryptedFavoriteContactRoutePersistence(MemoryRouteStorage(), testCipher()),
        )
        val contact = FavoriteContactId.Android("contact")
        val shortcut = shortcutClient("became-favorite")
        val mapping = FavoriteMessagingClientMapping(listOf(shortcut), shortcut.key)
        assertTrue(store.updateMessagingClients(contact, "endpoint", mapping))

        assertTrue(
            store.updateMessagingClients(
                contactId = contact,
                endpointFingerprint = "endpoint",
                mapping = FavoriteMessagingClientMapping(),
                reservedShortcutKeys = setOf(shortcut.key),
            ),
        )
        assertTrue(store.linkedMessagingShortcutKeys().isEmpty())
    }

    @Test fun reverseShortcutLinkCreatesTheContactsPreferredClient() {
        val store = FavoriteContactRouteStore(
            EncryptedFavoriteContactRoutePersistence(MemoryRouteStorage(), testCipher()),
        )
        val linker = FavoriteConversationShortcutLinker(store)
        val contact = androidFavorite("contact")
        val phone = contact.phones.single()
        val shortcut = launcherShortcut("kelsey")

        assertTrue(
            linker.link(
                contact = contact,
                phone = phone,
                shortcut = shortcut,
                exactPreference = shortcutPreference(shortcut),
                reservedShortcutKeys = emptySet(),
            ) is FavoriteConversationShortcutLinkResult.Linked,
        )

        val endpoint = favoritePhoneFingerprint(contact.id, phone.normalizedNumber)
        val mapping = store.routes(contact.id).messagingClientsByEndpoint.getValue(endpoint)
        assertEquals(shortcut.selectionKey, mapping.preferredClientKey)
        assertEquals(setOf(shortcut.selectionKey), mapping.linkedShortcutKeys)
    }

    @Test fun reverseShortcutLinkRequiresConfirmationBeforeReplacingTheSameAppProfile() {
        val store = FavoriteContactRouteStore(
            EncryptedFavoriteContactRoutePersistence(MemoryRouteStorage(), testCipher()),
        )
        val linker = FavoriteConversationShortcutLinker(store)
        val contact = androidFavorite("contact")
        val phone = contact.phones.single()
        val first = launcherShortcut("first")
        val replacement = launcherShortcut("replacement")
        assertTrue(
            linker.link(
                contact,
                phone,
                first,
                shortcutPreference(first),
                emptySet(),
            ) is FavoriteConversationShortcutLinkResult.Linked,
        )

        val pending = linker.link(
            contact,
            phone,
            replacement,
            shortcutPreference(replacement),
            emptySet(),
        )
        assertTrue(pending is FavoriteConversationShortcutLinkResult.NeedsReplacement)
        assertTrue(
            linker.link(
                contact,
                phone,
                replacement,
                shortcutPreference(replacement),
                emptySet(),
                replaceExistingAppShortcut = true,
            ) is FavoriteConversationShortcutLinkResult.Linked,
        )

        val endpoint = favoritePhoneFingerprint(contact.id, phone.normalizedNumber)
        val mapping = store.routes(contact.id).messagingClientsByEndpoint.getValue(endpoint)
        assertEquals(setOf(replacement.selectionKey), mapping.linkedShortcutKeys)
    }

    @Test fun reverseShortcutLinkPreservesAReservedTopLevelFavorite() {
        val store = FavoriteContactRouteStore(
            EncryptedFavoriteContactRoutePersistence(MemoryRouteStorage(), testCipher()),
        )
        val linker = FavoriteConversationShortcutLinker(store)
        val contact = androidFavorite("contact")
        val shortcut = launcherShortcut("existing-favorite")

        assertEquals(
            FavoriteConversationShortcutLinkResult.Unavailable(
                FavoriteConversationShortcutLinkResult.Failure.RESERVED_SHORTCUT,
            ),
            linker.link(
                contact = contact,
                phone = contact.phones.single(),
                shortcut = shortcut,
                exactPreference = shortcutPreference(shortcut),
                reservedShortcutKeys = setOf(shortcut.selectionKey),
            ),
        )
        assertTrue(store.linkedMessagingShortcutKeys().isEmpty())
    }

    @Test fun routeMutationRetriesATransientReadFailureWithoutOverwritingExistingRoutes() {
        val storage = MemoryRouteStorage()
        val persistence = EncryptedFavoriteContactRoutePersistence(storage, testCipher())
        val existingContact = FavoriteContactId.Android("existing")
        assertTrue(
            persistence.save(
                mapOf(
                    existingContact.storageKey to FavoriteContactActionRoutes(
                        message = SmartComposeRoutePreference.SystemMessages,
                    ),
                ),
            ),
        )
        val store = FavoriteContactRouteStore(persistence)
        storage.failRead = true
        assertEquals(FavoriteContactActionRoutes(), store.routes(existingContact))

        storage.failRead = false
        val linkedContact = FavoriteContactId.Android("linked")
        val shortcut = shortcutClient("recovered")
        assertEquals(
            FavoriteContactRouteMutationResult.Saved,
            store.updateMessagingClientsResult(
                contactId = linkedContact,
                endpointFingerprint = "linked-endpoint",
                mapping = FavoriteMessagingClientMapping(listOf(shortcut), shortcut.key),
            ),
        )

        assertEquals(
            SmartComposeRoutePreference.SystemMessages,
            store.routes(existingContact).message,
        )
        assertEquals(
            setOf(shortcut.key),
            store.routes(linkedContact).messagingClientsByEndpoint
                .getValue("linked-endpoint")
                .linkedShortcutKeys,
        )
    }

    @Test fun routeMutationReportsPersistentWriteFailureWithoutChangingCachedState() {
        val storage = MemoryRouteStorage()
        val store = FavoriteContactRouteStore(
            EncryptedFavoriteContactRoutePersistence(storage, testCipher()),
        )
        storage.failWrite = true
        val contact = FavoriteContactId.Android("contact")
        val shortcut = shortcutClient("write-failure")

        assertEquals(
            FavoriteContactRouteMutationResult.Failed(
                FavoriteContactRouteMutationFailure.PERSISTENCE_FAILED,
            ),
            store.updateMessagingClientsResult(
                contactId = contact,
                endpointFingerprint = "endpoint",
                mapping = FavoriteMessagingClientMapping(listOf(shortcut), shortcut.key),
            ),
        )
        assertEquals(FavoriteContactActionRoutes(), store.routes(contact))
    }

    @Test fun clearingOneStoreInstanceIsVisibleToOtherLiveInstances() {
        val storage = MemoryRouteStorage()
        val cipher = testCipher()
        val first = FavoriteContactRouteStore(
            EncryptedFavoriteContactRoutePersistence(storage, cipher),
        )
        val second = FavoriteContactRouteStore(
            EncryptedFavoriteContactRoutePersistence(storage, cipher),
        )
        val contactId = FavoriteContactId.Android("lookup")
        val initialRevision = first.revision.value
        assertTrue(first.updateMessage(contactId, SmartComposeRoutePreference.SystemMessages))
        assertTrue(second.revision.value > initialRevision)
        assertEquals(
            SmartComposeRoutePreference.SystemMessages,
            second.routes(contactId).message,
        )

        val populatedRevision = first.revision.value
        assertTrue(second.clear())
        assertTrue(first.revision.value > populatedRevision)

        assertEquals(SmartComposeRoutePreference.Inherit, first.routes(contactId).message)
    }

    @Test fun portableSnapshotIncludesOnlyAndroidContactRoutes() {
        val store = FavoriteContactRouteStore(
            EncryptedFavoriteContactRoutePersistence(MemoryRouteStorage(), testCipher()),
        )
        assertTrue(
            store.updateMessage(
                FavoriteContactId.Android("android"),
                SmartComposeRoutePreference.SystemMessages,
            ),
        )
        assertTrue(
            store.updateMessage(
                FavoriteContactId.Integrated("mink"),
                SmartComposeRoutePreference.SystemMessages,
            ),
        )

        assertEquals(
            setOf("android"),
            store.androidMessagingRoutesForBackup().keys,
        )
    }

    @Test fun importedMessagingNeverOverwritesExistingLocalChoices() {
        val store = FavoriteContactRouteStore(
            EncryptedFavoriteContactRoutePersistence(MemoryRouteStorage(), testCipher()),
        )
        val contact = FavoriteContactId.Android("destination")
        val existingShortcut = shortcutClient("existing")
        val existingMapping = FavoriteMessagingClientMapping(listOf(existingShortcut))
        assertTrue(store.updateMessagingClients(contact, "endpoint", existingMapping))
        assertTrue(store.updateMessage(contact, SmartComposeRoutePreference.SystemMessages))

        val importedShortcut = shortcutClient("imported")
        assertTrue(
            store.mergeImportedAndroidMessaging(
                lookupKey = contact.lookupKey,
                imported = FavoriteContactActionRoutes(
                    message = SmartComposeRoutePreference.fromLegacyPackage("com.other.messages"),
                    messagingClientsByEndpoint = mapOf(
                        "endpoint" to FavoriteMessagingClientMapping(listOf(importedShortcut)),
                    ),
                ),
            ),
        )

        val restored = store.routes(contact)
        assertEquals(SmartComposeRoutePreference.SystemMessages, restored.message)
        assertEquals(setOf(existingShortcut.key), restored.messagingClientsByEndpoint
            .getValue("endpoint").linkedShortcutKeys)
    }

    @Test fun reservedImportedShortcutIsRejectedWithoutPartialContactChanges() {
        val store = FavoriteContactRouteStore(
            EncryptedFavoriteContactRoutePersistence(MemoryRouteStorage(), testCipher()),
        )
        val importedShortcut = shortcutClient("reserved")

        assertFalse(
            store.mergeImportedAndroidMessaging(
                lookupKey = "destination",
                imported = FavoriteContactActionRoutes(
                    message = SmartComposeRoutePreference.SystemMessages,
                    messagingClientsByEndpoint = mapOf(
                        "endpoint" to FavoriteMessagingClientMapping(listOf(importedShortcut)),
                    ),
                ),
                reservedShortcutKeys = setOf(importedShortcut.key),
            ),
        )
        assertEquals(
            FavoriteContactActionRoutes(),
            store.routes(FavoriteContactId.Android("destination")),
        )
    }

    @Test fun routeMaintenanceProtectionIncludesOnlyExactFavoriteConversations() {
        val store = FavoriteContactRouteStore(
            EncryptedFavoriteContactRoutePersistence(MemoryRouteStorage(), testCipher()),
        )
        val exactFavoriteTarget = SmartComposeRoutePreferenceTarget(
            integrationId = "whatsapp",
            packageName = "com.whatsapp",
            userSerial = 0L,
            providerConversationFingerprint = "favorite-conversation",
        )
        val linkedShortcut = shortcutClient("linked-chat")
        assertTrue(
            store.updateMessage(
                FavoriteContactId.Integrated("favorite"),
                SmartComposeRoutePreference.Integration(exactFavoriteTarget),
            ),
        )
        assertTrue(
            store.updateMessage(
                FavoriteContactId.Android("package-only"),
                SmartComposeRoutePreference.fromLegacyPackage("com.example.messages"),
            ),
        )
        assertTrue(
            store.updateMessagingClients(
                contactId = FavoriteContactId.Android("linked"),
                endpointFingerprint = "linked-endpoint",
                mapping = FavoriteMessagingClientMapping(
                    linkedClients = listOf(
                        FavoriteMessagingClient.App(
                            integrationId = "messages",
                            packageName = "com.example.messages",
                            label = "Messages",
                            userSerial = 0L,
                        ),
                        linkedShortcut,
                    ),
                    preferredClientKey = linkedShortcut.key,
                ),
            ),
        )

        assertEquals(
            setOf(exactFavoriteTarget, linkedShortcut.preferenceTarget),
            (store.smartComposeRouteProtection() as
                SmartComposeRouteProtectionSnapshot.Available).targets,
        )
    }

    @Test fun routeMaintenanceProtectionFailsClosedWhenFavoriteStorageIsUnreadable() {
        val storage = MemoryRouteStorage()
        val persistence = EncryptedFavoriteContactRoutePersistence(storage, testCipher())
        val store = FavoriteContactRouteStore(persistence)
        assertTrue(
            store.updateMessage(
                FavoriteContactId.Integrated("favorite"),
                shortcutPreference(launcherShortcut("favorite")),
            ),
        )
        storage.failRead = true
        val restartedStore = FavoriteContactRouteStore(persistence)

        assertEquals(
            SmartComposeRouteProtectionSnapshot.Unavailable,
            restartedStore.smartComposeRouteProtection(),
        )
    }

    private fun testCipher(): AesGcmContactDataCipher {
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

    private fun shortcutClient(shortcutId: String) = FavoriteMessagingClient.Shortcut(
        packageName = "com.example.messages",
        shortcutId = shortcutId,
        userSerial = 0L,
        workProfile = false,
        label = shortcutId,
        preferenceTarget = SmartComposeRoutePreferenceTarget(
            integrationId = "messages",
            packageName = "com.example.messages",
            userSerial = 0L,
            providerConversationFingerprint = "conversation-$shortcutId",
        ),
    )

    private fun androidFavorite(lookupKey: String) = FavoriteAndroidContact(
        id = FavoriteContactId.Android(lookupKey),
        contactUri = "content://contacts/$lookupKey",
        displayName = "Kelsey",
        photoUri = null,
        organization = null,
        phones = listOf(
            AndroidContactPhone(
                rawNumber = "+1 (555) 123-4567",
                normalizedNumber = "+15551234567",
                label = "Mobile",
                isPrimary = true,
                isSuperPrimary = true,
            ),
        ),
    )

    private fun launcherShortcut(shortcutId: String) = LauncherShortcutTarget(
        label = shortcutId,
        packageName = "com.example.messages",
        shortcutId = shortcutId,
        userSerial = 0L,
        isWorkProfile = false,
    )

    private fun shortcutPreference(
        shortcut: LauncherShortcutTarget,
    ) = SmartComposeRoutePreference.Integration(
        SmartComposeRoutePreferenceTarget(
            integrationId = "messages",
            packageName = shortcut.packageName,
            userSerial = shortcut.userSerial,
            providerConversationFingerprint = "conversation-${shortcut.shortcutId}",
        ),
    )
}

private class MemoryRouteStorage : ContactDataBlobStorage {
    var bytes: ByteArray? = null
    var failRead = false
    var failWrite = false

    override fun read(): ByteArray? {
        if (failRead) error("read failure")
        return bytes?.copyOf()
    }

    override fun write(bytes: ByteArray) {
        if (failWrite) error("write failure")
        this.bytes = bytes.copyOf()
    }

    override fun clear() {
        bytes = null
    }
}

private class ResetTrackingCipher : ContactDataCipher {
    var resetCount = 0
    private var usable = false

    override fun encrypt(plaintext: ByteArray): ByteArray {
        if (!usable) throw IllegalStateException("Key is invalid")
        return plaintext.copyOf()
    }

    override fun decrypt(envelope: ByteArray): ByteArray {
        if (!usable) throw IllegalStateException("Key is invalid")
        return envelope.copyOf()
    }

    override fun resetKey() {
        resetCount++
        usable = true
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

private fun DataOutputStream.writeTestString(value: String) {
    val bytes = value.toByteArray(Charsets.UTF_8)
    writeInt(bytes.size)
    write(bytes)
}
