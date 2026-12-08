package com.katoaapps.openminilaunch.features.messaging.smartcompose

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartComposeRouteMaintenanceTest {
    @Test fun retentionKeepsExactFavoriteRoutesAndRemovesStaleUnpreferredRoutes() = runBlocking {
        val now = SmartComposeRouteLedger.DEFAULT_UNPREFERRED_RETENTION_MILLIS + 200L
        val ledger = testLedger()
        val protectedKey = testRouteKey(conversation = "favorite")
        val staleKey = testRouteKey(conversation = "stale")
        val recentKey = testRouteKey(conversation = "recent")
        ledger.upsertReadyRoute(protectedKey, SmartComposeRouteIdentityStrength.EXACT, 1L)
        ledger.upsertReadyRoute(staleKey, SmartComposeRouteIdentityStrength.EXACT, 1L)
        ledger.upsertReadyRoute(recentKey, SmartComposeRouteIdentityStrength.EXACT, now - 50L)
        val maintenance = maintenance(
            ledger = ledger,
            protectedTargets = setOf(protectedKey.toPreferenceTarget()),
            nowEpochMillis = now,
        )

        val result = maintenance.runRetention()

        val mutation = (result as SmartComposeRouteMaintenanceRunResult.Completed).mutation
        assertEquals(
            1,
            (mutation as SmartComposeRouteLedgerMutationResult.Persisted).changedCount,
        )
        assertTrue(ledger.query(protectedKey) is SmartComposeRouteLedgerQueryResult.Found)
        assertTrue(ledger.query(staleKey) is SmartComposeRouteLedgerQueryResult.Missing)
        assertTrue(ledger.query(recentKey) is SmartComposeRouteLedgerQueryResult.Found)
    }

    @Test fun packageOnlyPreferenceCannotProtectEveryConversationFromAProvider() = runBlocking {
        val now = SmartComposeRouteLedger.DEFAULT_UNPREFERRED_RETENTION_MILLIS + 200L
        val ledger = testLedger()
        val staleKey = testRouteKey(conversation = "stale")
        ledger.upsertReadyRoute(staleKey, SmartComposeRouteIdentityStrength.EXACT, 1L)
        val packageOnlyTarget = SmartComposeRoutePreferenceTarget(
            integrationId = staleKey.integrationId,
            packageName = staleKey.packageName,
        )
        val maintenance = maintenance(
            ledger = ledger,
            protectedTargets = setOf(packageOnlyTarget),
            nowEpochMillis = now,
        )

        maintenance.runRetention()

        assertTrue(ledger.query(staleKey) is SmartComposeRouteLedgerQueryResult.Missing)
    }

    @Test fun retentionRunsOnlyOncePerProcess() = runBlocking {
        val ledger = testLedger()
        var protectionReads = 0
        val writer = SmartComposeRouteWriter(
            ledger,
            SmartComposeRouteHandleVault<String, String>(),
        )
        val maintenance = SmartComposeRouteMaintenance(
            writer = writer,
            protectionSource = SmartComposeRouteProtectionSource {
                protectionReads++
                SmartComposeRouteProtectionSnapshot.Available(emptySet())
            },
            nowEpochMillis = { 200L },
        )

        maintenance.runRetention()
        maintenance.runRetention()
        maintenance.prepareForIngest(candidate(testRouteKey(), observedAt = 200L))

        assertEquals(1, protectionReads)
    }

    @Test fun unavailableFavoriteProtectionSkipsDestructiveRetention() = runBlocking {
        val now = SmartComposeRouteLedger.DEFAULT_UNPREFERRED_RETENTION_MILLIS + 200L
        val ledger = testLedger()
        val staleKey = testRouteKey()
        ledger.upsertReadyRoute(staleKey, SmartComposeRouteIdentityStrength.EXACT, 1L)
        val maintenance = SmartComposeRouteMaintenance(
            writer = SmartComposeRouteWriter(
                ledger,
                SmartComposeRouteHandleVault<String, String>(),
            ),
            protectionSource = SmartComposeRouteProtectionSource {
                SmartComposeRouteProtectionSnapshot.Unavailable
            },
            nowEpochMillis = { now },
        )

        val result = maintenance.runRetention()

        assertEquals(SmartComposeRouteMaintenanceRunResult.ProtectionUnavailable, result)
        assertTrue(ledger.query(staleKey) is SmartComposeRouteLedgerQueryResult.Found)
    }

    @Test fun fullLedgerEvictsOldestUnprotectedRouteBeforePersistingANewOne() = runBlocking {
        val storage = MemoryRouteBlobStorage()
        val cipher = CopyingRouteCipher()
        val records = List(SMART_COMPOSE_ROUTE_MAX_RECORDS) { index ->
            testRecord(
                id = "route-$index",
                key = testRouteKey(
                    recipient = "recipient-$index",
                    conversation = "conversation-$index",
                ),
                observedAt = index.toLong() + 1L,
            )
        }
        val seedResult = SmartComposeRouteLedgerPersistence(
            storage = storage,
            cipher = cipher,
            codec = SmartComposeRouteLedgerCodec(),
        ).save(records)
        assertTrue(seedResult is SmartComposeRouteLedgerSaveResult.Saved)
        val ledger = testLedger(storage, cipher)
        val protectedOldest = records.first()
        val expectedEviction = records[1]
        val writer = SmartComposeRouteWriter(
            ledger,
            SmartComposeRouteHandleVault<String, String>(),
        )
        val maintenance = SmartComposeRouteMaintenance(
            writer = writer,
            protectionSource = SmartComposeRouteProtectionSource {
                SmartComposeRouteProtectionSnapshot.Available(
                    setOf(protectedOldest.key.toPreferenceTarget()),
                )
            },
            nowEpochMillis = { 1_000L },
        )
        val incomingKey = testRouteKey(
            recipient = "new-recipient",
            conversation = "new-conversation",
        )

        val incoming = candidate(incomingKey, observedAt = 2_000L)
        val capacity = maintenance.prepareForIngest(incoming)
        val learned = writer.ingest(incoming)

        assertEquals(
            expectedEviction.routeId,
            (capacity as SmartComposeRouteCapacityResult.Ready).evictedRouteId,
        )
        assertTrue(learned is SmartComposeRouteWriteResult.Learned)
        assertEquals(
            SmartComposeRouteDurability.DURABLE,
            (learned as SmartComposeRouteWriteResult.Learned).availability.durability,
        )
        assertTrue(ledger.query(protectedOldest.key) is SmartComposeRouteLedgerQueryResult.Found)
        assertTrue(ledger.query(expectedEviction.key) is SmartComposeRouteLedgerQueryResult.Missing)
        assertTrue(ledger.query(incomingKey) is SmartComposeRouteLedgerQueryResult.Found)
        assertEquals(
            SMART_COMPOSE_ROUTE_MAX_RECORDS,
            (ledger.snapshot() as SmartComposeRouteLedgerLoadResult.Loaded).records.size,
        )
    }

    @Test fun rejectedCandidateCannotEvictFromAFullLedger() = runBlocking {
        val storage = MemoryRouteBlobStorage()
        val cipher = CopyingRouteCipher()
        val records = List(SMART_COMPOSE_ROUTE_MAX_RECORDS) { index ->
            testRecord(
                id = "route-$index",
                key = testRouteKey(
                    recipient = "recipient-$index",
                    conversation = "conversation-$index",
                ),
                observedAt = index.toLong() + 1L,
            )
        }
        assertTrue(
            SmartComposeRouteLedgerPersistence(
                storage = storage,
                cipher = cipher,
                codec = SmartComposeRouteLedgerCodec(),
            ).save(records) is SmartComposeRouteLedgerSaveResult.Saved,
        )
        val ledger = testLedger(storage, cipher)
        val maintenance = maintenance(
            ledger = ledger,
            protectedTargets = emptySet(),
            nowEpochMillis = 1_000L,
        )
        val key = testRouteKey(
            recipient = "new-recipient",
            conversation = "new-conversation",
        )
        val rejectedCandidate = candidate(key, observedAt = 2_000L).copy(
            creatorPackageName = "wrong.package",
        )

        val capacity = maintenance.prepareForIngest(rejectedCandidate)

        assertEquals(
            SmartComposeRouteRejectionReason.CREATOR_PACKAGE_MISMATCH,
            (capacity as SmartComposeRouteCapacityResult.CandidateRejected).reason,
        )
        assertEquals(
            SMART_COMPOSE_ROUTE_MAX_RECORDS,
            (ledger.snapshot() as SmartComposeRouteLedgerLoadResult.Loaded).records.size,
        )
        assertTrue(ledger.query(records.first().key) is SmartComposeRouteLedgerQueryResult.Found)
        assertTrue(ledger.query(key) is SmartComposeRouteLedgerQueryResult.Missing)
    }

    @Test fun storageFailureRemainsFailClosedAndAllowsVolatileSessionUse() = runBlocking {
        val storage = MemoryRouteBlobStorage().apply { failRead = true }
        val ledger = testLedger(storage)
        val writer = SmartComposeRouteWriter(
            ledger,
            SmartComposeRouteHandleVault<String, String>(),
        )
        val maintenance = SmartComposeRouteMaintenance(
            writer = writer,
            protectionSource = SmartComposeRouteProtectionSource {
                SmartComposeRouteProtectionSnapshot.Available(emptySet())
            },
            nowEpochMillis = { 1_000L },
        )
        val key = testRouteKey()

        val incoming = candidate(key, observedAt = 1_000L)
        val capacity = maintenance.prepareForIngest(incoming)
        val learned = writer.ingest(incoming)

        assertTrue(capacity is SmartComposeRouteCapacityResult.StorageUnavailable)
        assertEquals(
            SmartComposeRouteDurability.VOLATILE,
            (learned as SmartComposeRouteWriteResult.Learned).availability.durability,
        )
        assertNull(storage.bytes)
    }

    private fun maintenance(
        ledger: SmartComposeRouteLedger,
        protectedTargets: Set<SmartComposeRoutePreferenceTarget>,
        nowEpochMillis: Long,
    ): SmartComposeRouteMaintenance<String, String> = SmartComposeRouteMaintenance(
        writer = SmartComposeRouteWriter(
            ledger,
            SmartComposeRouteHandleVault<String, String>(),
        ),
        protectionSource = SmartComposeRouteProtectionSource {
            SmartComposeRouteProtectionSnapshot.Available(protectedTargets)
        },
        nowEpochMillis = { nowEpochMillis },
    )

    private fun SmartComposeRouteKey.toPreferenceTarget() = SmartComposeRoutePreferenceTarget(
        integrationId = integrationId,
        packageName = packageName,
        userSerial = userSerial,
        providerAccountFingerprint = providerAccountFingerprint,
        providerConversationFingerprint = providerConversationFingerprint,
        endpointFingerprint = endpointFingerprint,
    )

    private fun candidate(
        key: SmartComposeRouteKey,
        observedAt: Long,
    ) = SmartComposeRouteWriteCandidate(
        key = key,
        identityStrength = SmartComposeRouteIdentityStrength.EXACT,
        replyAction = "reply-action",
        freeFormInputs = listOf("free-form-input"),
        sourceNotificationKey = "notification",
        observedAtEpochMillis = observedAt,
        creatorPackageName = key.packageName,
        creatorUserSerial = key.userSerial,
    )
}
