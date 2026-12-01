package com.katoaapps.openminilaunch.features.messaging.integratedroutes

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@JvmInline
internal value class IntegratedMessageComposeToken(val value: String) {
    init {
        require(value.isNotBlank())
    }
}

internal sealed interface IntegratedMessageRouteDispatchResult {
    data class HandedOff(val candidate: IntegratedMessageRouteCandidate) :
        IntegratedMessageRouteDispatchResult

    data class HandleExpired(val candidate: IntegratedMessageRouteCandidate) :
        IntegratedMessageRouteDispatchResult

    data object DuplicateSuppressed : IntegratedMessageRouteDispatchResult
    data object InvalidMessage : IntegratedMessageRouteDispatchResult
}

/**
 * Generation-safe, one-shot dispatcher. A consumed compose token cannot hand a message to a
 * provider twice, even when hardware Enter and a software action race one another.
 */
internal class IntegratedMessageRouteDispatcher<Action : Any, Input : Any>(
    private val writer: IntegratedMessageRouteWriter<Action, Input>,
    private val handoff: suspend (
        snapshot: IntegratedMessageRouteHandleSnapshot<Action, Input>,
        body: String,
    ) -> Unit,
) {
    private val dispatchMutex = Mutex()
    private val consumedTokens = linkedSetOf<IntegratedMessageComposeToken>()

    suspend fun dispatch(
        token: IntegratedMessageComposeToken,
        candidate: IntegratedMessageRouteCandidate,
        body: String,
    ): IntegratedMessageRouteDispatchResult = dispatchMutex.withLock {
        val frozenBody = body.takeIf(String::isNotBlank)
            ?: return@withLock IntegratedMessageRouteDispatchResult.InvalidMessage
        if (!consumedTokens.add(token)) {
            return@withLock IntegratedMessageRouteDispatchResult.DuplicateSuppressed
        }
        while (consumedTokens.size > DEFAULT_MAXIMUM_CONSUMED_TOKENS) {
            consumedTokens.remove(consumedTokens.first())
        }

        val snapshot = writer.handleSnapshot(candidate.key)
        if (
            snapshot == null ||
            snapshot.routeId != candidate.routeId ||
            snapshot.generation != candidate.generation
        ) {
            return@withLock IntegratedMessageRouteDispatchResult.HandleExpired(candidate)
        }
        return@withLock try {
            handoff(snapshot, frozenBody)
            IntegratedMessageRouteDispatchResult.HandedOff(candidate)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            writer.disarmFailedHandle(snapshot.key, snapshot.generation)
            IntegratedMessageRouteDispatchResult.HandleExpired(candidate)
        }
    }

    private companion object {
        const val DEFAULT_MAXIMUM_CONSUMED_TOKENS = 128
    }
}
