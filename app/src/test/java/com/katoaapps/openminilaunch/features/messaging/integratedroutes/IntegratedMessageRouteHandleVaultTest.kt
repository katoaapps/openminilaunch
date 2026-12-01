package com.katoaapps.openminilaunch.features.messaging.integratedroutes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IntegratedMessageRouteHandleVaultTest {
    @Test fun exactRemovalRetainsHandleWithoutDeletingIt() {
        val vault = IntegratedMessageRouteHandleVault<String, String>()
        val key = testRouteKey()
        vault.install(handle(key = key, generation = 1L, source = "notification-1"))

        val result = vault.retain(key, "notification-1", generation = 1L)

        assertTrue(result is IntegratedMessageRouteHandleMutationResult.Updated)
        assertEquals(
            IntegratedMessageRouteHandleLifecycle.RETAINED,
            vault.snapshot(key)?.lifecycle,
        )
    }

    @Test fun staleRemovalCannotRetainNewerReplacement() {
        val vault = IntegratedMessageRouteHandleVault<String, String>()
        val key = testRouteKey()
        vault.install(handle(key, generation = 1L, source = "old", observedAt = 1L))
        vault.install(handle(key, generation = 2L, source = "new", observedAt = 2L))

        val result = vault.retain(key, "old", generation = 1L)

        assertTrue(result is IntegratedMessageRouteHandleMutationResult.IgnoredMismatch)
        assertEquals(IntegratedMessageRouteHandleLifecycle.ACTIVE, vault.snapshot(key)?.lifecycle)
        assertEquals(2L, vault.snapshot(key)?.generation)
    }

    @Test fun oldSendFailureCannotDisarmNewerGeneration() {
        val vault = IntegratedMessageRouteHandleVault<String, String>()
        val key = testRouteKey()
        vault.install(handle(key, generation = 1L, observedAt = 1L))
        vault.install(handle(key, generation = 2L, observedAt = 2L))

        val result = vault.disarm(key, generation = 1L)

        assertTrue(result is IntegratedMessageRouteHandleMutationResult.IgnoredMismatch)
        assertEquals(2L, vault.snapshot(key)?.generation)
    }

    @Test fun matchingFailureDisarmsOnlyThatRoute() {
        val vault = IntegratedMessageRouteHandleVault<String, String>()
        val first = testRouteKey(conversation = "first")
        val sibling = testRouteKey(conversation = "sibling")
        vault.install(handle(first, generation = 1L))
        vault.install(handle(sibling, generation = 2L))

        vault.disarm(first, generation = 1L)

        assertNull(vault.snapshot(first))
        assertEquals(2L, vault.snapshot(sibling)?.generation)
    }

    @Test fun boundedVaultEvictsOldestRetainedBeforeActive() {
        val vault = IntegratedMessageRouteHandleVault<String, String>(maximumSize = 2)
        val retained = testRouteKey(conversation = "retained")
        val active = testRouteKey(conversation = "active")
        val newest = testRouteKey(conversation = "newest")
        vault.install(handle(retained, generation = 1L, observedAt = 50L))
        vault.retain(retained, "notification", generation = 1L)
        vault.install(handle(active, generation = 2L, observedAt = 1L))

        val result = vault.install(handle(newest, generation = 3L, observedAt = 100L))

        assertTrue(result is IntegratedMessageRouteHandleInstallResult.Installed)
        assertNull(vault.snapshot(retained))
        assertTrue(vault.snapshot(active) != null)
        assertTrue(vault.snapshot(newest) != null)
    }

    @Test fun olderPrimerHandleCannotReplaceNewerLiveHandle() {
        val vault = IntegratedMessageRouteHandleVault<String, String>()
        val key = testRouteKey()
        vault.install(handle(key, generation = 1L, observedAt = 2_000L, action = "live"))

        val result = vault.install(
            handle(key, generation = 2L, observedAt = 1_000L, action = "primer"),
        )

        assertTrue(result is IntegratedMessageRouteHandleInstallResult.IgnoredStale)
        assertEquals("live", vault.snapshot(key)?.replyAction)
    }

    @Test fun newerPrimerSnapshotStillCannotReplaceLiveHandle() {
        val vault = IntegratedMessageRouteHandleVault<String, String>()
        val key = testRouteKey()
        vault.install(handle(key, generation = 1L, observedAt = 1L, action = "live"))

        val result = vault.install(
            handle(key, generation = 2L, observedAt = 2_000L, action = "primer").copy(
                observationSource = IntegratedMessageRouteObservationSource.ACTIVE_PRIMER,
            ),
        )

        assertTrue(result is IntegratedMessageRouteHandleInstallResult.IgnoredStale)
        assertEquals("live", vault.snapshot(key)?.replyAction)
    }

    @Test fun activePrimerOutranksNewerSnoozedSnapshot() {
        val vault = IntegratedMessageRouteHandleVault<String, String>()
        val key = testRouteKey()
        vault.install(
            handle(key, generation = 1L, observedAt = 1L, action = "active").copy(
                observationSource = IntegratedMessageRouteObservationSource.ACTIVE_PRIMER,
            ),
        )

        val result = vault.install(
            handle(key, generation = 2L, observedAt = 2_000L, action = "snoozed").copy(
                observationSource = IntegratedMessageRouteObservationSource.SNOOZED_PRIMER,
            ),
        )

        assertTrue(result is IntegratedMessageRouteHandleInstallResult.IgnoredStale)
        assertEquals("active", vault.snapshot(key)?.replyAction)
    }

    @Test fun liveCallbackReplacesPrimerAtTheSameObservationTime() {
        val vault = IntegratedMessageRouteHandleVault<String, String>()
        val key = testRouteKey()
        vault.install(
            handle(key, generation = 1L, observedAt = 1_000L, action = "primer").copy(
                observationSource = IntegratedMessageRouteObservationSource.ACTIVE_PRIMER,
            ),
        )

        val result = vault.install(
            handle(key, generation = 2L, observedAt = 1_000L, action = "live"),
        )

        assertTrue(result is IntegratedMessageRouteHandleInstallResult.Installed)
        assertEquals("live", vault.snapshot(key)?.replyAction)
    }

    @Test fun installedHandleDoesNotShareItsInputListWithTheCaller() {
        val vault = IntegratedMessageRouteHandleVault<String, String>()
        val key = testRouteKey()
        val mutableInputs = mutableListOf("reply-input")
        val candidate = handle(key, generation = 1L).copy(freeFormInputs = mutableInputs)

        vault.install(candidate)
        mutableInputs += "later-mutation"

        assertEquals(listOf("reply-input"), vault.snapshot(key)?.freeFormInputs)
    }

    private fun handle(
        key: IntegratedMessageRouteKey,
        generation: Long,
        source: String = "notification",
        observedAt: Long = generation,
        action: String = "reply-action-$generation",
    ): IntegratedMessageRouteHandleSnapshot<String, String> =
        IntegratedMessageRouteHandleSnapshot(
            routeId = requireNotNull(IntegratedMessageRouteId.create("route-$generation")),
            key = key,
            identityStrength = IntegratedMessageRouteIdentityStrength.EXACT,
            generation = generation,
            replyAction = action,
            freeFormInputs = listOf("input"),
            sourceNotificationKey = source,
            observedAtEpochMillis = observedAt,
            observationSource = IntegratedMessageRouteObservationSource.LIVE,
            lifecycle = IntegratedMessageRouteHandleLifecycle.ACTIVE,
            creatorPackageName = key.packageName,
            creatorUserSerial = key.userSerial,
        )
}
