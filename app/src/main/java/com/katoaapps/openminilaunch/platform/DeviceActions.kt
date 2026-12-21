package com.katoaapps.openminilaunch.platform

import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.features.calendar.model.CalendarDraft
import com.katoaapps.openminilaunch.features.bubbles.AppBubbleLaunchResult
import com.katoaapps.openminilaunch.features.bubbles.AppBubbleManager
import com.katoaapps.openminilaunch.features.ai.AiHandoffMode
import com.katoaapps.openminilaunch.features.ai.AiHandoffResult
import com.katoaapps.openminilaunch.features.ai.AiProviderCatalog
import com.katoaapps.openminilaunch.features.ai.AiProviderOption
import com.katoaapps.openminilaunch.features.apps.DesktopAppLauncher
import com.katoaapps.openminilaunch.features.apps.DesktopFreeformStatus
import com.katoaapps.openminilaunch.features.apps.DesktopLaunchCanvas
import com.katoaapps.openminilaunch.features.apps.DesktopPanelBoundsKind
import com.katoaapps.openminilaunch.features.apps.FreshHomeFolderCandidate
import com.katoaapps.openminilaunch.features.apps.FreshHomeFolderSeed
import com.katoaapps.openminilaunch.features.apps.HomeFolderPurpose
import com.katoaapps.openminilaunch.features.apps.LauncherAppRepository
import com.katoaapps.openminilaunch.features.apps.HomeFolderCapabilityDiscovery
import com.katoaapps.openminilaunch.features.apps.freshHomeFolderSeeds
import com.katoaapps.openminilaunch.features.apps.LauncherPackageRemoval
import com.katoaapps.openminilaunch.features.apps.LauncherShortcutRepository
import com.katoaapps.openminilaunch.features.apps.LegacyLauncherShortcutRepository
import com.katoaapps.openminilaunch.features.privatespace.PrivateSpaceRepository
import com.katoaapps.openminilaunch.features.workprofile.WorkProfileRepository
import com.katoaapps.openminilaunch.features.workprofile.WorkProfileSnapshot
import com.katoaapps.openminilaunch.features.conversations.ConversationNotificationStore
import com.katoaapps.openminilaunch.features.contacts.CallingAppOption
import com.katoaapps.openminilaunch.features.magic.normalizedWebUrl
import com.katoaapps.openminilaunch.features.messaging.MessagingDeviceActions
import com.katoaapps.openminilaunch.features.messaging.MessagingProviderOption
import com.katoaapps.openminilaunch.features.messaging.MessagingProviderAvailability
import com.katoaapps.openminilaunch.features.messaging.PreferredMessageDraftResult
import com.katoaapps.openminilaunch.features.minkpad.MinkPadLauncherEntry
import com.katoaapps.openminilaunch.features.games.SableGameLauncherCatalog
import com.katoaapps.openminilaunch.features.quickdrawer.QuickAppBuiltIn
import com.katoaapps.openminilaunch.features.quickdrawer.QuickAppBuiltInCatalog
import com.katoaapps.openminilaunch.features.updates.GITHUB_LATEST_APK_URL
import com.katoaapps.openminilaunch.features.updates.GITHUB_RELEASES_URL
import com.katoaapps.openminilaunch.features.updates.FDROID_PACKAGE_URL
import com.katoaapps.openminilaunch.model.*
import com.katoaapps.openminilaunch.ui.apps.AllAppsActivity
import com.katoaapps.openminilaunch.ui.apps.PrivateAppsActivity
import com.katoaapps.openminilaunch.ui.apps.work.WorkAppsActivity
import com.katoaapps.openminilaunch.ui.launcher.MainActivity
import com.katoaapps.openminilaunch.ui.launcher.home.DesktopDockSlotPanelMode
import com.katoaapps.openminilaunch.ui.launcher.home.DesktopPanelActivity
import com.katoaapps.openminilaunch.ui.launcher.home.DesktopPanelDestination
import com.katoaapps.openminilaunch.ui.minkspace.media.MediaLabActivity
import com.katoaapps.openminilaunch.todoFeatureRuntime

import android.Manifest
import android.app.Activity
import android.app.ActivityOptions
import android.provider.AlarmClock
import android.content.Context
import android.content.ComponentName
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.app.admin.DevicePolicyManager
import android.app.role.RoleManager
import android.accessibilityservice.AccessibilityServiceInfo
import android.view.accessibility.AccessibilityManager
import android.graphics.drawable.Drawable
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.app.SearchManager
import android.telecom.TelecomManager
import android.provider.Settings
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.provider.Telephony
import android.telephony.PhoneNumberUtils
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.SharedFlow

class DeviceActions(private val context: Context) {
    private val permissionSettings = PermissionSettingsNavigator(context)
    private val appBubbleManager = AppBubbleManager.get(context)
    private val launcherAppRepository = LauncherAppRepository.get(context)
    private val desktopAppLauncher = DesktopAppLauncher(
        context,
        launcherAppRepository,
        appBubbleManager,
    )
    private val launcherShortcutRepository = LauncherShortcutRepository.get(context)
    private val legacyShortcutRepository = LegacyLauncherShortcutRepository.get(context)
    private val privateSpaceRepository = PrivateSpaceRepository.get(context)
    private val workProfileRepository = WorkProfileRepository.get(context)
    private val quickAppBuiltIns = QuickAppBuiltInCatalog(context)
    private val sableGames = SableGameLauncherCatalog(context)
    val launcherAppsRevision: StateFlow<Long> = launcherAppRepository.revision
    val launcherShortcutsRevision: StateFlow<Long> = launcherShortcutRepository.revision
    internal val launcherPackageRemovals: SharedFlow<LauncherPackageRemoval> =
        launcherAppRepository.packageRemovals
    private val labelCache = mutableMapOf<String, String>()
    private val contactSearch = ContactSearch(context)
    private val shareTargetDiscovery = ShareTargetDiscovery(context)
    private val directSmsSender = DirectSmsSender(context, ::isAssistantRoleHeld)
    private val legacyLockAdminComponent = ComponentName(
        context.packageName,
        "${context.packageName}.LockDeviceAdminReceiver",
    )
    private val messagingActions by lazy {
        MessagingDeviceActions(
            context = context,
            appLabel = ::appLabel,
            startActivity = ::start,
        )
    }

    fun isLockServiceEnabled(): Boolean {
        val component = ComponentName(context, LockScreenAccessibilityService::class.java)
        return context.getSystemService(AccessibilityManager::class.java)
            ?.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            ?.any { service ->
                val info = service.resolveInfo.serviceInfo
                ComponentName(info.packageName, info.name) == component
            } == true
    }

    fun supportsLockScreenAction(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P

    fun isHomeRoleHeld(): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        context.getSystemService(RoleManager::class.java)?.isRoleHeld(RoleManager.ROLE_HOME) == true
    } else {
        Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_HOME)
            .resolveActivity(context.packageManager)
            ?.packageName == context.packageName
    }

    fun openHomeSettings(): Boolean = start(Intent(Settings.ACTION_HOME_SETTINGS))

    fun updateDesktopUsableVerticalBounds(
        contentTopPixels: Int?,
        taskbarTopPixels: Int?,
    ) {
        desktopAppLauncher.updateUsableVerticalBounds(
            contentTopPixels = contentTopPixels,
            taskbarTopPixels = taskbarTopPixels,
        )
    }

    internal fun useDesktopLaunchCanvas(launchCanvas: DesktopLaunchCanvas) {
        desktopAppLauncher.setLaunchCanvasOverride(launchCanvas)
    }

    fun lockDevice(): Boolean = isLockServiceEnabled() && LockScreenAccessibilityService.lockScreen()

    fun lockAccessibilitySettingsIntent(): Intent {
        val service = ComponentName(context, LockScreenAccessibilityService::class.java)
        return Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            // Android Settings uses this preference key to scroll to and highlight a row.
            // The protected details action is unavailable to ordinary third-party apps.
            .putExtra(EXTRA_SETTINGS_FRAGMENT_ARG_KEY, service.flattenToString())
    }

    fun openLockAccessibilitySettings() = start(lockAccessibilitySettingsIntent())

    fun isAssistantRoleAvailable(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            context.getSystemService(RoleManager::class.java)?.isRoleAvailable(RoleManager.ROLE_ASSISTANT) == true

    fun isAssistantRoleHeld(): Boolean {
        val configuredAssistant = Settings.Secure.getString(
            context.contentResolver,
            "assistant",
        )?.let(ComponentName::unflattenFromString)
        if (configuredAssistant?.packageName == context.packageName) return true

        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            context.getSystemService(RoleManager::class.java)?.isRoleHeld(RoleManager.ROLE_ASSISTANT) == true
    }

    fun assistantRoleSelectionIntent(): Intent =
        Intent(Settings.ACTION_VOICE_INPUT_SETTINGS).takeIf(::canResolve)
            ?: Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)

    /** Removes the retired force-lock admin so future locks do not require a PIN. */
    fun removeLegacyLockAdmin() {
        val manager = context.getSystemService(DevicePolicyManager::class.java) ?: return
        if (manager.isAdminActive(legacyLockAdminComponent)) manager.removeActiveAdmin(legacyLockAdminComponent)
    }

    fun installedApps(): List<LauncherAppTarget> = launcherAppRepository.targets()

    /** Every personal-profile app that can be selected as the Music mini-app fallback. */
    internal fun musicLaunchChoices(selectedPackageName: String?): List<LaunchableApp> =
        musicLaunchChoices(installedApps(), selectedPackageName)

    fun personalUserSerial(): Long = launcherAppRepository.personalUserSerial()

    /** Apps plus in-process game destinations that may occupy launcher-owned surfaces. */
    internal fun selectableApps(): List<LauncherTarget> = installedApps() + sableGames.targets()

    fun installedShortcuts(): List<LauncherShortcutTarget> = launcherShortcutRepository.targets()

    /** Warms target caches away from Home's first composition after a cold process start. */
    internal fun preloadLauncherTargets() {
        launcherAppRepository.targets()
        launcherShortcutRepository.targets()
    }

    /** Drops stale app-published shortcut state after a launch failure and refreshes observers. */
    fun refreshLauncherShortcuts() = launcherShortcutRepository.invalidate()

    fun recentConversationShortcuts(
        sendAutomatically: Boolean,
        preferredMessagingPackage: String?,
    ): List<LauncherShortcutTarget> = launcherShortcutRepository.recentConversationTargets(
        messagingActions.recentConversationPackages(
            sendAutomatically = sendAutomatically,
            preferredPackage = preferredMessagingPackage,
        ),
    )

    fun canAddressConversationDraft(packageName: String): Boolean =
        messagingActions.canAddressConversationDraft(packageName)

    fun canDraftToConversationShortcut(shortcut: LauncherShortcutTarget): Boolean =
        !shortcut.isWorkProfile &&
            shortcut.isAvailable &&
            messagingActions.canDraftToConversationShortcut(
                packageName = shortcut.packageName,
                shortcutId = shortcut.shortcutId,
                shortcutCategories = launcherShortcutRepository.categories(shortcut),
            )

    /** Tries the provider's Direct Share draft contract without discarding an unaccepted body. */
    internal fun openConversationShortcutDraft(
        shortcut: LauncherShortcutTarget,
        body: String,
    ): Boolean = !shortcut.isWorkProfile && messagingActions.openConversationShortcutDraft(
        packageName = shortcut.packageName,
        shortcutId = shortcut.shortcutId,
        shortcutCategories = launcherShortcutRepository.categories(shortcut),
        body = body,
    )

    /**
     * Opens the selected provider's own recipient picker with the body attached. Work-profile
     * shortcuts are excluded because a package-scoped intent from the personal profile could open
     * the wrong copy of the app.
     */
    internal fun openConversationProviderPickerDraft(
        shortcut: LauncherShortcutTarget,
        body: String,
    ): Boolean = !shortcut.isWorkProfile && shortcut.isAvailable &&
        messagingActions.openProviderRecipientPickerDraft(shortcut.packageName, body)

    fun syncPinnedLauncherShortcuts(selectionKeys: Collection<String>) {
        // A picker can change a saved target while the launcher shortcut query is cached.
        // Clear that snapshot first so Home resolves the new drawer or tile target immediately.
        launcherShortcutRepository.invalidate()
        launcherShortcutRepository.syncPinnedSelections(selectionKeys)
        legacyShortcutRepository.retainSelections(selectionKeys)
    }

    fun invalidateInstalledApps() {
        launcherAppRepository.invalidate()
        launcherShortcutRepository.invalidate()
    }

    internal fun isLauncherPackageInstalled(removal: LauncherPackageRemoval): Boolean =
        launcherAppRepository.isPackageInstalled(removal.packageName, removal.userSerial)

    fun refreshDynamicLauncherIcons() {
        launcherAppRepository.refreshDynamicIconsIfDateChanged()
    }

    fun resolveLauncherTarget(selectionKey: String): LauncherAppTarget =
        launcherAppRepository.resolve(selectionKey)

    fun resolveLauncherSelection(selectionKey: String): LauncherTarget =
        quickAppBuiltIns.resolve(selectionKey)
            ?: sableGames.resolve(selectionKey)
            ?: launcherShortcutRepository.resolve(selectionKey)
            ?: legacyShortcutRepository.resolve(selectionKey)
            ?: launcherAppRepository.resolve(selectionKey)

    fun normalizedLauncherSelectionKey(selectionKey: String): String? =
        quickAppBuiltIns.resolve(selectionKey)?.selectionKey
            ?: sableGames.resolve(selectionKey)?.selectionKey
            ?: launcherAppRepository.normalizedSelectionKey(selectionKey)

    internal fun quickAppBuiltInTargets(): List<LauncherActionTarget> = quickAppBuiltIns.targets()

    internal fun sableGameTargets(): List<LauncherActionTarget> = sableGames.targets()

    internal fun sableGameEntry(selectionKey: String) = sableGames.entry(selectionKey)

    internal fun defaultQuickAppSelectionKeys(): List<String> =
        QuickAppBuiltIn.defaultOrder.map(QuickAppBuiltIn::selectionKey) + MinkPadLauncherEntry.KEY

    /** Builds the one-time purpose folders used by both fresh Mink and Classic layouts. */
    internal fun freshHomeFolderSeeds(): List<FreshHomeFolderSeed> {
        val preferredPackages = buildMap {
            defaultMessagingPackage()?.let { put(it, HomeFolderPurpose.CONNECT) }
            context.getSystemService(TelecomManager::class.java)
                ?.defaultDialerPackage
                ?.let { put(it, HomeFolderPurpose.CONNECT) }
            defaultPackageForCategory(Intent.CATEGORY_APP_CONTACTS)
                ?.let { put(it, HomeFolderPurpose.CONNECT) }
            defaultPackageForCategory(Intent.CATEGORY_APP_EMAIL)
                ?.let { put(it, HomeFolderPurpose.CONNECT) }
            defaultPackageForCategory(Intent.CATEGORY_APP_CALENDAR)
                ?.let { put(it, HomeFolderPurpose.TASKS) }
            defaultPackageForCategory(Intent.CATEGORY_APP_MUSIC)
                ?.let { put(it, HomeFolderPurpose.MEDIA) }
            defaultPackageForCategory(Intent.CATEGORY_APP_GALLERY)
                ?.let { put(it, HomeFolderPurpose.COMPOSE) }
            defaultPackageForCategory(Intent.CATEGORY_APP_BROWSER)
                ?.let { put(it, HomeFolderPurpose.BROWSE) }
            defaultPackageForCategory(Intent.CATEGORY_APP_MAPS)
                ?.let { put(it, HomeFolderPurpose.BROWSE) }
            defaultPackageForCategory(Intent.CATEGORY_APP_FILES)
                ?.let { put(it, HomeFolderPurpose.TOOLS) }
        }
        val capabilityPurposes = HomeFolderCapabilityDiscovery(context.packageManager)
            .purposesByPackage()
        val candidates = installedApps()
            .asSequence()
            .filter { !it.isWorkProfile && it.isAvailable && it.selectionKey != MinkPadLauncherEntry.KEY }
            .map { target ->
                FreshHomeFolderCandidate(
                    selectionKey = target.selectionKey,
                    packageName = target.packageName,
                    label = target.label,
                    applicationCategory = launcherAppRepository.applicationCategory(target),
                    preferredPurpose = preferredPackages[target.packageName],
                    capabilityPurposes = capabilityPurposes[target.packageName].orEmpty(),
                )
            }
            .toList()
        return freshHomeFolderSeeds(
            candidates = candidates,
            locale = context.resources.configuration.locales[0],
            title = { purpose -> context.getString(purpose.titleRes) },
        )
    }

    private fun defaultPackageForCategory(category: String): String? =
        Intent(Intent.ACTION_MAIN)
            .addCategory(category)
            .resolveActivity(context.packageManager)
            ?.packageName
            ?.takeUnless { it == "android" }

    fun launcherTargetLabel(selectionKey: String): String = resolveLauncherSelection(selectionKey).label

    fun launcherAppIcon(selectionKey: String): Drawable? =
        launcherAppRepository.icon(resolveLauncherTarget(selectionKey))

    fun launcherAppIcon(target: LauncherAppTarget): Drawable? = launcherAppRepository.icon(target)

    fun launcherTargetIcon(target: LauncherTarget): Drawable? = when (target) {
        // Launcher-owned actions use the same Compose vectors as the Mink App Grid.
        // There is intentionally no duplicate Android Drawable for this path.
        is LauncherActionTarget -> null
        is LauncherAppTarget -> launcherAppRepository.icon(target)
        is LauncherShortcutTarget -> launcherShortcutRepository.icon(target)
        is LegacyLauncherShortcutTarget -> legacyShortcutRepository.icon(target)
    }

    fun launchLauncherTarget(target: LauncherTarget): Boolean = when (target) {
        is LauncherActionTarget -> launchQuickAppBuiltIn(target)
        is LauncherAppTarget -> launcherAppRepository.launch(target)
        is LauncherShortcutTarget -> launcherShortcutRepository.launch(target)
        is LegacyLauncherShortcutTarget -> legacyShortcutRepository.launch(target)
    }

    internal fun desktopFreeformStatus(): DesktopFreeformStatus =
        desktopAppLauncher.freeformStatus()

    internal val desktopFreeformGuidanceRequest: StateFlow<DesktopFreeformStatus?>
        get() = desktopAppLauncher.freeformGuidanceRequest

    internal fun dismissDesktopFreeformGuidance() =
        desktopAppLauncher.dismissFreeformGuidance()

    internal fun continueDesktopFreeformGuidance() =
        desktopAppLauncher.continueFreeformGuidance()

    internal fun cancelDesktopFreeformGuidance() =
        desktopAppLauncher.cancelFreeformGuidance()

    fun supportsDesktopFreeformWindows(): Boolean = desktopAppLauncher.supportsFreeformWindows()

    internal fun defaultDesktopAppLaunchMode(): DesktopAppLaunchMode =
        resolveDefaultDesktopAppLaunchMode(
            freeformReady = supportsDesktopFreeformWindows(),
            appBubblesSupported = supportsAppBubbles(),
        )

    fun openDesktopDeveloperOptions(): Boolean =
        start(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))

    fun launchDesktopTarget(
        target: LauncherTarget,
        mode: DesktopAppLaunchMode,
        placement: DesktopWindowPlacement = DesktopWindowPlacement.STANDARD,
    ): Boolean = desktopAppLauncher.launch(
        target = target,
        mode = mode,
        placement = placement,
        launchNormally = ::launchLauncherTarget,
    )

    fun launchDesktopAppGridSlot(
        slot: AppGridSlot,
        mode: DesktopAppLaunchMode,
        openDrawer: () -> Unit,
    ): Boolean {
        val actionTarget = quickAppBuiltIns.targetForSlot(slot)
        if (actionTarget == null) {
            launchAppGridSlot(slot = slot, assignedTarget = null, openDrawer = openDrawer)
            return true
        }
        return desktopAppLauncher.launch(
            target = actionTarget,
            mode = mode,
            placement = DesktopWindowPlacement.STANDARD,
            launchNormally = {
                // Preserve the exact default-slot behavior. In particular, EVENT creates an event;
                // the separately assignable Quick Apps Calendar action opens the calendar app.
                launchAppGridSlot(slot = slot, assignedTarget = null, openDrawer = openDrawer)
                true
            },
        )
    }

    fun openDesktopAllAppsPanel(): Boolean = desktopAppLauncher.launchPanel(
        DesktopPanelActivity.allAppsIntent(context),
        DesktopPanelDestination.ALL_APPS.boundsKind,
    )

    fun openDesktopWidgetsPanel(): Boolean = desktopAppLauncher.launchPanel(
        DesktopPanelActivity.widgetsIntent(context),
        DesktopPanelDestination.WIDGETS.boundsKind,
    )

    fun openDesktopMagicBoxPanel(): Boolean = desktopAppLauncher.launchPanel(
        DesktopPanelActivity.magicBoxIntent(context),
        DesktopPanelDestination.MAGIC_BOX.boundsKind,
    )

    fun openDesktopConversationsPanel(): Boolean = desktopAppLauncher.launchPanel(
        DesktopPanelActivity.conversationsIntent(context),
        DesktopPanelDestination.CONVERSATIONS.boundsKind,
    )

    fun openDesktopFolderPanel(slot: AppGridSlot): Boolean = desktopAppLauncher.launchPanel(
        DesktopPanelActivity.folderIntent(context, slot),
        DesktopPanelDestination.FOLDER.boundsKind,
    )

    fun openDesktopFolderEditPanel(slot: AppGridSlot): Boolean = desktopAppLauncher.launchPanel(
        DesktopPanelActivity.folderIntent(
            context = context,
            slot = slot,
            mode = DesktopDockSlotPanelMode.EDIT,
        ),
        DesktopPanelBoundsKind.FOLDER_MANAGE,
    )

    fun launchLauncherSelection(selectionKey: String): Boolean =
        launchLauncherTarget(resolveLauncherSelection(selectionKey))

    private fun launchQuickAppBuiltIn(target: LauncherActionTarget): Boolean {
        if (sableGames.launch(target)) return true
        val action = QuickAppBuiltIn.fromSelectionKey(target.selectionKey) ?: return false
        if (action == QuickAppBuiltIn.CALENDAR) {
            return start(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR),
            )
        }
        action.appGridSlot?.let { slot ->
            launchAppGridSlot(slot = slot, assignedTarget = null, openDrawer = {})
            return true
        }
        return when (action) {
            QuickAppBuiltIn.TODOS -> {
                if (context is MainActivity) {
                    context.todoFeatureRuntime.requestHomeBoardNavigation()
                    true
                } else {
                    // Assistant and other temporary surfaces hand navigation to the launcher as
                    // one explicit request. A generic HOME intent would independently reset Home
                    // and race the asynchronous board-navigation request.
                    start(MainActivity.openTodosIntent(context))
                }
            }
            else -> false
        }
    }

    fun supportsAppBubbles(): Boolean = appBubbleManager.isSupported()

    fun appBubbleNotificationsGranted(): Boolean = appBubbleManager.notificationsGranted()

    fun appBubblesAllowed(): Boolean = appBubbleManager.bubblesAllowed()

    internal fun launchAppBubble(target: LauncherAppTarget): AppBubbleLaunchResult =
        appBubbleManager.launch(target)

    internal fun dismissAppBubble(target: LauncherAppTarget) =
        appBubbleManager.dismiss(target)

    fun appNotificationSettingsIntent(): Intent = appBubbleManager.notificationSettingsIntent()

    fun appBubbleSettingsIntent(): Intent = appBubbleManager.bubbleSettingsIntent()

    fun openAppNotificationSettings(): Boolean = start(appNotificationSettingsIntent())

    fun openAppBubbleSettings(): Boolean = start(appBubbleSettingsIntent())

    fun openLauncherTargetAppInfo(target: LauncherTarget): Boolean {
        if (launcherAppRepository.openAppDetails(target)) return true
        if (target.isWorkProfile) return false
        return start(
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${target.packageName}"),
            ),
        )
    }

    fun openInstalledAppsSettings() = start(Intent(Settings.ACTION_APPLICATION_SETTINGS))

    fun openSystemSettings() = start(Intent(Settings.ACTION_SETTINGS))

    fun openAllApps() = startWithAnimation(
        intent = workspaceIntent(AllAppsActivity::class.java),
        options = ActivityOptions.makeCustomAnimation(
            context,
            R.anim.slide_in_from_bottom,
            R.anim.hold_position,
        ),
    )

    fun openPrivateApps() = start(workspaceIntent(PrivateAppsActivity::class.java))

    fun openWorkApps() = start(workspaceIntent(WorkAppsActivity::class.java))

    fun openMediaLab() = start(workspaceIntent(MediaLabActivity::class.java))

    private fun workspaceIntent(activityClass: Class<out Activity>): Intent =
        Intent(context, activityClass)
            .setData(
                Uri.Builder()
                    .scheme("mink")
                    .authority(context.packageName)
                    .appendPath("workspace")
                    .appendPath(activityClass.simpleName.lowercase())
                    .build(),
            )
            .addFlags(
                Intent.FLAG_ACTIVITY_NEW_DOCUMENT or
                    Intent.FLAG_ACTIVITY_RETAIN_IN_RECENTS,
            )

    internal fun workProfileSnapshot(): WorkProfileSnapshot = workProfileRepository.snapshot()

    fun workProfileAvailable(): Boolean = workProfileRepository.snapshot().available

    fun setWorkProfilePaused(paused: Boolean): Boolean =
        workProfileRepository.setPaused(paused)

    fun privateContainerEntryPointAvailable(userGatewaySelectionKey: String?): Boolean =
        privateSpaceRepository.isEntryPointAvailable() ||
            userGatewaySelectionKey
                ?.let(::resolveLauncherSelection)
                ?.isAvailable == true

    fun appLabel(packageName: String): String {
        synchronized(labelCache) { labelCache[packageName]?.let { return it } }
        return runCatching {
            val info = context.packageManager.getApplicationInfo(packageName, 0)
            context.packageManager.getApplicationLabel(info).toString()
        }.getOrDefault(context.getString(R.string.not_installed)).also { synchronized(labelCache) { labelCache[packageName] = it } }
    }

    fun appIcon(packageName: String): Drawable? {
        return runCatching { context.packageManager.getApplicationIcon(packageName) }
            .getOrNull()
    }

    fun launchPackage(packageName: String): Boolean =
        context.packageManager.getLaunchIntentForPackage(packageName)?.let(::start) ?: false

    fun openClock(): Boolean {
        if (Build.MANUFACTURER.equals("samsung", ignoreCase = true) && launchPackage(SAMSUNG_CLOCK_PACKAGE)) {
            return true
        }
        val showAlarms = Intent(AlarmClock.ACTION_SHOW_ALARMS)
        if (canResolve(showAlarms) && start(showAlarms)) return true
        CLOCK_PACKAGES.forEach { packageName ->
            if (launchPackage(packageName)) return true
        }
        val discoveredClock = installedApps().firstOrNull { app ->
            app.packageName.contains("clock", ignoreCase = true) ||
                app.label.equals("Clock", ignoreCase = true)
        }
        return discoveredClock?.let(::launchLauncherTarget) == true
    }

    fun launchAppGridSlot(slot: AppGridSlot, assignedTarget: String?, openDrawer: () -> Unit) {
        if (!assignedTarget.isNullOrBlank() && slot != AppGridSlot.DRAWER) {
            launchLauncherSelection(assignedTarget)
            return
        }
        when (slot) {
            AppGridSlot.NOTE -> createNote("")
            AppGridSlot.EVENT -> start(Intent(Intent.ACTION_INSERT).setData(CalendarContract.Events.CONTENT_URI))
            AppGridSlot.WEATHER -> start(Intent(Intent.ACTION_VIEW, Uri.parse("https://weather.com/")))
            AppGridSlot.EXTRA -> openDrawer()
            AppGridSlot.CALL -> start(Intent(Intent.ACTION_DIAL))
            AppGridSlot.MESSAGE -> launchDefaultMessagesApp()
            AppGridSlot.FILES -> openFilesApp()
            AppGridSlot.DRAWER -> openDrawer()
        }
    }

    fun appGridSlotTargetPackage(slot: AppGridSlot, assignedTarget: String?): String? {
        if (!assignedTarget.isNullOrBlank() && slot != AppGridSlot.DRAWER) {
            return resolveLauncherSelection(assignedTarget).takeUnless(LauncherTarget::isWorkProfile)?.packageName
        }
        return if (slot == AppGridSlot.MESSAGE) Telephony.Sms.getDefaultSmsPackage(context) else null
    }

    fun searchContacts(query: String, useDemoData: Boolean = false): List<ContactResult> {
        return contactSearch.search(query, useDemoData)
    }

    private fun launchDefaultMessagesApp() {
        val packageName = Telephony.Sms.getDefaultSmsPackage(context)
        if (!packageName.isNullOrBlank()) launchPackage(packageName)
        else start(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MESSAGING))
    }

    internal fun messagingProviderOptions(): List<MessagingProviderOption> =
        messagingActions.providerOptions()

    fun defaultMessagingAppLabel(): String = messagingActions.defaultMessagingAppLabel()

    internal fun messagingProviderAvailability(packageName: String): MessagingProviderAvailability =
        messagingActions.providerAvailability(packageName)

    internal fun openMessagingProviderInstallPage(packageName: String): Boolean =
        messagingActions.openProviderInstallPage(packageName)

    fun defaultMessagingPackage(): String? = messagingActions.defaultMessagingPackage()

    internal fun openPreferredMessageDraft(
        recipient: CommunicationRecipient,
        body: String,
        preferredPackage: String?,
    ): PreferredMessageDraftResult = messagingActions.openPreferredMessageDraft(
        recipient = recipient,
        body = body,
        preferredPackage = preferredPackage,
    )

    fun chooseMessagingApp(body: String): Boolean = messagingActions.chooseMessagingApp(body)

    internal fun sendSmsDirect(
        phone: String,
        body: String,
        onSentResult: (DirectSmsSentResult) -> Unit,
    ): DirectSmsResult {
        return directSmsSender.send(phone, body, onSentResult)
    }

    @Suppress("DEPRECATION")
    fun placeCall(phone: String, packageName: String? = null): Boolean {
        if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY) ||
            runCatching { PhoneNumberUtils.isEmergencyNumber(phone) }.getOrDefault(false)
        ) {
            return dial(phone, packageName)
        }
        val direct = Intent(Intent.ACTION_CALL, Uri.parse("tel:${Uri.encode(phone)}"))
        if (!packageName.isNullOrBlank() && start(Intent(direct).setPackage(packageName))) {
            return true
        }
        return if (packageName == null && canResolve(direct) && start(direct)) {
            true
        } else {
            dial(phone, packageName)
        }
    }

    /** Applies the launcher-wide behavior while preserving an explicit calling-app route. */
    fun openCall(
        phone: String,
        packageName: String? = null,
        automatically: Boolean,
    ): Boolean = if (automatically) {
        placeCall(phone, packageName)
    } else {
        dial(phone, packageName)
    }

    /** Opens a dial request in one person's override when available, then falls back safely. */
    fun dial(phone: String, packageName: String? = null): Boolean {
        val dial = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(phone)}"))
        if (!packageName.isNullOrBlank() && start(Intent(dial).setPackage(packageName))) {
            return true
        }
        return start(dial)
    }

    @Suppress("DEPRECATION")
    internal fun callingAppOptions(): List<CallingAppOption> {
        val probe = Intent(Intent.ACTION_DIAL, Uri.parse("tel:+15551234567"))
        return context.packageManager.queryIntentActivities(
            probe,
            PackageManager.MATCH_DEFAULT_ONLY,
        ).asSequence()
            .map { it.activityInfo.packageName }
            .filter { it.isNotBlank() && it != context.packageName }
            .distinct()
            .map { packageName -> CallingAppOption(packageName, appLabel(packageName)) }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER, CallingAppOption::label))
            .toList()
    }

    /** Whether the current device still exposes a handler for this standard Android call route. */
    internal fun isCallingAppAvailable(phone: String, packageName: String?): Boolean {
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(phone)}"))
        return canResolve(
            if (packageName.isNullOrBlank()) intent else Intent(intent).setPackage(packageName),
        )
    }

    fun defaultCallingAppLabel(): String {
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:+15551234567"))
        @Suppress("DEPRECATION")
        val packageName = context.packageManager.resolveActivity(
            intent,
            PackageManager.MATCH_DEFAULT_ONLY,
        )?.activityInfo?.packageName
        return packageName?.takeIf { it != "android" }?.let(::appLabel)
            ?: context.getString(R.string.use_system_calling_app)
    }

    fun openContact(contactUri: String): Boolean = runCatching {
        Uri.parse(contactUri)
    }.getOrNull()?.let { uri ->
        start(Intent(Intent.ACTION_VIEW, uri))
    } == true

    fun openContactsApp(): Boolean {
        val contactsApp = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CONTACTS)
        if (start(contactsApp)) return true
        return start(Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI))
    }

    fun chooseCallingApp(phone: String): Boolean {
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(phone)}"))
        return hasHandler(intent) && start(intent, chooser = true)
    }

    fun compatibleAiApps(): List<LaunchableApp> {
        return shareTargetDiscovery.compatibleAiApps()
    }

    internal fun aiProviderOptions(): List<AiProviderOption> {
        return shareTargetDiscovery.aiProviderOptions()
    }

    internal fun openAiProviderInstallPage(option: AiProviderOption): Boolean =
        start(Intent(Intent.ACTION_VIEW, Uri.parse(option.installUrl)))

    fun webSearchApps(): List<LaunchableApp> {
        return shareTargetDiscovery.webSearchApps()
    }

    internal fun handoffQueryToAiApp(query: String, packageName: String): AiHandoffResult {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) return AiHandoffResult.FAILED
        return when (AiProviderCatalog.handoffMode(packageName)) {
            AiHandoffMode.TEXT_SHARE -> shareQueryWithApp(cleanQuery, packageName)
            AiHandoffMode.COPY_AND_LAUNCH -> copyQueryAndLaunchApp(cleanQuery, packageName)
        }
    }

    private fun shareQueryWithApp(query: String, packageName: String): AiHandoffResult {
        val intent = Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, query)
            .setPackage(packageName)
        return if (canResolve(intent) && start(intent)) {
            AiHandoffResult.SHARED
        } else {
            AiHandoffResult.FAILED
        }
    }

    private fun copyQueryAndLaunchApp(query: String, packageName: String): AiHandoffResult {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: return AiHandoffResult.FAILED
        val clipboard = context.getSystemService(ClipboardManager::class.java)
            ?: return AiHandoffResult.FAILED
        if (!start(launchIntent)) return AiHandoffResult.FAILED

        clipboard.setPrimaryClip(
            ClipData.newPlainText(context.getString(R.string.ai_query_clipboard_label), query),
        )
        return AiHandoffResult.COPIED_AND_OPENED
    }

    fun shareText(text: String) = start(
        Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), chooser = true
    )

    fun createNote(text: String): Boolean {
        val clean = text.trim()
        if (clean.isNotEmpty()) return shareText(clean)

        val modern = Intent(Intent.ACTION_CREATE_NOTE).setType("text/plain")
        val legacy = Intent("com.google.android.gms.actions.CREATE_NOTE").setType("text/plain")

        modern.takeIf(::canResolve)?.let { return start(it) }
        legacy.takeIf(::canResolve)?.let { return start(it) }

        val samsungPackage = "com.samsung.android.app.notes"
        return launchPackage(samsungPackage)
    }

    internal fun createEvent(draft: CalendarDraft): Boolean {
        val intent = Intent(Intent.ACTION_INSERT).setData(CalendarContract.Events.CONTENT_URI)
            .putExtra(CalendarContract.Events.TITLE, draft.title)
            .putExtra(CalendarContract.Events.DESCRIPTION, draft.description)
            .putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, draft.allDay)
        draft.startMillis?.let { intent.putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, it) }
        draft.endMillis?.let { intent.putExtra(CalendarContract.EXTRA_EVENT_END_TIME, it) }
        return start(intent)
    }

    fun emailSupport() = start(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:contact@katoaapps.com")))

    fun openPrivacyPolicy() = start(Intent(Intent.ACTION_VIEW, Uri.parse("https://minklauncher.com/privacy")))

    fun openTermsOfUse() = start(Intent(Intent.ACTION_VIEW, Uri.parse("https://minklauncher.com/terms")))

    fun openLicensesAndAttribution() =
        start(Intent(Intent.ACTION_VIEW, Uri.parse(OPENMINK_ATTRIBUTIONS_URL)))

    fun openLatestGitHubReleaseDownload(): Boolean =
        start(Intent(Intent.ACTION_VIEW, Uri.parse(GITHUB_LATEST_APK_URL)))

    fun openGitHubReleasesPage(): Boolean =
        start(Intent(Intent.ACTION_VIEW, Uri.parse(GITHUB_RELEASES_URL)))

    fun openFdroidPackagePage(): Boolean =
        start(Intent(Intent.ACTION_VIEW, Uri.parse(FDROID_PACKAGE_URL)))

    fun openMinkLauncherSubreddit(): Boolean =
        start(Intent(Intent.ACTION_VIEW, Uri.parse(MINKLAUNCHER_SUBREDDIT_URL)))

    fun openGooglePlayBetaPage(): Boolean =
        start(Intent(Intent.ACTION_VIEW, Uri.parse(MINKLAUNCHER_BETA_URL)))

    fun openDonationPage(): Boolean =
        start(Intent(Intent.ACTION_VIEW, Uri.parse(OPENMINK_DONATION_URL)))

    fun webSearch(query: String, preferredPackage: String? = null): Boolean {
        val clean = query.trim()
        if (clean.isEmpty()) return false
        val searchIntent = normalizedWebUrl(clean)?.let { destination ->
            Intent(Intent.ACTION_VIEW, Uri.parse(destination))
        } ?: Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, clean)
        if (!preferredPackage.isNullOrBlank()) {
            val explicitSearch = Intent(searchIntent).setPackage(preferredPackage)
            if (canResolve(explicitSearch)) return start(explicitSearch)
        }
        return start(searchIntent)
    }

    private fun openFilesApp(): Boolean {
        val files = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_FILES)
        if (canResolve(files)) return start(files)
        return start(
            Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
        )
    }

    fun openFile(result: FileSearchResult) = start(
        Intent(Intent.ACTION_VIEW)
            .setDataAndType(result.uri, result.mimeType.ifBlank { "*/*" })
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
        chooser = true,
    )

    fun openAppInfo(): Boolean = permissionSettings.openAppInfo()

    fun openAppPermissionSettings(): Boolean = permissionSettings.openAppPermissions()

    fun openNotificationAccessSettings() = start(
        ConversationNotificationStore.notificationAccessSettingsIntent(),
    )

    fun expandNotificationShade(): Boolean = expandStatusBarPanel("expandNotificationsPanel")

    fun expandSystemControlPanel(): Boolean = expandStatusBarPanel("expandSettingsPanel")

    private fun expandStatusBarPanel(methodName: String): Boolean = runCatching {
        val statusBar = context.getSystemService("statusbar")
        statusBar.javaClass.getMethod(methodName).invoke(statusBar)
        true
    }.getOrDefault(false)

    private fun canResolve(intent: Intent): Boolean = intent.resolveActivity(context.packageManager) != null

    private fun hasHandler(intent: Intent): Boolean =
        context.packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY).isNotEmpty()

    private fun start(intent: Intent, chooser: Boolean = false): Boolean {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(if (chooser) Intent.createChooser(intent, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) else intent)
            true
        }.getOrDefault(false)
    }

    private fun startWithAnimation(intent: Intent, options: ActivityOptions): Boolean {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent, options.toBundle())
            true
        }.getOrDefault(false)
    }

    private companion object {
        const val EXTRA_SETTINGS_FRAGMENT_ARG_KEY = ":settings:fragment_args_key"
        const val MINKLAUNCHER_BETA_URL = "https://minklauncher.com/beta"
        const val MINKLAUNCHER_SUBREDDIT_URL = "https://reddit.com/r/minklauncher"
        const val OPENMINK_DONATION_URL = "https://buymeacoffee.com/katoaapps"
        const val OPENMINK_ATTRIBUTIONS_URL = "https://minklauncher.com/about#openmink-licenses"
        const val SAMSUNG_CLOCK_PACKAGE = "com.sec.android.app.clockpackage"
        val CLOCK_PACKAGES = listOf(
            SAMSUNG_CLOCK_PACKAGE,
            "com.google.android.deskclock",
            "com.android.deskclock",
        )

    }
}

internal fun musicLaunchChoices(
    targets: List<LauncherAppTarget>,
    selectedPackageName: String?,
): List<LaunchableApp> =
    targets.asSequence()
    .filter { target -> !target.isWorkProfile && target.isAvailable }
    .distinctBy(LauncherAppTarget::packageName)
    .map { target -> LaunchableApp(target.label, target.packageName) }
    .sortedWith(
        compareByDescending<LaunchableApp> { app ->
            app.packageName == selectedPackageName
        }.thenBy(String.CASE_INSENSITIVE_ORDER, LaunchableApp::label),
    )
    .toList()
