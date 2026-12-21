package com.katoaapps.openminilaunch.ui.launcher.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopTalkBackTraversalTest {
    @Test fun `desktop regions retain keyboard focus order for TalkBack`() {
        assertEquals(
            listOf(
                DesktopTalkBackRegion.STATUS_BAR,
                DesktopTalkBackRegion.WORKSPACE,
                DesktopTalkBackRegion.TASKBAR,
                DesktopTalkBackRegion.MAGIC_BOX,
            ),
            DesktopTalkBackRegion.entries.sortedBy(DesktopTalkBackRegion::traversalIndex),
        )
    }

    @Test fun `desktop traversal indices are unique`() {
        assertTrue(
            DesktopTalkBackRegion.entries
                .map(DesktopTalkBackRegion::traversalIndex)
                .let { indices -> indices.size == indices.distinct().size },
        )
    }
}
