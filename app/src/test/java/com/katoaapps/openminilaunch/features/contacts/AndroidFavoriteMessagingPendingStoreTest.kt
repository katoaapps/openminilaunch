package com.katoaapps.openminilaunch.features.contacts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidFavoriteMessagingPendingStoreTest {
    @Test fun pendingTransfersRoundTripThroughEncryptedPersistenceBoundary() {
        val storage = MessagingPendingMemoryStorage()
        val store = AndroidFavoriteMessagingPendingStore(storage, MessagingPendingCopyingCipher)
        val transfer = validTransfer('A', 'B')

        assertTrue(store.add(transfer))
        assertEquals(
            listOf(transfer),
            AndroidFavoriteMessagingPendingStore(
                storage,
                MessagingPendingCopyingCipher,
            ).load(),
        )
    }

    @Test fun sameExportScopeReplacesItsOlderPendingCopy() {
        val store = AndroidFavoriteMessagingPendingStore(
            MessagingPendingMemoryStorage(),
            MessagingPendingCopyingCipher,
        )
        val first = validTransfer('A', 'B')
        val revised = first.copy(
            entries = listOf(
                first.entries.single().copy(
                    providerPreference = PortableFavoriteProviderPreference.SystemMessages,
                ),
            ),
        )

        assertTrue(store.add(first))
        assertTrue(store.add(revised))
        assertEquals(listOf(revised), store.load())
    }

    @Test fun malformedTransfersAreRejectedBeforePersistence() {
        val store = AndroidFavoriteMessagingPendingStore(
            MessagingPendingMemoryStorage(),
            MessagingPendingCopyingCipher,
        )

        assertFalse(store.add(validTransfer('A', 'B').copy(scopeKey = "invalid")))
        assertTrue(store.load().isEmpty())
    }

    private fun validTransfer(scope: Char, token: Char) = AndroidFavoriteMessagingTransfer(
        scopeKey = scope.toString().repeat(43),
        entries = listOf(
            AndroidFavoriteMessagingTransferEntry(
                contactTokens = listOf(token.toString().repeat(43)),
                preferredPhoneToken = null,
                providerPreference = PortableFavoriteProviderPreference.Integration(
                    integrationId = "whatsapp",
                    packageName = "com.whatsapp",
                    workProfile = false,
                ),
                endpointMappings = emptyList(),
            ),
        ),
    )
}

private class MessagingPendingMemoryStorage : ContactDataBlobStorage {
    private var bytes: ByteArray? = null
    override fun read(): ByteArray? = bytes?.copyOf()
    override fun write(bytes: ByteArray) { this.bytes = bytes.copyOf() }
    override fun clear() { bytes = null }
}

private object MessagingPendingCopyingCipher : ContactDataCipher {
    override fun encrypt(plaintext: ByteArray): ByteArray = plaintext.copyOf()
    override fun decrypt(envelope: ByteArray): ByteArray = envelope.copyOf()
    override fun resetKey() = Unit
}
