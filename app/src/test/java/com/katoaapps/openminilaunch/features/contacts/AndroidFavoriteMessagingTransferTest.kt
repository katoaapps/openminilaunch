package com.katoaapps.openminilaunch.features.contacts

import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreference
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreferenceTarget
import com.katoaapps.openminilaunch.model.AndroidContactPhone
import com.katoaapps.openminilaunch.model.FavoriteAndroidContact
import com.katoaapps.openminilaunch.model.FavoriteContactActionRoutes
import com.katoaapps.openminilaunch.model.FavoriteContactId
import com.katoaapps.openminilaunch.model.FavoriteMessagingClient
import com.katoaapps.openminilaunch.model.FavoriteMessagingClientMapping
import com.katoaapps.openminilaunch.model.favoritePhoneFingerprint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidFavoriteMessagingTransferTest {
    @Test fun explicitShortcutRestoresAcrossNewContactAndProfileIdentities() {
        val source = favorite("source-lookup")
        val sourceClient = shortcutClient(userSerial = 10L, workProfile = true)
        val sourceEndpoint = favoritePhoneFingerprint(source.id, NUMBER)
        val transfer = checkNotNull(
            AndroidFavoriteMessagingTransfers.create(
                routesByLookupKey = mapOf(
                    source.id.lookupKey to FavoriteContactActionRoutes(
                        preferredPhoneFingerprint = sourceEndpoint,
                        messagingClientsByEndpoint = mapOf(
                            sourceEndpoint to FavoriteMessagingClientMapping(
                                linkedClients = listOf(sourceClient),
                                preferredClientKey = sourceClient.key,
                            ),
                        ),
                    ),
                ),
                contactsByLookupKey = mapOf(source.id.lookupKey to source),
                candidatesByLookupKey = mapOf(source.id.lookupKey to listOf(identityCandidate())),
                personalUserSerial = 0L,
                scopeKeyBytes = TEST_SCOPE,
            ),
        )
        val destination = favorite("destination-lookup")

        val resolved = AndroidFavoriteMessagingTransfers.resolve(
            transfer = transfer,
            contactsByLookupKey = mapOf(destination.id.lookupKey to destination),
            candidatesByLookupKey = mapOf(
                destination.id.lookupKey to listOf(identityCandidate()),
            ),
            resolver = resolver(workUserSerial = 42L),
        )

        assertTrue(resolved.unresolvedEntries.isEmpty())
        val match = resolved.matches.single()
        assertEquals(destination.id.lookupKey, match.lookupKey)
        assertEquals(
            favoritePhoneFingerprint(destination.id, NUMBER),
            match.routes.preferredPhoneFingerprint,
        )
        val restoredMapping = match.routes.messagingClientsByEndpoint.values.single()
        val restoredClient = restoredMapping.preferredClient as FavoriteMessagingClient.Shortcut
        assertEquals(42L, restoredClient.userSerial)
        assertTrue(restoredClient.workProfile)
        assertEquals("sparda", restoredClient.shortcutId)
    }

    @Test fun unavailableShortcutStaysUnresolvedAndDoesNotCreateAPartialMapping() {
        val source = favorite("source-lookup")
        val client = shortcutClient(userSerial = 10L, workProfile = true)
        val endpoint = favoritePhoneFingerprint(source.id, NUMBER)
        val transfer = checkNotNull(
            AndroidFavoriteMessagingTransfers.create(
                routesByLookupKey = mapOf(
                    source.id.lookupKey to FavoriteContactActionRoutes(
                        messagingClientsByEndpoint = mapOf(
                            endpoint to FavoriteMessagingClientMapping(
                                linkedClients = listOf(client),
                                preferredClientKey = client.key,
                            ),
                        ),
                    ),
                ),
                contactsByLookupKey = mapOf(source.id.lookupKey to source),
                candidatesByLookupKey = mapOf(source.id.lookupKey to listOf(identityCandidate())),
                personalUserSerial = 0L,
                scopeKeyBytes = TEST_SCOPE,
            ),
        )
        val destination = favorite("destination-lookup")

        val resolved = AndroidFavoriteMessagingTransfers.resolve(
            transfer,
            contactsByLookupKey = mapOf(destination.id.lookupKey to destination),
            candidatesByLookupKey = mapOf(
                destination.id.lookupKey to listOf(identityCandidate()),
            ),
            resolver = object : PortableFavoriteMessagingResolver {
                override fun resolveProvider(
                    preference: PortableFavoriteProviderPreference,
                ): SmartComposeRoutePreference? = null

                override fun resolveClient(
                    client: PortableFavoriteMessagingClient,
                ): FavoriteMessagingClient? = null
            },
        )

        assertTrue(resolved.matches.isEmpty())
        assertEquals(1, resolved.unresolvedEntries.size)
    }

    @Test fun exactLearnedPreferenceIsReducedToADeclarativeProviderChoice() {
        val source = favorite("source-lookup")
        val exact = SmartComposeRoutePreference.Integration(
            SmartComposeRoutePreferenceTarget(
                integrationId = "whatsapp",
                packageName = "com.whatsapp",
                userSerial = 10L,
                providerAccountFingerprint = "account-secret",
                providerConversationFingerprint = "conversation-secret",
                endpointFingerprint = "endpoint-secret",
            ),
        )
        val transfer = checkNotNull(
            AndroidFavoriteMessagingTransfers.create(
                routesByLookupKey = mapOf(
                    source.id.lookupKey to FavoriteContactActionRoutes(message = exact),
                ),
                contactsByLookupKey = mapOf(source.id.lookupKey to source),
                candidatesByLookupKey = mapOf(source.id.lookupKey to listOf(identityCandidate())),
                personalUserSerial = 0L,
                scopeKeyBytes = TEST_SCOPE,
            ),
        )
        val portable = transfer.entries.single().providerPreference
            as PortableFavoriteProviderPreference.Integration

        assertEquals("whatsapp", portable.integrationId)
        assertEquals("com.whatsapp", portable.packageName)
        assertEquals(true, portable.workProfile)
        val destination = favorite("destination-lookup")
        val restored = AndroidFavoriteMessagingTransfers.resolve(
            transfer,
            mapOf(destination.id.lookupKey to destination),
            mapOf(destination.id.lookupKey to listOf(identityCandidate())),
            resolver(workUserSerial = 42L),
        ).matches.single().routes.message as SmartComposeRoutePreference.Integration
        assertEquals(42L, restored.target.userSerial)
        assertNull(restored.target.providerAccountFingerprint)
        assertNull(restored.target.providerConversationFingerprint)
        assertNull(restored.target.endpointFingerprint)
    }

    @Test fun ambiguousContactTokensNeverRestore() {
        val source = favorite("source-lookup")
        val transfer = checkNotNull(
            AndroidFavoriteMessagingTransfers.create(
                routesByLookupKey = mapOf(
                    source.id.lookupKey to FavoriteContactActionRoutes(
                        message = SmartComposeRoutePreference.SystemMessages,
                    ),
                ),
                contactsByLookupKey = mapOf(source.id.lookupKey to source),
                candidatesByLookupKey = mapOf(source.id.lookupKey to listOf(identityCandidate())),
                personalUserSerial = 0L,
                scopeKeyBytes = TEST_SCOPE,
            ),
        )
        val first = favorite("first")
        val second = favorite("second")

        val resolved = AndroidFavoriteMessagingTransfers.resolve(
            transfer,
            contactsByLookupKey = mapOf(first.id.lookupKey to first, second.id.lookupKey to second),
            candidatesByLookupKey = mapOf(
                first.id.lookupKey to listOf(identityCandidate()),
                second.id.lookupKey to listOf(identityCandidate()),
            ),
            resolver = resolver(workUserSerial = 42L),
        )

        assertTrue(resolved.matches.isEmpty())
        assertEquals(1, resolved.unresolvedEntries.size)
    }

    @Test fun multiNumberContactDoesNotExportEndpointScopedChoices() {
        val source = favorite("source-lookup").copy(
            phones = favorite("source-lookup").phones + AndroidContactPhone(
                rawNumber = "+15557654321",
                normalizedNumber = "+15557654321",
                label = "Work",
                isPrimary = false,
                isSuperPrimary = false,
            ),
        )
        val endpoint = favoritePhoneFingerprint(source.id, NUMBER)
        val shortcut = shortcutClient(userSerial = 0L, workProfile = false)

        val transfer = AndroidFavoriteMessagingTransfers.create(
            routesByLookupKey = mapOf(
                source.id.lookupKey to FavoriteContactActionRoutes(
                    preferredPhoneFingerprint = endpoint,
                    messagingClientsByEndpoint = mapOf(
                        endpoint to FavoriteMessagingClientMapping(listOf(shortcut)),
                    ),
                ),
            ),
            contactsByLookupKey = mapOf(source.id.lookupKey to source),
            candidatesByLookupKey = mapOf(source.id.lookupKey to listOf(identityCandidate())),
            personalUserSerial = 0L,
            scopeKeyBytes = TEST_SCOPE,
        )

        assertNull(transfer)
    }

    private fun resolver(workUserSerial: Long) = object : PortableFavoriteMessagingResolver {
        override fun resolveProvider(
            preference: PortableFavoriteProviderPreference,
        ): SmartComposeRoutePreference = when (preference) {
            PortableFavoriteProviderPreference.SystemMessages ->
                SmartComposeRoutePreference.SystemMessages
            is PortableFavoriteProviderPreference.Integration ->
                SmartComposeRoutePreference.Integration(
                    SmartComposeRoutePreferenceTarget(
                        integrationId = preference.integrationId,
                        packageName = preference.packageName,
                        userSerial = preference.workProfile?.let { work ->
                            if (work) workUserSerial else 0L
                        },
                    ),
                )
        }

        override fun resolveClient(
            client: PortableFavoriteMessagingClient,
        ): FavoriteMessagingClient = when (client) {
            is PortableFavoriteMessagingClient.App -> FavoriteMessagingClient.App(
                integrationId = client.integrationId,
                packageName = client.packageName,
                label = "Current app label",
                userSerial = if (client.workProfile) workUserSerial else 0L,
                workProfile = client.workProfile,
            )
            is PortableFavoriteMessagingClient.Shortcut -> FavoriteMessagingClient.Shortcut(
                packageName = client.packageName,
                shortcutId = client.shortcutId,
                userSerial = if (client.workProfile) workUserSerial else 0L,
                workProfile = client.workProfile,
                label = "Current shortcut label",
                preferenceTarget = SmartComposeRoutePreferenceTarget(
                    integrationId = client.integrationId,
                    packageName = client.packageName,
                    userSerial = if (client.workProfile) workUserSerial else 0L,
                    providerConversationFingerprint = "restored-${client.shortcutId}",
                ),
            )
        }
    }

    private fun shortcutClient(
        userSerial: Long,
        workProfile: Boolean,
    ) = FavoriteMessagingClient.Shortcut(
        packageName = "com.whatsapp",
        shortcutId = "sparda",
        userSerial = userSerial,
        workProfile = workProfile,
        label = "Sparda",
        preferenceTarget = SmartComposeRoutePreferenceTarget(
            integrationId = "whatsapp",
            packageName = "com.whatsapp",
            userSerial = userSerial,
            providerConversationFingerprint = "source-conversation",
        ),
    )

    private fun favorite(lookupKey: String) = FavoriteAndroidContact(
        id = FavoriteContactId.Android(lookupKey),
        contactUri = "content://contacts/$lookupKey",
        displayName = "Desmond",
        photoUri = null,
        organization = null,
        phones = listOf(
            AndroidContactPhone(
                rawNumber = NUMBER,
                normalizedNumber = NUMBER,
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
        value = "opaque-source-01",
    )

    private companion object {
        const val NUMBER = "+15551234567"
        val TEST_SCOPE = ByteArray(32) { 7 }
    }
}
