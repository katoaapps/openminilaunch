package com.katoaapps.openminilaunch.ui.launcher.home

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeMagicBoxSurfaceTest {
    @Test fun `a live Desktop window leaves only a passive bar on Home`() {
        assertEquals(
            HomeMagicBoxMount.TASKBAR_PASSIVE,
            homeMagicBoxMount(
                desktopLayout = true,
                desktopPanelActive = true,
                showOnHome = true,
                expandedOnHome = false,
                launcherKeyboardVisible = false,
            ),
        )
    }

    @Test fun `Desktop uses the taskbar until fallback expands or Mink Keyboard is visible`() {
        val expectedMounts = listOf(
            Triple(false, false, HomeMagicBoxMount.TASKBAR_EDITOR),
            Triple(true, false, HomeMagicBoxMount.FULL_HOME_EDITOR),
            Triple(false, true, HomeMagicBoxMount.FULL_HOME_EDITOR),
            Triple(true, true, HomeMagicBoxMount.FULL_HOME_EDITOR),
        )
        for ((expanded, keyboardVisible, expected) in expectedMounts) {
            assertEquals(
                expected,
                homeMagicBoxMount(
                    desktopLayout = true,
                    desktopPanelActive = false,
                    showOnHome = true,
                    expandedOnHome = expanded,
                    launcherKeyboardVisible = keyboardVisible,
                ),
            )
        }
    }

    @Test fun `Classic and Mink never mount a Desktop taskbar editor`() {
        for (showOnHome in listOf(false, true)) {
            assertEquals(
                if (showOnHome) HomeMagicBoxMount.FULL_HOME_EDITOR else HomeMagicBoxMount.HIDDEN,
                homeMagicBoxMount(
                    desktopLayout = false,
                    desktopPanelActive = false,
                    showOnHome = showOnHome,
                    expandedOnHome = false,
                    launcherKeyboardVisible = false,
                ),
            )
        }
    }
}
