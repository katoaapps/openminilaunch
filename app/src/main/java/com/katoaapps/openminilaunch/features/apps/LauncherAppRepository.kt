package com.katoaapps.openminilaunch.features.apps

import android.content.ComponentName
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.util.Printer
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.features.minkpad.MinkPadLauncherEntry
import com.katoaapps.openminilaunch.features.privatespace.AndroidProfileClassifier
import com.katoaapps.openminilaunch.features.privatespace.AndroidProfileKind
import com.katoaapps.openminilaunch.model.LauncherAppTarget
import com.katoaapps.openminilaunch.model.LauncherTarget
import com.katoaapps.openminilaunch.model.launcherAppIdentity
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Profile-aware source of truth for apps that can appear on launcher surfaces. */
internal class LauncherAppRepository private constructor(context: Context) {
    private val appContext = context.applicationContext
    private val launcherApps = appContext.getSystemService(LauncherApps::class.java)
    private val userManager = appContext.getSystemService(UserManager::class.java)
    private val personalUser = Process.myUserHandle()
    private val profileClassifier = AndroidProfileClassifier(launcherApps)
    private val personalSerial = userManager?.getSerialNumberForUser(personalUser) ?: 0L
    private val densityDpi = appContext.resources.displayMetrics.densityDpi
    private val dynamicCalendarIcons = DynamicCalendarIconResolver(appContext, densityDpi)
    private val revisionState = MutableStateFlow(0L)
    val revision: StateFlow<Long> = revisionState.asStateFlow()
    private val packageRemovalEvents = MutableSharedFlow<LauncherPackageRemoval>(
        extraBufferCapacity = 8,
    )
    val packageRemovals: SharedFlow<LauncherPackageRemoval> = packageRemovalEvents.asSharedFlow()

    private val cacheLock = Any()
    @Volatile private var targetsCache: List<LauncherAppTarget>? = null
    private val activityCache = mutableMapOf<String, LauncherActivityInfo>()
    private val dynamicIconMonitor = DynamicLauncherIconMonitor(appContext, ::invalidate)

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) {
            invalidate()
            userManager?.getSerialNumberForUser(user)
                ?.takeIf { it >= 0 }
                ?.let { userSerial ->
                    packageRemovalEvents.tryEmit(LauncherPackageRemoval(packageName, userSerial))
                }
        }
        override fun onPackageAdded(packageName: String, user: UserHandle) = invalidate()
        override fun onPackageChanged(packageName: String, user: UserHandle) = invalidate()
        override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = invalidate()
        override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = invalidate()
    }

    init {
        runCatching { launcherApps?.registerCallback(callback) }
    }

    fun isPackageInstalled(packageName: String, userSerial: Long): Boolean {
        val service = launcherApps ?: return false
        val user = accessibleProfiles(service).firstOrNull {
            userManager?.getSerialNumberForUser(it) == userSerial
        } ?: return false
        return runCatching { service.getApplicationInfo(packageName, 0, user) != null }
            .getOrDefault(false)
    }

    fun personalUserSerial(): Long = personalSerial

    fun targets(): List<LauncherAppTarget> {
        targetsCache?.let { return it }
        return synchronized(cacheLock) {
            targetsCache?.let { return@synchronized it }
            val service = launcherApps ?: return@synchronized emptyList()
            activityCache.clear()
            val discovered = ordinaryProfiles(service).flatMap { user ->
                val serial = userManager?.getSerialNumberForUser(user)?.takeIf { it >= 0 }
                    ?: return@flatMap emptyList()
                // Private Space is filtered before this point. Other non-personal profiles retain
                // OpenMink's existing work-style presentation and isolation behavior.
                val workProfile = serial != personalSerial
                val quiet = runCatching { userManager?.isQuietModeEnabled(user) == true }.getOrDefault(false)
                runCatching { service.getActivityList(null, user) }
                    .getOrDefault(emptyList())
                    .filterNot { info ->
                        isEmbeddedSableLauncherActivity(info.componentName.className)
                    }
                    .map { info ->
                        val available = !quiet && runCatching {
                            service.isActivityEnabled(info.componentName, user)
                        }.getOrDefault(true)
                        LauncherAppTarget(
                            label = info.label.toString(),
                            packageName = info.applicationInfo.packageName,
                            componentName = info.componentName,
                            userSerial = serial,
                            isWorkProfile = workProfile,
                            isAvailable = available,
                        ).also { target ->
                            activityCache[target.selectionKey] = info
                        }
                    }
            }.filterNot { it.packageName == appContext.packageName }
                .plus(MinkPadLauncherEntry.target(appContext, personalSerial))
                .distinctBy(LauncherAppTarget::selectionKey)
                .sortedWith(
                    compareBy<LauncherAppTarget, String>(String.CASE_INSENSITIVE_ORDER) { it.label }
                        .thenBy { it.isWorkProfile },
                )
            targetsCache = discovered
            discovered
        }
    }

    /** Resolves new profile-aware keys and legacy package-only selections. */
    fun resolve(selectionKey: String): LauncherAppTarget {
        val currentTargets = targets()
        currentTargets.firstOrNull { it.selectionKey == selectionKey }?.let { return it }
        val identity = launcherAppIdentity(selectionKey)
        if (identity == null) {
            currentTargets.firstOrNull { !it.isWorkProfile && it.packageName == selectionKey }?.let { return it }
            return unavailableLegacyTarget(selectionKey)
        }
        val workProfile = identity.userSerial != personalSerial
        return LauncherAppTarget(
            label = identity.componentName.packageName,
            packageName = identity.componentName.packageName,
            componentName = identity.componentName,
            userSerial = identity.userSerial,
            isWorkProfile = workProfile,
            isAvailable = false,
            selectionKey = selectionKey,
        )
    }

    fun normalizedSelectionKey(selectionKey: String): String? {
        if (selectionKey == MinkPadLauncherEntry.KEY) return selectionKey
        if (launcherAppIdentity(selectionKey) != null) return selectionKey
        return targets().firstOrNull { !it.isWorkProfile && it.packageName == selectionKey }?.selectionKey
    }

    fun applicationCategory(target: LauncherAppTarget): Int =
        activityInfo(target.selectionKey)?.applicationInfo?.category
            ?: ApplicationInfo.CATEGORY_UNDEFINED

    /**
     * Returns true only when Android explicitly marks the launch activity as non-resizable.
     * Unknown metadata and Android 10/11 fail open so OEM freeform support still gets a chance.
     */
    fun explicitlyRejectsFreeformWindow(target: LauncherAppTarget): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
        val info = activityInfo(target.selectionKey)?.activityInfo ?: return false
        val dump = runCatching {
            buildString {
                info.dump(Printer { line -> appendLine(line) }, "")
            }
        }.getOrNull() ?: return false
        return activityInfoExplicitlyRejectsFreeform(dump)
    }

    fun icon(target: LauncherAppTarget): Drawable? {
        if (target.selectionKey == MinkPadLauncherEntry.KEY) return appContext.getDrawable(R.drawable.ic_minkpad_notification)
        dynamicCalendarIcons.iconFor(target)?.let { return it }
        val info = activityInfo(target.selectionKey)
        if (info != null) return runCatching { info.getBadgedIcon(densityDpi) }.getOrNull()
        if (target.isWorkProfile) return null
        return runCatching { appContext.packageManager.getApplicationIcon(target.packageName) }.getOrNull()
    }

    fun launch(target: LauncherAppTarget, options: Bundle? = null): Boolean {
        if (target.selectionKey == MinkPadLauncherEntry.KEY) return MinkPadLauncherEntry.open(appContext)
        if (!target.isAvailable) return false
        val service = launcherApps ?: return false
        val user = userManager?.getUserForSerialNumber(target.userSerial) ?: return false
        return runCatching {
            service.startMainActivity(target.componentName, user, null, options)
            true
        }.getOrDefault(false)
    }

    fun openAppDetails(target: LauncherTarget): Boolean {
        if (target.selectionKey == MinkPadLauncherEntry.KEY) return MinkPadLauncherEntry.open(appContext)
        val service = launcherApps ?: return false
        val user = userManager?.getUserForSerialNumber(target.userSerial) ?: return false
        val component = appDetailsComponent(target, targets()) ?: return false
        return runCatching {
            service.startAppDetailsActivity(component, user, null, null)
            true
        }.getOrDefault(false)
    }

    fun invalidate() {
        synchronized(cacheLock) {
            targetsCache = null
            activityCache.clear()
        }
        revisionState.update { it + 1 }
    }

    fun refreshDynamicIconsIfDateChanged() {
        dynamicIconMonitor.refreshIfDateChanged()
    }

    private fun accessibleProfiles(service: LauncherApps): List<UserHandle> = runCatching {
        service.profiles
    }.getOrDefault(emptyList()).ifEmpty { listOf(personalUser) }

    private fun ordinaryProfiles(service: LauncherApps): List<UserHandle> =
        accessibleProfiles(service).filter { user ->
            profileClassifier.classify(user).let { kind ->
                kind != AndroidProfileKind.PRIVATE && kind != AndroidProfileKind.UNKNOWN
            }
        }

    private fun activityInfo(selectionKey: String): LauncherActivityInfo? {
        synchronized(cacheLock) { activityCache[selectionKey]?.let { return it } }
        targets()
        return synchronized(cacheLock) { activityCache[selectionKey] }
    }

    private fun unavailableLegacyTarget(packageName: String) = LauncherAppTarget(
        label = packageName,
        packageName = packageName,
        componentName = ComponentName(packageName, ""),
        userSerial = personalSerial,
        isWorkProfile = false,
        isAvailable = false,
        selectionKey = packageName,
    )

    companion object {
        @Volatile private var instance: LauncherAppRepository? = null

        fun get(context: Context): LauncherAppRepository = instance ?: synchronized(this) {
            instance ?: LauncherAppRepository(context.applicationContext).also { instance = it }
        }
    }
}

internal fun activityInfoExplicitlyRejectsFreeform(activityInfoDump: String): Boolean =
    activityInfoDump.lineSequence().any { line ->
        line.trim() == "resizeMode=RESIZE_MODE_UNRESIZEABLE"
    }

/**
 * Embedded Sable task hosts are published as launcher activities so Android can give every game an
 * independent task identity. Another installed Mink host may publish the same hosts, but OpenMink
 * already exposes one canonical in-process target per game through its Sable game catalog.
 * Re-ingesting a sibling host's task activities would therefore duplicate the catalog in All Apps.
 */
internal fun isEmbeddedSableLauncherActivity(className: String): Boolean =
    className.startsWith(EMBEDDED_SABLE_COMPONENT_PREFIX)

private const val EMBEDDED_SABLE_COMPONENT_PREFIX = "org.sableos.games."
