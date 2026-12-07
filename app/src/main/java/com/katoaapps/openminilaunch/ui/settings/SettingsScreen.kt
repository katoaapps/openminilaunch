@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.katoaapps.openminilaunch.ui.settings

import com.katoaapps.openminilaunch.data.*
import com.katoaapps.openminilaunch.model.*
import com.katoaapps.openminilaunch.platform.*
import com.katoaapps.openminilaunch.features.files.*
import com.katoaapps.openminilaunch.features.messaging.MessagingProviderCatalog
import com.katoaapps.openminilaunch.features.demo.DemoCaptureMoment
import com.katoaapps.openminilaunch.ui.onboarding.FileSearchScopeDialog

import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun SettingsScreen(
    store: LauncherStore,
    actions: DeviceActions,
    requestHomeRole: () -> Unit,
    onRepeatTutorial: () -> Unit,
    onReplayHomeTour: () -> Unit,
    onReplayMagicBoxTour: () -> Unit,
    onReplayQuickDrawerTour: () -> Unit,
    onReplayConversationCenterTour: () -> Unit,
    initialDestination: SettingsDestination = SettingsDestination.OVERVIEW,
    initialDestinationIsRoot: Boolean = false,
    onIconStyleApplied: () -> Unit,
    onHomeLayoutApplied: () -> Unit,
    onDemoCaptureMoment: (DemoCaptureMoment) -> Unit,
    goBack: () -> Unit,
) {
    val context = LocalContext.current
    val fileSearchRepository = remember { FileSearchRepository(context.applicationContext) }
    var picker by remember { mutableStateOf<SettingsPicker?>(null) }
    var appListRefresh by remember { mutableIntStateOf(0) }
    val launcherAppsRevision by actions.launcherAppsRevision.collectAsState()
    val launcherShortcutsRevision by actions.launcherShortcutsRevision.collectAsState()
    val loadLauncherTargets = picker is SettingsPicker.AppGridSlotPicker ||
        picker == SettingsPicker.PrivateContainerGateway
    val installedApps by produceState(
        LauncherAppListLoadState(),
        loadLauncherTargets,
        appListRefresh,
        launcherAppsRevision,
    ) {
        if (loadLauncherTargets) {
            value = LauncherAppListLoadState(
                apps = withContext(Dispatchers.IO) { actions.installedApps() },
                loaded = true,
            )
        }
    }
    val installedShortcuts by produceState(
        LauncherShortcutListLoadState(),
        loadLauncherTargets,
        appListRefresh,
        launcherShortcutsRevision,
    ) {
        if (loadLauncherTargets) {
            value = LauncherShortcutListLoadState(
                shortcuts = withContext(Dispatchers.IO) { actions.installedShortcuts() },
                loaded = true,
            )
        }
    }
    val aiProviders by produceState(
        AiProviderLoadState(),
        picker,
        appListRefresh,
        launcherAppsRevision,
    ) {
        if (picker == SettingsPicker.CuratedAiApp) {
            value = AiProviderLoadState(
                options = withContext(Dispatchers.IO) { actions.aiProviderOptions() },
                loaded = true,
            )
        }
    }
    val allAiApps by produceState(
        AppListLoadState(),
        picker,
        appListRefresh,
        launcherAppsRevision,
    ) {
        if (picker == SettingsPicker.CompatibleAiApp) {
            value = AppListLoadState(
                apps = withContext(Dispatchers.IO) { actions.compatibleAiApps() },
                loaded = true,
            )
        }
    }
    val webApps by produceState(AppListLoadState(), picker, appListRefresh) {
        if (picker == SettingsPicker.WebApp) {
            value = AppListLoadState(
                apps = withContext(Dispatchers.IO) { actions.webSearchApps() },
                loaded = true,
            )
        }
    }
    val messagingProviders by produceState(
        MessagingProviderLoadState(),
        picker,
        appListRefresh,
    ) {
        if (picker == SettingsPicker.MessagingApp) {
            value = MessagingProviderLoadState(
                options = withContext(Dispatchers.IO) { actions.messagingProviderOptions() },
                loaded = true,
            )
        }
    }
    val callingApps by produceState(CallingAppLoadState(), picker, appListRefresh) {
        if (picker == SettingsPicker.CallingApp) {
            value = CallingAppLoadState(
                options = withContext(Dispatchers.IO) { actions.callingAppOptions() },
                loaded = true,
            )
        }
    }
    var showFileScopeChoice by remember { mutableStateOf(false) }
    val permissionHost = rememberSettingsPermissionHost(actions) {
        showFileScopeChoice = true
    }
    DisposableEffect(context, actions) {
        val lifecycle = (context as? ComponentActivity)?.lifecycle
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                actions.invalidateInstalledApps()
                appListRefresh++
            }
        }
        lifecycle?.addObserver(observer)
        onDispose { lifecycle?.removeObserver(observer) }
    }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let {
            runCatching {
                context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            store.addSearchFolder(it.toString(), fileSearchRepository.folderLabel(it))
            fileSearchRepository.invalidateFolders()
        }
    }
    LaunchedEffect(allAiApps.loaded, allAiApps.apps, store.preferredAiPackage) {
        if (allAiApps.loaded && store.preferredAiPackage != null && allAiApps.apps.none { it.packageName == store.preferredAiPackage }) {
            store.resetPreferredAiApp()
        }
    }
    LaunchedEffect(webApps.loaded, webApps.apps, store.preferredWebPackage) {
        if (webApps.loaded && store.preferredWebPackage != null && webApps.apps.none { it.packageName == store.preferredWebPackage }) {
            store.resetPreferredWebApp()
        }
    }
    LaunchedEffect(
        installedApps.loaded,
        installedApps.apps,
        installedShortcuts.loaded,
        installedShortcuts.shortcuts,
        store.privateContainerGatewaySelectionKey,
    ) {
        val savedGateway = store.privateContainerGatewaySelectionKey ?: return@LaunchedEffect
        if (
            installedApps.loaded && installedShortcuts.loaded &&
            installedApps.apps.none { it.selectionKey == savedGateway } &&
            installedShortcuts.shortcuts.none { it.selectionKey == savedGateway }
        ) {
            store.clearPrivateContainerGateway()
            actions.syncPinnedLauncherShortcuts(store.pinnedLauncherSelectionKeys)
        }
    }
    LaunchedEffect(
        messagingProviders.loaded,
        messagingProviders.options,
        store.preferredMessagingPackage,
    ) {
        val savedPackage = store.preferredMessagingPackage
        if (messagingProviders.loaded && savedPackage != null) {
            val savedProviderId = MessagingProviderCatalog.providerForPackage(savedPackage)?.id
            val installedVariant = messagingProviders.options.firstOrNull {
                it.id == savedProviderId && it.installed
            }
            // Preferences store the concrete package so handoffs remain explicit. If an official
            // alternate build replaces it, migrate to that installed package without changing the
            // provider selected by the user.
            when {
                installedVariant == null -> store.resetPreferredMessagingApp()
                installedVariant.preferencePackageName != savedPackage -> {
                    installedVariant.preferencePackageName?.let(store::setPreferredMessagingApp)
                }
            }
        }
    }
    LaunchedEffect(callingApps.loaded, callingApps.options, store.preferredCallingPackage) {
        val savedPackage = store.preferredCallingPackage
        if (
            callingApps.loaded && savedPackage != null &&
            callingApps.options.none { it.packageName == savedPackage }
        ) {
            store.resetPreferredCallingApp()
        }
    }
    var settingsStack by remember(initialDestination, initialDestinationIsRoot) {
        mutableStateOf(
            settingsEntryRoutes(
                destination = initialDestination,
                destinationIsRoot = initialDestinationIsRoot,
            ),
        )
    }
    var navigatingBack by remember { mutableStateOf(false) }
    val settingsScrollStates = remember {
        SettingsDestination.entries.associateWith { ScrollState(0) }
    }
    val overviewScrollStates = remember {
        SettingsSection.entries.associateWith { ScrollState(0) }
    }
    val currentRoute = settingsStack.last()
    val destination = currentRoute.destination
    val selectedSection = currentRoute.section

    fun navigateTo(next: SettingsDestination) {
        if (destination == next) return
        navigatingBack = false
        settingsStack = pushSettingsRoute(settingsStack, SettingsRoute(selectedSection, next))
    }

    fun navigateFromOverview(next: SettingsDestination) {
        navigatingBack = false
        settingsStack = openSettingsDestinationFromOverview(
            stack = settingsStack,
            section = selectedSection,
            destination = next,
        )
    }

    fun selectSection(next: SettingsSection) {
        val updatedStack = selectSettingsSection(settingsStack, next)
        if (updatedStack == settingsStack) return
        navigatingBack = updatedStack.size < settingsStack.size
        settingsStack = updatedStack
    }

    fun navigateBack() {
        if (settingsStack.size > 1) {
            navigatingBack = true
            settingsStack = popSettingsRoute(settingsStack)
        } else {
            goBack()
        }
    }

    BackHandler { navigateBack() }

    val destinationContent: @Composable (SettingsDestination) -> Unit = { page ->
        val scrollState = if (page == SettingsDestination.OVERVIEW) {
            overviewScrollStates.getValue(selectedSection)
        } else {
            settingsScrollStates.getValue(page)
        }
        CompositionLocalProvider(LocalSettingsScrollState provides scrollState) {
            SettingsDestinationContent(
                destination = page,
                selectedSection = selectedSection,
                store = store,
                actions = actions,
                permissionState = permissionHost.state,
                permissionActions = permissionHost.actions,
                requestHomeRole = requestHomeRole,
                onRepeatTutorial = onRepeatTutorial,
                onReplayHomeTour = onReplayHomeTour,
                onReplayMagicBoxTour = onReplayMagicBoxTour,
                onReplayQuickDrawerTour = onReplayQuickDrawerTour,
                onReplayConversationCenterTour = onReplayConversationCenterTour,
                onNavigate = ::navigateTo,
                onOverviewNavigate = ::navigateFromOverview,
                onNavigateBack = ::navigateBack,
                onExitSettings = ::navigateBack,
                onDemoCaptureMoment = onDemoCaptureMoment,
                onIconStyleApplied = onIconStyleApplied,
                onHomeLayoutApplied = onHomeLayoutApplied,
                onPickAppGridSlot = { picker = SettingsPicker.AppGridSlotPicker(it) },
                onPickDrawer = { picker = SettingsPicker.DrawerApps },
                onPickPrivateContainerGateway = {
                    picker = SettingsPicker.PrivateContainerGateway
                },
                onPickWeb = { picker = SettingsPicker.WebApp },
                onPickAi = { picker = SettingsPicker.CuratedAiApp },
                onPickMessagingApp = { picker = SettingsPicker.MessagingApp },
                onPickCallingApp = { picker = SettingsPicker.CallingApp },
                onPickSocialApps = { picker = SettingsPicker.MinkDayApps },
                onAddFolder = { folderPicker.launch(null) },
                onRemoveFolder = { folder ->
                    runCatching {
                        context.contentResolver.releasePersistableUriPermission(
                            android.net.Uri.parse(folder.uri),
                            Intent.FLAG_GRANT_READ_URI_PERMISSION,
                        )
                    }
                    store.removeSearchFolder(folder.uri)
                    fileSearchRepository.invalidateFolders()
                },
            )
        }
    }

    SettingsAdaptiveLayout(
        twoPanelEnabled = store.twoPanelModeForLargeDisplays,
        destination = destination,
        selectedSection = selectedSection,
        onSectionSelected = ::selectSection,
        navigatingBack = navigatingBack,
        showPageBackButton = settingsStack.size > 1,
        overviewContent = { destinationContent(SettingsDestination.OVERVIEW) },
        destinationContent = destinationContent,
    )

    SettingsPickerDialogs(
        picker = picker,
        store = store,
        actions = actions,
        installedApps = installedApps,
        installedShortcuts = installedShortcuts,
        aiProviders = aiProviders,
        allAiApps = allAiApps,
        webApps = webApps,
        messagingProviders = messagingProviders,
        callingApps = callingApps,
        usageInsights = permissionHost.usageInsights,
        onPickerChange = { picker = it },
    )
    if (showFileScopeChoice) {
        FileSearchScopeDialog(
            onChooseFolder = {
                showFileScopeChoice = false
                folderPicker.launch(null)
            },
            onSkip = { showFileScopeChoice = false },
        )
    }
}
