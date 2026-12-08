package com.katoaapps.openminilaunch.features.messaging.smartcompose

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartComposeRouteWriterTest {
    @Test fun notificationRemovalRetainsTheExecutableHandle() = runBlocking {
        val ledger = testLedger()
        val vault = SmartComposeRouteHandleVault<String, String>()
        val writer = SmartComposeRouteWriter(ledger, vault)
        val key = testRouteKey()

        val learned = writer.ingest(candidate(key, observedAt = 1_000L))
            as SmartComposeRouteWriteResult.Learned
        assertEquals(SmartComposeRouteRuntimeState.READY_ACTIVE, learned.availability.state)
        assertEquals(SmartComposeRouteDurability.DURABLE, learned.availability.durability)
        val generation = requireNotNull(vault.snapshot(key)).generation

        writer.notificationRemoved(key, "notification", generation)
        assertEquals(
            SmartComposeRouteRuntimeState.READY_RETAINED,
            (writer.availability(key) as SmartComposeRouteAvailabilityResult.Available)
                .value.state,
        )

        assertEquals(generation, writer.handleSnapshot(key)?.generation)
    }

    @Test fun restartKeepsMetadataButCannotPretendActionSurvived() = runBlocking {
        val storage = MemoryRouteBlobStorage()
        val key = testRouteKey()
        SmartComposeRouteWriter(
            testLedger(storage),
            SmartComposeRouteHandleVault<String, String>(),
        ).ingest(candidate(key, observedAt = 1_000L))

        val restartedWriter = SmartComposeRouteWriter(
            testLedger(storage),
            SmartComposeRouteHandleVault<String, String>(),
        )

        val availability = restartedWriter.availability(key)
            as SmartComposeRouteAvailabilityResult.Available
        assertEquals(SmartComposeRouteRuntimeState.KNOWN_SAVED, availability.value.state)
        assertEquals(SmartComposeRouteDurability.DURABLE, availability.value.durability)
    }

    @Test fun newNotificationRearmsRestartedRouteWithoutCreatingADuplicate() = runBlocking {
        val storage = MemoryRouteBlobStorage()
        val key = testRouteKey()
        val firstWriter = SmartComposeRouteWriter(
            testLedger(storage),
            SmartComposeRouteHandleVault<String, String>(),
        )
        val original = firstWriter.ingest(candidate(key, observedAt = 1_000L))
            as SmartComposeRouteWriteResult.Learned
        val restartedWriter = SmartComposeRouteWriter(
            testLedger(storage),
            SmartComposeRouteHandleVault<String, String>(),
        )

        val refreshed = restartedWriter.ingest(candidate(key, observedAt = 2_000L))
            as SmartComposeRouteWriteResult.Learned

        assertTrue(!refreshed.created)
        assertEquals(original.availability.routeId, refreshed.availability.routeId)
        assertEquals(SmartComposeRouteRuntimeState.READY_ACTIVE, refreshed.availability.state)
        val persisted = (
            testLedger(storage).snapshot() as SmartComposeRouteLedgerLoadResult.Loaded
            ).records
        assertEquals(1, persisted.size)
    }

    @Test fun diskFailureKeepsCurrentSessionHandleButReportsVolatile() = runBlocking {
        val storage = MemoryRouteBlobStorage().apply { failWrite = true }
        val key = testRouteKey()
        val writer = SmartComposeRouteWriter(
            testLedger(storage),
            SmartComposeRouteHandleVault<String, String>(),
        )

        val result = writer.ingest(candidate(key, observedAt = 1_000L))
            as SmartComposeRouteWriteResult.Learned

        assertEquals(SmartComposeRouteDurability.VOLATILE, result.availability.durability)
        assertEquals(
            SmartComposeRouteDurability.VOLATILE,
            (writer.availability(key) as SmartComposeRouteAvailabilityResult.Available)
                .value.durability,
        )
    }

    @Test fun invalidCreatorIdentityIsRejectedBeforeAnythingIsPersisted() = runBlocking {
        val ledger = testLedger()
        val writer = SmartComposeRouteWriter(
            ledger,
            SmartComposeRouteHandleVault<String, String>(),
        )
        val key = testRouteKey()

        val result = writer.ingest(
            candidate(key, observedAt = 1L).copy(creatorPackageName = "com.attacker"),
        )

        assertEquals(
            SmartComposeRouteRejectionReason.CREATOR_PACKAGE_MISMATCH,
            (result as SmartComposeRouteWriteResult.Rejected).reason,
        )
        assertTrue(ledger.query(key) is SmartComposeRouteLedgerQueryResult.Missing)
    }

    @Test fun primerObservationCannotOverwriteNewerLiveRoute() = runBlocking {
        val key = testRouteKey()
        val vault = SmartComposeRouteHandleVault<String, String>()
        val writer = SmartComposeRouteWriter(testLedger(), vault)
        writer.ingest(candidate(key, observedAt = 2_000L, action = "live"))

        val stale = writer.ingest(candidate(key, observedAt = 1_000L, action = "primer"))

        assertTrue(stale is SmartComposeRouteWriteResult.IgnoredStale)
        assertEquals("live", vault.snapshot(key)?.replyAction)
    }

    @Test fun olderActiveSnapshotCanRearmDurableRouteAfterProcessRestart() = runBlocking {
        val storage = MemoryRouteBlobStorage()
        val key = testRouteKey()
        SmartComposeRouteWriter(
            testLedger(storage),
            SmartComposeRouteHandleVault<String, String>(),
        ).ingest(candidate(key, observedAt = 2_000L, action = "snoozed"))
        val restartedVault = SmartComposeRouteHandleVault<String, String>()
        val restartedWriter = SmartComposeRouteWriter(testLedger(storage), restartedVault)

        val result = restartedWriter.ingest(
            candidate(key, observedAt = 1_000L, action = "active").copy(
                observationSource = SmartComposeRouteObservationSource.ACTIVE_PRIMER,
            ),
        )

        assertTrue(result is SmartComposeRouteWriteResult.Learned)
        assertEquals("active", restartedVault.snapshot(key)?.replyAction)
    }

    @Test fun siblingProvidersNeverReplaceOneAnother() = runBlocking {
        val recipient = "same-person"
        val whatsapp = testRouteKey(recipient = recipient)
        val messages = testRouteKey(
            recipient = recipient,
            integration = "messages",
            packageName = "com.google.android.apps.messaging",
        )
        val vault = SmartComposeRouteHandleVault<String, String>()
        val writer = SmartComposeRouteWriter(testLedger(), vault)

        writer.ingest(candidate(whatsapp, 1L, action = "whatsapp-action"))
        writer.ingest(candidate(messages, 2L, action = "messages-action"))

        assertEquals("whatsapp-action", vault.snapshot(whatsapp)?.replyAction)
        assertEquals("messages-action", vault.snapshot(messages)?.replyAction)
    }

    @Test fun localDataResetClearsDurableKnowledgeAndExecutableHandles() = runBlocking {
        val storage = MemoryRouteBlobStorage()
        val ledger = testLedger(storage)
        val vault = SmartComposeRouteHandleVault<String, String>()
        val writer = SmartComposeRouteWriter(ledger, vault)
        val key = testRouteKey()
        writer.ingest(candidate(key, observedAt = 1_000L))

        val result = writer.clearLocalData()

        assertTrue(result is SmartComposeRouteLedgerMutationResult.Persisted)
        assertEquals(0, vault.size())
        assertTrue(ledger.query(key) is SmartComposeRouteLedgerQueryResult.Missing)
        assertEquals(
            emptyList<SmartComposeRouteRecord>(),
            (testLedger(storage).snapshot() as SmartComposeRouteLedgerLoadResult.Loaded).records,
        )
    }

    @Test fun failedDurableResetStillClearsExecutableHandles() = runBlocking {
        val storage = MemoryRouteBlobStorage()
        val ledger = testLedger(storage)
        val vault = SmartComposeRouteHandleVault<String, String>()
        val writer = SmartComposeRouteWriter(ledger, vault)
        val key = testRouteKey()
        writer.ingest(candidate(key, observedAt = 1_000L))
        storage.failClear = true

        val result = writer.clearLocalData()

        assertTrue(result is SmartComposeRouteLedgerMutationResult.Failed)
        assertEquals(0, vault.size())
    }

    private fun candidate(
        key: SmartComposeRouteKey,
        observedAt: Long,
        action: String = "reply-action",
    ): SmartComposeRouteWriteCandidate<String, String> =
        SmartComposeRouteWriteCandidate(
            key = key,
            identityStrength = SmartComposeRouteIdentityStrength.EXACT,
            replyAction = action,
            freeFormInputs = listOf("free-form-input"),
            sourceNotificationKey = "notification",
            observedAtEpochMillis = observedAt,
            creatorPackageName = key.packageName,
            creatorUserSerial = key.userSerial,
        )
}
