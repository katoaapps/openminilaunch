package com.katoaapps.openminilaunch.features.contacts

import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreference
import com.katoaapps.openminilaunch.model.AndroidContactPhone
import com.katoaapps.openminilaunch.model.FavoriteAndroidContact
import com.katoaapps.openminilaunch.model.FavoriteContactActionRoutes
import com.katoaapps.openminilaunch.model.FavoriteContactId
import com.katoaapps.openminilaunch.model.FavoriteMessagingClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidFavoriteMessagingReconcilerTest {
    @Test fun unresolvedTransferWaitsThenAppliesExactlyOnce() {
        val routeStore = messagingRouteStore()
        val pendingStore = AndroidFavoriteMessagingPendingStore(
            MessagingReconcilerMemoryStorage(),
            MessagingReconcilerCopyingCipher,
        )
        var snapshot = AndroidFavoriteMessagingContactSnapshot(emptyMap(), emptyMap())
        val reconciler = AndroidFavoriteMessagingReconciler(
            routeStore = routeStore,
            pendingStore = pendingStore,
            currentContacts = { snapshot },
            resolver = { systemMessagesResolver() },
            reservedShortcutKeys = { emptySet() },
            personalUserSerial = { 0L },
        )
        val transfer = sourceTransfer()

        reconciler.restore(transfer)
        assertEquals(0, reconciler.reconcilePending())
        assertEquals(listOf(transfer), pendingStore.load())

        val destination = favorite("destination")
        snapshot = AndroidFavoriteMessagingContactSnapshot(
            contactsByLookupKey = mapOf(destination.id.lookupKey to destination),
            candidatesByLookupKey = mapOf(destination.id.lookupKey to listOf(identityCandidate())),
        )
        assertEquals(1, reconciler.reconcilePending())
        assertEquals(
            SmartComposeRoutePreference.SystemMessages,
            routeStore.routes(destination.id).message,
        )
        assertTrue(pendingStore.load().isEmpty())
        assertEquals(0, reconciler.reconcilePending())
    }

    @Test fun failedRouteWriteKeepsTheOriginalEntryPending() {
        val routeStore = messagingRouteStore(failWrites = true)
        val pendingStore = AndroidFavoriteMessagingPendingStore(
            MessagingReconcilerMemoryStorage(),
            MessagingReconcilerCopyingCipher,
        )
        val destination = favorite("destination")
        val reconciler = AndroidFavoriteMessagingReconciler(
            routeStore = routeStore,
            pendingStore = pendingStore,
            currentContacts = {
                AndroidFavoriteMessagingContactSnapshot(
                    mapOf(destination.id.lookupKey to destination),
                    mapOf(destination.id.lookupKey to listOf(identityCandidate())),
                )
            },
            resolver = { systemMessagesResolver() },
            reservedShortcutKeys = { emptySet() },
            personalUserSerial = { 0L },
        )
        val transfer = sourceTransfer()

        reconciler.restore(transfer)

        assertEquals(0, reconciler.reconcilePending())
        assertEquals(listOf(transfer), pendingStore.load())
    }

    private fun sourceTransfer(): AndroidFavoriteMessagingTransfer {
        val source = favorite("source")
        return checkNotNull(
            AndroidFavoriteMessagingTransfers.create(
                routesByLookupKey = mapOf(
                    source.id.lookupKey to FavoriteContactActionRoutes(
                        message = SmartComposeRoutePreference.SystemMessages,
                    ),
                ),
                contactsByLookupKey = mapOf(source.id.lookupKey to source),
                candidatesByLookupKey = mapOf(source.id.lookupKey to listOf(identityCandidate())),
                personalUserSerial = 0L,
                scopeKeyBytes = ByteArray(32) { 6 },
            ),
        )
    }

    private fun systemMessagesResolver() = object : PortableFavoriteMessagingResolver {
        override fun resolveProvider(
            preference: PortableFavoriteProviderPreference,
        ): SmartComposeRoutePreference? = when (preference) {
            PortableFavoriteProviderPreference.SystemMessages ->
                SmartComposeRoutePreference.SystemMessages
            is PortableFavoriteProviderPreference.Integration -> null
        }

        override fun resolveClient(
            client: PortableFavoriteMessagingClient,
        ): FavoriteMessagingClient? = null
    }

    private fun favorite(lookupKey: String) = FavoriteAndroidContact(
        id = FavoriteContactId.Android(lookupKey),
        contactUri = "content://contacts/$lookupKey",
        displayName = "Favorite",
        photoUri = null,
        organization = null,
        phones = listOf(
            AndroidContactPhone(
                rawNumber = "+15551234567",
                normalizedNumber = "+15551234567",
                label = "Mobile",
                isPrimary = true,
                isSuperPrimary = true,
            ),
        ),
    )

    private fun identityCandidate() = AndroidFavoriteIdentityCandidate(
        kind = AndroidFavoriteIdentityKind.SOURCE_ID,
        accountType = "com.example.contacts",
        dataSet = null,
        value = "source-identity",
    )

    private fun messagingRouteStore(failWrites: Boolean = false) = FavoriteContactRouteStore(
        EncryptedFavoriteContactRoutePersistence(
            storage = if (failWrites) {
                MessagingReconcilerFailingStorage()
            } else {
                MessagingReconcilerMemoryStorage()
            },
            cipher = MessagingReconcilerCopyingCipher,
        ),
    )
}

private open class MessagingReconcilerMemoryStorage : ContactDataBlobStorage {
    private var bytes: ByteArray? = null
    override fun read(): ByteArray? = bytes?.copyOf()
    override fun write(bytes: ByteArray) { this.bytes = bytes.copyOf() }
    override fun clear() { bytes = null }
}

private class MessagingReconcilerFailingStorage : MessagingReconcilerMemoryStorage() {
    override fun write(bytes: ByteArray) = error("simulated persistence failure")
}

private object MessagingReconcilerCopyingCipher : ContactDataCipher {
    override fun encrypt(plaintext: ByteArray): ByteArray = plaintext.copyOf()
    override fun decrypt(envelope: ByteArray): ByteArray = envelope.copyOf()
    override fun resetKey() = Unit
}
