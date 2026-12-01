package com.katoaapps.openminilaunch.features.messaging.integratedroutes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IntegratedMessageRouteLedgerTest {
    @Test fun repeatedObservationRearmsOneRecordWithoutDuplicatingIt() {
        val ledger = testLedger()
        val key = testRouteKey()
        val first = ledger.upsertReadyRoute(
            key,
            IntegratedMessageRouteIdentityStrength.EXACT,
            observedAtEpochMillis = 1_000L,
        ) as IntegratedMessageRouteLedgerUpsertResult.Persisted
        val second = ledger.upsertReadyRoute(
            key,
            IntegratedMessageRouteIdentityStrength.EXACT,
            observedAtEpochMillis = 2_000L,
        ) as IntegratedMessageRouteLedgerUpsertResult.Persisted

        assertTrue(first.created)
        assertTrue(!second.created)
        assertEquals(first.record.routeId, second.record.routeId)
        assertEquals(
            listOf(second.record),
            (ledger.snapshot() as IntegratedMessageRouteLedgerLoadResult.Loaded).records,
        )
    }

    @Test fun providerAndProfileSiblingRoutesRemainIndependent() {
        val ledger = testLedger()
        val personal = testRouteKey()
        val work = testRouteKey(userSerial = 18L, account = "work-account")
        val messages = testRouteKey(
            integration = "messages",
            packageName = "com.google.android.apps.messaging",
        )

        ledger.upsertReadyRoute(personal, IntegratedMessageRouteIdentityStrength.EXACT, 1L)
        ledger.upsertReadyRoute(work, IntegratedMessageRouteIdentityStrength.EXACT, 2L)
        ledger.upsertReadyRoute(messages, IntegratedMessageRouteIdentityStrength.EXACT, 3L)

        val records = (ledger.snapshot() as IntegratedMessageRouteLedgerLoadResult.Loaded).records
        assertEquals(3, records.size)
        assertEquals(3, records.map { it.routeId }.toSet().size)
    }

    @Test fun restartLoadsMetadataButDoesNotCreateAnExecutableHandle() {
        val storage = MemoryRouteBlobStorage()
        val key = testRouteKey()
        testLedger(storage).upsertReadyRoute(
            key,
            IntegratedMessageRouteIdentityStrength.EXACT,
            1_000L,
        )

        val restarted = testLedger(storage)
        val record = (restarted.query(key) as IntegratedMessageRouteLedgerQueryResult.Found).record

        assertEquals(IntegratedMessageRouteObservedReadiness.READY_WHEN_OBSERVED, record.observedReadiness)
    }

    @Test fun failedWriteIsVolatileAndLeavesLastPersistedSnapshotAuthoritative() {
        val storage = MemoryRouteBlobStorage()
        val ledger = testLedger(storage)
        val firstKey = testRouteKey()
        ledger.upsertReadyRoute(firstKey, IntegratedMessageRouteIdentityStrength.EXACT, 1L)
        val writesBeforeFailure = storage.writeCount
        storage.failWrite = true
        val secondKey = testRouteKey(conversation = "second")

        val failed = ledger.upsertReadyRoute(
            secondKey,
            IntegratedMessageRouteIdentityStrength.EXACT,
            2L,
        )

        assertTrue(failed is IntegratedMessageRouteLedgerUpsertResult.VolatileOnly)
        assertEquals(writesBeforeFailure, storage.writeCount)
        assertTrue(ledger.query(secondKey) is IntegratedMessageRouteLedgerQueryResult.Missing)
        assertTrue(ledger.query(firstKey) is IntegratedMessageRouteLedgerQueryResult.Found)
    }

    @Test fun corruptBlobStaysFailClosedUntilExplicitRecovery() {
        val storage = MemoryRouteBlobStorage(byteArrayOf(1, 2, 3, 4))
        val ledger = testLedger(storage)
        val originalBytes = storage.bytes?.copyOf()

        val unavailable = ledger.snapshot()
        val volatile = ledger.upsertReadyRoute(
            testRouteKey(),
            IntegratedMessageRouteIdentityStrength.EXACT,
            10L,
        )

        assertTrue(unavailable is IntegratedMessageRouteLedgerLoadResult.Unavailable)
        assertTrue(volatile is IntegratedMessageRouteLedgerUpsertResult.VolatileOnly)
        assertTrue(originalBytes.contentEquals(storage.bytes))
        assertTrue(
            ledger.recoverUnavailableStorage() is
                IntegratedMessageRouteLedgerMutationResult.Persisted,
        )
        assertTrue(
            ledger.upsertReadyRoute(
                testRouteKey(),
                IntegratedMessageRouteIdentityStrength.EXACT,
                11L,
            ) is IntegratedMessageRouteLedgerUpsertResult.Persisted,
        )
    }

    @Test fun olderPrimerObservationCannotReplaceNewerLiveMetadata() {
        val ledger = testLedger()
        val key = testRouteKey()
        val newest = ledger.upsertReadyRoute(
            key,
            IntegratedMessageRouteIdentityStrength.EXACT,
            2_000L,
        ) as IntegratedMessageRouteLedgerUpsertResult.Persisted

        val stale = ledger.upsertReadyRoute(
            key,
            IntegratedMessageRouteIdentityStrength.PROVIDER_EXACT,
            1_000L,
        )

        assertTrue(stale is IntegratedMessageRouteLedgerUpsertResult.IgnoredStale)
        assertEquals(
            newest.record,
            (ledger.query(key) as IntegratedMessageRouteLedgerQueryResult.Found).record,
        )
    }

    @Test fun retentionNeverPrunesExplicitlyProtectedRoutes() {
        val ledger = testLedger()
        val protectedKey = testRouteKey(conversation = "protected")
        val staleKey = testRouteKey(conversation = "stale")
        val protectedRecord = (
            ledger.upsertReadyRoute(
                protectedKey,
                IntegratedMessageRouteIdentityStrength.EXACT,
                1L,
            ) as IntegratedMessageRouteLedgerUpsertResult.Persisted
            ).record
        ledger.upsertReadyRoute(staleKey, IntegratedMessageRouteIdentityStrength.EXACT, 1L)

        val result = ledger.pruneUnpreferredRoutes(
            nowEpochMillis = 200L,
            protectedRouteIds = setOf(protectedRecord.routeId),
            retentionMillis = 100L,
        ) as IntegratedMessageRouteLedgerMutationResult.Persisted

        assertEquals(1, result.changedCount)
        assertTrue(ledger.query(protectedKey) is IntegratedMessageRouteLedgerQueryResult.Found)
        assertTrue(ledger.query(staleKey) is IntegratedMessageRouteLedgerQueryResult.Missing)
    }

    @Test fun differentObservationsUseDifferentOpaqueIds() {
        val ledger = testLedger()
        val first = ledger.upsertReadyRoute(
            testRouteKey(conversation = "a"),
            IntegratedMessageRouteIdentityStrength.EXACT,
            1L,
        ) as IntegratedMessageRouteLedgerUpsertResult.Persisted
        val second = ledger.upsertReadyRoute(
            testRouteKey(conversation = "b"),
            IntegratedMessageRouteIdentityStrength.EXACT,
            1L,
        ) as IntegratedMessageRouteLedgerUpsertResult.Persisted

        assertNotEquals(first.record.routeId, second.record.routeId)
    }
}
