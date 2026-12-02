package com.katoaapps.openminilaunch.features.messaging.smartcompose

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartComposeRouteLedgerTest {
    @Test fun repeatedObservationRearmsOneRecordWithoutDuplicatingIt() {
        val ledger = testLedger()
        val key = testRouteKey()
        val first = ledger.upsertReadyRoute(
            key,
            SmartComposeRouteIdentityStrength.EXACT,
            observedAtEpochMillis = 1_000L,
        ) as SmartComposeRouteLedgerUpsertResult.Persisted
        val second = ledger.upsertReadyRoute(
            key,
            SmartComposeRouteIdentityStrength.EXACT,
            observedAtEpochMillis = 2_000L,
        ) as SmartComposeRouteLedgerUpsertResult.Persisted

        assertTrue(first.created)
        assertTrue(!second.created)
        assertEquals(first.record.routeId, second.record.routeId)
        assertEquals(
            listOf(second.record),
            (ledger.snapshot() as SmartComposeRouteLedgerLoadResult.Loaded).records,
        )
    }

    @Test fun newerProviderLabelsRefreshWithoutErasingKnownLabels() {
        val ledger = testLedger()
        val key = testRouteKey()
        ledger.upsertReadyRoute(
            key,
            SmartComposeRouteIdentityStrength.PROVIDER_EXACT,
            observedAtEpochMillis = 1_000L,
            presentation = SmartComposeRoutePresentation(
                shortcutLabel = "#chat",
                accountLabel = "Community",
            ),
        )

        ledger.upsertReadyRoute(
            key,
            SmartComposeRouteIdentityStrength.PROVIDER_EXACT,
            observedAtEpochMillis = 2_000L,
            presentation = SmartComposeRoutePresentation(
                conversationTitle = "Mink Testers",
            ),
        )

        val record = (ledger.query(key) as SmartComposeRouteLedgerQueryResult.Found).record
        assertEquals("#chat", record.presentation.shortcutLabel)
        assertEquals("Mink Testers", record.presentation.conversationTitle)
        assertEquals("Community", record.presentation.accountLabel)
    }

    @Test fun providerAndProfileSiblingRoutesRemainIndependent() {
        val ledger = testLedger()
        val personal = testRouteKey()
        val work = testRouteKey(userSerial = 18L, account = "work-account")
        val messages = testRouteKey(
            integration = "messages",
            packageName = "com.google.android.apps.messaging",
        )

        ledger.upsertReadyRoute(personal, SmartComposeRouteIdentityStrength.EXACT, 1L)
        ledger.upsertReadyRoute(work, SmartComposeRouteIdentityStrength.EXACT, 2L)
        ledger.upsertReadyRoute(messages, SmartComposeRouteIdentityStrength.EXACT, 3L)

        val records = (ledger.snapshot() as SmartComposeRouteLedgerLoadResult.Loaded).records
        assertEquals(3, records.size)
        assertEquals(3, records.map { it.routeId }.toSet().size)
    }

    @Test fun restartLoadsMetadataButDoesNotCreateAnExecutableHandle() {
        val storage = MemoryRouteBlobStorage()
        val key = testRouteKey()
        testLedger(storage).upsertReadyRoute(
            key,
            SmartComposeRouteIdentityStrength.EXACT,
            1_000L,
        )

        val restarted = testLedger(storage)
        val record = (restarted.query(key) as SmartComposeRouteLedgerQueryResult.Found).record

        assertEquals(SmartComposeRouteObservedReadiness.READY_WHEN_OBSERVED, record.observedReadiness)
    }

    @Test fun failedWriteIsVolatileAndLeavesLastPersistedSnapshotAuthoritative() {
        val storage = MemoryRouteBlobStorage()
        val ledger = testLedger(storage)
        val firstKey = testRouteKey()
        ledger.upsertReadyRoute(firstKey, SmartComposeRouteIdentityStrength.EXACT, 1L)
        val writesBeforeFailure = storage.writeCount
        storage.failWrite = true
        val secondKey = testRouteKey(conversation = "second")

        val failed = ledger.upsertReadyRoute(
            secondKey,
            SmartComposeRouteIdentityStrength.EXACT,
            2L,
        )

        assertTrue(failed is SmartComposeRouteLedgerUpsertResult.VolatileOnly)
        assertEquals(writesBeforeFailure, storage.writeCount)
        assertTrue(ledger.query(secondKey) is SmartComposeRouteLedgerQueryResult.Missing)
        assertTrue(ledger.query(firstKey) is SmartComposeRouteLedgerQueryResult.Found)
    }

    @Test fun corruptBlobStaysFailClosedUntilExplicitRecovery() {
        val storage = MemoryRouteBlobStorage(byteArrayOf(1, 2, 3, 4))
        val ledger = testLedger(storage)
        val originalBytes = storage.bytes?.copyOf()

        val unavailable = ledger.snapshot()
        val volatile = ledger.upsertReadyRoute(
            testRouteKey(),
            SmartComposeRouteIdentityStrength.EXACT,
            10L,
        )

        assertTrue(unavailable is SmartComposeRouteLedgerLoadResult.Unavailable)
        assertTrue(volatile is SmartComposeRouteLedgerUpsertResult.VolatileOnly)
        assertTrue(originalBytes.contentEquals(storage.bytes))
        assertTrue(
            ledger.recoverUnavailableStorage() is
                SmartComposeRouteLedgerMutationResult.Persisted,
        )
        assertTrue(
            ledger.upsertReadyRoute(
                testRouteKey(),
                SmartComposeRouteIdentityStrength.EXACT,
                11L,
            ) is SmartComposeRouteLedgerUpsertResult.Persisted,
        )
    }

    @Test fun olderPrimerObservationCannotReplaceNewerLiveMetadata() {
        val ledger = testLedger()
        val key = testRouteKey()
        val newest = ledger.upsertReadyRoute(
            key,
            SmartComposeRouteIdentityStrength.EXACT,
            2_000L,
        ) as SmartComposeRouteLedgerUpsertResult.Persisted

        val stale = ledger.upsertReadyRoute(
            key,
            SmartComposeRouteIdentityStrength.PROVIDER_EXACT,
            1_000L,
        )

        assertTrue(stale is SmartComposeRouteLedgerUpsertResult.IgnoredStale)
        assertEquals(
            newest.record,
            (ledger.query(key) as SmartComposeRouteLedgerQueryResult.Found).record,
        )
    }

    @Test fun retentionNeverPrunesExplicitlyProtectedRoutes() {
        val ledger = testLedger()
        val protectedKey = testRouteKey(conversation = "protected")
        val staleKey = testRouteKey(conversation = "stale")
        val protectedRecord = (
            ledger.upsertReadyRoute(
                protectedKey,
                SmartComposeRouteIdentityStrength.EXACT,
                1L,
            ) as SmartComposeRouteLedgerUpsertResult.Persisted
            ).record
        ledger.upsertReadyRoute(staleKey, SmartComposeRouteIdentityStrength.EXACT, 1L)

        val result = ledger.pruneUnpreferredRoutes(
            nowEpochMillis = 200L,
            protectedRouteIds = setOf(protectedRecord.routeId),
            retentionMillis = 100L,
        ) as SmartComposeRouteLedgerMutationResult.Persisted

        assertEquals(1, result.changedCount)
        assertTrue(ledger.query(protectedKey) is SmartComposeRouteLedgerQueryResult.Found)
        assertTrue(ledger.query(staleKey) is SmartComposeRouteLedgerQueryResult.Missing)
    }

    @Test fun differentObservationsUseDifferentOpaqueIds() {
        val ledger = testLedger()
        val first = ledger.upsertReadyRoute(
            testRouteKey(conversation = "a"),
            SmartComposeRouteIdentityStrength.EXACT,
            1L,
        ) as SmartComposeRouteLedgerUpsertResult.Persisted
        val second = ledger.upsertReadyRoute(
            testRouteKey(conversation = "b"),
            SmartComposeRouteIdentityStrength.EXACT,
            1L,
        ) as SmartComposeRouteLedgerUpsertResult.Persisted

        assertNotEquals(first.record.routeId, second.record.routeId)
    }
}
