package com.katoaapps.openminilaunch.features.messaging.smartcompose

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartComposeRouteEventQueueTest {
    @Test fun postedThenRemovedKeepsCallbackOrderWhenIngestIsSuspended() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val queue = SmartComposeRouteEventQueue(scope, onFailure = {})
            val writer = SmartComposeRouteWriter(
                testLedger(),
                SmartComposeRouteHandleVault<String, String>(),
            )
            val key = testRouteKey()
            val ingestStarted = CompletableDeferred<Unit>()
            val finishIngest = CompletableDeferred<Unit>()
            val generation = CompletableDeferred<Long>()

            val posted = queue.enqueue {
                ingestStarted.complete(Unit)
                finishIngest.await()
                generation.complete(
                    (writer.ingest(candidate(key)) as
                        SmartComposeRouteWriteResult.Learned).generation,
                )
            }
            ingestStarted.await()
            val removed = queue.enqueue {
                writer.notificationRemoved(
                    key = key,
                    sourceNotificationKey = "notification",
                    generation = generation.await(),
                )
            }

            assertFalse(removed.isCompleted)
            finishIngest.complete(Unit)
            posted.await()
            removed.await()

            assertEquals(
                SmartComposeRouteRuntimeState.READY_RETAINED,
                (writer.availability(key) as SmartComposeRouteAvailabilityResult.Available)
                    .value.state,
            )
        } finally {
            scope.cancel()
        }
    }

    @Test fun clearIsABarrierForAnAlreadyQueuedIngest() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val queue = SmartComposeRouteEventQueue(scope, onFailure = {})
            val ledger = testLedger()
            val vault = SmartComposeRouteHandleVault<String, String>()
            val writer = SmartComposeRouteWriter(ledger, vault)
            val key = testRouteKey()
            val ingestStarted = CompletableDeferred<Unit>()
            val finishIngest = CompletableDeferred<Unit>()

            val posted = queue.enqueue {
                ingestStarted.complete(Unit)
                finishIngest.await()
                writer.ingest(candidate(key))
            }
            ingestStarted.await()
            val cleared = queue.enqueue { writer.clearLocalData() }

            assertFalse(cleared.isCompleted)
            finishIngest.complete(Unit)
            posted.await()
            assertTrue(cleared.await() is SmartComposeRouteLedgerMutationResult.Persisted)

            assertTrue(ledger.query(key) is SmartComposeRouteLedgerQueryResult.Missing)
            assertEquals(0, vault.size())

            val learnedAfterClear = queue.enqueue { writer.ingest(candidate(key)) }.await()
            assertTrue(learnedAfterClear is SmartComposeRouteWriteResult.Learned)
            assertEquals(
                SmartComposeRouteRuntimeState.READY_ACTIVE,
                (writer.availability(key) as SmartComposeRouteAvailabilityResult.Available)
                    .value.state,
            )
        } finally {
            scope.cancel()
        }
    }

    private fun candidate(
        key: SmartComposeRouteKey,
    ): SmartComposeRouteWriteCandidate<String, String> = SmartComposeRouteWriteCandidate(
        key = key,
        identityStrength = SmartComposeRouteIdentityStrength.EXACT,
        replyAction = "reply-action",
        freeFormInputs = listOf("free-form-input"),
        sourceNotificationKey = "notification",
        observedAtEpochMillis = 1_000L,
        creatorPackageName = key.packageName,
        creatorUserSerial = key.userSerial,
    )
}
