package com.katoaapps.openminilaunch.features.apps

import android.content.ComponentName
import com.katoaapps.openminilaunch.features.bubbles.AppBubbleLaunchResult
import com.katoaapps.openminilaunch.model.DesktopAppLaunchMode
import com.katoaapps.openminilaunch.model.DesktopWindowPlacement
import com.katoaapps.openminilaunch.model.LauncherActionTarget
import com.katoaapps.openminilaunch.model.LauncherAppTarget
import com.katoaapps.openminilaunch.model.LauncherWindowWidthClass
import com.katoaapps.openminilaunch.model.desktopWindowPlacementsFor
import com.katoaapps.openminilaunch.model.parseDesktopAppLaunchMode
import com.katoaapps.openminilaunch.model.parseDesktopWindowPlacement
import com.katoaapps.openminilaunch.model.resolveDefaultDesktopAppLaunchMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DesktopAppLauncherTest {
    private val app = LauncherAppTarget(
        label = "Example",
        packageName = "com.example",
        componentName = ComponentName("com.example", "com.example.MainActivity"),
        userSerial = 0L,
        isWorkProfile = false,
        selectionKey = "app:0:com.example/.MainActivity",
    )

    @Test fun `app bubbles remain the portable default for missing and unknown values`() {
        assertEquals(DesktopAppLaunchMode.APP_BUBBLE, parseDesktopAppLaunchMode(null))
        assertEquals(DesktopAppLaunchMode.APP_BUBBLE, parseDesktopAppLaunchMode("future-mode"))
    }

    @Test fun `desktop defaults prefer windows then bubbles then full screen`() {
        assertEquals(
            DesktopAppLaunchMode.WINDOW,
            resolveDefaultDesktopAppLaunchMode(
                freeformReady = true,
                appBubblesSupported = true,
            ),
        )
        assertEquals(
            DesktopAppLaunchMode.APP_BUBBLE,
            resolveDefaultDesktopAppLaunchMode(
                freeformReady = false,
                appBubblesSupported = true,
            ),
        )
        assertEquals(
            DesktopAppLaunchMode.FULL_SCREEN,
            resolveDefaultDesktopAppLaunchMode(
                freeformReady = false,
                appBubblesSupported = false,
            ),
        )
    }

    @Test fun `saved desktop launch modes parse by stable enum name`() {
        DesktopAppLaunchMode.entries.forEach { mode ->
            assertEquals(mode, parseDesktopAppLaunchMode(mode.name))
        }
    }

    @Test fun `freeform windows require Android 10 or newer`() {
        assertFalse(
            supportsDesktopFreeformWindows(
                apiLevel = 28,
                platformFeature = true,
                globalSettingEnabled = true,
            ),
        )
    }

    @Test fun `platform feature or enabled global setting can expose freeform windows`() {
        assertTrue(
            supportsDesktopFreeformWindows(
                apiLevel = 29,
                platformFeature = true,
                globalSettingEnabled = false,
            ),
        )
        assertTrue(
            supportsDesktopFreeformWindows(
                apiLevel = 35,
                platformFeature = false,
                globalSettingEnabled = true,
            ),
        )
        assertFalse(
            supportsDesktopFreeformWindows(
                apiLevel = 35,
                platformFeature = false,
                globalSettingEnabled = false,
            ),
        )
    }

    @Test fun `desktop freeform capability distinguishes ready setup and unavailable`() {
        assertEquals(
            DesktopFreeformCapability.READY,
            desktopFreeformCapability(
                apiLevel = 35,
                platformFeature = true,
                globalSettingValue = false,
                developerOptionsAvailable = true,
                developerOptionsEnabled = true,
            ),
        )
        assertEquals(
            DesktopFreeformCapability.READY,
            desktopFreeformCapability(
                apiLevel = 35,
                platformFeature = false,
                globalSettingValue = true,
                developerOptionsAvailable = true,
                developerOptionsEnabled = true,
            ),
        )
        assertEquals(
            DesktopFreeformCapability.SETUP_REQUIRED,
            desktopFreeformCapability(
                apiLevel = 35,
                platformFeature = false,
                globalSettingValue = false,
                developerOptionsAvailable = true,
                developerOptionsEnabled = true,
            ),
        )
        assertEquals(
            DesktopFreeformCapability.UNAVAILABLE,
            desktopFreeformCapability(
                apiLevel = 28,
                platformFeature = true,
                globalSettingValue = true,
                developerOptionsAvailable = true,
                developerOptionsEnabled = true,
            ),
        )
        assertEquals(
            DesktopFreeformCapability.UNAVAILABLE,
            desktopFreeformCapability(
                apiLevel = 35,
                platformFeature = false,
                globalSettingValue = null,
                developerOptionsAvailable = false,
                developerOptionsEnabled = false,
            ),
        )
    }

    @Test fun `desktop freeform setup identifies the next developer options step`() {
        assertEquals(
            DesktopFreeformStatus(
                capability = DesktopFreeformCapability.SETUP_REQUIRED,
                setupStep = DesktopFreeformSetupStep.REVEAL_DEVELOPER_OPTIONS,
            ),
            desktopFreeformStatus(
                apiLevel = 35,
                platformFeature = false,
                globalSettingValue = false,
                developerOptionsAvailable = true,
                developerOptionsEnabled = false,
            ),
        )
        assertEquals(
            DesktopFreeformStatus(
                capability = DesktopFreeformCapability.SETUP_REQUIRED,
                setupStep = DesktopFreeformSetupStep.ENABLE_FREEFORM_WINDOWS,
            ),
            desktopFreeformStatus(
                apiLevel = 35,
                platformFeature = false,
                globalSettingValue = false,
                developerOptionsAvailable = true,
                developerOptionsEnabled = true,
            ),
        )
        assertEquals(
            DesktopFreeformStatus(DesktopFreeformCapability.UNAVAILABLE),
            desktopFreeformStatus(
                apiLevel = 35,
                platformFeature = false,
                globalSettingValue = null,
                developerOptionsAvailable = true,
                developerOptionsEnabled = true,
            ),
        )
    }

    @Test fun `desktop guidance uses the revised one-time preference keys`() {
        assertEquals(
            "desktop_window_guidance_v4_reveal_developer_options_seen",
            DesktopFreeformStatus(
                capability = DesktopFreeformCapability.SETUP_REQUIRED,
                setupStep = DesktopFreeformSetupStep.REVEAL_DEVELOPER_OPTIONS,
            ).guidancePreferenceKey(),
        )
        assertEquals(
            "desktop_window_guidance_v4_enable_freeform_windows_seen",
            DesktopFreeformStatus(
                capability = DesktopFreeformCapability.SETUP_REQUIRED,
                setupStep = DesktopFreeformSetupStep.ENABLE_FREEFORM_WINDOWS,
            ).guidancePreferenceKey(),
        )
        assertEquals(
            "desktop_window_guidance_v5_unavailable_seen",
            DesktopFreeformStatus(DesktopFreeformCapability.UNAVAILABLE)
                .guidancePreferenceKey(),
        )
    }

    @Test fun `desktop guidance pauses installed apps and launcher owned actions that need setup`() {
        val unavailable = DesktopFreeformStatus(DesktopFreeformCapability.UNAVAILABLE)
        val ready = DesktopFreeformStatus(DesktopFreeformCapability.READY)
        val launcherAction = LauncherActionTarget(
            label = "Launcher action",
            packageName = "com.example.action",
            selectionKey = "action:example",
        )

        assertTrue(shouldRequestDesktopFreeformGuidance(app, unavailable))
        assertFalse(shouldRequestDesktopFreeformGuidance(app, ready))
        assertTrue(shouldRequestDesktopFreeformGuidance(launcherAction, unavailable))
        assertTrue(shouldHoldDesktopLaunchForGuidance(guidanceRequested = true))
        assertFalse(shouldHoldDesktopLaunchForGuidance(guidanceRequested = false))
        assertEquals(
            DesktopAppLaunchMode.APP_BUBBLE,
            unavailable.guidanceContinuationMode(),
        )
        assertNull(
            DesktopFreeformStatus(
                capability = DesktopFreeformCapability.SETUP_REQUIRED,
                setupStep = DesktopFreeformSetupStep.ENABLE_FREEFORM_WINDOWS,
            ).guidanceContinuationMode(),
        )
    }

    @Test fun `desktop guidance button destination matches its actual settings surface`() {
        assertEquals(
            DesktopFreeformGuidanceDestination.SYSTEM_SETTINGS,
            DesktopFreeformStatus(
                capability = DesktopFreeformCapability.SETUP_REQUIRED,
                setupStep = DesktopFreeformSetupStep.REVEAL_DEVELOPER_OPTIONS,
            ).guidanceDestination(),
        )
        assertEquals(
            DesktopFreeformGuidanceDestination.SYSTEM_SETTINGS,
            DesktopFreeformStatus(
                capability = DesktopFreeformCapability.SETUP_REQUIRED,
                setupStep = DesktopFreeformSetupStep.ENABLE_FREEFORM_WINDOWS,
            ).guidanceDestination(),
        )
        assertEquals(
            DesktopFreeformGuidanceDestination.LAUNCHER_SETTINGS,
            DesktopFreeformStatus(DesktopFreeformCapability.UNAVAILABLE)
                .guidanceDestination(),
        )
    }

    @Test fun `desktop freeform support does not add overlay permission`() {
        val manifest = File("src/main/AndroidManifest.xml").readText()

        assertFalse(manifest.contains("android.permission.SYSTEM_ALERT_WINDOW"))
    }

    @Test fun `successful special launch does not also open full screen`() {
        var normalLaunches = 0

        val launched = launchDesktopTargetWithFallback(
            target = app,
            mode = DesktopAppLaunchMode.WINDOW,
            placement = DesktopWindowPlacement.RIGHT,
            launchWindow = { _, placement -> placement == DesktopWindowPlacement.RIGHT },
            launchBubble = { _, _ -> AppBubbleLaunchResult.FAILED },
            launchNormally = {
                normalLaunches++
                true
            },
        )

        assertTrue(launched)
        assertEquals(0, normalLaunches)
    }

    @Test fun `failed bubble launch falls back exactly once`() {
        var normalLaunches = 0

        val launched = launchDesktopTargetWithFallback(
            target = app,
            mode = DesktopAppLaunchMode.APP_BUBBLE,
            placement = DesktopWindowPlacement.STANDARD,
            launchWindow = { _, _ -> false },
            launchBubble = { _, _ -> AppBubbleLaunchResult.FAILED },
            launchNormally = {
                normalLaunches++
                true
            },
        )

        assertTrue(launched)
        assertEquals(1, normalLaunches)
    }

    @Test fun `launcher owned actions bypass special app presentation`() {
        val action = LauncherActionTarget(
            label = "Action",
            packageName = "com.example.action",
            selectionKey = "action:test",
        )
        var specialLaunches = 0
        var normalLaunches = 0

        val launched = launchDesktopTargetWithFallback(
            target = action,
            mode = DesktopAppLaunchMode.WINDOW,
            placement = DesktopWindowPlacement.STANDARD,
            launchWindow = { _, _ ->
                specialLaunches++
                true
            },
            launchBubble = { _, _ ->
                specialLaunches++
                AppBubbleLaunchResult.PUBLISHED
            },
            launchNormally = {
                normalLaunches++
                true
            },
        )

        assertTrue(launched)
        assertEquals(0, specialLaunches)
        assertEquals(1, normalLaunches)
    }

    @Test fun `failed window launch tries a bubble before normal launch`() {
        val events = mutableListOf<String>()

        val launched = launchDesktopTargetWithFallback(
            target = app,
            mode = DesktopAppLaunchMode.WINDOW,
            placement = DesktopWindowPlacement.LEFT,
            launchWindow = { _, _ ->
                events += "window"
                false
            },
            launchBubble = { _, _ ->
                events += "bubble"
                AppBubbleLaunchResult.FAILED
            },
            launchNormally = {
                events += "normal"
                true
            },
            onWindowFallback = { events += "window-feedback" },
            onBubbleFallback = { events += "bubble-feedback" },
        )

        assertTrue(launched)
        assertEquals(
            listOf("window", "window-feedback", "bubble", "bubble-feedback", "normal"),
            events,
        )
    }

    @Test fun `published fallback bubble does not immediately open normally`() {
        var normalLaunches = 0

        val launched = launchDesktopTargetWithFallback(
            target = app,
            mode = DesktopAppLaunchMode.WINDOW,
            placement = DesktopWindowPlacement.LEFT,
            launchWindow = { _, _ -> false },
            launchBubble = { _, _ -> AppBubbleLaunchResult.PUBLISHED },
            launchNormally = {
                normalLaunches++
                true
            },
        )

        assertTrue(launched)
        assertEquals(0, normalLaunches)
    }

    @Test fun `later bubble rejection falls back normally exactly once`() {
        var normalLaunches = 0
        var publicationRejected: (() -> Unit)? = null

        val launched = launchDesktopTargetWithFallback(
            target = app,
            mode = DesktopAppLaunchMode.WINDOW,
            placement = DesktopWindowPlacement.LEFT,
            launchWindow = { _, _ -> false },
            launchBubble = { _, onRejected ->
                publicationRejected = onRejected
                AppBubbleLaunchResult.PUBLISHED
            },
            launchNormally = {
                normalLaunches++
                true
            },
        )

        assertTrue(launched)
        assertEquals(0, normalLaunches)

        publicationRejected?.invoke()
        publicationRejected?.invoke()

        assertEquals(1, normalLaunches)
    }

    @Test fun `only explicit non resizable activity metadata is rejected`() {
        assertTrue(
            activityInfoExplicitlyRejectsFreeform(
                "resizeMode=RESIZE_MODE_UNRESIZEABLE\nother=value",
            ),
        )
        assertFalse(
            activityInfoExplicitlyRejectsFreeform(
                "resizeMode=RESIZE_MODE_RESIZEABLE\nother=value",
            ),
        )
        assertFalse(activityInfoExplicitlyRejectsFreeform("other=value"))
    }

    @Test fun `window placement parses safely and uses stable enum names`() {
        assertEquals(DesktopWindowPlacement.STANDARD, parseDesktopWindowPlacement(null))
        assertEquals(
            DesktopWindowPlacement.STANDARD,
            parseDesktopWindowPlacement("future-placement"),
        )
        DesktopWindowPlacement.entries.forEach { placement ->
            assertEquals(placement, parseDesktopWindowPlacement(placement.name))
        }
    }

    @Test fun `medium screens expose only standard and side positions`() {
        assertEquals(
            listOf(
                DesktopWindowPlacement.STANDARD,
                DesktopWindowPlacement.LEFT,
                DesktopWindowPlacement.RIGHT,
            ),
            desktopWindowPlacementsFor(LauncherWindowWidthClass.MEDIUM),
        )
    }

    @Test fun `expanded screens expose all window positions`() {
        assertEquals(
            DesktopWindowPlacement.entries,
            desktopWindowPlacementsFor(LauncherWindowWidthClass.EXPANDED),
        )
    }

    @Test fun `standard window is taskbar large centered bounds`() {
        assertEquals(
            DesktopWindowBounds(150, 100, 1050, 700),
            desktopWindowBounds(
                displayBounds = DesktopWindowBounds(0, 0, 1200, 800),
                widthClass = LauncherWindowWidthClass.EXPANDED,
                requestedPlacement = DesktopWindowPlacement.STANDARD,
            ),
        )
    }

    @Test fun `medium side positions use display halves`() {
        val display = DesktopWindowBounds(0, 0, 800, 1000)

        assertEquals(
            DesktopWindowBounds(0, 0, 400, 1000),
            desktopWindowBounds(
                display,
                LauncherWindowWidthClass.MEDIUM,
                DesktopWindowPlacement.LEFT,
            ),
        )
        assertEquals(
            DesktopWindowBounds(400, 0, 800, 1000),
            desktopWindowBounds(
                display,
                LauncherWindowWidthClass.MEDIUM,
                DesktopWindowPlacement.RIGHT,
            ),
        )
    }

    @Test fun `expanded positions use thirds and half-height center slots`() {
        val display = DesktopWindowBounds(0, 0, 1200, 900)

        assertEquals(
            DesktopWindowBounds(0, 0, 400, 900),
            desktopWindowBounds(
                display,
                LauncherWindowWidthClass.EXPANDED,
                DesktopWindowPlacement.LEFT,
            ),
        )
        assertEquals(
            DesktopWindowBounds(800, 0, 1200, 900),
            desktopWindowBounds(
                display,
                LauncherWindowWidthClass.EXPANDED,
                DesktopWindowPlacement.RIGHT,
            ),
        )
        assertEquals(
            DesktopWindowBounds(400, 0, 800, 900),
            desktopWindowBounds(
                display,
                LauncherWindowWidthClass.EXPANDED,
                DesktopWindowPlacement.CENTER,
            ),
        )
        assertEquals(
            DesktopWindowBounds(400, 0, 800, 450),
            desktopWindowBounds(
                display,
                LauncherWindowWidthClass.EXPANDED,
                DesktopWindowPlacement.UPPER_CENTER,
            ),
        )
        assertEquals(
            DesktopWindowBounds(400, 450, 800, 900),
            desktopWindowBounds(
                display,
                LauncherWindowWidthClass.EXPANDED,
                DesktopWindowPlacement.BOTTOM_CENTER,
            ),
        )
    }

    @Test fun `launcher taskbar reservation keeps full height positions above the shelf`() {
        val display = DesktopWindowBounds(0, 0, 1200, 900)

        assertEquals(
            DesktopWindowBounds(0, 0, 400, 780),
            desktopWindowBounds(
                displayBounds = display,
                widthClass = LauncherWindowWidthClass.EXPANDED,
                requestedPlacement = DesktopWindowPlacement.LEFT,
                reservedBottomPixels = 120,
            ),
        )
        assertEquals(
            DesktopWindowBounds(400, 390, 800, 780),
            desktopWindowBounds(
                displayBounds = display,
                widthClass = LauncherWindowWidthClass.EXPANDED,
                requestedPlacement = DesktopWindowPlacement.BOTTOM_CENTER,
                reservedBottomPixels = 120,
            ),
        )
    }

    @Test fun `superfolder panel stays compact centered and above the taskbar`() {
        assertEquals(
            DesktopWindowBounds(390, 268, 810, 768),
            desktopFolderPanelBounds(
                displayBounds = DesktopWindowBounds(0, 0, 1200, 900),
                reservedTopPixels = 100,
                reservedBottomPixels = 120,
                density = 1f,
            ),
        )
    }

    @Test fun `superfolder panel clamps to a small usable canvas`() {
        assertEquals(
            DesktopWindowBounds(12, 92, 288, 288),
            desktopFolderPanelBounds(
                displayBounds = DesktopWindowBounds(0, 0, 300, 400),
                reservedTopPixels = 80,
                reservedBottomPixels = 100,
                density = 1f,
            ),
        )
    }

    @Test fun `all apps panel is square at the lower left of the Home canvas`() {
        assertEquals(
            DesktopWindowBounds(12, 248, 532, 768),
            desktopPanelBounds(
                launchCanvas = DesktopLaunchCanvas(
                    displayBounds = DesktopWindowBounds(0, 0, 1200, 900),
                    widthClass = LauncherWindowWidthClass.MEDIUM,
                    chromeInsets = DesktopWindowChromeInsets(top = 100, bottom = 120),
                    density = 1f,
                ),
                kind = DesktopPanelBoundsKind.ALL_APPS,
            ),
        )
    }

    @Test fun `superfolder management uses standard taskbar-safe window bounds`() {
        assertEquals(
            DesktopWindowBounds(150, 185, 1050, 695),
            desktopPanelBounds(
                launchCanvas = DesktopLaunchCanvas(
                    displayBounds = DesktopWindowBounds(0, 0, 1200, 900),
                    widthClass = LauncherWindowWidthClass.MEDIUM,
                    chromeInsets = DesktopWindowChromeInsets(top = 100, bottom = 120),
                    density = 1f,
                ),
                kind = DesktopPanelBoundsKind.FOLDER_MANAGE,
            ),
        )
    }

    @Test fun `widgets panel is tall at the right of the Home canvas`() {
        assertEquals(
            DesktopWindowBounds(808, 112, 1188, 768),
            desktopPanelBounds(
                launchCanvas = DesktopLaunchCanvas(
                    displayBounds = DesktopWindowBounds(0, 0, 1200, 900),
                    widthClass = LauncherWindowWidthClass.MEDIUM,
                    chromeInsets = DesktopWindowChromeInsets(top = 100, bottom = 120),
                    density = 1f,
                ),
                kind = DesktopPanelBoundsKind.WIDGETS,
            ),
        )
    }

    @Test fun `magic box panel keeps the accepted all apps geometry`() {
        val launchCanvas = DesktopLaunchCanvas(
            displayBounds = DesktopWindowBounds(0, 0, 1200, 900),
            widthClass = LauncherWindowWidthClass.MEDIUM,
            chromeInsets = DesktopWindowChromeInsets(top = 100, bottom = 120),
            density = 1f,
        )

        assertEquals(
            desktopPanelBounds(launchCanvas, DesktopPanelBoundsKind.ALL_APPS),
            desktopPanelBounds(launchCanvas, DesktopPanelBoundsKind.MAGIC_BOX),
        )
        assertEquals(
            DesktopWindowBounds(12, 248, 532, 768),
            desktopPanelBounds(launchCanvas, DesktopPanelBoundsKind.MAGIC_BOX),
        )
    }

    @Test fun `conversation center panel is compact portrait and taskbar safe`() {
        assertEquals(
            DesktopWindowBounds(768, 112, 1188, 768),
            desktopPanelBounds(
                launchCanvas = DesktopLaunchCanvas(
                    displayBounds = DesktopWindowBounds(0, 0, 1200, 900),
                    widthClass = LauncherWindowWidthClass.MEDIUM,
                    chromeInsets = DesktopWindowChromeInsets(top = 100, bottom = 120),
                    density = 1f,
                ),
                kind = DesktopPanelBoundsKind.CONVERSATIONS,
            ),
        )
    }

    @Test fun `apps opened from a superfolder keep the Home launch canvas`() {
        val homeCanvas = DesktopLaunchCanvas(
            displayBounds = DesktopWindowBounds(0, 0, 1200, 900),
            widthClass = LauncherWindowWidthClass.MEDIUM,
            chromeInsets = DesktopWindowChromeInsets(top = 100, bottom = 120),
            density = 1f,
        )

        assertEquals(
            DesktopWindowBounds(0, 100, 600, 780),
            desktopWindowBounds(homeCanvas, DesktopWindowPlacement.LEFT),
        )
    }

    @Test fun `taskbar reservation includes launcher chrome and navigation inset`() {
        assertEquals(
            DesktopWindowChromeInsets(top = 56, bottom = 216),
            desktopWindowChromeInsets(
                displayHeightPixels = 900,
                contentTopInWindowPixels = null,
                taskbarTopInWindowPixels = null,
                density = 2f,
                systemTopInsetPixels = 56,
                systemBottomInsetPixels = 48,
            ),
        )
    }

    @Test fun `measured desktop canvas is the exact freeform vertical boundary`() {
        assertEquals(
            DesktopWindowChromeInsets(top = 110, bottom = 220),
            desktopWindowChromeInsets(
                displayHeightPixels = 900,
                contentTopInWindowPixels = 110,
                taskbarTopInWindowPixels = 680,
                density = 2f,
                systemTopInsetPixels = 56,
                systemBottomInsetPixels = 48,
            ),
        )
    }

    @Test fun `window geometry uses both measured desktop edges`() {
        assertEquals(
            DesktopWindowBounds(0, 110, 400, 680),
            desktopWindowBounds(
                displayBounds = DesktopWindowBounds(0, 0, 1200, 900),
                widthClass = LauncherWindowWidthClass.EXPANDED,
                requestedPlacement = DesktopWindowPlacement.LEFT,
                reservedTopPixels = 110,
                reservedBottomPixels = 220,
            ),
        )
    }

    @Test fun `unsupported medium placement falls back to standard bounds`() {
        assertEquals(
            DesktopWindowBounds(100, 125, 700, 875),
            desktopWindowBounds(
                displayBounds = DesktopWindowBounds(0, 0, 800, 1000),
                widthClass = LauncherWindowWidthClass.MEDIUM,
                requestedPlacement = DesktopWindowPlacement.CENTER,
            ),
        )
    }
}
