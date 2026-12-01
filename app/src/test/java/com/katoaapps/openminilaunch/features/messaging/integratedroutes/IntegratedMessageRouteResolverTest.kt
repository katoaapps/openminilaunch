package com.katoaapps.openminilaunch.features.messaging.integratedroutes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IntegratedMessageRouteResolverTest {
    @Test fun oneExactRecipientRouteIsReady() {
        val route = handle(testRouteKey(), generation = 1L)

        val result = IntegratedMessageRouteResolver.resolve(
            preference = providerPreference(route.key),
            recipient = IntegratedMessageRouteRecipientSelector(
                endpointFingerprint = route.key.endpointFingerprint,
            ),
            handles = listOf(route),
        )

        assertEquals(route.routeId, (result as IntegratedMessageRouteResolution.Ready).candidate.routeId)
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

        val result = IntegratedMessageRouteResolver.resolve(
            preference = providerPreference(whatsapp.key),
            recipient = IntegratedMessageRouteRecipientSelector(
                endpointFingerprint = whatsapp.key.endpointFingerprint,
            ),
            handles = listOf(messages),
        )

        assertEquals(IntegratedMessageRouteResolution.RouteUnarmed, result)
    }

    @Test fun severalProfilesRequireAnExactChoiceInsteadOfFavoringNewest() {
        val personal = handle(testRouteKey(userSerial = 0L), generation = 1L, observedAt = 1L)
        val work = handle(
            testRouteKey(userSerial = 10L, conversation = "work-conversation"),
            generation = 2L,
            observedAt = 10L,
        )

        val result = IntegratedMessageRouteResolver.resolve(
            preference = providerPreference(personal.key, packageOnly = true),
            recipient = IntegratedMessageRouteRecipientSelector(
                endpointFingerprint = personal.key.endpointFingerprint,
            ),
            handles = listOf(personal, work),
        )

        val choices = result as IntegratedMessageRouteResolution.NeedsExactRouteChoice
        assertEquals(2, choices.candidates.size)
        assertEquals(personal.routeId, choices.candidates.first().routeId)
    }

    @Test fun providerOnlyIdentityRequiresExplicitConversationSelection() {
        val route = handle(
            testRouteKey(endpoint = null),
            generation = 1L,
            strength = IntegratedMessageRouteIdentityStrength.PROVIDER_EXACT,
        )

        val result = IntegratedMessageRouteResolver.resolve(
            preference = providerPreference(route.key),
            recipient = IntegratedMessageRouteRecipientSelector(
                minkRecipientFingerprints = setOf(route.key.minkRecipientFingerprint),
            ),
            handles = listOf(route),
        )

        assertEquals(IntegratedMessageRouteResolution.RouteUnarmed, result)
    }

    @Test fun exactConversationSelectionCanUseProviderExactIdentity() {
        val route = handle(
            testRouteKey(endpoint = null),
            generation = 1L,
            strength = IntegratedMessageRouteIdentityStrength.PROVIDER_EXACT,
        )
        val exactTarget = IntegratedMessageRoutePreferenceTarget.fromRouteKey(route.key)

        val result = IntegratedMessageRouteResolver.resolve(
            preference = IntegratedMessageRoutePreference.Integration(exactTarget),
            recipient = IntegratedMessageRouteRecipientSelector(
                explicitConversationTarget = exactTarget,
            ),
            handles = listOf(route),
        )

        assertTrue(result is IntegratedMessageRouteResolution.Ready)
    }

    private fun providerPreference(
        key: IntegratedMessageRouteKey,
        packageOnly: Boolean = false,
    ): IntegratedMessageRoutePreference = IntegratedMessageRoutePreference.Integration(
        if (packageOnly) {
            IntegratedMessageRoutePreferenceTarget(
                integrationId = key.integrationId,
                packageName = key.packageName,
            )
        } else {
            IntegratedMessageRoutePreferenceTarget.fromRouteKey(key).copy(
                userSerial = null,
                providerAccountFingerprint = null,
                providerConversationFingerprint = null,
                kind = null,
                endpointFingerprint = null,
            )
        },
    )

    private fun handle(
        key: IntegratedMessageRouteKey,
        generation: Long,
        observedAt: Long = generation,
        strength: IntegratedMessageRouteIdentityStrength =
            IntegratedMessageRouteIdentityStrength.EXACT,
    ) = IntegratedMessageRouteHandleSnapshot(
        routeId = requireNotNull(IntegratedMessageRouteId.create("route-$generation")),
        key = key,
        identityStrength = strength,
        generation = generation,
        replyAction = "action-$generation",
        freeFormInputs = listOf("input"),
        sourceNotificationKey = "notification-$generation",
        observedAtEpochMillis = observedAt,
        observationSource = IntegratedMessageRouteObservationSource.LIVE,
        lifecycle = IntegratedMessageRouteHandleLifecycle.ACTIVE,
        creatorPackageName = key.packageName,
        creatorUserSerial = key.userSerial,
    )
}
