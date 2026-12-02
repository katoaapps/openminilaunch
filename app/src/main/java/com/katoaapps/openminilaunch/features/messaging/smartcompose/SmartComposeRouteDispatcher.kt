package com.katoaapps.openminilaunch.features.messaging.smartcompose

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@JvmInline
internal value class SmartComposeDispatchToken(val value: String) {
    init {
        require(value.isNotBlank())
    }
}

internal sealed interface SmartComposeRouteDispatchResult {
    data class HandedOff(val candidate: SmartComposeRouteCandidate) :
        SmartComposeRouteDispatchResult

    data class HandleChanged(val candidate: SmartComposeRouteCandidate) :
        SmartComposeRouteDispatchResult

    data class ReplyActionFailed(val candidate: SmartComposeRouteCandidate) :
        SmartComposeRouteDispatchResult

    data object DuplicateSuppressed : SmartComposeRouteDispatchResult
    data object InvalidMessage : SmartComposeRouteDispatchResult
}

/**
 * Generation-safe, one-shot dispatcher. A consumed compose token cannot hand a message to a
 * provider twice, even when hardware Enter and a software action race one another.
 */
internal class SmartComposeRouteDispatcher<Action : Any, Input : Any>(
    private val writer: SmartComposeRouteWriter<Action, Input>,
    private val handoff: suspend (
        snapshot: SmartComposeRouteHandleSnapshot<Action, Input>,
        body: String,
    ) -> Unit,
) {
    private val dispatchMutex = Mutex()
    private val consumedTokens = linkedSetOf<SmartComposeDispatchToken>()

    suspend fun dispatch(
        token: SmartComposeDispatchToken,
        candidate: SmartComposeRouteCandidate,
        body: String,
    ): SmartComposeRouteDispatchResult = dispatchMutex.withLock {
        val frozenBody = body.takeIf(String::isNotBlank)
            ?: return@withLock SmartComposeRouteDispatchResult.InvalidMessage
        if (!consumedTokens.add(token)) {
            return@withLock SmartComposeRouteDispatchResult.DuplicateSuppressed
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
            return@withLock SmartComposeRouteDispatchResult.HandleChanged(candidate)
        }
        return@withLock try {
            handoff(snapshot, frozenBody)
            SmartComposeRouteDispatchResult.HandedOff(candidate)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // The provider owns this action's lifetime. A synchronous failure is an attempt result,
            // not authority to delete Mink's retained handle. A later notification write-through
            // replaces the handle for this exact route key.
            SmartComposeRouteDispatchResult.ReplyActionFailed(candidate)
        }
    }

    private companion object {
        const val DEFAULT_MAXIMUM_CONSUMED_TOKENS = 128
    }
}
