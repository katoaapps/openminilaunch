package com.katoaapps.openminilaunch.ui.launcher.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeDoubleTapToLockTest {
    @Test fun `unsupported lock shows feedback without trying to lock`() {
        val state = HomeLockPrompt()
        var unsupported = 0

        state.request(
            supported = false,
            attemptLock = { error("An unsupported device must not attempt lock") },
            onUnsupported = { unsupported++ },
        )

        assertEquals(1, unsupported)
        assertFalse(state.visible)
    }

    @Test fun `successful lock does not show disclosure`() {
        val state = HomeLockPrompt()
        state.request(supported = true, attemptLock = { true }, onUnsupported = { error("Supported") })
        assertFalse(state.visible)
    }

    @Test fun `failed lock requires confirmation before settings opens`() {
        val state = HomeLockPrompt()
        var settingsRequests = 0
        state.request(supported = true, attemptLock = { false }, onUnsupported = { error("Supported") })
        assertTrue(state.visible)
        assertEquals(0, settingsRequests)

        state.continueToSettings {
            assertFalse(state.visible)
            settingsRequests++
        }

        assertEquals(1, settingsRequests)
    }
}
