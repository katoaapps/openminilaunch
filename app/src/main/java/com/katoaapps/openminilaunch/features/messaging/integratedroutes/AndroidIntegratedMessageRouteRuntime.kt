package com.katoaapps.openminilaunch.features.messaging.integratedroutes

import android.app.Notification
import android.app.RemoteInput
import android.content.Context
import android.service.notification.StatusBarNotification
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Process-owned ingestion runtime. It learns executable routes without mutating Conversations UI.
 */
internal class AndroidIntegratedMessageRouteRuntime private constructor(
    private val extractor: AndroidIntegratedMessageRouteNotificationExtractor,
    private val writer: IntegratedMessageRouteWriter<Notification.Action, RemoteInput>,
    private val scope: CoroutineScope,
) {
    private val operationMutex = Mutex()
    private val observations = linkedMapOf<ObservationToken, HandleReference>()

    fun notificationPosted(sbn: StatusBarNotification) {
        scope.launch {
            operationMutex.withLock {
                ingest(sbn, IntegratedMessageRouteObservationSource.LIVE)
            }
        }
    }

    fun notificationRemoved(sbn: StatusBarNotification) {
        scope.launch {
            operationMutex.withLock {
                val reference = observations.remove(ObservationToken(sbn.key, sbn.postTime))
                    ?: return@withLock
                writer.notificationRemoved(
                    key = reference.key,
                    sourceNotificationKey = sbn.key,
                    generation = reference.generation,
                )
            }
        }
    }

    /**
     * Re-arms routes from already-authorized listener state. Active wins over snoozed for a key,
     * then the newest observation wins. No visible feed or attention state is touched.
     */
    fun prime(
        active: List<StatusBarNotification>,
        snoozed: List<StatusBarNotification>,
    ) {
        scope.launch {
            operationMutex.withLock {
                val extractionResults = buildList {
                    active.forEach { sbn ->
                        extractor.extract(
                            sbn,
                            IntegratedMessageRouteObservationSource.ACTIVE_PRIMER,
                        )?.let { add(sbn to it) }
                    }
                    snoozed.forEach { sbn ->
                        extractor.extract(
                            sbn,
                            IntegratedMessageRouteObservationSource.SNOOZED_PRIMER,
                        )?.let { add(sbn to it) }
                    }
                }
                val qualified = extractionResults.mapNotNull { (sbn, result) ->
                    val candidate = (result as? IntegratedMessageRouteExtractionResult.Qualified)
                        ?.candidate
                        ?: return@mapNotNull null
                    PrimerCandidate(sbn, candidate)
                }
                val selected = qualified.groupBy { it.candidate.key }.values.map { matches ->
                    matches.maxWith(
                        compareBy<PrimerCandidate> { it.candidate.observationSource.priority }
                            .thenBy { it.candidate.observedAtEpochMillis },
                    )
                }
                val outcomes = selected.map { selection ->
                    selection to ingestQualified(selection.sbn, selection.candidate)
                }
                val learned = outcomes.filter { (_, result) ->
                    result is IntegratedMessageRouteWriteResult.Learned
                }
                val armedActive = learned.count { (selection, _) ->
                    selection.candidate.observationSource ==
                        IntegratedMessageRouteObservationSource.ACTIVE_PRIMER
                }
                val armedSnoozed = learned.count { (selection, _) ->
                    selection.candidate.observationSource ==
                        IntegratedMessageRouteObservationSource.SNOOZED_PRIMER
                }
                val refreshed = learned.count { (_, result) ->
                    result is IntegratedMessageRouteWriteResult.Learned && !result.created
                }
                val failed = outcomes.count { (_, result) ->
                    result is IntegratedMessageRouteWriteResult.Rejected ||
                        result is IntegratedMessageRouteWriteResult.LearnedWithoutHandle ||
                        result is IntegratedMessageRouteWriteResult.Learned &&
                        result.availability.durability == IntegratedMessageRouteDurability.VOLATILE
                }
                Log.d(
                    LOG_TAG,
                    "Route primer scanned=${active.size + snoozed.size} " +
                        "integratedCandidates=${extractionResults.size} " +
                        "unsupported=${active.size + snoozed.size - extractionResults.size} " +
                        "rejected=${extractionResults.size - qualified.size} " +
                        "armedActive=$armedActive " +
                        "armedSnoozed=$armedSnoozed " +
                        "refreshed=$refreshed " +
                        "failed=$failed",
                )
            }
        }
    }

    private suspend fun ingest(
        sbn: StatusBarNotification,
        source: IntegratedMessageRouteObservationSource,
    ) {
        when (val result = extractor.extract(sbn, source)) {
            is IntegratedMessageRouteExtractionResult.Qualified ->
                ingestQualified(sbn, result.candidate)
            is IntegratedMessageRouteExtractionResult.Rejected, null -> Unit
        }
    }

    private suspend fun ingestQualified(
        sbn: StatusBarNotification,
        candidate: IntegratedMessageRouteWriteCandidate<Notification.Action, RemoteInput>,
    ): IntegratedMessageRouteWriteResult {
        val result = writer.ingest(candidate)
        if (result !is IntegratedMessageRouteWriteResult.Learned) return result
        observations[ObservationToken(sbn.key, sbn.postTime)] = HandleReference(
            key = candidate.key,
            generation = result.generation,
        )
        while (observations.size > MAXIMUM_OBSERVATION_TOKENS) {
            observations.remove(observations.keys.first())
        }
        return result
    }

    private data class ObservationToken(
        val notificationKey: String,
        val postedAtEpochMillis: Long,
    )

    private data class HandleReference(
        val key: IntegratedMessageRouteKey,
        val generation: Long,
    )

    private data class PrimerCandidate(
        val sbn: StatusBarNotification,
        val candidate: IntegratedMessageRouteWriteCandidate<Notification.Action, RemoteInput>,
    )

    companion object {
        private const val LOG_TAG = "IntegratedMsgRoutes"
        private const val MAXIMUM_OBSERVATION_TOKENS = 128

        fun create(context: Context, scope: CoroutineScope): AndroidIntegratedMessageRouteRuntime {
            val storage = AndroidIntegratedMessageRouteStorage.create(context)
            val vault = IntegratedMessageRouteHandleVault<Notification.Action, RemoteInput>()
            return AndroidIntegratedMessageRouteRuntime(
                extractor = AndroidIntegratedMessageRouteNotificationExtractor(
                    context = context,
                    identityFingerprinter = storage.identityFingerprinter(),
                    endpointFingerprinter = storage.endpointFingerprinter(),
                ),
                writer = IntegratedMessageRouteWriter(storage.ledger, vault),
                scope = scope,
            )
        }
    }
}
