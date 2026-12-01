package com.katoaapps.openminilaunch.features.messaging.integratedroutes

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
import com.katoaapps.openminilaunch.features.messaging.MessagingProviderCatalog
import com.katoaapps.openminilaunch.model.LauncherShortcutTarget
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Process-owned ingestion runtime. It learns executable routes without mutating Conversations UI.
 */
internal class AndroidIntegratedMessageRouteRuntime private constructor(
    private val appContext: Context,
    private val extractor: AndroidIntegratedMessageRouteNotificationExtractor,
    private val writer: IntegratedMessageRouteWriter<Notification.Action, RemoteInput>,
    private val identityFingerprinter: IntegratedMessageRouteIdentityFingerprinter,
    private val phoneCanonicalizer: PhoneAddressCanonicalizer,
    private val scope: CoroutineScope,
) {
    private val operationMutex = Mutex()
    private val observations = linkedMapOf<ObservationToken, HandleReference>()
    private val userManager = appContext.getSystemService(UserManager::class.java)
    private val telephonyManager = appContext.getSystemService(TelephonyManager::class.java)
    private val personalUserSerial = userManager
        ?.getSerialNumberForUser(Process.myUserHandle())
        ?.takeIf { it >= 0L }
        ?: 0L
    private val dispatcher = IntegratedMessageRouteDispatcher(writer, ::handoff)

    fun hasNotificationAccess(): Boolean =
        appContext.packageName in NotificationManagerCompat.getEnabledListenerPackages(appContext)

    fun preferenceForPackage(packageName: String): IntegratedMessageRoutePreference =
        if (packageName == Telephony.Sms.getDefaultSmsPackage(appContext)) {
            IntegratedMessageRoutePreference.SystemMessages
        } else {
            IntegratedMessageRoutePreference.fromLegacyPackage(packageName)
        }

    fun preferenceForConversation(
        shortcut: LauncherShortcutTarget,
    ): IntegratedMessageRoutePreference? {
        val integrationId = integrationId(shortcut.packageName) ?: return null
        return IntegratedMessageRoutePreference.Integration(
            IntegratedMessageRoutePreferenceTarget.fromConversationShortcut(
                integrationId = integrationId,
                shortcut = shortcut,
                kind = IntegratedMessageRouteKind.DIRECT,
                identityFingerprinter = identityFingerprinter,
            ),
        )
    }

    suspend fun resolveAddress(
        preference: IntegratedMessageRoutePreference,
        rawAddress: String,
        contactLookupKey: String?,
    ): IntegratedMessageRouteResolution = operationMutex.withLock {
        val canonical = phoneCanonicalizer.canonicalize(rawAddress, preferredPhoneRegion())
        val fingerprints = recipientFingerprints(contactLookupKey, canonical?.endpointFingerprint)
        sanitizeChoices(IntegratedMessageRouteResolver.resolve(
            preference = preference,
            recipient = IntegratedMessageRouteRecipientSelector(
                minkRecipientFingerprints = fingerprints,
                endpointFingerprint = canonical?.endpointFingerprint,
                explicitConversationTarget = preference.exactConversationTarget(),
            ),
            handles = writer.handleSnapshots(),
        ))
    }

    suspend fun resolveConversation(
        shortcut: LauncherShortcutTarget,
    ): IntegratedMessageRouteResolution = operationMutex.withLock {
        val preference = preferenceForConversation(shortcut)
            ?: return@withLock IntegratedMessageRouteResolution.RouteUnarmed
        sanitizeChoices(IntegratedMessageRouteResolver.resolve(
            preference = preference,
            recipient = IntegratedMessageRouteRecipientSelector(
                explicitConversationTarget = preference.exactConversationTarget(),
            ),
            handles = writer.handleSnapshots(),
        ))
    }

    suspend fun dispatch(
        token: IntegratedMessageComposeToken,
        candidate: IntegratedMessageRouteCandidate,
        body: String,
    ): IntegratedMessageRouteDispatchResult = dispatcher.dispatch(token, candidate, body)

    fun isWorkProfile(candidate: IntegratedMessageRouteCandidate): Boolean =
        candidate.key.userSerial != personalUserSerial

    /** Multiple routes in one app/profile are not visually distinguishable with safe metadata. */
    private fun sanitizeChoices(
        resolution: IntegratedMessageRouteResolution,
    ): IntegratedMessageRouteResolution {
        val choices = (resolution as? IntegratedMessageRouteResolution.NeedsExactRouteChoice)
            ?: return resolution
        val visibleIdentities = choices.candidates.map { candidate ->
            candidate.key.packageName to candidate.key.userSerial
        }
        return if (visibleIdentities.distinct().size == visibleIdentities.size) {
            resolution
        } else {
            IntegratedMessageRouteResolution.RouteUnarmed
        }
    }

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

    private fun handoff(
        snapshot: IntegratedMessageRouteHandleSnapshot<Notification.Action, RemoteInput>,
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
            IntegratedMessageRouteFingerprintPurpose.MINK_RECIPIENT,
            identity,
        )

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
            val identityFingerprinter = storage.identityFingerprinter()
            val endpointFingerprinter = storage.endpointFingerprinter()
            return AndroidIntegratedMessageRouteRuntime(
                appContext = context.applicationContext,
                extractor = AndroidIntegratedMessageRouteNotificationExtractor(
                    context = context,
                    identityFingerprinter = identityFingerprinter,
                    endpointFingerprinter = endpointFingerprinter,
                ),
                writer = IntegratedMessageRouteWriter(storage.ledger, vault),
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

private fun IntegratedMessageRoutePreference.exactConversationTarget():
    IntegratedMessageRoutePreferenceTarget? =
    (this as? IntegratedMessageRoutePreference.Integration)
        ?.target
        ?.takeIf(IntegratedMessageRoutePreferenceTarget::isExactConversation)
