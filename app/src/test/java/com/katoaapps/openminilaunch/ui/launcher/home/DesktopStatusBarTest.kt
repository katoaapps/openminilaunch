package com.katoaapps.openminilaunch.ui.launcher.home

import org.junit.Assert.assertEquals
import org.junit.Test

class DesktopStatusBarTest {
    @Test
    fun `demo mode hides the live system notification count`() {
        assertEquals(
            0,
            resolveDesktopNotificationCount(liveCount = 12, demoModeEnabled = true),
        )
    }

    @Test
    fun `normal mode retains the live system notification count`() {
        assertEquals(
            12,
            resolveDesktopNotificationCount(liveCount = 12, demoModeEnabled = false),
        )
    }
}
