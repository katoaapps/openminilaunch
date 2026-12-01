package com.katoaapps.openminilaunch.features.messaging.integratedroutes

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IntegratedMessageRouteDispatcherTest {
    @Test fun acceptedHandoffConsumesTokenExactlyOnce() = runBlocking {
        val fixture = fixture()
        var handoffCount = 0
        val dispatcher = IntegratedMessageRouteDispatcher(fixture.writer) { _, _ -> handoffCount++ }

        val results = listOf(
            async { dispatcher.dispatch(fixture.token, fixture.candidate, "hello") },
            async { dispatcher.dispatch(fixture.token, fixture.candidate, "hello") },
        ).awaitAll()

        assertEquals(1, handoffCount)
        assertEquals(1, results.count { it is IntegratedMessageRouteDispatchResult.HandedOff })
        assertEquals(
            1,
            results.count { it == IntegratedMessageRouteDispatchResult.DuplicateSuppressed },
        )
    }

    @Test fun synchronousFailureDisarmsOnlyTheAttemptedGeneration() = runBlocking {
        val fixture = fixture()
        val dispatcher = IntegratedMessageRouteDispatcher(fixture.writer) { _, _ -> error("expired") }

        val result = dispatcher.dispatch(fixture.token, fixture.candidate, "hello")

        assertTrue(result is IntegratedMessageRouteDispatchResult.HandleExpired)
        assertEquals(null, fixture.writer.handleSnapshot(fixture.candidate.key))
    }

    @Test fun replacedGenerationCannotBeDispatchedFromAStaleChoice() = runBlocking {
        val fixture = fixture()
        fixture.writer.ingest(candidate(fixture.candidate.key, observedAt = 2L))
        var handoffCount = 0
        val dispatcher = IntegratedMessageRouteDispatcher(fixture.writer) { _, _ -> handoffCount++ }

        val result = dispatcher.dispatch(fixture.token, fixture.candidate, "hello")

        assertTrue(result is IntegratedMessageRouteDispatchResult.HandleExpired)
        assertEquals(0, handoffCount)
        assertEquals(2L, fixture.writer.handleSnapshot(fixture.candidate.key)?.generation)
    }

    @Test fun blankMessageDoesNotConsumeTheToken() = runBlocking {
        val fixture = fixture()
        var handoffCount = 0
        val dispatcher = IntegratedMessageRouteDispatcher(fixture.writer) { _, _ -> handoffCount++ }

        assertEquals(
            IntegratedMessageRouteDispatchResult.InvalidMessage,
            dispatcher.dispatch(fixture.token, fixture.candidate, "  "),
        )
        assertTrue(
            dispatcher.dispatch(fixture.token, fixture.candidate, "hello") is
                IntegratedMessageRouteDispatchResult.HandedOff,
        )
        assertEquals(1, handoffCount)
    }

    private suspend fun fixture(): Fixture {
        val key = testRouteKey()
        val writer = IntegratedMessageRouteWriter(
            testLedger(),
            IntegratedMessageRouteHandleVault<String, String>(),
        )
        writer.ingest(candidate(key, observedAt = 1L))
        val snapshot = requireNotNull(writer.handleSnapshot(key))
        return Fixture(
            writer = writer,
            token = IntegratedMessageComposeToken("compose-1"),
            candidate = IntegratedMessageRouteCandidate(
                routeId = snapshot.routeId,
                key = key,
                generation = snapshot.generation,
                lifecycle = snapshot.lifecycle,
                identityStrength = snapshot.identityStrength,
                observedAtEpochMillis = snapshot.observedAtEpochMillis,
            ),
        )
    }

    private fun candidate(
        key: IntegratedMessageRouteKey,
        observedAt: Long,
    ) = IntegratedMessageRouteWriteCandidate(
        key = key,
        identityStrength = IntegratedMessageRouteIdentityStrength.EXACT,
        replyAction = "action-$observedAt",
        freeFormInputs = listOf("input"),
        sourceNotificationKey = "notification-$observedAt",
        observedAtEpochMillis = observedAt,
        creatorPackageName = key.packageName,
        creatorUserSerial = key.userSerial,
    )

    private data class Fixture(
        val writer: IntegratedMessageRouteWriter<String, String>,
        val token: IntegratedMessageComposeToken,
        val candidate: IntegratedMessageRouteCandidate,
    )
}
