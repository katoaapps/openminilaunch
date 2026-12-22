package com.katoaapps.openminilaunch.features.backup

import com.katoaapps.openminilaunch.data.LauncherStore
import com.katoaapps.openminilaunch.data.WidgetRecipeImportResult
import com.katoaapps.openminilaunch.features.appearance.BundledHomeThemeCatalog
import com.katoaapps.openminilaunch.features.profile.ProfileState
import com.katoaapps.openminilaunch.data.conversationShortcutProviderKey
import com.katoaapps.openminilaunch.model.FontSource
import com.katoaapps.openminilaunch.model.IconSource
import com.katoaapps.openminilaunch.model.defaultCompactHomeLayoutStyle

internal fun LauncherStore.createPortableBackup(
    appVersion: String,
    minkBoardEnvelope: ByteArray? = null,
    minkBoardHomeEnvelope: ByteArray? = null,
): LauncherBackup {
    val profile = profileRepository.state as? ProfileState.Ready
    return LauncherBackup(
        sourceAppVersion = appVersion,
        exportedAtMillis = System.currentTimeMillis(),
        launcher = LauncherBackupLayout(
            appGridAssignments = appGridAssignments.toMap(),
            appFolders = appFolders.toList(),
            appGridOrder = appGridOrder.toList(),
            confirmedAppGridChoices = confirmedAppGridChoices.toList(),
            drawerTargets = drawerTargets.toList(),
            libraryShortcutTargets = libraryShortcutTargets.toList(),
            iconOverrides = appIconOverrides.toMap(),
            desktopWindowPlacements = savedDesktopWindowPlacements.toMap(),
        ),
        settings = LauncherBackupSettings(
            themePreference = themePreference,
            palettePreference = palettePreference,
            hideStatusBar = hideStatusBar,
            alignHomePanelBottom = alignHomePanelBottom,
            twoPanelModeForLargeDisplays = twoPanelModeForLargeDisplays,
            showClock = showClock,
            showDate = showDate,
            showBatteryPercentage = showBatteryPercentage,
            use24HourClock = use24HourClock,
            homePanelColorArgb = homePanelColorArgb,
            watermelonModeEnabled = watermelonModeEnabled,
            homePanelTransparency = homePanelTransparency,
            appBackgroundColorArgb = appBackgroundColorArgb,
            appBackgroundPresetId = appBackgroundPreset?.id,
            iconAppearance = iconAppearance,
            openSoftwareKeyboardOnHome = openSoftwareKeyboardOnHome,
            openSoftwareKeyboardOnDesktopHome = openSoftwareKeyboardOnDesktopHome,
            launcherKeyboardPreferences = launcherKeyboardPreferences,
            includeAppShortcutsInDiscovery = includeAppShortcutsInDiscovery,
            automaticAppBubbleTargets = automaticAppBubbleTargets.toList(),
            minkSpaceMiniAppOrder = minkSpaceMiniAppOrder.filter { it.readyForHome },
            enabledMinkSpaceMiniApps = enabledMinkSpaceMiniApps.filterTo(mutableSetOf()) { it.readyForHome },
            minkSpaceTotalScreenShortcut = MinkSpaceTotalScreenShortcutBackup(
                minkSpaceTotalScreenShortcut,
            ),
            minkSpaceMusicApp = MinkSpaceMusicAppBackup(preferredMusicPackageName),
            sendMessagesAutomatically = sendMessagesAutomatically,
            preferredMessagingPackage = preferredMessagingPackage,
            conversationShortcutVisibility = conversationShortcutVisibilityForBackup(),
            callAutomatically = callAutomatically,
            preferredCallingPackage = preferredCallingPackage,
            quickDrawer = quickDrawerConfig,
            folderIndicatorStyle = folderIndicatorStyle,
            folderAnimationStyle = folderAnimationStyle,
            homeLayoutStyle = homeLayoutStyle,
            compactHomeLayoutStyle = compactHomeLayoutStyle,
            desktopAppLaunchMode = desktopAppLaunchModeForBackup,
            desktopMiniAppBarPlacement = desktopMiniAppBarPlacement,
            desktopMinkBarPlacement = desktopMinkBarPlacement,
            classicHomeSlot = ClassicHomeSlotBackup(classicHomeSlot),
            preferredAiPackage = preferredAiPackage,
            preferredWebPackage = preferredWebPackage,
            usesAutomaticSocialApps = usesAutomaticSocialApps,
            socialPackages = socialPackages.toList(),
            socialGoalHours = socialGoalHours,
            minkAppPauseMode = minkAppPauseMode,
            showMinkDayTab = showMinkDayTab,
            githubUpdateChecksEnabled = githubUpdateChecksEnabled,
            minkPadPreferences = minkPadPreferences.state.value,
            fontAppearance = fontAppearance,
        ),
        // Rich exports never manufacture a rollback projection for the retired flat To-Do store.
        todos = if (minkBoardEnvelope == null) savedTodosForBackup else emptyList(),
        legacyTodosPresent = minkBoardEnvelope == null,
        minkBoardEnvelope = minkBoardEnvelope,
        minkBoardHomeEnvelope = minkBoardHomeEnvelope,
        profile = profile?.card?.copy(hasPortrait = false),
        profileLinks = profile?.links.orEmpty(),
        widgetRecipes = portableWidgetRestoreRecipes(),
        integratedContacts = favoriteIntegratedContactStore.contacts(),
        integratedContactOrder = favoriteIntegratedContactStore.contacts()
            .map { it.id.localId }
            .toSet()
            .let(favoriteContactOrderStore::portableIntegratedOrder),
        favoriteAttentionColors = favoriteAttentionColorStore.colorsForBackup(),
        androidFavoriteAttention = favoriteAndroidAttentionReconciler.createTransfer(),
        androidFavoriteMessaging = favoriteAndroidMessagingReconciler.createTransfer(),
    )
}

internal fun LauncherStore.restorePortableBackup(
    backup: LauncherBackup,
    restoreWidgetPlaceholders: Boolean = true,
): WidgetRecipeImportResult {
    // Android widget IDs, provider-owned configuration, and the MinkSpace widget binding
    // remain installation-local. Portable provider recipes append setup placeholders without
    // replacing widgets that are already configured on this installation.
    if (demoModeEnabled) disableDemoMode()
    val settings = backup.settings
    replaceLauncherSelectionsFromBackup(
        appGridAssignments = backup.launcher.appGridAssignments,
        appFolders = backup.launcher.appFolders,
        appGridOrder = backup.launcher.appGridOrder,
        confirmedAppGridChoices = backup.launcher.confirmedAppGridChoices,
        drawerTargets = settings.quickDrawer?.orderedTargetKeys ?: backup.launcher.drawerTargets,
        libraryShortcutTargets = backup.launcher.libraryShortcutTargets,
    )
    replaceAppIconOverrides(backup.launcher.iconOverrides)
    replaceDesktopWindowPlacements(backup.launcher.desktopWindowPlacements)
    // The board coordinator imports both rich MinkBoard data and legacy flat To-Dos before this
    // settings restore runs. Never repopulate the retired SharedPreferences To-Do runtime.
    profileRepository.replaceFromBackup(backup.profile, backup.profileLinks)

    setTheme(settings.themePreference)
    setPalette(settings.palettePreference)
    updateHideStatusBar(settings.hideStatusBar)
    updateAlignHomePanelBottom(settings.alignHomePanelBottom)
    settings.twoPanelModeForLargeDisplays?.let(::updateTwoPanelModeForLargeDisplays)
    updateShowClock(settings.showClock)
    updateShowDate(settings.showDate)
    updateShowBatteryPercentage(settings.showBatteryPercentage)
    updateUse24HourClock(settings.use24HourClock)
    // Backups written before themes and wallpapers were independently selectable derived their
    // colors from the wallpaper id instead of storing the effective background color.
    val legacyCombinedTheme = settings.appBackgroundPresetId
        ?.takeIf { settings.appBackgroundColorArgb == null }
        ?.let(BundledHomeThemeCatalog::find)
    setHomePanelColor(legacyCombinedTheme?.panelColorArgb ?: settings.homePanelColorArgb)
    if (settings.watermelonModeEnabled) activateWatermelonMode()
    setHomePanelTransparency(settings.homePanelTransparency)
    setAppBackgroundColor(
        legacyCombinedTheme?.backgroundColorArgb ?: settings.appBackgroundColorArgb,
    )
    settings.appBackgroundPresetId?.let(::restoreAppBackgroundPreset)
    when (settings.iconAppearance.source) {
        IconSource.MINK -> useMinkIcons()
        IconSource.SYSTEM -> useSystemIcons()
        IconSource.ICON_PACK -> settings.iconAppearance.iconPackPackage
            ?.let(::useIconPack)
            ?: useMinkIcons()
    }
    setMinkIconColor(settings.iconAppearance.minkIconColorArgb)
    val restoredFontSource = settings.fontAppearance.source
    useFont(if (restoredFontSource == FontSource.CUSTOM && !hasCustomFont) FontSource.DEFAULT else restoredFontSource)
    setFontSizeScale(settings.fontAppearance.sizeScale)
    setFontColor(settings.fontAppearance.colorArgb)

    updateOpenSoftwareKeyboardOnHome(settings.openSoftwareKeyboardOnHome)
    settings.openSoftwareKeyboardOnDesktopHome
        ?.let(::updateOpenSoftwareKeyboardOnDesktopHome)
    settings.launcherKeyboardPreferences?.let(::updateLauncherKeyboardPreferences)
    updateIncludeAppShortcutsInDiscovery(settings.includeAppShortcutsInDiscovery)
    settings.folderIndicatorStyle?.let(::updateFolderIndicatorStyle)
    settings.folderAnimationStyle?.let(::updateFolderAnimationStyle)
    settings.homeLayoutStyle?.let { restoredStyle ->
        updateHomeLayoutStyle(restoredStyle)
        if (settings.compactHomeLayoutStyle == null) {
            updateCompactHomeLayoutStyle(defaultCompactHomeLayoutStyle(restoredStyle))
        }
    }
    settings.compactHomeLayoutStyle?.let(::updateCompactHomeLayoutStyle)
    settings.desktopAppLaunchMode?.let(::updateDesktopAppLaunchMode)
    settings.desktopMiniAppBarPlacement?.let(::updateDesktopMiniAppBarPlacement)
    settings.desktopMinkBarPlacement?.let(::updateDesktopMinkBarPlacement)
    settings.classicHomeSlot?.let { updateClassicHomeSlot(it.slot) }
    replaceAutomaticAppBubbleTargets(settings.automaticAppBubbleTargets)
    if (settings.minkSpaceMiniAppOrder != null && settings.enabledMinkSpaceMiniApps != null) {
        replaceMinkSpacePreferencesFromBackup(
            order = settings.minkSpaceMiniAppOrder,
            enabledMiniApps = settings.enabledMinkSpaceMiniApps,
        )
    }
    settings.minkSpaceTotalScreenShortcut?.let { shortcut ->
        setMinkSpaceTotalScreenShortcut(shortcut.miniApp)
    }
    settings.minkSpaceMusicApp?.let { musicApp ->
        setPreferredMusicPackage(musicApp.packageName)
    }
    updateSendMessagesAutomatically(settings.sendMessagesAutomatically)
    settings.preferredMessagingPackage?.let(::setPreferredMessagingApp)
        ?: resetPreferredMessagingApp()
    settings.conversationShortcutVisibility?.let { visibility ->
        if (visibility.usesAllProviders) {
            useAllConversationShortcutProviders()
        } else {
            val personalSerial = personalLauncherUserSerial
            val appTargets = launcherAppTargetsForRestore()
            val providerKeys = visibility.providers.mapNotNull { provider ->
                val serial = if (!provider.workProfile) {
                    personalSerial
                } else {
                    appTargets.asSequence()
                        .filter { target ->
                            target.packageName == provider.packageName && target.isWorkProfile
                        }
                        .map { it.userSerial }
                        .distinct()
                        .singleOrNull()
                } ?: return@mapNotNull null
                conversationShortcutProviderKey(provider.packageName, serial)
            }.toSet()
            replaceVisibleConversationShortcutProviders(providerKeys)
        }
    }
    updateCallAutomatically(settings.callAutomatically)
    settings.preferredCallingPackage?.let(::setPreferredCallingApp)
        ?: resetPreferredCallingApp()
    settings.quickDrawer?.let { quickDrawer ->
        updateShowMinkPadInQuickDrawer(quickDrawer.showMinkPad)
        updateShowPrivateSpaceInQuickDrawer(quickDrawer.showPrivateSpace)
        updateShowWorkProfileInQuickDrawer(quickDrawer.showWorkProfile)
        setQuickDrawerColor(quickDrawer.colorArgb)
    }
    settings.preferredAiPackage?.let(::setPreferredAiApp) ?: resetPreferredAiApp()
    settings.preferredWebPackage?.let(::setPreferredWebApp) ?: resetPreferredWebApp()

    updateSocialGoalHours(settings.socialGoalHours)
    updateMinkAppPauseMode(settings.minkAppPauseMode)
    settings.showMinkDayTab?.let(::updateShowMinkDayTab)
    if (settings.usesAutomaticSocialApps) clearSocialApps()
    else replaceSocialApps(settings.socialPackages.toSet())

    setGitHubUpdateChecksEnabled(settings.githubUpdateChecksEnabled)
    settings.minkPadPreferences?.let(minkPadPreferences::update)
    backup.integratedContacts?.let { importedContacts ->
        favoriteIntegratedContactStore.mergeFromBackup(importedContacts)
        backup.integratedContactOrder?.let { importedOrder ->
            val availableIds = favoriteIntegratedContactStore.contacts()
                .map { it.id.localId }
                .toSet()
            favoriteContactOrderStore.restoreIntegratedOrder(
                importedOrder.filter(availableIds::contains),
            )
        }
    }
    backup.favoriteAttentionColors?.let(favoriteAttentionColorStore::mergeFromBackup)
    favoriteAndroidAttentionReconciler.restore(backup.androidFavoriteAttention)
    favoriteAndroidMessagingReconciler.restore(backup.androidFavoriteMessaging)

    return if (restoreWidgetPlaceholders) {
        importWidgetRestoreRecipes(backup.widgetRecipes)
    } else {
        WidgetRecipeImportResult(
            added = 0,
            alreadyPresent = 0,
            skippedAtLimit = 0,
        )
    }
}

private fun LauncherStore.conversationShortcutVisibilityForBackup():
    ConversationShortcutVisibilityBackup {
    if (usesAllConversationShortcutProviders) {
        return ConversationShortcutVisibilityBackup(usesAllProviders = true)
    }
    val personalSerial = personalLauncherUserSerial
    return ConversationShortcutVisibilityBackup(
        usesAllProviders = false,
        providers = visibleConversationShortcutProviderKeys.mapNotNull { providerKey ->
            val separator = providerKey.indexOf(':')
            if (separator <= 0 || separator == providerKey.lastIndex) return@mapNotNull null
            val serial = providerKey.substring(0, separator).toLongOrNull()
                ?: return@mapNotNull null
            val packageName = providerKey.substring(separator + 1).takeIf(String::isNotBlank)
                ?: return@mapNotNull null
            PortableConversationShortcutProvider(
                packageName = packageName,
                workProfile = serial != personalSerial,
            )
        }.distinct(),
    )
}
