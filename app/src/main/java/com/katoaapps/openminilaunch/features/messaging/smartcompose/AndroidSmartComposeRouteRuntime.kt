package com.katoaapps.openminilaunch.features.messaging.smartcompose

import android.app.Notification
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Process
import android.os.UserManager
import android.provider.Telephony
import android.service.notification.StatusBarNotification
import android.telephony.TelephonyManager
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import com.katoaapps.openminilaunch.features.contacts.FavoriteContactRouteStore
import com.katoaapps.openminilaunch.features.messaging.MessagingProviderCatalog
import com.katoaapps.openminilaunch.model.LauncherShortcutTarget
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Process-owned ingestion runtime. It learns executable routes without mutating the Messages tab.
 */
internal class AndroidSmartComposeRouteRuntime private constructor(
    private val appContext: Context,
    private val extractor: AndroidSmartComposeRouteNotificationExtractor,
    private val writer: SmartComposeRouteWriter<Notification.Action, RemoteInput>,
    private val routeMaintenance: SmartComposeRouteMaintenance<Notification.Action, RemoteInput>,
    private val identityFingerprinter: SmartComposeRouteIdentityFingerprinter,
    private val phoneCanonicalizer: PhoneAddressCanonicalizer,
    scope: CoroutineScope,
) {
    private val operationMutex = Mutex()
    private val eventQueue = SmartComposeRouteEventQueue(scope) { failure ->
        Log.e(LOG_TAG, "Ordered route event failed", failure)
    }
    @Volatile private var primerJob: Job? = null
    private val observations = linkedMapOf<ObservationToken, HandleReference>()
    private val userManager = appContext.getSystemService(UserManager::class.java)
    private val telephonyManager = appContext.getSystemService(TelephonyManager::class.java)
    private val personalUserSerial = userManager
        ?.getSerialNumberForUser(Process.myUserHandle())
        ?.takeIf { it >= 0L }
        ?: 0L
    private val dispatcher = SmartComposeRouteDispatcher(writer, ::handoff)
    private val routeInspector = AndroidSmartComposeRouteInspector(
        context = appContext,
        identityFingerprinter = identityFingerprinter,
        phoneCanonicalizer = phoneCanonicalizer,
        personalUserSerial = personalUserSerial,
        preferredPhoneRegion = ::preferredPhoneRegion,
    )

    fun hasNotificationAccess(): Boolean =
        appContext.packageName in NotificationManagerCompat.getEnabledListenerPackages(appContext)

    fun preferenceForPackage(packageName: String): SmartComposeRoutePreference =
        if (packageName == Telephony.Sms.getDefaultSmsPackage(appContext)) {
            SmartComposeRoutePreference.SystemMessages
        } else {
            SmartComposeRoutePreference.fromLegacyPackage(packageName)
        }

    fun preferenceForConversation(
        shortcut: LauncherShortcutTarget,
    ): SmartComposeRoutePreference? {
        val integrationId = integrationId(shortcut.packageName) ?: return null
        return SmartComposeRoutePreference.Integration(
            SmartComposeRoutePreferenceTarget.fromConversationShortcut(
                integrationId = integrationId,
                shortcut = shortcut,
                identityFingerprinter = identityFingerprinter,
            ),
        )
    }

    /**
     * Returns provider notification evidence for a shortcut without guessing from its title.
     * Conflicting evidence is treated as a group so it can never be attached to an Android person.
     */
    suspend fun knownConversationGroupStatus(shortcut: LauncherShortcutTarget): Boolean? {
        val target = (preferenceForConversation(shortcut) as? SmartComposeRoutePreference.Integration)
            ?.target
            ?: return null
        awaitCurrentPrimer()
        return operationMutex.withLock {
            val groupStates = writer.savedRouteRecords()
                .asSequence()
                .filter { record -> target.matches(record.key) }
                .mapNotNull { record -> record.presentation.isGroupConversation }
                .toSet()
            when {
                true in groupStates -> true
                false in groupStates -> false
                else -> null
            }
        }
    }

    suspend fun resolveAddress(
        preference: SmartComposeRoutePreference,
        rawAddress: String,
        contactLookupKey: String?,
    ): SmartComposeRouteResolution {
        awaitCurrentPrimer()
        return operationMutex.withLock {
            val canonical = phoneCanonicalizer.canonicalize(rawAddress, preferredPhoneRegion())
            val fingerprints = recipientFingerprints(
                contactLookupKey,
                canonical?.endpointFingerprint,
            )
            val records = writer.savedRouteRecords()
            val handles = writer.handleSnapshots()
            val resolution = sanitizeChoices(SmartComposeRouteResolver.resolve(
                preference = preference,
                recipient = SmartComposeRouteRecipientSelector(
                    minkRecipientFingerprints = fingerprints,
                    endpointFingerprint = canonical?.endpointFingerprint,
                    explicitConversationTarget = preference.exactConversationTarget(),
                ),
                records = records,
                handles = handles,
            ))
            Log.d(
                LOG_TAG,
                "Address resolve provider=${preference.diagnosticProviderLabel()} " +
                    "contactLookup=${contactLookupKey != null} endpoint=${canonical != null} " +
                    "savedRoutes=${records.size} executableHandles=${handles.size} " +
                    "outcome=${resolution.diagnosticLabel()}",
            )
            resolution
        }
    }

    /**
     * Preserves all exact saved routes for an Android contact before provider policy is applied.
     * Phase 6 uses this set to put notification-backed choices ahead of ordinary app drafts.
     */
    suspend fun discoverAddressRoutes(
        rawAddress: String,
        contactLookupKey: String?,
    ): List<SmartComposeRouteDiscovery> {
        awaitCurrentPrimer()
        return operationMutex.withLock {
            val canonical = phoneCanonicalizer.canonicalize(rawAddress, preferredPhoneRegion())
            SmartComposeRouteResolver.discover(
                recipient = SmartComposeRouteRecipientSelector(
                    minkRecipientFingerprints = recipientFingerprints(
                        contactLookupKey,
                        canonical?.endpointFingerprint,
                    ),
                    endpointFingerprint = canonical?.endpointFingerprint,
                ),
                records = writer.savedRouteRecords(),
                handles = writer.handleSnapshots(),
            )
        }
    }

    suspend fun resolveConversation(
        shortcut: LauncherShortcutTarget,
    ): SmartComposeRouteResolution {
        awaitCurrentPrimer()
        return operationMutex.withLock {
            val preference = preferenceForConversation(shortcut)
                ?: return@withLock SmartComposeRouteResolution.NoSavedRoute
            val records = writer.savedRouteRecords()
            val handles = writer.handleSnapshots()
            val resolution = sanitizeChoices(SmartComposeRouteResolver.resolve(
                preference = preference,
                recipient = SmartComposeRouteRecipientSelector(
                    explicitConversationTarget = preference.exactConversationTarget(),
                ),
                records = records,
                handles = handles,
            ))
            Log.d(
                LOG_TAG,
                "Conversation resolve provider=${preference.diagnosticProviderLabel()} " +
                    "profile=${if (shortcut.isWorkProfile) "work" else "personal"} " +
                    "savedRoutes=${records.size} executableHandles=${handles.size} " +
                    "outcome=${resolution.diagnosticLabel()}",
            )
            resolution
        }
    }

    suspend fun dispatch(
        token: SmartComposeDispatchToken,
        candidate: SmartComposeRouteCandidate,
        body: String,
    ): SmartComposeRouteDispatchResult = dispatcher.dispatch(token, candidate, body)

    /** User-confirmed reset of Smart Compose knowledge; contacts and messages are untouched. */
    suspend fun clearLocalData(): SmartComposeRouteLedgerMutationResult =
        eventQueue.enqueueAndAwait {
            operationMutex.withLock {
                observations.clear()
                writer.clearLocalData()
            }
        }

    private fun logMaintenanceResult(result: SmartComposeRouteMaintenanceRunResult) {
        when (result) {
            is SmartComposeRouteMaintenanceRunResult.Completed -> when (
                val mutation = result.mutation
            ) {
                is SmartComposeRouteLedgerMutationResult.Persisted -> Log.d(
                    LOG_TAG,
                    "Route maintenance removed=${mutation.changedCount}",
                )
                is SmartComposeRouteLedgerMutationResult.Failed -> Log.w(
                    LOG_TAG,
                    "Route maintenance unavailable failure=${mutation.failure}",
                )
            }
            SmartComposeRouteMaintenanceRunResult.ProtectionUnavailable -> Log.w(
                LOG_TAG,
                "Route maintenance skipped because Favorite routes were unavailable",
            )
        }
    }

    /**
     * Read-only inspection metadata. Android Contacts names are resolved in memory; provider-owned
     * route labels come from the encrypted ledger and remain presentation-only.
     */
    suspend fun storedRouteSummaries(): List<SmartComposeStoredRouteSummary> {
        awaitCurrentPrimer()
        val snapshot = operationMutex.withLock {
            StoredRouteSnapshot(
                records = writer.savedRouteRecords(),
                executableRouteIds = writer.handleSnapshots()
                    .mapTo(mutableSetOf(), SmartComposeRouteHandleSnapshot<*, *>::routeId),
            )
        }
        return routeInspector.summaries(snapshot.records, snapshot.executableRouteIds)
    }

    fun isWorkProfile(candidate: SmartComposeRouteCandidate): Boolean =
        candidate.key.userSerial != personalUserSerial

    /** Same-profile routes are eligible only when provider-owned labels distinguish every choice. */
    private fun sanitizeChoices(
        resolution: SmartComposeRouteResolution,
    ): SmartComposeRouteResolution {
        val choices = (resolution as? SmartComposeRouteResolution.NeedsExactRouteChoice)
            ?: return resolution
        val visuallyDistinct = choices.candidates
            .visuallyDistinguishableChoices()
            .size == choices.candidates.size
        return if (visuallyDistinct) {
            resolution
        } else {
            SmartComposeRouteResolution.IndistinguishableRoutes(choices.candidates)
        }
    }

    fun notificationPosted(sbn: StatusBarNotification) {
        eventQueue.enqueue {
            operationMutex.withLock {
                ingest(sbn, SmartComposeRouteObservationSource.LIVE)
            }
        }
    }

    fun notificationRemoved(sbn: StatusBarNotification) {
        eventQueue.enqueue {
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
        primerJob = eventQueue.enqueue {
            operationMutex.withLock {
                logMaintenanceResult(routeMaintenance.runRetention())
                val extractionResults = buildList {
                    active.forEach { sbn ->
                        extractor.extract(
                            sbn,
                            SmartComposeRouteObservationSource.ACTIVE_PRIMER,
                        )?.let { add(sbn to it) }
                    }
                    snoozed.forEach { sbn ->
                        extractor.extract(
                            sbn,
                            SmartComposeRouteObservationSource.SNOOZED_PRIMER,
                        )?.let { add(sbn to it) }
                    }
                }
                val qualified = extractionResults.mapNotNull { (sbn, result) ->
                    val candidate = (result as? SmartComposeRouteExtractionResult.Qualified)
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
                    result is SmartComposeRouteWriteResult.Learned
                }
                val armedActive = learned.count { (selection, _) ->
                    selection.candidate.observationSource ==
                        SmartComposeRouteObservationSource.ACTIVE_PRIMER
                }
                val armedSnoozed = learned.count { (selection, _) ->
                    selection.candidate.observationSource ==
                        SmartComposeRouteObservationSource.SNOOZED_PRIMER
                }
                val refreshed = learned.count { (_, result) ->
                    result is SmartComposeRouteWriteResult.Learned && !result.created
                }
                val failed = outcomes.count { (_, result) ->
                    result is SmartComposeRouteWriteResult.Rejected ||
                        result is SmartComposeRouteWriteResult.LearnedWithoutHandle ||
                        result is SmartComposeRouteWriteResult.Learned &&
                        result.availability.durability == SmartComposeRouteDurability.VOLATILE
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

    /** Resolution waits for the latest reconnect snapshot instead of racing an empty vault. */
    private suspend fun awaitCurrentPrimer() {
        primerJob?.join()
    }

    private suspend fun ingest(
        sbn: StatusBarNotification,
        source: SmartComposeRouteObservationSource,
    ) {
        when (val result = extractor.extract(sbn, source)) {
            is SmartComposeRouteExtractionResult.Qualified ->
                ingestQualified(sbn, result.candidate)
            is SmartComposeRouteExtractionResult.Rejected, null -> Unit
        }
    }

    private suspend fun ingestQualified(
        sbn: StatusBarNotification,
        candidate: SmartComposeRouteWriteCandidate<Notification.Action, RemoteInput>,
    ): SmartComposeRouteWriteResult {
        when (val capacity = routeMaintenance.prepareForIngest(candidate)) {
            SmartComposeRouteCapacityResult.ProtectedCapacityExhausted -> {
                Log.w(LOG_TAG, "Route maintenance could not free protected capacity")
                return SmartComposeRouteWriteResult.Rejected(
                    SmartComposeRouteRejectionReason.CAPACITY_REJECTED,
                )
            }
            SmartComposeRouteCapacityResult.ProtectionUnavailable -> Unit
            is SmartComposeRouteCapacityResult.CandidateRejected -> {
                return SmartComposeRouteWriteResult.Rejected(capacity.reason)
            }
            is SmartComposeRouteCapacityResult.Ready -> {
                if (capacity.evictedRouteId != null) {
                    Log.d(LOG_TAG, "Route maintenance freed one capacity slot")
                }
            }
            is SmartComposeRouteCapacityResult.StorageUnavailable -> Unit
        }
        val result = writer.ingest(candidate)
        if (result !is SmartComposeRouteWriteResult.Learned) return result
        observations[ObservationToken(sbn.key, sbn.postTime)] = HandleReference(
            key = candidate.key,
            generation = result.generation,
        )
        while (observations.size > MAXIMUM_OBSERVATION_TOKENS) {
            observations.remove(observations.keys.first())
        }
        return result
    }

    private fun handoff(
        snapshot: SmartComposeRouteHandleSnapshot<Notification.Action, RemoteInput>,
        body: String,
    ) {
        val results = Bundle().apply {
            snapshot.freeFormInputs.forEach { input -> putCharSequence(input.resultKey, body) }
        }
        val fillInIntent = Intent()
        RemoteInput.addResultsToIntent(
            snapshot.freeFormInputs.toTypedArray(),
            fillInIntent,
            results,
        )
        snapshot.replyAction.actionIntent.send(appContext, 0, fillInIntent)
    }

    private fun integrationId(packageName: String): String? =
        if (packageName == Telephony.Sms.getDefaultSmsPackage(appContext)) {
            MessagingProviderCatalog.SYSTEM_DEFAULT_PROVIDER_ID
        } else {
            MessagingProviderCatalog.providerForPackage(packageName)?.id
        }

    private fun preferredPhoneRegion(): String? = preferredPhoneRegion(
        networkCountryIso = runCatching { telephonyManager?.networkCountryIso }.getOrNull(),
        simCountryIso = runCatching { telephonyManager?.simCountryIso }.getOrNull(),
        localeCountry = Locale.getDefault().country,
    )

    private fun recipientFingerprints(
        contactLookupKey: String?,
        endpointFingerprint: String?,
    ): Set<String> = buildSet {
        contactLookupKey
            ?.trim()
            ?.takeIf(String::isNotEmpty)
            ?.let { lookupKey ->
                add(fingerprintRecipient("contact:$lookupKey"))
            }
        endpointFingerprint?.let { fingerprint ->
            add(fingerprintRecipient("endpoint:$fingerprint"))
        }
    }

    private fun fingerprintRecipient(identity: String): String =
        identityFingerprinter.fingerprint(
            SmartComposeRouteFingerprintPurpose.MINK_RECIPIENT,
            identity,
        )

    private data class ObservationToken(
        val notificationKey: String,
        val postedAtEpochMillis: Long,
    )

    private data class HandleReference(
        val key: SmartComposeRouteKey,
        val generation: Long,
    )

    private data class PrimerCandidate(
        val sbn: StatusBarNotification,
        val candidate: SmartComposeRouteWriteCandidate<Notification.Action, RemoteInput>,
    )

    private data class StoredRouteSnapshot(
        val records: List<SmartComposeRouteRecord>,
        val executableRouteIds: Set<SmartComposeRouteId>,
    )

    companion object {
        private const val LOG_TAG = "SmartCompose"
        private const val MAXIMUM_OBSERVATION_TOKENS = 128

        fun create(context: Context, scope: CoroutineScope): AndroidSmartComposeRouteRuntime {
            val appContext = context.applicationContext
            val storage = AndroidSmartComposeRouteStorage.create(appContext)
            val vault = SmartComposeRouteHandleVault<Notification.Action, RemoteInput>()
            val writer = SmartComposeRouteWriter(storage.ledger, vault)
            val identityFingerprinter = storage.identityFingerprinter()
            val endpointFingerprinter = storage.endpointFingerprinter()
            val favoriteRoutes = FavoriteContactRouteStore(appContext)
            return AndroidSmartComposeRouteRuntime(
                appContext = appContext,
                extractor = AndroidSmartComposeRouteNotificationExtractor(
                    context = appContext,
                    identityFingerprinter = identityFingerprinter,
                    endpointFingerprinter = endpointFingerprinter,
                ),
                writer = writer,
                routeMaintenance = SmartComposeRouteMaintenance(
                    writer = writer,
                    protectionSource = SmartComposeRouteProtectionSource {
                        favoriteRoutes.smartComposeRouteProtection()
                    },
                ),
                identityFingerprinter = identityFingerprinter,
                phoneCanonicalizer = PhoneAddressCanonicalizer(
                    formatter = AndroidE164PhoneFormatter,
                    fingerprinter = endpointFingerprinter,
                ),
                scope = scope,
            )
        }
    }
}

private fun SmartComposeRoutePreference.exactConversationTarget():
    SmartComposeRoutePreferenceTarget? =
    (this as? SmartComposeRoutePreference.Integration)
        ?.target
        ?.takeIf(SmartComposeRoutePreferenceTarget::isExactConversation)

private fun SmartComposeRoutePreference.diagnosticProviderLabel(): String = when (this) {
    SmartComposeRoutePreference.Inherit -> "inherit"
    SmartComposeRoutePreference.SystemMessages -> "system-messages"
    is SmartComposeRoutePreference.Integration -> target.packageName
}

private fun SmartComposeRouteResolution.diagnosticLabel(): String = when (this) {
    is SmartComposeRouteResolution.Ready -> "ready"
    is SmartComposeRouteResolution.NeedsExactRouteChoice -> "needs-choice"
    SmartComposeRouteResolution.NoSavedRoute -> "no-saved-route"
    is SmartComposeRouteResolution.SavedRouteUnavailable -> "saved-route-unavailable"
    is SmartComposeRouteResolution.IndistinguishableRoutes -> "indistinguishable-routes"
    SmartComposeRouteResolution.InvalidRecipient -> "invalid-recipient"
}

private suspend fun <Action : Any, Input : Any>
    SmartComposeRouteWriter<Action, Input>.savedRouteRecords(): List<SmartComposeRouteRecord> =
    when (val result = routeRecords()) {
        is SmartComposeRouteLedgerLoadResult.Loaded -> result.records
        is SmartComposeRouteLedgerLoadResult.Unavailable -> emptyList()
    }
