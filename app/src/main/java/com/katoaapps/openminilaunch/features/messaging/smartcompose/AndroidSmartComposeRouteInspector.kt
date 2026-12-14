package com.katoaapps.openminilaunch.features.messaging.smartcompose

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.core.content.ContextCompat

/**
 * Builds read-only descriptions of saved routes for Manage Data.
 *
 * Contact queries and package-label lookups intentionally stay outside the route runtime's writer
 * lock: Settings inspection must not delay notification ingestion or message dispatch.
 */
internal class AndroidSmartComposeRouteInspector(
    context: Context,
    private val identityFingerprinter: SmartComposeRouteIdentityFingerprinter,
    private val phoneCanonicalizer: PhoneAddressCanonicalizer,
    private val personalUserSerial: Long,
    private val preferredPhoneRegion: () -> String?,
) {
    private val appContext = context.applicationContext

    fun summaries(
        records: List<SmartComposeRouteRecord>,
        executableRouteIds: Set<SmartComposeRouteId>,
    ): List<SmartComposeStoredRouteSummary> {
        val contactNames = contactNamesByRouteIdentity()
        return records
            .sortedByDescending(SmartComposeRouteRecord::lastObservedEpochMillis)
            .map { record ->
                val matchingNames = buildSet {
                    contactNames.byRecipientFingerprint[record.key.minkRecipientFingerprint]
                        ?.let(::addAll)
                    record.key.endpointFingerprint
                        ?.let(contactNames.byEndpointFingerprint::get)
                        ?.let(::addAll)
                }
                SmartComposeStoredRouteSummary(
                    androidContactName = matchingNames.singleOrNull(),
                    providerLabels = record.presentation.labels(),
                    providerLabel = providerLabel(record.key.packageName),
                    packageName = record.key.packageName,
                    isWorkProfile = record.key.userSerial != personalUserSerial,
                    lastObservedEpochMillis = record.lastObservedEpochMillis,
                    executable = record.routeId in executableRouteIds,
                    valid = record.status == SmartComposeRouteRecordStatus.KNOWN,
                )
            }
    }

    private fun contactNamesByRouteIdentity(): ContactNamesByRouteIdentity {
        if (
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.READ_CONTACTS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return ContactNamesByRouteIdentity.Empty
        }
        val byRecipient = mutableMapOf<String, MutableSet<String>>()
        val byEndpoint = mutableMapOf<String, MutableSet<String>>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY,
        )
        val phoneRegion = preferredPhoneRegion()
        runCatching {
            appContext.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                null,
            )?.use { cursor ->
                val nameIndex = cursor.getColumnIndexOrThrow(projection[0])
                val numberIndex = cursor.getColumnIndexOrThrow(projection[1])
                val lookupIndex = cursor.getColumnIndexOrThrow(projection[2])
                while (cursor.moveToNext()) {
                    val name = cursor.getString(nameIndex)?.trim()?.takeIf(String::isNotEmpty)
                        ?: continue
                    val lookupKey = cursor.getString(lookupIndex)?.trim()?.takeIf(String::isNotEmpty)
                    val canonical = cursor.getString(numberIndex)
                        ?.let { phoneCanonicalizer.canonicalize(it, phoneRegion) }
                    recipientFingerprints(
                        lookupKey,
                        canonical?.endpointFingerprint,
                    ).forEach { fingerprint ->
                        byRecipient.getOrPut(fingerprint, ::linkedSetOf).add(name)
                    }
                    canonical?.endpointFingerprint?.let { fingerprint ->
                        byEndpoint.getOrPut(fingerprint, ::linkedSetOf).add(name)
                    }
                }
            }
        }
        return ContactNamesByRouteIdentity(byRecipient, byEndpoint)
    }

    private fun recipientFingerprints(
        contactLookupKey: String?,
        endpointFingerprint: String?,
    ): Set<String> = buildSet {
        contactLookupKey
            ?.trim()
            ?.takeIf(String::isNotEmpty)
            ?.let { lookupKey -> add(fingerprintRecipient("contact:$lookupKey")) }
        endpointFingerprint?.let { fingerprint ->
            add(fingerprintRecipient("endpoint:$fingerprint"))
        }
    }

    private fun fingerprintRecipient(identity: String): String =
        identityFingerprinter.fingerprint(
            SmartComposeRouteFingerprintPurpose.MINK_RECIPIENT,
            identity,
        )

    @Suppress("DEPRECATION")
    private fun providerLabel(packageName: String): String = runCatching {
        val application = appContext.packageManager.getApplicationInfo(packageName, 0)
        appContext.packageManager.getApplicationLabel(application).toString()
    }.getOrDefault(packageName)

    private data class ContactNamesByRouteIdentity(
        val byRecipientFingerprint: Map<String, Set<String>>,
        val byEndpointFingerprint: Map<String, Set<String>>,
    ) {
        companion object {
            val Empty = ContactNamesByRouteIdentity(emptyMap(), emptyMap())
        }
    }
}

internal data class SmartComposeStoredRouteSummary(
    val androidContactName: String?,
    val providerLabels: List<String>,
    val providerLabel: String,
    val packageName: String,
    val isWorkProfile: Boolean,
    val lastObservedEpochMillis: Long,
    val executable: Boolean,
    val valid: Boolean,
)
