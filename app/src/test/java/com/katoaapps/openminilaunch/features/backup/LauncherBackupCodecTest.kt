package com.katoaapps.openminilaunch.features.backup

import com.katoaapps.openminilaunch.features.contacts.AndroidFavoriteAttentionTransfer
import com.katoaapps.openminilaunch.features.contacts.AndroidFavoriteAttentionTransferEntry
import com.katoaapps.openminilaunch.features.contacts.AndroidFavoriteAttentionTransfers
import com.katoaapps.openminilaunch.features.contacts.AndroidFavoriteIdentityCandidate
import com.katoaapps.openminilaunch.features.contacts.AndroidFavoriteIdentityKind
import com.katoaapps.openminilaunch.features.contacts.AndroidFavoriteMessagingTransfer
import com.katoaapps.openminilaunch.features.contacts.AndroidFavoriteMessagingTransferEntry
import com.katoaapps.openminilaunch.features.contacts.PortableFavoriteEndpointMapping
import com.katoaapps.openminilaunch.features.contacts.PortableFavoriteMessagingClient
import com.katoaapps.openminilaunch.features.minkspace.MinkSpaceMiniApp
import com.katoaapps.openminilaunch.features.profile.ProfileCard
import com.katoaapps.openminilaunch.features.profile.ProfileLink
import com.katoaapps.openminilaunch.features.profile.ProfileLinkType
import com.katoaapps.openminilaunch.model.AppFolderConfig
import com.katoaapps.openminilaunch.model.AppFolderAnimationStyle
import com.katoaapps.openminilaunch.model.AppFolderColorMode
import com.katoaapps.openminilaunch.model.AppFolderIndicatorStyle
import com.katoaapps.openminilaunch.model.AppGridAssignment
import com.katoaapps.openminilaunch.model.AppGridSlot
import com.katoaapps.openminilaunch.model.CompactHomeLayoutStyle
import com.katoaapps.openminilaunch.model.DesktopAppLaunchMode
import com.katoaapps.openminilaunch.model.DesktopEdgeBarPlacement
import com.katoaapps.openminilaunch.model.DesktopEdgeBarSide
import com.katoaapps.openminilaunch.model.DesktopEdgeBarVerticalAnchor
import com.katoaapps.openminilaunch.model.DesktopWindowPlacement
import com.katoaapps.openminilaunch.model.FontAppearance
import com.katoaapps.openminilaunch.model.FontSource
import com.katoaapps.openminilaunch.model.FavoriteContactId
import com.katoaapps.openminilaunch.model.FavoriteIntegratedContact
import com.katoaapps.openminilaunch.model.FavoriteIntegratedContactKind
import com.katoaapps.openminilaunch.model.FavoriteIntegratedContactNameSource
import com.katoaapps.openminilaunch.model.IconAppearance
import com.katoaapps.openminilaunch.model.HomeLayoutStyle
import com.katoaapps.openminilaunch.model.IntegratedContactCallEndpoint
import com.katoaapps.openminilaunch.model.IntegratedContactEndpoint
import com.katoaapps.openminilaunch.model.ProviderAddressType
import com.katoaapps.openminilaunch.model.MinkAppPauseMode
import com.katoaapps.openminilaunch.model.LauncherKeyboardColorSource
import com.katoaapps.openminilaunch.model.LauncherKeyboardHeightPreset
import com.katoaapps.openminilaunch.model.LauncherKeyboardLayout
import com.katoaapps.openminilaunch.model.LauncherKeyboardPreferences
import com.katoaapps.openminilaunch.model.LauncherKeyboardStyle
import com.katoaapps.openminilaunch.model.LauncherIconOverride
import com.katoaapps.openminilaunch.model.PalettePreference
import com.katoaapps.openminilaunch.model.QuickDrawerConfig
import com.katoaapps.openminilaunch.model.ThemePreference
import com.katoaapps.openminilaunch.model.WidgetGridSize
import com.katoaapps.openminilaunch.model.WidgetProviderIdentity
import com.katoaapps.openminilaunch.model.WidgetRestoreRecipe
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherBackupCodecTest {
    @Test fun conversationShortcutVisibilitySurvivesPortableBackupRoundTrip() {
        val sample = sampleBackup(twoPanelMode = true)
        val visibility = ConversationShortcutVisibilityBackup(
            usesAllProviders = false,
            providers = listOf(
                PortableConversationShortcutProvider("com.whatsapp", workProfile = false),
                PortableConversationShortcutProvider("com.slack", workProfile = true),
            ),
        )

        val restored = LauncherBackupCodec.decode(
            LauncherBackupCodec.encode(
                sample.copy(settings = sample.settings.copy(
                    conversationShortcutVisibility = visibility,
                )),
            ),
        )

        assertEquals(visibility, restored.settings.conversationShortcutVisibility)
    }

    @Test fun oldBackupLeavesConversationShortcutVisibilityUnspecified() {
        val json = JSONObject(LauncherBackupCodec.encode(sampleBackup(twoPanelMode = true)))
        json.getJSONObject("settings").getJSONObject("messaging")
            .remove("shortcutVisibility")

        assertNull(
            LauncherBackupCodec.decode(json.toString()).settings.conversationShortcutVisibility,
        )
    }

    @Test fun classicHomeLayoutSurvivesPortableBackupRoundTrip() {
        val sample = sampleBackup(twoPanelMode = true)
        val restored = LauncherBackupCodec.decode(
            LauncherBackupCodec.encode(
                sample.copy(
                    settings = sample.settings.copy(
                        homeLayoutStyle = HomeLayoutStyle.CLASSIC,
                        compactHomeLayoutStyle = CompactHomeLayoutStyle.MINK,
                        classicHomeSlot = ClassicHomeSlotBackup(AppGridSlot.FILES),
                    ),
                ),
            ),
        )

        assertEquals(HomeLayoutStyle.CLASSIC, restored.settings.homeLayoutStyle)
        assertEquals(
            CompactHomeLayoutStyle.MINK,
            restored.settings.compactHomeLayoutStyle,
        )
        assertEquals(AppGridSlot.FILES, restored.settings.classicHomeSlot?.slot)
    }

    @Test fun oldBackupLeavesHomeLayoutPreferenceAlone() {
        val json = JSONObject(LauncherBackupCodec.encode(sampleBackup(twoPanelMode = true)))
        json.getJSONObject("settings").optJSONObject("appGrid")?.remove("homeLayoutStyle")
        json.getJSONObject("settings").optJSONObject("appGrid")
            ?.remove("compactHomeLayoutStyle")
        json.getJSONObject("settings").optJSONObject("appGrid")?.remove("classicHomeSlot")

        assertNull(LauncherBackupCodec.decode(json.toString()).settings.homeLayoutStyle)
        assertNull(
            LauncherBackupCodec.decode(json.toString()).settings.compactHomeLayoutStyle,
        )
        assertNull(LauncherBackupCodec.decode(json.toString()).settings.classicHomeSlot)
    }

    @Test fun desktopHomeLayoutSurvivesPortableBackupRoundTrip() {
        val sample = sampleBackup(twoPanelMode = true)
        val miniAppPlacement = DesktopEdgeBarPlacement(
            side = DesktopEdgeBarSide.LEFT,
            verticalAnchor = DesktopEdgeBarVerticalAnchor.BOTTOM,
        )
        val minkBarPlacement = DesktopEdgeBarPlacement(
            side = DesktopEdgeBarSide.RIGHT,
            verticalAnchor = DesktopEdgeBarVerticalAnchor.TOP,
        )
        val restored = LauncherBackupCodec.decode(
            LauncherBackupCodec.encode(
                sample.copy(
                    settings = sample.settings.copy(
                        homeLayoutStyle = HomeLayoutStyle.DESKTOP,
                        desktopAppLaunchMode = DesktopAppLaunchMode.WINDOW,
                        desktopMiniAppBarPlacement = miniAppPlacement,
                        desktopMinkBarPlacement = minkBarPlacement,
                        openSoftwareKeyboardOnDesktopHome = true,
                    ),
                ),
            ),
        )

        assertEquals(HomeLayoutStyle.DESKTOP, restored.settings.homeLayoutStyle)
        assertEquals(DesktopAppLaunchMode.WINDOW, restored.settings.desktopAppLaunchMode)
        assertEquals(miniAppPlacement, restored.settings.desktopMiniAppBarPlacement)
        assertEquals(minkBarPlacement, restored.settings.desktopMinkBarPlacement)
        assertEquals(true, restored.settings.openSoftwareKeyboardOnDesktopHome)
    }

    @Test fun oldBackupLeavesDesktopHomeKeyboardPreferenceAlone() {
        val restored = LauncherBackupCodec.decode(
            LauncherBackupCodec.encode(sampleBackup(twoPanelMode = true)),
        )

        assertNull(restored.settings.openSoftwareKeyboardOnDesktopHome)
    }

    @Test fun oldBackupLeavesDesktopAppLaunchModeAlone() {
        val json = JSONObject(LauncherBackupCodec.encode(sampleBackup(twoPanelMode = true)))
        json.getJSONObject("settings").optJSONObject("appGrid")
            ?.remove("desktopAppLaunchMode")

        assertNull(LauncherBackupCodec.decode(json.toString()).settings.desktopAppLaunchMode)
    }

    @Test fun oldBackupLeavesDesktopEdgeBarPlacementsAlone() {
        val json = JSONObject(LauncherBackupCodec.encode(sampleBackup(twoPanelMode = true)))
        json.getJSONObject("settings").optJSONObject("appGrid")?.apply {
            remove("desktopMiniAppBarPlacement")
            remove("desktopMinkBarPlacement")
        }

        val restored = LauncherBackupCodec.decode(json.toString()).settings

        assertNull(restored.desktopMiniAppBarPlacement)
        assertNull(restored.desktopMinkBarPlacement)
    }

    @Test fun desktopWindowPlacementsSurvivePortableBackupRoundTrip() {
        val sample = sampleBackup(twoPanelMode = true)
        val placements = mapOf(
            "app:0:com.example/.MainActivity" to DesktopWindowPlacement.LEFT,
            "app:0:com.example.notes/.MainActivity" to DesktopWindowPlacement.UPPER_CENTER,
        )

        val restored = LauncherBackupCodec.decode(
            LauncherBackupCodec.encode(
                sample.copy(
                    launcher = sample.launcher.copy(desktopWindowPlacements = placements),
                ),
            ),
        )

        assertEquals(placements, restored.launcher.desktopWindowPlacements)
    }

    @Test fun oldBackupDefaultsToNoDesktopWindowPlacements() {
        val json = JSONObject(LauncherBackupCodec.encode(sampleBackup(twoPanelMode = true)))
        json.getJSONObject("launcher").remove("desktopWindowPlacements")

        assertTrue(
            LauncherBackupCodec.decode(json.toString())
                .launcher.desktopWindowPlacements.isEmpty(),
        )
    }

    @Test fun classicMiniAppsDefaultSurvivesPortableBackupRoundTrip() {
        val sample = sampleBackup(twoPanelMode = true)
        val restored = LauncherBackupCodec.decode(
            LauncherBackupCodec.encode(
                sample.copy(
                    settings = sample.settings.copy(
                        classicHomeSlot = ClassicHomeSlotBackup(null),
                    ),
                ),
            ),
        )

        assertEquals(null, restored.settings.classicHomeSlot?.slot)
        assertTrue(restored.settings.classicHomeSlot != null)
    }

    @Test fun minkDayTabAndPerAppIconsSurvivePortableBackupRoundTrip() {
        val targetKey = "app:0:com.example/.MainActivity"
        val override = LauncherIconOverride("com.example.icons", "custom_mail")
        val sample = sampleBackup(twoPanelMode = true)
        val original = sample.copy(
            launcher = sample.launcher.copy(iconOverrides = mapOf(targetKey to override)),
            settings = sample.settings.copy(showMinkDayTab = false),
        )

        val restored = LauncherBackupCodec.decode(LauncherBackupCodec.encode(original))

        assertEquals(mapOf(targetKey to override), restored.launcher.iconOverrides)
        assertEquals(false, restored.settings.showMinkDayTab)
    }

    @Test fun oldBackupLeavesMinkDayTabPreferenceAlone() {
        val json = JSONObject(LauncherBackupCodec.encode(sampleBackup(twoPanelMode = true)))
        json.getJSONObject("settings").getJSONObject("minkDay").remove("showTab")

        assertNull(LauncherBackupCodec.decode(json.toString()).settings.showMinkDayTab)
    }

    @Test fun launcherKeyboardPreferencesSurvivePortableBackupRoundTrip() {
        val keyboard = LauncherKeyboardPreferences(
            useMinkKeyboard = false,
            style = LauncherKeyboardStyle.OUTLINED_SECONDARY,
            layout = LauncherKeyboardLayout.DVORAK,
            colorSource = LauncherKeyboardColorSource.CUSTOM,
            customPrimaryArgb = 0xFF123456.toInt(),
            customSecondaryArgb = 0xFFABCDEF.toInt(),
            keyColorOverrideArgb = 0xFF2468AC.toInt(),
            splitOnWideDisplays = true,
            hapticFeedbackEnabled = false,
            heightDp = 321f,
            portraitHeightPreset = LauncherKeyboardHeightPreset.TALL,
        )
        val sample = sampleBackup(twoPanelMode = true)
        val restored = LauncherBackupCodec.decode(
            LauncherBackupCodec.encode(sample.copy(settings = sample.settings.copy(launcherKeyboardPreferences = keyboard))),
        )
        assertEquals(keyboard, restored.settings.launcherKeyboardPreferences)
    }

    @Test fun olderBackupWithoutLauncherKeyboardLeavesCurrentPreferencesAlone() {
        val sample = sampleBackup(twoPanelMode = true)
        val json = JSONObject(
            LauncherBackupCodec.encode(
                sample.copy(
                    settings = sample.settings.copy(
                        launcherKeyboardPreferences = LauncherKeyboardPreferences(),
                    ),
                ),
            ),
        )
        json.getJSONObject("settings").getJSONObject("magicBox").remove("launcherKeyboard")
        assertNull(LauncherBackupCodec.decode(json.toString()).settings.launcherKeyboardPreferences)
    }

    @Test fun olderLauncherKeyboardBackupDefaultsToMinkKeyboard() {
        val sample = sampleBackup(twoPanelMode = true)
        val json = JSONObject(
            LauncherBackupCodec.encode(
                sample.copy(
                    settings = sample.settings.copy(
                        launcherKeyboardPreferences = LauncherKeyboardPreferences(useMinkKeyboard = false),
                    ),
                ),
            ),
        )
        json.getJSONObject("settings")
            .getJSONObject("magicBox")
            .getJSONObject("launcherKeyboard")
            .remove("useMinkKeyboard")

        assertEquals(
            true,
            LauncherBackupCodec.decode(json.toString())
                .settings.launcherKeyboardPreferences
                ?.useMinkKeyboard,
        )
    }

    @Test fun palettePreferenceSurvivesPortableBackupRoundTrip() {
        val sample = sampleBackup(twoPanelMode = true)
        val original = sample.copy(
            settings = sample.settings.copy(palettePreference = PalettePreference.SYSTEM),
        )

        val restored = LauncherBackupCodec.decode(LauncherBackupCodec.encode(original))

        assertEquals(PalettePreference.SYSTEM, restored.settings.palettePreference)
    }

    @Test fun olderBackupWithoutPaletteUsesMink() {
        val json = JSONObject(LauncherBackupCodec.encode(sampleBackup(twoPanelMode = true)))
        json.getJSONObject("settings").getJSONObject("appearance").remove("palette")

        assertEquals(
            PalettePreference.MINK,
            LauncherBackupCodec.decode(json.toString()).settings.palettePreference,
        )
    }

    @Test fun twoPanelPreferenceSurvivesPortableBackupRoundTrip() {
        val restored = LauncherBackupCodec.decode(LauncherBackupCodec.encode(sampleBackup(twoPanelMode = true)))

        assertEquals(true, restored.settings.twoPanelModeForLargeDisplays)
    }

    @Test fun explicitTwoPanelOptOutSurvivesPortableBackupRoundTrip() {
        val restored = LauncherBackupCodec.decode(LauncherBackupCodec.encode(sampleBackup(twoPanelMode = false)))

        assertEquals(false, restored.settings.twoPanelModeForLargeDisplays)
    }

    @Test fun olderBackupWithoutTwoPanelPreferenceLeavesCurrentDefaultAlone() {
        val json = JSONObject(LauncherBackupCodec.encode(sampleBackup(twoPanelMode = true)))
        json.getJSONObject("settings").getJSONObject("appearance")
            .remove("twoPanelModeForLargeDisplays")

        assertNull(LauncherBackupCodec.decode(json.toString()).settings.twoPanelModeForLargeDisplays)
    }

    @Test fun minkSpacePreferencesSurvivePortableBackupRoundTrip() {
        val sample = sampleBackup(twoPanelMode = true)
        val original = sample.copy(
            settings = sample.settings.copy(
                minkSpaceTotalScreenShortcut = MinkSpaceTotalScreenShortcutBackup(
                    MinkSpaceMiniApp.MEDIA,
                ),
                minkSpaceMusicApp = MinkSpaceMusicAppBackup("com.example.player"),
            ),
        )
        val encoded = LauncherBackupCodec.encode(original)
        val restored = LauncherBackupCodec.decode(encoded)

        assertEquals(6, JSONObject(encoded).getInt("schemaVersion"))
        assertEquals(
            listOf(
                MinkSpaceMiniApp.MUSIC,
                MinkSpaceMiniApp.TODO,
                MinkSpaceMiniApp.CALCULATOR,
                MinkSpaceMiniApp.VCARD,
            ),
            restored.settings.minkSpaceMiniAppOrder,
        )
        assertEquals(
            setOf(MinkSpaceMiniApp.TODO, MinkSpaceMiniApp.MUSIC),
            restored.settings.enabledMinkSpaceMiniApps,
        )
        assertEquals(
            MinkSpaceTotalScreenShortcutBackup(MinkSpaceMiniApp.MEDIA),
            restored.settings.minkSpaceTotalScreenShortcut,
        )
        assertEquals(
            MinkSpaceMusicAppBackup("com.example.player"),
            restored.settings.minkSpaceMusicApp,
        )
    }

    @Test fun richMinkBoardEnvelopeIsAuthoritativeAndSurvivesRoundTrip() {
        val envelope = "encrypted-board-data".toByteArray()
        val homeEnvelope = "encrypted-home-data".toByteArray()
        val encoded = LauncherBackupCodec.encode(
            sampleBackup(twoPanelMode = true).copy(
                todos = listOf(
                    com.katoaapps.openminilaunch.features.minkspace.todo.TodoItem(
                        id = "legacy",
                        text = "must not leak",
                        completed = false,
                    ),
                ),
                minkBoardEnvelope = envelope,
                minkBoardHomeEnvelope = homeEnvelope,
            ),
        )
        val json = JSONObject(encoded)
        val restored = LauncherBackupCodec.decode(encoded)

        assertFalse(json.has("todos"))
        assertTrue(json.has("minkBoard"))
        assertTrue(json.has("minkBoardHome"))
        assertTrue(checkNotNull(restored.minkBoardEnvelope).contentEquals(envelope))
        assertTrue(checkNotNull(restored.minkBoardHomeEnvelope).contentEquals(homeEnvelope))
        assertTrue(restored.todos.isEmpty())
    }

    @Test(expected = IllegalArgumentException::class)
    fun homeSettingsWithoutRichMinkBoardDataAreRejected() {
        val json = JSONObject(LauncherBackupCodec.encode(sampleBackup(twoPanelMode = true)))
        json.put("minkBoardHome", java.util.Base64.getEncoder().encodeToString("orphan".toByteArray()))

        LauncherBackupCodec.decode(json.toString())
    }

    @Test fun disabledTotalScreenShortcutSurvivesPortableBackupRoundTrip() {
        val sample = sampleBackup(twoPanelMode = true)
        val original = sample.copy(
            settings = sample.settings.copy(
                minkSpaceTotalScreenShortcut = MinkSpaceTotalScreenShortcutBackup(null),
            ),
        )

        val restored = LauncherBackupCodec.decode(LauncherBackupCodec.encode(original))

        assertEquals(
            MinkSpaceTotalScreenShortcutBackup(null),
            restored.settings.minkSpaceTotalScreenShortcut,
        )
    }

    @Test fun systemSelectedMusicAppSurvivesPortableBackupRoundTrip() {
        val sample = sampleBackup(twoPanelMode = true)
        val original = sample.copy(
            settings = sample.settings.copy(
                minkSpaceMusicApp = MinkSpaceMusicAppBackup(null),
            ),
        )

        val restored = LauncherBackupCodec.decode(LauncherBackupCodec.encode(original))

        assertEquals(MinkSpaceMusicAppBackup(null), restored.settings.minkSpaceMusicApp)
    }

    @Test fun olderMinkSpaceBackupLeavesMusicAppPreferenceAlone() {
        val json = JSONObject(LauncherBackupCodec.encode(sampleBackup(twoPanelMode = true)))
        json.getJSONObject("settings").getJSONObject("minkSpace").remove("musicAppPackage")

        val restored = LauncherBackupCodec.decode(json.toString())

        assertNull(restored.settings.minkSpaceMusicApp)
    }

    @Test fun backupWithoutMinkSpaceLeavesCurrentPreferencesAlone() {
        val json = JSONObject(LauncherBackupCodec.encode(sampleBackup(twoPanelMode = true)))
        json.getJSONObject("settings").remove("minkSpace")

        val restored = LauncherBackupCodec.decode(json.toString())

        assertNull(restored.settings.minkSpaceMiniAppOrder)
        assertNull(restored.settings.enabledMinkSpaceMiniApps)
        assertNull(restored.settings.minkSpaceTotalScreenShortcut)
        assertNull(restored.settings.minkSpaceMusicApp)
    }

    @Test fun bundledWallpaperSelectionSurvivesPortableBackupRoundTrip() {
        val sample = sampleBackup(twoPanelMode = true)
        val original = sample.copy(
            settings = sample.settings.copy(
                appBackgroundPresetId = "mink-07",
            ),
        )

        val restored = LauncherBackupCodec.decode(LauncherBackupCodec.encode(original))

        assertEquals("mink-07", restored.settings.appBackgroundPresetId)
    }

    @Test fun olderBackupWithoutBundledWallpaperHasNoPresetSelection() {
        val json = JSONObject(LauncherBackupCodec.encode(sampleBackup(twoPanelMode = true)))
        json.getJSONObject("settings").getJSONObject("appearance").remove("appBackgroundPresetId")

        assertNull(LauncherBackupCodec.decode(json.toString()).settings.appBackgroundPresetId)
    }

    @Test fun fontAppearanceSurvivesPortableBackupRoundTrip() {
        val original = sampleBackup(twoPanelMode = true).let { sample ->
            sample.copy(
                settings = sample.settings.copy(
                    fontAppearance = FontAppearance(
                        source = FontSource.SERIF,
                        sizeScale = 1.3f,
                        colorArgb = 0xFF123456.toInt(),
                    ),
                ),
            )
        }

        val restored = LauncherBackupCodec.decode(LauncherBackupCodec.encode(original))

        assertEquals(original.settings.fontAppearance, restored.settings.fontAppearance)
    }

    @Test fun olderBackupWithoutFontAppearanceUsesDefaults() {
        val json = JSONObject(LauncherBackupCodec.encode(sampleBackup(twoPanelMode = true)))
        val appearance = json.getJSONObject("settings").getJSONObject("appearance")
        appearance.remove("fontSource")
        appearance.remove("fontSizeScale")
        appearance.remove("fontColorArgb")
        appearance.remove("customFontName")

        assertEquals(FontAppearance(), LauncherBackupCodec.decode(json.toString()).settings.fontAppearance)
    }

    @Test fun callingPreferencesSurvivePortableBackupRoundTrip() {
        val original = sampleBackup(twoPanelMode = true).let { sample ->
            sample.copy(
                settings = sample.settings.copy(
                    callAutomatically = true,
                    preferredCallingPackage = "com.example.phone",
                ),
            )
        }

        val restored = LauncherBackupCodec.decode(LauncherBackupCodec.encode(original))

        assertEquals(true, restored.settings.callAutomatically)
        assertEquals("com.example.phone", restored.settings.preferredCallingPackage)
    }

    @Test fun olderBackupWithoutCallingPreferencesUsesSafeDefaults() {
        val json = JSONObject(LauncherBackupCodec.encode(sampleBackup(twoPanelMode = true)))
        json.getJSONObject("settings").remove("calling")

        val restored = LauncherBackupCodec.decode(json.toString())

        assertEquals(false, restored.settings.callAutomatically)
        assertNull(restored.settings.preferredCallingPackage)
    }

    @Test fun quickDrawerPreferencesSurvivePortableBackupRoundTrip() {
        val sample = sampleBackup(twoPanelMode = true)
        val original = sample.copy(
            settings = sample.settings.copy(
                quickDrawer = QuickDrawerConfig(
                    orderedTargetKeys = listOf("app:0:com.example/.MainActivity"),
                    showMinkPad = false,
                    showPrivateSpace = false,
                    showWorkProfile = false,
                    colorArgb = 0xFF123456.toInt(),
                ),
            ),
        )

        val restored = LauncherBackupCodec.decode(LauncherBackupCodec.encode(original))

        assertEquals(original.settings.quickDrawer, restored.settings.quickDrawer)
    }

    @Test fun appFolderAssignmentsSurvivePortableBackupRoundTrip() {
        val sample = sampleBackup(twoPanelMode = true)
        val folder = AppFolderConfig(
            id = "folder-1",
            customName = "Travel",
            orderedTargetKeys = listOf(
                "app:0:com.example.maps/.MainActivity",
                "app:0:com.example.transit/.MainActivity",
            ),
            colorMode = AppFolderColorMode.CUSTOM,
            colorArgb = 0xFF123456.toInt(),
            retainAsContainer = true,
        )
        val singleTargetFolder = folder.copy(
            id = "folder-2",
            customName = "Maps",
            orderedTargetKeys = listOf(folder.orderedTargetKeys.first()),
            retainAsContainer = false,
        )
        val original = sample.copy(
            launcher = sample.launcher.copy(
                appGridAssignments = mapOf(
                    AppGridSlot.NOTE to AppGridAssignment.Target("app:0:com.example.notes/.MainActivity"),
                    AppGridSlot.EVENT to AppGridAssignment.Folder(folder.id),
                    AppGridSlot.EXTRA to AppGridAssignment.Folder(singleTargetFolder.id),
                ),
                appFolders = listOf(folder, singleTargetFolder),
            ),
        )

        val restored = LauncherBackupCodec.decode(LauncherBackupCodec.encode(original))

        assertEquals(original.launcher.appGridAssignments, restored.launcher.appGridAssignments)
        assertEquals(original.launcher.appFolders, restored.launcher.appFolders)
    }

    @Test fun folderIndicatorStyleSurvivesPortableBackupRoundTrip() {
        val sample = sampleBackup(twoPanelMode = true)
        val original = sample.copy(
            settings = sample.settings.copy(folderIndicatorStyle = AppFolderIndicatorStyle.GRID),
        )

        val restored = LauncherBackupCodec.decode(LauncherBackupCodec.encode(original))

        assertEquals(AppFolderIndicatorStyle.GRID, restored.settings.folderIndicatorStyle)
    }

    @Test fun folderAnimationStyleSurvivesPortableBackupRoundTrip() {
        val sample = sampleBackup(twoPanelMode = true)
        val original = sample.copy(
            settings = sample.settings.copy(folderAnimationStyle = AppFolderAnimationStyle.RIPPLE),
        )

        val restored = LauncherBackupCodec.decode(LauncherBackupCodec.encode(original))

        assertEquals(AppFolderAnimationStyle.RIPPLE, restored.settings.folderAnimationStyle)
    }

    @Test fun backupWithoutFolderIndicatorStyleLeavesCurrentPreferenceAlone() {
        val json = JSONObject(LauncherBackupCodec.encode(sampleBackup(twoPanelMode = true)))
        json.getJSONObject("settings").remove("appGrid")

        val restored = LauncherBackupCodec.decode(json.toString())

        assertNull(restored.settings.folderIndicatorStyle)
    }

    @Test fun backupWithoutFolderAnimationStyleLeavesCurrentPreferenceAlone() {
        val sample = sampleBackup(twoPanelMode = true)
        val original = sample.copy(
            settings = sample.settings.copy(folderIndicatorStyle = AppFolderIndicatorStyle.GRID),
        )
        val json = JSONObject(LauncherBackupCodec.encode(original))
        json.getJSONObject("settings").getJSONObject("appGrid").remove("folderAnimationStyle")

        val restored = LauncherBackupCodec.decode(json.toString())

        assertNull(restored.settings.folderAnimationStyle)
    }

    @Test fun unknownFolderPresentationStylesAreIgnored() {
        val sample = sampleBackup(twoPanelMode = true)
        val original = sample.copy(
            settings = sample.settings.copy(
                folderIndicatorStyle = AppFolderIndicatorStyle.GRID,
                folderAnimationStyle = AppFolderAnimationStyle.RIPPLE,
            ),
        )
        val json = JSONObject(LauncherBackupCodec.encode(original))
        json.getJSONObject("settings").getJSONObject("appGrid").apply {
            put("folderIndicatorStyle", "FUTURE_INDICATOR")
            put("folderAnimationStyle", "FUTURE_ANIMATION")
        }

        val restored = LauncherBackupCodec.decode(json.toString())

        assertNull(restored.settings.folderIndicatorStyle)
        assertNull(restored.settings.folderAnimationStyle)
    }

    @Test fun olderFolderColorWithoutModeRestoresAsCustom() {
        val sample = sampleBackup(twoPanelMode = true)
        val folder = AppFolderConfig(
            id = "folder-1",
            orderedTargetKeys = listOf(
                "app:0:com.example.maps/.MainActivity",
                "app:0:com.example.transit/.MainActivity",
            ),
            colorMode = AppFolderColorMode.CUSTOM,
            colorArgb = 0xFF123456.toInt(),
        )
        val original = sample.copy(
            launcher = sample.launcher.copy(
                appGridAssignments = mapOf(AppGridSlot.EVENT to AppGridAssignment.Folder(folder.id)),
                appFolders = listOf(folder),
            ),
        )
        val json = JSONObject(LauncherBackupCodec.encode(original))
        json.getJSONObject("launcher")
            .getJSONArray("appFolders")
            .getJSONObject(0)
            .remove("colorMode")

        val restored = LauncherBackupCodec.decode(json.toString()).launcher.appFolders.single()

        assertEquals(AppFolderColorMode.CUSTOM, restored.colorMode)
        assertEquals(0xFF123456.toInt(), restored.colorArgb)
    }

    @Test fun appFolderWritesFirstItemForPreFolderBackupReaders() {
        val sample = sampleBackup(twoPanelMode = true)
        val folder = AppFolderConfig(
            id = "folder-1",
            orderedTargetKeys = listOf(
                "app:0:com.example.maps/.MainActivity",
                "app:0:com.example.transit/.MainActivity",
            ),
        )
        val backup = sample.copy(
            launcher = sample.launcher.copy(
                appGridAssignments = mapOf(
                    AppGridSlot.EVENT to AppGridAssignment.Folder(folder.id),
                ),
                appFolders = listOf(folder),
            ),
        )

        val launcherJson = JSONObject(LauncherBackupCodec.encode(backup))
            .getJSONObject("launcher")

        assertEquals(
            folder.orderedTargetKeys.first(),
            launcherJson.getJSONObject("shortcutTargets").getString(AppGridSlot.EVENT.name),
        )
    }

    @Test fun targetAssignmentsRestoreFromLegacyShortcutTargets() {
        val sample = sampleBackup(twoPanelMode = true)
        val original = sample.copy(
            launcher = sample.launcher.copy(
                appGridAssignments = mapOf(
                    AppGridSlot.NOTE to AppGridAssignment.Target("app:0:com.example.notes/.MainActivity"),
                ),
            ),
        )
        val json = JSONObject(LauncherBackupCodec.encode(original))
        json.getJSONObject("launcher").apply {
            remove("appGridAssignments")
            remove("appFolders")
        }

        val restored = LauncherBackupCodec.decode(json.toString())

        assertEquals(original.launcher.appGridAssignments, restored.launcher.appGridAssignments)
        assertEquals(emptyList<AppFolderConfig>(), restored.launcher.appFolders)
    }

    @Test fun olderBackupWithoutQuickDrawerPreferencesLeavesCurrentPreferencesAlone() {
        val json = JSONObject(LauncherBackupCodec.encode(sampleBackup(twoPanelMode = true)))
        json.getJSONObject("settings").remove("quickDrawer")

        val restored = LauncherBackupCodec.decode(json.toString())

        assertNull(restored.settings.quickDrawer)
    }

    @Test fun olderBackupWithoutAutomaticMessagingPreferenceKeepsProductDefaultEnabled() {
        val json = JSONObject(LauncherBackupCodec.encode(sampleBackup(twoPanelMode = true)))
        json.getJSONObject("settings").getJSONObject("messaging")
            .remove("sendMessagesAutomatically")

        val restored = LauncherBackupCodec.decode(json.toString())

        assertEquals(true, restored.settings.sendMessagesAutomatically)
    }

    @Test fun interimSchemaFourBackupStillImports() {
        val json = JSONObject(LauncherBackupCodec.encode(sampleBackup(twoPanelMode = true)))
        json.put("schemaVersion", 4)

        val restored = LauncherBackupCodec.decode(json.toString())

        assertEquals(
            setOf(MinkSpaceMiniApp.TODO, MinkSpaceMiniApp.MUSIC),
            restored.settings.enabledMinkSpaceMiniApps,
        )
    }

    @Test fun olderTodoShortcutMigratesToExtraAppSlot() {
        val json = JSONObject(LauncherBackupCodec.encode(sampleBackup(twoPanelMode = true)))
        json.put("schemaVersion", 2)
        json.getJSONObject("launcher").put("shortcutOrder", org.json.JSONArray(listOf("TODO", "DRAWER")))

        val restored = LauncherBackupCodec.decode(json.toString())

        assertEquals(com.katoaapps.openminilaunch.model.AppGridSlot.EXTRA, restored.launcher.appGridOrder.first())
        assertEquals(com.katoaapps.openminilaunch.model.AppGridSlot.DRAWER, restored.launcher.appGridOrder.last())
    }

    @Test fun minkSpaceBackupFromBeforeVCardEnablesVCardDuringMigration() {
        val json = JSONObject(LauncherBackupCodec.encode(sampleBackup(twoPanelMode = true)))
        json.getJSONObject("settings").getJSONObject("minkSpace").apply {
            put("order", org.json.JSONArray(listOf("todo", "music", "calculator")))
            put("enabled", org.json.JSONArray(listOf("todo", "music")))
        }

        val restored = LauncherBackupCodec.decode(json.toString())

        assertEquals(
            setOf(MinkSpaceMiniApp.TODO, MinkSpaceMiniApp.MUSIC, MinkSpaceMiniApp.VCARD),
            restored.settings.enabledMinkSpaceMiniApps,
        )
    }

    @Test fun profileTextAndLinksSurviveBackupWithoutPortrait() {
        val original = sampleBackup(twoPanelMode = true).copy(
            profile = ProfileCard("Mink User", selectedLinkIds = listOf("site"), hasPortrait = true),
            profileLinks = listOf(ProfileLink("site", ProfileLinkType.WEBSITE, "Site", "minklauncher.com")),
        )

        val restored = LauncherBackupCodec.decode(LauncherBackupCodec.encode(original))

        assertEquals("Mink User", restored.profile?.fullName)
        assertEquals(false, restored.profile?.hasPortrait)
        assertEquals("site", restored.profileLinks.single().id)
    }

    @Test fun widgetRestoreRecipesSurvivePortableBackupRoundTrip() {
        val recipe = WidgetRestoreRecipe(
            entryId = "widget-entry",
            provider = WidgetProviderIdentity(
                packageName = "com.example.widgets",
                className = "com.example.widgets.WeatherWidget",
                appLabel = "Example Weather",
                widgetLabel = "Forecast",
            ),
            gridSize = WidgetGridSize(columns = 4, rows = 2),
        )
        val encoded = LauncherBackupCodec.encode(
            sampleBackup(twoPanelMode = true).copy(widgetRecipes = listOf(recipe)),
        )
        val restored = LauncherBackupCodec.decode(encoded)

        assertEquals(listOf(recipe), restored.widgetRecipes)
        assertFalse(encoded.contains("appWidgetId"))
    }

    @Test fun olderBackupWithoutWidgetRecipesRestoresNoPlaceholders() {
        val json = JSONObject(LauncherBackupCodec.encode(sampleBackup(twoPanelMode = true)))
        json.remove("widgets")

        assertEquals(emptyList<WidgetRestoreRecipe>(), LauncherBackupCodec.decode(json.toString()).widgetRecipes)
    }

    @Test fun minkCreatedFavoritesSurvivePortableBackupRoundTrip() {
        val favorite = FavoriteIntegratedContact(
            id = FavoriteContactId.Integrated("favorite-may"),
            displayName = "May Wong",
            endpoints = listOf(
                IntegratedContactEndpoint.ProviderAddress(
                    providerId = "whatsapp",
                    packageName = "com.whatsapp",
                    addressType = ProviderAddressType.PHONE,
                    address = "+15550100",
                ),
            ),
            callEndpoint = IntegratedContactCallEndpoint.PhoneNumber(
                number = "+15550100",
                packageName = "com.example.phone",
            ),
        )
        val encoded = LauncherBackupCodec.encode(
            sampleBackup(twoPanelMode = true).copy(integratedContacts = listOf(favorite)),
        )

        assertEquals(
            listOf(favorite),
            LauncherBackupCodec.decode(encoded).integratedContacts,
        )
        assertFalse(encoded.contains("contactUri"))
        assertFalse(encoded.contains("photoUri"))
    }

    @Test fun providerManagedFavoriteNameSurvivesPortableBackupRoundTrip() {
        val favorite = FavoriteIntegratedContact(
            id = FavoriteContactId.Integrated("favorite-may-shortcut"),
            displayName = "May Wong",
            endpoints = listOf(
                IntegratedContactEndpoint.ConversationShortcut(
                    packageName = "com.example.chat",
                    shortcutId = "may-conversation",
                    userSerial = 0L,
                    label = "May Wong",
                ),
            ),
            nameSource = FavoriteIntegratedContactNameSource.PROVIDER,
            kind = FavoriteIntegratedContactKind.CONVERSATION_GROUP,
        )
        val encoded = LauncherBackupCodec.encode(
            sampleBackup(twoPanelMode = true).copy(integratedContacts = listOf(favorite)),
        )

        assertEquals(
            listOf(favorite),
            LauncherBackupCodec.decode(encoded).integratedContacts,
        )
    }

    @Test fun olderBackupWithoutMinkCreatedFavoritesLeavesExistingFavoritesAlone() {
        val json = JSONObject(
            LauncherBackupCodec.encode(
                sampleBackup(twoPanelMode = true).copy(integratedContacts = emptyList()),
            ),
        )
        json.remove("favoriteContacts")

        assertNull(LauncherBackupCodec.decode(json.toString()).integratedContacts)
    }

    @Test fun minkCreatedFavoriteOrderSurvivesPortableBackupRoundTrip() {
        val order = listOf("favorite-gary", "favorite-may")
        val encoded = LauncherBackupCodec.encode(
            sampleBackup(twoPanelMode = true).copy(integratedContactOrder = order),
        )

        assertEquals(order, LauncherBackupCodec.decode(encoded).integratedContactOrder)
    }

    @Test fun olderBackupWithoutFavoriteOrderLeavesLocalOrderAlone() {
        val json = JSONObject(
            LauncherBackupCodec.encode(
                sampleBackup(twoPanelMode = true).copy(
                    integratedContactOrder = listOf("favorite-may"),
                ),
            ),
        )
        json.remove("favoriteContactOrder")

        assertNull(LauncherBackupCodec.decode(json.toString()).integratedContactOrder)
    }

    @Test fun exactFavoriteAttentionColorsSurvivePortableBackupRoundTrip() {
        val colors = mapOf(
            "android-contact:amy" to 0xFF005BBB.toInt(),
            "integrated-contact:favorite-may" to 0xFFCC5500.toInt(),
        )

        val restored = LauncherBackupCodec.decode(
            LauncherBackupCodec.encode(
                sampleBackup(twoPanelMode = true).copy(favoriteAttentionColors = colors),
            ),
        )

        assertEquals(
            mapOf("integrated-contact:favorite-may" to 0xFFCC5500.toInt()),
            restored.favoriteAttentionColors,
        )
    }

    @Test fun androidFavoriteAttentionTokensSurvivePortableBackupRoundTrip() {
        val transfer = AndroidFavoriteAttentionTransfer(
            scopeKey = "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA",
            entries = listOf(
                AndroidFavoriteAttentionTransferEntry(
                    tokens = listOf("BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB"),
                    colorArgb = 0xFF005BBB.toInt(),
                ),
            ),
        )

        val restored = LauncherBackupCodec.decode(
            LauncherBackupCodec.encode(
                sampleBackup(twoPanelMode = true).copy(androidFavoriteAttention = transfer),
            ),
        )

        assertEquals(transfer, restored.androidFavoriteAttention)
    }

    @Test fun androidFavoriteMessagingChoicesSurvivePortableBackupRoundTrip() {
        val transfer = AndroidFavoriteMessagingTransfer(
            scopeKey = "A".repeat(43),
            entries = listOf(
                AndroidFavoriteMessagingTransferEntry(
                    contactTokens = listOf("B".repeat(43)),
                    preferredPhoneToken = "single",
                    providerPreference = null,
                    endpointMappings = listOf(
                        PortableFavoriteEndpointMapping(
                            endpointToken = "single",
                            clients = listOf(
                                PortableFavoriteMessagingClient.Shortcut(
                                    integrationId = "whatsapp",
                                    packageName = "com.whatsapp",
                                    shortcutId = "sparda",
                                    workProfile = false,
                                ),
                            ),
                            preferredClientIndex = 0,
                        ),
                    ),
                ),
            ),
        )

        val encoded = LauncherBackupCodec.encode(
            sampleBackup(twoPanelMode = true).copy(androidFavoriteMessaging = transfer),
        )
        val restored = LauncherBackupCodec.decode(encoded)

        assertEquals(transfer, restored.androidFavoriteMessaging)
        assertFalse(encoded.contains("Sparda"))
        assertFalse(encoded.contains("+15551234567"))
        assertFalse(encoded.contains("\"label\""))
        assertFalse(encoded.contains("smart_compose_routes_v1.bin"))
        assertFalse(encoded.contains("PendingIntent"))
    }

    @Test fun malformedAndroidFavoriteMessagingTransferIsIgnoredAsAWhole() {
        val json = JSONObject(LauncherBackupCodec.encode(sampleBackup(twoPanelMode = true)))
        json.put(
            "androidFavoriteMessaging",
            JSONObject()
                .put("scopeKey", "invalid")
                .put("entries", org.json.JSONArray().put(JSONObject())),
        )

        assertNull(LauncherBackupCodec.decode(json.toString()).androidFavoriteMessaging)
    }

    @Test fun androidFavoriteAttentionBackupDoesNotExposeProviderIdentifiersOrLookupKeys() {
        val transfer = checkNotNull(
            AndroidFavoriteAttentionTransfers.create(
                colorsByLookupKey = mapOf("local-lookup-key" to 0xFF005BBB.toInt()),
                candidatesByLookupKey = mapOf(
                    "local-lookup-key" to listOf(
                        AndroidFavoriteIdentityCandidate(
                            kind = AndroidFavoriteIdentityKind.SOURCE_ID,
                            accountType = "com.example.contacts",
                            dataSet = null,
                            value = "opaque-source-01",
                        ),
                    ),
                ),
                scopeKeyBytes = ByteArray(32) { 7 },
            ),
        )

        val encoded = LauncherBackupCodec.encode(
            sampleBackup(twoPanelMode = true).copy(androidFavoriteAttention = transfer),
        )

        assertFalse(encoded.contains("local-lookup-key"))
        assertFalse(encoded.contains("opaque-source-01"))
        assertFalse(encoded.contains("com.example.contacts"))
    }

    @Test fun malformedAndroidFavoriteAttentionIsIgnoredAsAWhole() {
        val json = JSONObject(LauncherBackupCodec.encode(sampleBackup(twoPanelMode = true)))
        json.put(
            "androidFavoriteAttention",
            JSONObject()
                .put("scopeKey", "A".repeat(43))
                .put(
                    "entries",
                    org.json.JSONArray()
                        .put(
                            JSONObject()
                                .put("color", 0xFF005BBB.toInt())
                                .put("tokens", org.json.JSONArray().put("B".repeat(43))),
                        )
                        .put(JSONObject().put("color", 0xFFCC5500.toInt())),
                ),
        )

        assertNull(LauncherBackupCodec.decode(json.toString()).androidFavoriteAttention)
    }

    @Test fun olderBackupWithoutFavoriteAttentionColorsLeavesLocalColorsAlone() {
        val json = JSONObject(
            LauncherBackupCodec.encode(
                sampleBackup(twoPanelMode = true).copy(
                    favoriteAttentionColors = mapOf("android-contact:amy" to 0xFF005BBB.toInt()),
                ),
            ),
        )
        json.remove("favoriteAttentionColors")

        assertNull(LauncherBackupCodec.decode(json.toString()).favoriteAttentionColors)
    }

    @Test fun favoriteAttentionColorBackupRejectsUnknownIdentityKeys() {
        val json = JSONObject(LauncherBackupCodec.encode(sampleBackup(twoPanelMode = true)))
        json.put(
            "favoriteAttentionColors",
            JSONObject()
                .put("unknown-contact:amy", 0xFF005BBB.toInt())
                .put("android-contact:", 0xFF005BBB.toInt())
                .put("android-contact:amy", 0xFFCC5500.toInt()),
        )

        assertEquals(
            mapOf("android-contact:amy" to 0xFFCC5500.toInt()),
            LauncherBackupCodec.decode(json.toString()).favoriteAttentionColors,
        )
    }

    @Test fun legacyAndroidFavoriteAttentionColorsRemainReadable() {
        val json = JSONObject(LauncherBackupCodec.encode(sampleBackup(twoPanelMode = true)))
        json.put(
            "favoriteAttentionColors",
            JSONObject().put("android-contact:legacy-lookup", 0xFF005BBB.toInt()),
        )

        assertEquals(
            mapOf("android-contact:legacy-lookup" to 0xFF005BBB.toInt()),
            LauncherBackupCodec.decode(json.toString()).favoriteAttentionColors,
        )
    }

    @Test fun widgetRestoreRecipesAreCappedAndInvalidRecipesAreIgnored() {
        val recipes = (0 until 70).map { index ->
            WidgetRestoreRecipe(
                entryId = "widget-$index",
                provider = WidgetProviderIdentity(
                    packageName = "com.example.widgets",
                    className = "com.example.widgets.Widget$index",
                    appLabel = "Example",
                    widgetLabel = "Widget $index",
                ),
                gridSize = WidgetGridSize(columns = 2, rows = 2),
            )
        }
        val encoded = JSONObject(
            LauncherBackupCodec.encode(
                sampleBackup(twoPanelMode = true).copy(widgetRecipes = recipes),
            ),
        )
        encoded.getJSONArray("widgets").getJSONObject(0).put("columns", 0)

        val restored = LauncherBackupCodec.decode(encoded.toString())

        assertEquals(63, restored.widgetRecipes.size)
        assertEquals("widget-1", restored.widgetRecipes.first().entryId)
    }

    private fun sampleBackup(twoPanelMode: Boolean) = LauncherBackup(
        sourceAppVersion = "test",
        exportedAtMillis = 0L,
        launcher = LauncherBackupLayout(
            appGridAssignments = emptyMap(),
            appFolders = emptyList(),
            appGridOrder = emptyList(),
            confirmedAppGridChoices = emptyList(),
            drawerTargets = emptyList(),
            libraryShortcutTargets = emptyList(),
        ),
        settings = LauncherBackupSettings(
            themePreference = ThemePreference.SYSTEM,
            hideStatusBar = true,
            alignHomePanelBottom = false,
            twoPanelModeForLargeDisplays = twoPanelMode,
            showClock = false,
            showDate = true,
            showBatteryPercentage = true,
            use24HourClock = false,
            homePanelColorArgb = 0xFF123456.toInt(),
            watermelonModeEnabled = true,
            homePanelTransparency = 0f,
            appBackgroundColorArgb = null,
            appBackgroundPresetId = null,
            iconAppearance = IconAppearance(),
            openSoftwareKeyboardOnHome = true,
            includeAppShortcutsInDiscovery = false,
            automaticAppBubbleTargets = listOf("app:0:com.example/.MainActivity"),
            minkSpaceMiniAppOrder = listOf(
                MinkSpaceMiniApp.MUSIC,
                MinkSpaceMiniApp.TODO,
                MinkSpaceMiniApp.CALCULATOR,
                MinkSpaceMiniApp.VCARD,
            ),
            enabledMinkSpaceMiniApps = setOf(MinkSpaceMiniApp.TODO, MinkSpaceMiniApp.MUSIC),
            sendMessagesAutomatically = false,
            preferredMessagingPackage = null,
            preferredAiPackage = null,
            preferredWebPackage = null,
            usesAutomaticSocialApps = true,
            socialPackages = emptyList(),
            socialGoalHours = 1,
            minkAppPauseMode = MinkAppPauseMode.NEVER,
            githubUpdateChecksEnabled = true,
        ),
        todos = emptyList(),
        profile = null,
        profileLinks = emptyList(),
    )
}
