package com.katoaapps.openminilaunch.features.apps

import android.content.ComponentName
import com.katoaapps.openminilaunch.model.DesktopAppLaunchMode
import com.katoaapps.openminilaunch.model.DesktopWindowPlacement
import com.katoaapps.openminilaunch.model.LauncherActionTarget
import com.katoaapps.openminilaunch.model.LauncherAppTarget
import com.katoaapps.openminilaunch.model.LauncherWindowWidthClass
import com.katoaapps.openminilaunch.model.desktopWindowPlacementsFor
import com.katoaapps.openminilaunch.model.parseDesktopAppLaunchMode
import com.katoaapps.openminilaunch.model.parseDesktopWindowPlacement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    @Test fun `full screen remains the safe default for missing and unknown values`() {
        assertEquals(DesktopAppLaunchMode.FULL_SCREEN, parseDesktopAppLaunchMode(null))
        assertEquals(DesktopAppLaunchMode.FULL_SCREEN, parseDesktopAppLaunchMode("future-mode"))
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
            launchBubble = { false },
            launchNormally = {
                normalLaunches++
                true
            },
        )

        assertTrue(launched)
        assertEquals(0, normalLaunches)
    }

    @Test fun `failed special launch falls back exactly once`() {
        var normalLaunches = 0

        val launched = launchDesktopTargetWithFallback(
            target = app,
            mode = DesktopAppLaunchMode.APP_BUBBLE,
            placement = DesktopWindowPlacement.STANDARD,
            launchWindow = { _, _ -> false },
            launchBubble = { false },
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
            launchBubble = {
                specialLaunches++
                true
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
