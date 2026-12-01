package com.katoaapps.openminilaunch.features.messaging.integratedroutes

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IntegratedMessageRouteWriterTest {
    @Test fun liveWriteMovesFromActiveToRetainedToKnownUnarmed() = runBlocking {
        val ledger = testLedger()
        val vault = IntegratedMessageRouteHandleVault<String, String>()
        val writer = IntegratedMessageRouteWriter(ledger, vault)
        val key = testRouteKey()

        val learned = writer.ingest(candidate(key, observedAt = 1_000L))
            as IntegratedMessageRouteWriteResult.Learned
        assertEquals(IntegratedMessageRouteRuntimeState.READY_ACTIVE, learned.availability.state)
        assertEquals(IntegratedMessageRouteDurability.DURABLE, learned.availability.durability)
        val generation = requireNotNull(vault.snapshot(key)).generation

        writer.notificationRemoved(key, "notification", generation)
        assertEquals(
            IntegratedMessageRouteRuntimeState.READY_RETAINED,
            (writer.availability(key) as IntegratedMessageRouteAvailabilityResult.Available)
                .value.state,
        )

        writer.disarmFailedHandle(key, generation)
        assertEquals(
            IntegratedMessageRouteRuntimeState.KNOWN_UNARMED,
            (writer.availability(key) as IntegratedMessageRouteAvailabilityResult.Available)
                .value.state,
        )
    }

    @Test fun restartKeepsMetadataButCannotPretendActionSurvived() = runBlocking {
        val storage = MemoryRouteBlobStorage()
        val key = testRouteKey()
        IntegratedMessageRouteWriter(
            testLedger(storage),
            IntegratedMessageRouteHandleVault<String, String>(),
        ).ingest(candidate(key, observedAt = 1_000L))

        val restartedWriter = IntegratedMessageRouteWriter(
            testLedger(storage),
            IntegratedMessageRouteHandleVault<String, String>(),
        )

        val availability = restartedWriter.availability(key)
            as IntegratedMessageRouteAvailabilityResult.Available
        assertEquals(IntegratedMessageRouteRuntimeState.KNOWN_UNARMED, availability.value.state)
        assertEquals(IntegratedMessageRouteDurability.DURABLE, availability.value.durability)
    }

    @Test fun newNotificationRearmsRestartedRouteWithoutCreatingADuplicate() = runBlocking {
        val storage = MemoryRouteBlobStorage()
        val key = testRouteKey()
        val firstWriter = IntegratedMessageRouteWriter(
            testLedger(storage),
            IntegratedMessageRouteHandleVault<String, String>(),
        )
        val original = firstWriter.ingest(candidate(key, observedAt = 1_000L))
            as IntegratedMessageRouteWriteResult.Learned
        val restartedWriter = IntegratedMessageRouteWriter(
            testLedger(storage),
            IntegratedMessageRouteHandleVault<String, String>(),
        )

        val rearmed = restartedWriter.ingest(candidate(key, observedAt = 2_000L))
            as IntegratedMessageRouteWriteResult.Learned

        assertTrue(!rearmed.created)
        assertEquals(original.availability.routeId, rearmed.availability.routeId)
        assertEquals(IntegratedMessageRouteRuntimeState.READY_ACTIVE, rearmed.availability.state)
        val persisted = (
            testLedger(storage).snapshot() as IntegratedMessageRouteLedgerLoadResult.Loaded
            ).records
        assertEquals(1, persisted.size)
    }

    @Test fun diskFailureKeepsCurrentSessionHandleButReportsVolatile() = runBlocking {
        val storage = MemoryRouteBlobStorage().apply { failWrite = true }
        val key = testRouteKey()
        val writer = IntegratedMessageRouteWriter(
            testLedger(storage),
            IntegratedMessageRouteHandleVault<String, String>(),
        )

        val result = writer.ingest(candidate(key, observedAt = 1_000L))
            as IntegratedMessageRouteWriteResult.Learned

        assertEquals(IntegratedMessageRouteDurability.VOLATILE, result.availability.durability)
        assertEquals(
            IntegratedMessageRouteDurability.VOLATILE,
            (writer.availability(key) as IntegratedMessageRouteAvailabilityResult.Available)
                .value.durability,
        )
    }

    @Test fun invalidCreatorIdentityIsRejectedBeforeAnythingIsPersisted() = runBlocking {
        val ledger = testLedger()
        val writer = IntegratedMessageRouteWriter(
            ledger,
            IntegratedMessageRouteHandleVault<String, String>(),
        )
        val key = testRouteKey()

        val result = writer.ingest(
            candidate(key, observedAt = 1L).copy(creatorPackageName = "com.attacker"),
        )

        assertEquals(
            IntegratedMessageRouteRejectionReason.CREATOR_PACKAGE_MISMATCH,
            (result as IntegratedMessageRouteWriteResult.Rejected).reason,
        )
        assertTrue(ledger.query(key) is IntegratedMessageRouteLedgerQueryResult.Missing)
    }

    @Test fun primerObservationCannotOverwriteNewerLiveRoute() = runBlocking {
        val key = testRouteKey()
        val vault = IntegratedMessageRouteHandleVault<String, String>()
        val writer = IntegratedMessageRouteWriter(testLedger(), vault)
        writer.ingest(candidate(key, observedAt = 2_000L, action = "live"))

        val stale = writer.ingest(candidate(key, observedAt = 1_000L, action = "primer"))

        assertTrue(stale is IntegratedMessageRouteWriteResult.IgnoredStale)
        assertEquals("live", vault.snapshot(key)?.replyAction)
    }

    @Test fun olderActiveSnapshotCanRearmDurableRouteAfterProcessRestart() = runBlocking {
        val storage = MemoryRouteBlobStorage()
        val key = testRouteKey()
        IntegratedMessageRouteWriter(
            testLedger(storage),
            IntegratedMessageRouteHandleVault<String, String>(),
        ).ingest(candidate(key, observedAt = 2_000L, action = "snoozed"))
        val restartedVault = IntegratedMessageRouteHandleVault<String, String>()
        val restartedWriter = IntegratedMessageRouteWriter(testLedger(storage), restartedVault)

        val result = restartedWriter.ingest(
            candidate(key, observedAt = 1_000L, action = "active").copy(
                observationSource = IntegratedMessageRouteObservationSource.ACTIVE_PRIMER,
            ),
        )

        assertTrue(result is IntegratedMessageRouteWriteResult.Learned)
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
        val vault = IntegratedMessageRouteHandleVault<String, String>()
        val writer = IntegratedMessageRouteWriter(testLedger(), vault)

        writer.ingest(candidate(whatsapp, 1L, action = "whatsapp-action"))
        writer.ingest(candidate(messages, 2L, action = "messages-action"))

        assertEquals("whatsapp-action", vault.snapshot(whatsapp)?.replyAction)
        assertEquals("messages-action", vault.snapshot(messages)?.replyAction)
    }

    private fun candidate(
        key: IntegratedMessageRouteKey,
        observedAt: Long,
        action: String = "reply-action",
    ): IntegratedMessageRouteWriteCandidate<String, String> =
        IntegratedMessageRouteWriteCandidate(
            key = key,
            identityStrength = IntegratedMessageRouteIdentityStrength.EXACT,
            replyAction = action,
            freeFormInputs = listOf("free-form-input"),
            sourceNotificationKey = "notification",
            observedAtEpochMillis = observedAt,
            creatorPackageName = key.packageName,
            creatorUserSerial = key.userSerial,
        )
}
