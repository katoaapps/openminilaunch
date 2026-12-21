package com.katoaapps.openminilaunch.ui.launcher.home

import com.katoaapps.openminilaunch.model.AppGridSlot
import com.katoaapps.openminilaunch.ui.widgets.WidgetHostListeningHandoff
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopPanelActivityTest {
    @Test fun `desktop magic box waits for a message handoff confirmation before closing`() {
        assertFalse(
            shouldCloseDesktopMagicBoxPanel(
                expanded = false,
                messageHandoffConfirmationVisible = true,
            ),
        )
        assertTrue(
            shouldCloseDesktopMagicBoxPanel(
                expanded = false,
                messageHandoffConfirmationVisible = false,
            ),
        )
    }

    @Test fun `superfolder intent slot names reject unknown values`() {
        assertEquals(AppGridSlot.NOTE, desktopPanelSlot("NOTE"))
        assertEquals(null, desktopPanelSlot("future-folder"))
        assertEquals(null, desktopPanelSlot(null))
    }

    @Test fun `desktop panel destination names reject unknown values`() {
        assertEquals(DesktopPanelDestination.ALL_APPS, desktopPanelDestination("all_apps"))
        assertEquals(DesktopPanelDestination.WIDGETS, desktopPanelDestination("widgets"))
        assertEquals(DesktopPanelDestination.MAGIC_BOX, desktopPanelDestination("magic_box"))
        assertEquals(
            DesktopPanelDestination.CONVERSATIONS,
            desktopPanelDestination("conversations"),
        )
        assertEquals(null, desktopPanelDestination("future-panel"))
        assertEquals(null, desktopPanelDestination(null))
    }

    @Test fun `dock slot panel modes reject unknown values`() {
        assertEquals(
            DesktopDockSlotPanelMode.CONTENT,
            desktopDockSlotPanelMode("CONTENT"),
        )
        assertEquals(DesktopDockSlotPanelMode.EDIT, desktopDockSlotPanelMode("EDIT"))
        assertEquals(null, desktopDockSlotPanelMode("future-mode"))
        assertEquals(null, desktopDockSlotPanelMode(null))
    }

    @Test fun `desktop panel session keeps independent surfaces active and closes only its target`() {
        val allAppsOwner = Any()
        val widgetsOwner = Any()
        val folderOwner = Any()
        var allAppsCloseRequests = 0
        var widgetsCloseRequests = 0
        var folderCloseRequests = 0
        DesktopPanelSession.attach(
            owner = allAppsOwner,
            destination = DesktopPanelDestination.ALL_APPS,
            slot = null,
            close = { allAppsCloseRequests++ },
        )
        DesktopPanelSession.attach(
            owner = widgetsOwner,
            destination = DesktopPanelDestination.WIDGETS,
            slot = null,
            close = { widgetsCloseRequests++ },
        )
        try {
            assertEquals(
                setOf(
                    DesktopPanelSelection(DesktopPanelDestination.ALL_APPS, null),
                    DesktopPanelSelection(DesktopPanelDestination.WIDGETS, null),
                ),
                DesktopPanelSession.activeSelections.value,
            )
            assertTrue(DesktopPanelSession.closeIfActive(DesktopPanelDestination.ALL_APPS))
            assertEquals(1, allAppsCloseRequests)
            assertEquals(0, widgetsCloseRequests)
            DesktopPanelSession.detach(allAppsOwner)
            assertEquals(
                setOf(DesktopPanelSelection(DesktopPanelDestination.WIDGETS, null)),
                DesktopPanelSession.activeSelections.value,
            )
            DesktopPanelSession.attach(
                owner = folderOwner,
                destination = DesktopPanelDestination.FOLDER,
                slot = AppGridSlot.NOTE,
                close = { folderCloseRequests++ },
            )
            assertEquals(
                setOf(
                    DesktopPanelSelection(DesktopPanelDestination.WIDGETS, null),
                    DesktopPanelSelection(DesktopPanelDestination.FOLDER, AppGridSlot.NOTE),
                ),
                DesktopPanelSession.activeSelections.value,
            )
            assertFalse(
                DesktopPanelSession.closeIfActive(
                    DesktopPanelDestination.FOLDER,
                    AppGridSlot.EVENT,
                ),
            )
            assertTrue(
                DesktopPanelSession.closeIfActive(
                    DesktopPanelDestination.FOLDER,
                    AppGridSlot.NOTE,
                ),
            )
            assertEquals(1, folderCloseRequests)
            assertEquals(0, widgetsCloseRequests)
        } finally {
            DesktopPanelSession.detach(allAppsOwner)
            DesktopPanelSession.detach(widgetsOwner)
            DesktopPanelSession.detach(folderOwner)
        }
        assertTrue(DesktopPanelSession.activeSelections.value.isEmpty())
    }

    @Test fun `replacement takes over the destination and ignores stale callbacks from its old owner`() {
        val destination = DesktopPanelDestination.FOLDER
        val previous = Any()
        val replacement = Any()
        var previousCloseRequests = 0
        var replacementCloseRequests = 0

        DesktopPanelSession.attach(previous, destination, AppGridSlot.NOTE) { previousCloseRequests++ }
        try {
            DesktopPanelSession.attach(replacement, destination, AppGridSlot.EVENT) {
                replacementCloseRequests++
            }
            DesktopPanelSession.update(previous, destination, AppGridSlot.NOTE)
            DesktopPanelSession.detach(previous)

            assertEquals(
                setOf(DesktopPanelSelection(destination, AppGridSlot.EVENT)),
                DesktopPanelSession.activeSelections.value,
            )
            assertFalse(DesktopPanelSession.closeIfActive(destination, AppGridSlot.NOTE))
            assertTrue(DesktopPanelSession.closeIfActive(destination, AppGridSlot.EVENT))
            assertEquals(0, previousCloseRequests)
            assertEquals(1, replacementCloseRequests)
        } finally {
            DesktopPanelSession.detach(previous)
            DesktopPanelSession.detach(replacement)
        }
        assertFalse(DesktopPanelSession.closeIfActive(destination))
        assertTrue(DesktopPanelSession.activeSelections.value.isEmpty())
    }

    @Test fun `a live folder retargets in place and stays selected until its owner detaches`() {
        val destination = DesktopPanelDestination.FOLDER
        val owner = Any()
        var closeRequests = 0
        DesktopPanelSession.attach(owner, destination, AppGridSlot.NOTE) { closeRequests++ }
        try {
            DesktopPanelSession.update(owner, destination, AppGridSlot.EVENT)
            assertFalse(DesktopPanelSession.closeIfActive(destination, AppGridSlot.NOTE))
            assertTrue(DesktopPanelSession.closeIfActive(destination, AppGridSlot.EVENT))
            assertEquals(1, closeRequests)
            assertEquals(
                setOf(DesktopPanelSelection(destination, AppGridSlot.EVENT)),
                DesktopPanelSession.activeSelections.value,
            )
        } finally {
            DesktopPanelSession.detach(owner)
        }
        assertTrue(DesktopPanelSession.activeSelections.value.isEmpty())
    }

    @Test fun `superfolder uses the Home surface only when panel launch is rejected`() {
        var panelAttempts = 0
        var homeSurfaceOpens = 0

        openDesktopPanelOrFallback(
            openPanel = {
                panelAttempts++
                false
            },
            openHomeSurface = { homeSurfaceOpens++ },
        )
        assertEquals(1, panelAttempts)
        assertEquals(1, homeSurfaceOpens)

        openDesktopPanelOrFallback(
            openPanel = {
                panelAttempts++
                true
            },
            openHomeSurface = { homeSurfaceOpens++ },
        )
        assertEquals(2, panelAttempts)
        assertEquals(1, homeSurfaceOpens)
    }

    @Test fun `dock slot panel toggles an active slot without reopening or falling back`() {
        var closeRequests = 0
        var panelAttempts = 0
        var homeSurfaceOpens = 0

        toggleDesktopDockSlotPanel(
            closeIfActive = {
                closeRequests++
                true
            },
            openPanel = {
                panelAttempts++
                true
            },
            openHomeSurface = { homeSurfaceOpens++ },
        )

        assertEquals(1, closeRequests)
        assertEquals(0, panelAttempts)
        assertEquals(0, homeSurfaceOpens)
    }

    @Test fun `dock slot panel retains the Home app menu as its rejected launch fallback`() {
        var panelAttempts = 0
        var homeSurfaceOpens = 0

        toggleDesktopDockSlotPanel(
            closeIfActive = { false },
            openPanel = {
                panelAttempts++
                false
            },
            openHomeSurface = { homeSurfaceOpens++ },
        )

        assertEquals(1, panelAttempts)
        assertEquals(1, homeSurfaceOpens)
    }

    @Test fun `direct dock activation closes its panel before launching the app`() {
        val events = mutableListOf<String>()

        closeDesktopDockSlotPanelThenActivate(
            closeIfActive = {
                events += "close panel"
                true
            },
            activate = { events += "launch app" },
        )

        assertEquals(listOf("close panel", "launch app"), events)
    }

    @Test fun `desktop widget panel hands the shared host callback back to Home`() {
        val homeOwner = Any()
        val panelOwner = Any()
        val suppressionStates = mutableListOf<Boolean>()
        WidgetHostListeningHandoff.attachHome(homeOwner, suppressionStates::add)
        try {
            assertTrue(WidgetHostListeningHandoff.acquirePanel(panelOwner))
            WidgetHostListeningHandoff.releasePanel(panelOwner)
        } finally {
            WidgetHostListeningHandoff.releasePanel(panelOwner)
            WidgetHostListeningHandoff.detachHome(homeOwner)
        }
        assertEquals(listOf(false, true, false), suppressionStates)
    }

    @Test fun `Home attaching behind an open widget panel starts suppressed and its replacement gets the handback`() {
        val oldHome = Any()
        val newHome = Any()
        val panel = Any()
        val oldHomeStates = mutableListOf<Boolean>()
        val newHomeStates = mutableListOf<Boolean>()
        try {
            assertTrue(WidgetHostListeningHandoff.acquirePanel(panel))
            WidgetHostListeningHandoff.attachHome(oldHome, oldHomeStates::add)
            WidgetHostListeningHandoff.attachHome(newHome, newHomeStates::add)
            WidgetHostListeningHandoff.detachHome(oldHome)
            WidgetHostListeningHandoff.releasePanel(panel)
            WidgetHostListeningHandoff.releasePanel(panel)

            assertEquals(listOf(true), oldHomeStates)
            assertEquals(listOf(true, false), newHomeStates)
        } finally {
            WidgetHostListeningHandoff.releasePanel(panel)
            WidgetHostListeningHandoff.detachHome(oldHome)
            WidgetHostListeningHandoff.detachHome(newHome)
        }
    }

    @Test fun `overlapping widget panels cannot take or release the current listening lease`() {
        val home = Any()
        val panel = Any()
        val nextPanel = Any()
        val homeStates = mutableListOf<Boolean>()
        WidgetHostListeningHandoff.attachHome(home, homeStates::add)
        try {
            assertTrue(WidgetHostListeningHandoff.acquirePanel(panel))
            assertTrue(WidgetHostListeningHandoff.acquirePanel(panel))
            assertFalse(WidgetHostListeningHandoff.acquirePanel(nextPanel))
            WidgetHostListeningHandoff.releasePanel(nextPanel)
            assertEquals(listOf(false, true), homeStates)

            WidgetHostListeningHandoff.releasePanel(panel)
            assertTrue(WidgetHostListeningHandoff.acquirePanel(nextPanel))
            WidgetHostListeningHandoff.releasePanel(panel)
            assertEquals(listOf(false, true, false, true), homeStates)

            WidgetHostListeningHandoff.releasePanel(nextPanel)
            assertEquals(listOf(false, true, false, true, false), homeStates)
        } finally {
            WidgetHostListeningHandoff.releasePanel(panel)
            WidgetHostListeningHandoff.releasePanel(nextPanel)
            WidgetHostListeningHandoff.detachHome(home)
        }
    }
}
