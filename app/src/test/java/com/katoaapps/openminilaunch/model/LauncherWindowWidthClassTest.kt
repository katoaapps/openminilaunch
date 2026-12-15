package com.katoaapps.openminilaunch.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherWindowWidthClassTest {
    @Test
    fun classifiesDesktopFormFactorAtEachMinkBreakpoint() {
        assertEquals(LauncherWindowWidthClass.COMPACT, launcherWindowWidthClass(599f))
        assertEquals(LauncherWindowWidthClass.MEDIUM, launcherWindowWidthClass(600f))
        assertEquals(LauncherWindowWidthClass.MEDIUM, launcherWindowWidthClass(874f))
        assertEquals(LauncherWindowWidthClass.EXPANDED, launcherWindowWidthClass(875f))
        assertEquals(LauncherWindowWidthClass.EXTRA_WIDE, launcherWindowWidthClass(1_200f))
    }

    @Test
    fun desktopHomeStartsAtMediumWidth() {
        assertFalse(LauncherWindowWidthClass.COMPACT.supportsDesktopHome())
        assertTrue(LauncherWindowWidthClass.MEDIUM.supportsDesktopHome())
        assertTrue(LauncherWindowWidthClass.EXPANDED.supportsDesktopHome())
        assertTrue(LauncherWindowWidthClass.EXTRA_WIDE.supportsDesktopHome())
    }
}
