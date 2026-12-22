package com.katoaapps.openminilaunch.features.apps

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherAppRepositoryTest {
    @Test
    fun `embedded game hosts from sibling Mink packages are not rediscovered as apps`() {
        assertTrue(isEmbeddedSableLauncherActivity("org.sableos.games.SudokuActivity"))
        assertTrue(isEmbeddedSableLauncherActivity("org.sableos.games.console.ConsoleActivity"))
    }

    @Test
    fun `ordinary and standalone launcher activities remain discoverable`() {
        assertFalse(isEmbeddedSableLauncherActivity("com.example.notes.MainActivity"))
        assertFalse(
            isEmbeddedSableLauncherActivity(
                "io.github.aimindseye.sablegames.sudoku.MainActivity",
            ),
        )
    }
}
