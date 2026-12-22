package com.katoaapps.openminilaunch.ui.settings

import androidx.compose.foundation.layout.WindowInsetsSides
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MiniAppSettingsInsetsTest {
    private val topAndSides = WindowInsetsSides.Top + WindowInsetsSides.Horizontal

    @Test
    fun compactMiniAppPagesLeaveTheBottomInsetToTheTabs() {
        assertEquals(
            topAndSides,
            miniAppSettingsInsetSides(SettingsDestination.OVERVIEW, SettingsSection.MINI_APPS, true),
        )
        assertEquals(
            topAndSides,
            miniAppSettingsInsetSides(SettingsDestination.TODOS_HOME, SettingsSection.MINI_APPS, true),
        )
    }

    @Test
    fun fullHeightMiniAppPagesAlsoReserveTheBottomInset() {
        assertEquals(
            topAndSides + WindowInsetsSides.Bottom,
            miniAppSettingsInsetSides(SettingsDestination.MINK_SPACE, SettingsSection.MINI_APPS, false),
        )
        assertEquals(
            topAndSides + WindowInsetsSides.Bottom,
            miniAppSettingsInsetSides(SettingsDestination.OVERVIEW, SettingsSection.MINI_APPS, false),
        )
    }

    @Test
    fun unrelatedSettingsKeepTheirExistingInsetPolicy() {
        assertNull(
            miniAppSettingsInsetSides(SettingsDestination.OVERVIEW, SettingsSection.HOME, true),
        )
        assertNull(
            miniAppSettingsInsetSides(SettingsDestination.MAGIC_BOX, SettingsSection.MAGIC_BOX, false),
        )
    }
}
