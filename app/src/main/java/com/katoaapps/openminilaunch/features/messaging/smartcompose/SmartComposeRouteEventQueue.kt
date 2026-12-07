package com.katoaapps.openminilaunch.features.messaging.smartcompose

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

/**
 * Preserves callback order at the runtime boundary.
 *
 * Every submitted operation starts only after the previous operation finishes. Awaiting a queued
 * clear therefore creates a real barrier: work accepted before the clear cannot run after it.
 */
internal class SmartComposeRouteEventQueue(
    scope: CoroutineScope,
    private val onFailure: (Throwable) -> Unit,
) {
    private val operations = Channel<QueuedOperation>(Channel.UNLIMITED)

    init {
        scope.launch {
            for (operation in operations) operation.run()
        }.invokeOnCompletion { cause ->
            operations.close(cause)
        }
    }

    fun <T> enqueue(operation: suspend () -> T): Deferred<T> {
        val completion = CompletableDeferred<T>()
        val queued = QueuedOperation {
            try {
                completion.complete(operation())
            } catch (cancellation: CancellationException) {
                completion.cancel(cancellation)
                throw cancellation
            } catch (failure: Throwable) {
                runCatching { onFailure(failure) }
                completion.completeExceptionally(failure)
            }
        }
        val result = operations.trySend(queued)
        if (result.isFailure) {
            completion.completeExceptionally(
                result.exceptionOrNull() ?: IllegalStateException("Route event queue is closed"),
            )
        }
        return completion
    }

    suspend fun <T> enqueueAndAwait(operation: suspend () -> T): T = enqueue(operation).await()

    private fun interface QueuedOperation {
        suspend fun run()
    }
}
