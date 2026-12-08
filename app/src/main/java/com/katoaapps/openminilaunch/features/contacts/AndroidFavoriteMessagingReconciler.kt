package com.katoaapps.openminilaunch.features.contacts

import android.content.Context
import android.provider.Telephony
import com.katoaapps.openminilaunch.features.apps.LauncherAppRepository
import com.katoaapps.openminilaunch.features.apps.LauncherShortcutRepository
import com.katoaapps.openminilaunch.features.messaging.MessagingProviderCatalog
import com.katoaapps.openminilaunch.features.messaging.smartcompose.AndroidSmartComposeRouteStorage
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreference
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreferenceTarget
import com.katoaapps.openminilaunch.model.FavoriteAndroidContact
import com.katoaapps.openminilaunch.model.FavoriteMessagingClient

/** Current Android-owned data needed to match an opaque messaging transfer. */
internal data class AndroidFavoriteMessagingContactSnapshot(
    val contactsByLookupKey: Map<String, FavoriteAndroidContact>,
    val candidatesByLookupKey: Map<String, List<AndroidFavoriteIdentityCandidate>>,
)

/** Coordinates delayed, exact-only restore of Android Favorite messaging choices. */
internal class AndroidFavoriteMessagingReconciler(
    private val routeStore: FavoriteContactRouteStore,
    private val pendingStore: AndroidFavoriteMessagingPendingStore,
    private val currentContacts: () -> AndroidFavoriteMessagingContactSnapshot,
    private val resolver: () -> PortableFavoriteMessagingResolver,
    private val reservedShortcutKeys: () -> Set<String>,
    private val personalUserSerial: () -> Long,
) {
    constructor(
        context: Context,
        routeStore: FavoriteContactRouteStore,
        integratedContactStore: FavoriteIntegratedContactStore,
    ) : this(
        routeStore = routeStore,
        pendingStore = AndroidFavoriteMessagingPendingStore(context.applicationContext),
        currentContacts = {
            FavoriteAndroidContactsRepository(context.applicationContext).use { repository ->
                AndroidFavoriteMessagingContactSnapshot(
                    contactsByLookupKey = repository.favorites().associateBy {
                        it.id.lookupKey
                    },
                    candidatesByLookupKey = repository.portableIdentityCandidates(),
                )
            }
        },
        resolver = { AndroidPortableFavoriteMessagingResolver(context.applicationContext) },
        reservedShortcutKeys = {
            integratedContactStore.contacts().conversationShortcutSelectionKeys()
        },
        personalUserSerial = {
            LauncherAppRepository.get(context.applicationContext).personalUserSerial()
        },
    )

    fun createTransfer(): AndroidFavoriteMessagingTransfer? {
        val routes = routeStore.androidMessagingRoutesForBackup()
        if (routes.isEmpty()) return null
        val snapshot = currentContacts()
        return AndroidFavoriteMessagingTransfers.create(
            routesByLookupKey = routes,
            contactsByLookupKey = snapshot.contactsByLookupKey,
            candidatesByLookupKey = snapshot.candidatesByLookupKey,
            personalUserSerial = personalUserSerial(),
        )
    }

    /** Save first because contacts, profiles, or app-published shortcuts may sync later. */
    @Synchronized
    fun restore(transfer: AndroidFavoriteMessagingTransfer?) {
        transfer?.takeIf(AndroidFavoriteMessagingTransfers::valid)?.let(pendingStore::add)
    }

    @Synchronized
    fun reconcilePending(
        snapshotOverride: AndroidFavoriteMessagingContactSnapshot? = null,
    ): Int {
        val pending = pendingStore.load()
        if (pending.isEmpty()) return 0
        val snapshot = snapshotOverride ?: currentContacts()
        if (snapshot.contactsByLookupKey.isEmpty() || snapshot.candidatesByLookupKey.isEmpty()) {
            return 0
        }
        val currentResolver = resolver()
        val reserved = reservedShortcutKeys()
        var resolvedCount = 0
        val remaining = buildList {
            pending.forEach { transfer ->
                val resolution = AndroidFavoriteMessagingTransfers.resolve(
                    transfer = transfer,
                    contactsByLookupKey = snapshot.contactsByLookupKey,
                    candidatesByLookupKey = snapshot.candidatesByLookupKey,
                    resolver = currentResolver,
                )
                val failedEntries = buildList {
                    resolution.matches.forEach { match ->
                        if (
                            routeStore.mergeImportedAndroidMessaging(
                                lookupKey = match.lookupKey,
                                imported = match.routes,
                                reservedShortcutKeys = reserved,
                            )
                        ) {
                            resolvedCount++
                        } else {
                            add(match.sourceEntry)
                        }
                    }
                }
                val remainingEntries = (resolution.unresolvedEntries + failedEntries).distinct()
                if (remainingEntries.isNotEmpty()) add(transfer.copy(entries = remainingEntries))
            }
        }
        pendingStore.replace(remaining)
        return resolvedCount
    }
}

/** Resolves portable app/profile descriptors against the device currently performing restore. */
internal class AndroidPortableFavoriteMessagingResolver(context: Context) :
    PortableFavoriteMessagingResolver {
    private val appContext = context.applicationContext
    private val appRepository = LauncherAppRepository.get(appContext)
    private val appTargets = appRepository.targets().filter { it.isAvailable }
    private val shortcutTargets = LauncherShortcutRepository.get(appContext).targets()
        .filter { it.isAvailable }
    private val identityFingerprinter = AndroidSmartComposeRouteStorage.create(appContext)
        .identityFingerprinter()
    private val defaultSmsPackage = Telephony.Sms.getDefaultSmsPackage(appContext)

    override fun resolveProvider(
        preference: PortableFavoriteProviderPreference,
    ): SmartComposeRoutePreference? {
        return when (preference) {
            PortableFavoriteProviderPreference.SystemMessages ->
                SmartComposeRoutePreference.SystemMessages
            is PortableFavoriteProviderPreference.Integration -> {
                if (!validProvider(preference.integrationId, preference.packageName)) return null
                if (appTargets.none { it.packageName == preference.packageName }) return null
                val serial = preference.workProfile?.let { workProfile ->
                    uniqueProfileSerial(preference.packageName, workProfile) ?: return null
                }
                SmartComposeRoutePreference.Integration(
                    SmartComposeRoutePreferenceTarget(
                        integrationId = preference.integrationId,
                        packageName = preference.packageName,
                        userSerial = serial,
                    ),
                )
            }
        }
    }

    override fun resolveClient(
        client: PortableFavoriteMessagingClient,
    ): FavoriteMessagingClient? {
        if (!validProvider(client.integrationId, client.packageName)) return null
        return when (client) {
            is PortableFavoriteMessagingClient.App -> {
                val serial = uniqueProfileSerial(client.packageName, client.workProfile)
                    ?: return null
                val target = appTargets.firstOrNull {
                    it.packageName == client.packageName && it.userSerial == serial
                } ?: return null
                FavoriteMessagingClient.App(
                    integrationId = client.integrationId,
                    packageName = client.packageName,
                    label = target.label,
                    userSerial = serial,
                    workProfile = target.isWorkProfile,
                )
            }
            is PortableFavoriteMessagingClient.Shortcut -> {
                val matches = shortcutTargets.filter { target ->
                    target.packageName == client.packageName &&
                        target.shortcutId == client.shortcutId &&
                        target.isWorkProfile == client.workProfile
                }
                val shortcut = matches.singleOrNull() ?: return null
                FavoriteMessagingClient.Shortcut(
                    packageName = shortcut.packageName,
                    shortcutId = shortcut.shortcutId,
                    userSerial = shortcut.userSerial,
                    workProfile = shortcut.isWorkProfile,
                    label = shortcut.label,
                    preferenceTarget = SmartComposeRoutePreferenceTarget.fromConversationShortcut(
                        integrationId = client.integrationId,
                        shortcut = shortcut,
                        identityFingerprinter = identityFingerprinter,
                    ),
                )
            }
        }
    }

    private fun uniqueProfileSerial(packageName: String, workProfile: Boolean): Long? =
        appTargets.asSequence()
            .filter { it.packageName == packageName && it.isWorkProfile == workProfile }
            .map { it.userSerial }
            .distinct()
            .singleOrNull()

    private fun validProvider(integrationId: String, packageName: String): Boolean {
        if (integrationId == MessagingProviderCatalog.SYSTEM_DEFAULT_PROVIDER_ID) {
            return packageName == defaultSmsPackage
        }
        val provider = MessagingProviderCatalog.providerForPackage(packageName) ?: return false
        return provider.id == integrationId
    }
}
