package com.katoaapps.openminilaunch.features.messaging.smartcompose

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartComposeRouteDispatcherTest {
    @Test fun acceptedHandoffConsumesTokenExactlyOnce() = runBlocking {
        val fixture = fixture()
        var handoffCount = 0
        val dispatcher = SmartComposeRouteDispatcher(fixture.writer) { _, _ -> handoffCount++ }

        val results = listOf(
            async { dispatcher.dispatch(fixture.token, fixture.candidate, "hello") },
            async { dispatcher.dispatch(fixture.token, fixture.candidate, "hello") },
        ).awaitAll()

        assertEquals(1, handoffCount)
        assertEquals(1, results.count { it is SmartComposeRouteDispatchResult.HandedOff })
        assertEquals(
            1,
            results.count { it == SmartComposeRouteDispatchResult.DuplicateSuppressed },
        )
    }

    @Test fun synchronousFailurePreservesTheAttemptedHandle() = runBlocking {
        val fixture = fixture()
        val dispatcher = SmartComposeRouteDispatcher(fixture.writer) { _, _ -> error("expired") }

        val result = dispatcher.dispatch(fixture.token, fixture.candidate, "hello")

        assertTrue(result is SmartComposeRouteDispatchResult.ReplyActionFailed)
        assertEquals(
            fixture.candidate.generation,
            fixture.writer.handleSnapshot(fixture.candidate.key)?.generation,
        )
    }

    @Test fun newerWriteThroughObservationRecoversAfterAProviderFailure() = runBlocking {
        val fixture = fixture()
        var failHandoff = true
        var handedOffAction: String? = null
        val dispatcher = SmartComposeRouteDispatcher(fixture.writer) { snapshot, _ ->
            if (failHandoff) error("provider rejected the old action")
            handedOffAction = snapshot.replyAction
        }

        assertTrue(
            dispatcher.dispatch(fixture.token, fixture.candidate, "first") is
                SmartComposeRouteDispatchResult.ReplyActionFailed,
        )

        failHandoff = false
        fixture.writer.ingest(candidate(fixture.candidate.key, observedAt = 2L))
        val refreshed = requireNotNull(fixture.writer.handleSnapshot(fixture.candidate.key))
        val refreshedCandidate = SmartComposeRouteCandidate(
            routeId = refreshed.routeId,
            key = refreshed.key,
            generation = refreshed.generation,
            lifecycle = refreshed.lifecycle,
            identityStrength = refreshed.identityStrength,
            observedAtEpochMillis = refreshed.observedAtEpochMillis,
        )

        val result = dispatcher.dispatch(
            SmartComposeDispatchToken("compose-2"),
            refreshedCandidate,
            "second",
        )

        assertTrue(result is SmartComposeRouteDispatchResult.HandedOff)
        assertEquals("action-2", handedOffAction)
    }

    @Test fun replacedGenerationCannotBeDispatchedFromAStaleChoice() = runBlocking {
        val fixture = fixture()
        fixture.writer.ingest(candidate(fixture.candidate.key, observedAt = 2L))
        var handoffCount = 0
        val dispatcher = SmartComposeRouteDispatcher(fixture.writer) { _, _ -> handoffCount++ }

        val result = dispatcher.dispatch(fixture.token, fixture.candidate, "hello")

        assertTrue(result is SmartComposeRouteDispatchResult.HandleChanged)
        assertEquals(0, handoffCount)
        assertEquals(2L, fixture.writer.handleSnapshot(fixture.candidate.key)?.generation)
    }

    @Test fun blankMessageDoesNotConsumeTheToken() = runBlocking {
        val fixture = fixture()
        var handoffCount = 0
        val dispatcher = SmartComposeRouteDispatcher(fixture.writer) { _, _ -> handoffCount++ }

        assertEquals(
            SmartComposeRouteDispatchResult.InvalidMessage,
            dispatcher.dispatch(fixture.token, fixture.candidate, "  "),
        )
        assertTrue(
            dispatcher.dispatch(fixture.token, fixture.candidate, "hello") is
                SmartComposeRouteDispatchResult.HandedOff,
        )
        assertEquals(1, handoffCount)
    }

    private suspend fun fixture(): Fixture {
        val key = testRouteKey()
        val writer = SmartComposeRouteWriter(
            testLedger(),
            SmartComposeRouteHandleVault<String, String>(),
        )
        writer.ingest(candidate(key, observedAt = 1L))
        val snapshot = requireNotNull(writer.handleSnapshot(key))
        return Fixture(
            writer = writer,
            token = SmartComposeDispatchToken("compose-1"),
            candidate = SmartComposeRouteCandidate(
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
        key: SmartComposeRouteKey,
        observedAt: Long,
    ) = SmartComposeRouteWriteCandidate(
        key = key,
        identityStrength = SmartComposeRouteIdentityStrength.EXACT,
        replyAction = "action-$observedAt",
        freeFormInputs = listOf("input"),
        sourceNotificationKey = "notification-$observedAt",
        observedAtEpochMillis = observedAt,
        creatorPackageName = key.packageName,
        creatorUserSerial = key.userSerial,
    )

    private data class Fixture(
        val writer: SmartComposeRouteWriter<String, String>,
        val token: SmartComposeDispatchToken,
        val candidate: SmartComposeRouteCandidate,
    )
}
