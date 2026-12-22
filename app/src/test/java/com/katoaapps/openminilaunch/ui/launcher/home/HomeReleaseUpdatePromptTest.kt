package com.katoaapps.openminilaunch.ui.launcher.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeReleaseUpdatePromptTest {
    @Test fun `opening a destination snoozes and dismisses only after success`() {
        val prompt = HomeReleaseUpdatePrompt()
        val events = mutableListOf<String>()
        prompt.show()

        prompt.openDestination(
            open = { events += "open"; true },
            snooze = { assertTrue(prompt.visible); events += "snooze" },
            onUnavailable = { error("Destination was opened") },
        )

        assertEquals(listOf("open", "snooze"), events)
        assertFalse(prompt.visible)
    }

    @Test fun `unavailable destination keeps the prompt available without snoozing`() {
        val prompt = HomeReleaseUpdatePrompt()
        var failures = 0
        prompt.show()

        prompt.openDestination(
            open = { false },
            snooze = { error("Failed destination must not snooze") },
            onUnavailable = { failures++ },
        )

        assertEquals(1, failures)
        assertTrue(prompt.visible)
    }

    @Test fun `dismissing reminder snoozes it`() {
        val prompt = HomeReleaseUpdatePrompt()
        prompt.show()
        var snoozes = 0

        prompt.dismiss { snoozes++ }

        assertEquals(1, snoozes)
        assertFalse(prompt.visible)
    }
}
