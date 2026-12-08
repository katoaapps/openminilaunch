package com.katoaapps.openminilaunch.features.messaging.smartcompose

import com.katoaapps.openminilaunch.model.LauncherShortcutTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartComposeRouteResolverTest {
    @Test fun ordinaryContactDiscoveryPreservesSavedRoutesAcrossProviders() {
        val whatsapp = handle(testRouteKey(), generation = 1L)
        val messages = handle(
            testRouteKey(
                integration = "system_sms",
                packageName = "com.google.android.apps.messaging",
                conversation = "messages-conversation",
            ),
            generation = 2L,
        )

        val candidates = SmartComposeRouteResolver.discover(
            recipient = SmartComposeRouteRecipientSelector(
                endpointFingerprint = whatsapp.key.endpointFingerprint,
            ),
            records = recordsFor(whatsapp, messages),
            handles = listOf(whatsapp, messages),
        )

        assertEquals(
            setOf(whatsapp.routeId, messages.routeId),
            candidates.map(SmartComposeRouteDiscovery::routeId).toSet(),
        )
    }

    @Test fun oneExactRecipientRouteIsReady() {
        val route = handle(testRouteKey(), generation = 1L)

        val result = SmartComposeRouteResolver.resolve(
            preference = providerPreference(route.key),
            recipient = SmartComposeRouteRecipientSelector(
                endpointFingerprint = route.key.endpointFingerprint,
            ),
            records = recordsFor(route),
            handles = listOf(route),
        )

        assertEquals(route.routeId, (result as SmartComposeRouteResolution.Ready).candidate.routeId)
    }

    @Test fun freshAndroidContactResolvesPreviouslyObservedMessagesRouteByPhoneEndpoint() {
        val messagesRoute = handle(
            testRouteKey(
                recipient = "recipient-observed-before-contact-existed",
                integration = "system_sms",
                packageName = "com.google.android.apps.messaging",
                conversation = "messages-shortcut-conversation",
                endpoint = "normalized-phone-endpoint",
            ),
            generation = 1L,
        )

        val result = SmartComposeRouteResolver.resolve(
            preference = SmartComposeRoutePreference.SystemMessages,
            recipient = SmartComposeRouteRecipientSelector(
                minkRecipientFingerprints = setOf("new-android-contact-lookup"),
                endpointFingerprint = "normalized-phone-endpoint",
            ),
            records = recordsFor(messagesRoute),
            handles = listOf(messagesRoute),
        )

        assertEquals(
            messagesRoute.routeId,
            (result as SmartComposeRouteResolution.Ready).candidate.routeId,
        )
    }

    @Test fun providerChoiceNeverFallsAcrossProviders() {
        val whatsapp = handle(testRouteKey(), generation = 1L)
        val messages = handle(
            testRouteKey(
                integration = "system_sms",
                packageName = "com.google.android.apps.messaging",
                conversation = "messages-conversation",
            ),
            generation = 2L,
        )

        val result = SmartComposeRouteResolver.resolve(
            preference = providerPreference(whatsapp.key),
            recipient = SmartComposeRouteRecipientSelector(
                endpointFingerprint = whatsapp.key.endpointFingerprint,
            ),
            records = recordsFor(messages),
            handles = listOf(messages),
        )

        assertEquals(SmartComposeRouteResolution.NoSavedRoute, result)
    }

    @Test fun severalProfilesRequireAnExactChoiceInsteadOfFavoringNewest() {
        val personal = handle(testRouteKey(userSerial = 0L), generation = 1L, observedAt = 1L)
        val work = handle(
            testRouteKey(userSerial = 10L, conversation = "work-conversation"),
            generation = 2L,
            observedAt = 10L,
        )

        val result = SmartComposeRouteResolver.resolve(
            preference = providerPreference(personal.key, packageOnly = true),
            recipient = SmartComposeRouteRecipientSelector(
                endpointFingerprint = personal.key.endpointFingerprint,
            ),
            records = recordsFor(personal, work),
            handles = listOf(personal, work),
        )

        val choices = result as SmartComposeRouteResolution.NeedsExactRouteChoice
        assertEquals(2, choices.candidates.size)
        assertEquals(personal.routeId, choices.candidates.first().routeId)
    }

    @Test fun providerOnlyIdentityRequiresExplicitConversationSelection() {
        val route = handle(
            testRouteKey(endpoint = null),
            generation = 1L,
            strength = SmartComposeRouteIdentityStrength.PROVIDER_EXACT,
        )

        val result = SmartComposeRouteResolver.resolve(
            preference = providerPreference(route.key),
            recipient = SmartComposeRouteRecipientSelector(
                minkRecipientFingerprints = setOf(route.key.minkRecipientFingerprint),
            ),
            records = recordsFor(route),
            handles = listOf(route),
        )

        assertEquals(SmartComposeRouteResolution.NoSavedRoute, result)
    }

    @Test fun exactConversationSelectionCanUseProviderExactIdentity() {
        val route = handle(
            testRouteKey(endpoint = null),
            generation = 1L,
            strength = SmartComposeRouteIdentityStrength.PROVIDER_EXACT,
        )
        val exactTarget = SmartComposeRoutePreferenceTarget.fromRouteKey(route.key)

        val result = SmartComposeRouteResolver.resolve(
            preference = SmartComposeRoutePreference.Integration(exactTarget),
            recipient = SmartComposeRouteRecipientSelector(
                explicitConversationTarget = exactTarget,
            ),
            records = recordsFor(route),
            handles = listOf(route),
        )

        assertTrue(result is SmartComposeRouteResolution.Ready)
    }

    @Test fun discordShortcutCanResolveItsExactProviderConversationRoute() {
        val fingerprinter = SmartComposeRouteIdentityFingerprinter { purpose, value ->
            "${purpose.domain}:$value"
        }
        val shortcut = LauncherShortcutTarget(
            label = "Discord room",
            packageName = "com.discord",
            shortcutId = "room-123",
            userSerial = 4L,
            isWorkProfile = false,
        )
        val exactTarget = SmartComposeRoutePreferenceTarget.fromConversationShortcut(
            integrationId = "discord",
            shortcut = shortcut,
            identityFingerprinter = fingerprinter,
        )
        val route = handle(
            key = testRouteKey(
                recipient = "provider-conversation",
                integration = "discord",
                packageName = "com.discord",
                userSerial = 4L,
                account = null,
                conversation = requireNotNull(exactTarget.providerConversationFingerprint),
                endpoint = null,
            ),
            generation = 1L,
            strength = SmartComposeRouteIdentityStrength.PROVIDER_EXACT,
        )

        val result = SmartComposeRouteResolver.resolve(
            preference = SmartComposeRoutePreference.Integration(exactTarget),
            recipient = SmartComposeRouteRecipientSelector(
                explicitConversationTarget = exactTarget,
            ),
            records = recordsFor(route),
            handles = listOf(route),
        )

        assertTrue(result is SmartComposeRouteResolution.Ready)
    }

    @Test fun durableRouteRemainsDiscoverableWithoutAnExecutableHandle() {
        val route = handle(testRouteKey(), generation = 1L)
        val records = recordsFor(route)

        val discovered = SmartComposeRouteResolver.discover(
            recipient = SmartComposeRouteRecipientSelector(
                endpointFingerprint = route.key.endpointFingerprint,
            ),
            records = records,
            handles = emptyList(),
        )
        val resolution = SmartComposeRouteResolver.resolve(
            preference = providerPreference(route.key),
            recipient = SmartComposeRouteRecipientSelector(
                endpointFingerprint = route.key.endpointFingerprint,
            ),
            records = records,
            handles = emptyList(),
        )

        assertEquals(route.routeId, discovered.single().routeId)
        assertEquals(null, discovered.single().executable)
        assertTrue(resolution is SmartComposeRouteResolution.SavedRouteUnavailable)
    }

    @Test fun encryptedPresentationLabelsFollowTheExecutableCandidate() {
        val route = handle(testRouteKey(), generation = 1L)
        val presentation = SmartComposeRoutePresentation(
            conversationTitle = "Kelsey",
            accountLabel = "Personal",
        )

        val result = SmartComposeRouteResolver.resolve(
            preference = providerPreference(route.key),
            recipient = SmartComposeRouteRecipientSelector(
                endpointFingerprint = route.key.endpointFingerprint,
            ),
            records = listOf(
                testRecord(
                    id = route.routeId.value,
                    key = route.key,
                    presentation = presentation,
                ),
            ),
            handles = listOf(route),
        ) as SmartComposeRouteResolution.Ready

        assertEquals(presentation, result.candidate.presentation)
        assertEquals(route.sourceNotificationKey, result.candidate.sourceNotificationKey)
    }

    @Test fun sameProfileChoicesRequireDistinctProviderLabels() {
        val first = candidate(
            id = "route-a",
            conversation = "conversation-a",
            presentation = SmartComposeRoutePresentation(conversationTitle = "Kelsey"),
        )
        val second = candidate(
            id = "route-b",
            conversation = "conversation-b",
            presentation = SmartComposeRoutePresentation(conversationTitle = "Support"),
        )

        assertEquals(
            listOf(first, second),
            listOf(first, second).visuallyDistinguishableChoices(),
        )
        assertTrue(
            listOf(
                first,
                second.copy(presentation = first.presentation),
            ).visuallyDistinguishableChoices().isEmpty(),
        )
    }

    private fun providerPreference(
        key: SmartComposeRouteKey,
        packageOnly: Boolean = false,
    ): SmartComposeRoutePreference = SmartComposeRoutePreference.Integration(
        if (packageOnly) {
            SmartComposeRoutePreferenceTarget(
                integrationId = key.integrationId,
                packageName = key.packageName,
            )
        } else {
            SmartComposeRoutePreferenceTarget.fromRouteKey(key).copy(
                userSerial = null,
                providerAccountFingerprint = null,
                providerConversationFingerprint = null,
                endpointFingerprint = null,
            )
        },
    )

    private fun handle(
        key: SmartComposeRouteKey,
        generation: Long,
        observedAt: Long = generation,
        strength: SmartComposeRouteIdentityStrength =
            SmartComposeRouteIdentityStrength.EXACT,
    ) = SmartComposeRouteHandleSnapshot(
        routeId = requireNotNull(SmartComposeRouteId.create("route-$generation")),
        key = key,
        identityStrength = strength,
        generation = generation,
        replyAction = "action-$generation",
        freeFormInputs = listOf("input"),
        sourceNotificationKey = "notification-$generation",
        observedAtEpochMillis = observedAt,
        observationSource = SmartComposeRouteObservationSource.LIVE,
        lifecycle = SmartComposeRouteHandleLifecycle.ACTIVE,
        creatorPackageName = key.packageName,
        creatorUserSerial = key.userSerial,
    )

    private fun candidate(
        id: String,
        conversation: String,
        presentation: SmartComposeRoutePresentation,
    ) = SmartComposeRouteCandidate(
        routeId = requireNotNull(SmartComposeRouteId.create(id)),
        key = testRouteKey(conversation = conversation),
        generation = 1L,
        lifecycle = SmartComposeRouteHandleLifecycle.ACTIVE,
        identityStrength = SmartComposeRouteIdentityStrength.EXACT,
        observedAtEpochMillis = 1L,
        presentation = presentation,
    )

    private fun recordsFor(
        vararg handles: SmartComposeRouteHandleSnapshot<String, String>,
    ): List<SmartComposeRouteRecord> = handles.map { handle ->
        testRecord(
            id = handle.routeId.value,
            key = handle.key,
            observedAt = handle.observedAtEpochMillis,
        ).copy(identityStrength = handle.identityStrength)
    }
}
