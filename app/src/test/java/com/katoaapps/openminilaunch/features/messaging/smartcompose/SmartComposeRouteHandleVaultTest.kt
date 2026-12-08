package com.katoaapps.openminilaunch.features.messaging.smartcompose

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartComposeRouteHandleVaultTest {
    @Test fun exactRemovalRetainsHandleWithoutDeletingIt() {
        val vault = SmartComposeRouteHandleVault<String, String>()
        val key = testRouteKey()
        vault.install(handle(key = key, generation = 1L, source = "notification-1"))

        val result = vault.retain(key, "notification-1", generation = 1L)

        assertTrue(result is SmartComposeRouteHandleMutationResult.Updated)
        assertEquals(
            SmartComposeRouteHandleLifecycle.RETAINED,
            vault.snapshot(key)?.lifecycle,
        )
    }

    @Test fun staleRemovalCannotRetainNewerReplacement() {
        val vault = SmartComposeRouteHandleVault<String, String>()
        val key = testRouteKey()
        vault.install(handle(key, generation = 1L, source = "old", observedAt = 1L))
        vault.install(handle(key, generation = 2L, source = "new", observedAt = 2L))

        val result = vault.retain(key, "old", generation = 1L)

        assertTrue(result is SmartComposeRouteHandleMutationResult.IgnoredMismatch)
        assertEquals(SmartComposeRouteHandleLifecycle.ACTIVE, vault.snapshot(key)?.lifecycle)
        assertEquals(2L, vault.snapshot(key)?.generation)
    }

    @Test fun boundedVaultEvictsOldestRetainedBeforeActive() {
        val vault = SmartComposeRouteHandleVault<String, String>(maximumSize = 2)
        val retained = testRouteKey(conversation = "retained")
        val active = testRouteKey(conversation = "active")
        val newest = testRouteKey(conversation = "newest")
        vault.install(handle(retained, generation = 1L, observedAt = 50L))
        vault.retain(retained, "notification", generation = 1L)
        vault.install(handle(active, generation = 2L, observedAt = 1L))

        val result = vault.install(handle(newest, generation = 3L, observedAt = 100L))

        assertTrue(result is SmartComposeRouteHandleInstallResult.Installed)
        assertNull(vault.snapshot(retained))
        assertTrue(vault.snapshot(active) != null)
        assertTrue(vault.snapshot(newest) != null)
    }

    @Test fun olderPrimerHandleCannotReplaceNewerLiveHandle() {
        val vault = SmartComposeRouteHandleVault<String, String>()
        val key = testRouteKey()
        vault.install(handle(key, generation = 1L, observedAt = 2_000L, action = "live"))

        val result = vault.install(
            handle(key, generation = 2L, observedAt = 1_000L, action = "primer"),
        )

        assertTrue(result is SmartComposeRouteHandleInstallResult.IgnoredStale)
        assertEquals("live", vault.snapshot(key)?.replyAction)
    }

    @Test fun newerPrimerSnapshotReplacesOlderLiveHandle() {
        val vault = SmartComposeRouteHandleVault<String, String>()
        val key = testRouteKey()
        vault.install(handle(key, generation = 1L, observedAt = 1L, action = "live"))

        val result = vault.install(
            handle(key, generation = 2L, observedAt = 2_000L, action = "primer").copy(
                observationSource = SmartComposeRouteObservationSource.ACTIVE_PRIMER,
            ),
        )

        assertTrue(result is SmartComposeRouteHandleInstallResult.Installed)
        assertEquals("primer", vault.snapshot(key)?.replyAction)
    }

    @Test fun newerSnoozedSnapshotReplacesOlderActiveSnapshot() {
        val vault = SmartComposeRouteHandleVault<String, String>()
        val key = testRouteKey()
        vault.install(
            handle(key, generation = 1L, observedAt = 1L, action = "active").copy(
                observationSource = SmartComposeRouteObservationSource.ACTIVE_PRIMER,
            ),
        )

        val result = vault.install(
            handle(key, generation = 2L, observedAt = 2_000L, action = "snoozed").copy(
                observationSource = SmartComposeRouteObservationSource.SNOOZED_PRIMER,
            ),
        )

        assertTrue(result is SmartComposeRouteHandleInstallResult.Installed)
        assertEquals("snoozed", vault.snapshot(key)?.replyAction)
    }

    @Test fun liveCallbackReplacesPrimerAtTheSameObservationTime() {
        val vault = SmartComposeRouteHandleVault<String, String>()
        val key = testRouteKey()
        vault.install(
            handle(key, generation = 1L, observedAt = 1_000L, action = "primer").copy(
                observationSource = SmartComposeRouteObservationSource.ACTIVE_PRIMER,
            ),
        )

        val result = vault.install(
            handle(key, generation = 2L, observedAt = 1_000L, action = "live"),
        )

        assertTrue(result is SmartComposeRouteHandleInstallResult.Installed)
        assertEquals("live", vault.snapshot(key)?.replyAction)
    }

    @Test fun installedHandleDoesNotShareItsInputListWithTheCaller() {
        val vault = SmartComposeRouteHandleVault<String, String>()
        val key = testRouteKey()
        val mutableInputs = mutableListOf("reply-input")
        val candidate = handle(key, generation = 1L).copy(freeFormInputs = mutableInputs)

        vault.install(candidate)
        mutableInputs += "later-mutation"

        assertEquals(listOf("reply-input"), vault.snapshot(key)?.freeFormInputs)
    }

    private fun handle(
        key: SmartComposeRouteKey,
        generation: Long,
        source: String = "notification",
        observedAt: Long = generation,
        action: String = "reply-action-$generation",
    ): SmartComposeRouteHandleSnapshot<String, String> =
        SmartComposeRouteHandleSnapshot(
            routeId = requireNotNull(SmartComposeRouteId.create("route-$generation")),
            key = key,
            identityStrength = SmartComposeRouteIdentityStrength.EXACT,
            generation = generation,
            replyAction = action,
            freeFormInputs = listOf("input"),
            sourceNotificationKey = source,
            observedAtEpochMillis = observedAt,
            observationSource = SmartComposeRouteObservationSource.LIVE,
            lifecycle = SmartComposeRouteHandleLifecycle.ACTIVE,
            creatorPackageName = key.packageName,
            creatorUserSerial = key.userSerial,
        )
}
