package com.katoaapps.openminilaunch.ui.launcher.home

import androidx.compose.ui.unit.dp
import com.katoaapps.openminilaunch.features.minkspace.MinkSpaceMiniApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DesktopMiniAppSidecarStateTest {
    @Test
    fun `tapping the active mini app closes only the sidecar content`() {
        val state = DesktopMiniAppSidecarState(MinkSpaceMiniApp.TODO)

        val closed = state.toggle(MinkSpaceMiniApp.TODO)

        assertNull(closed.selectedMiniApp)
    }

    @Test
    fun `tapping another mini app switches content and issues a navigation request`() {
        val state = DesktopMiniAppSidecarState(MinkSpaceMiniApp.TODO, requestToken = 4)

        val switched = state.toggle(MinkSpaceMiniApp.MUSIC)

        assertEquals(MinkSpaceMiniApp.MUSIC, switched.selectedMiniApp)
        assertEquals(5, switched.requestToken)
    }

    @Test
    fun `closed sidecar remains closed when available mini apps change`() {
        val state = DesktopMiniAppSidecarState(selectedMiniApp = null)

        val updated = state.retainAvailable(listOf(MinkSpaceMiniApp.MUSIC))

        assertNull(updated.selectedMiniApp)
    }

    @Test
    fun `removed active mini app falls back to the first available mini app`() {
        val state = DesktopMiniAppSidecarState(MinkSpaceMiniApp.TODO, requestToken = 1)

        val updated = state.retainAvailable(
            listOf(MinkSpaceMiniApp.CALCULATOR, MinkSpaceMiniApp.MUSIC),
        )

        assertEquals(MinkSpaceMiniApp.CALCULATOR, updated.selectedMiniApp)
        assertEquals(2, updated.requestToken)
    }

    @Test
    fun `compact Desktop surfaces share an app drawer sized ceiling`() {
        assertEquals(
            520.dp,
            desktopCompactPopoverSide(
                availableWidth = 1200.dp,
                availableHeight = 900.dp,
            ),
        )
        assertEquals(
            496.dp,
            desktopCompactPopoverSide(
                availableWidth = 576.dp,
                availableHeight = 900.dp,
                reservedWidth = DesktopMiniAppRailWidth,
            ),
        )
        assertEquals(394.dp, desktopMiniAppRailHeight(miniAppCount = 6, maximumHeight = 520.dp))
    }
}
