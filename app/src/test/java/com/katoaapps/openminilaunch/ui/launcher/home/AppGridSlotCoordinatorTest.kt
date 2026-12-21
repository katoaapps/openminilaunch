package com.katoaapps.openminilaunch.ui.launcher.home

import com.katoaapps.openminilaunch.model.AppFolderConfig
import com.katoaapps.openminilaunch.model.AppGridSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppGridSlotCoordinatorTest {
    @Test
    fun `demo mode exposes only the drawer action`() {
        assertEquals(
            AppGridSlotActivation.OpenDrawer,
            resolved(AppGridSlot.DRAWER).activation(demoModeEnabled = true),
        )
        assertEquals(
            AppGridSlotActivation.None,
            resolved(AppGridSlot.EXTRA).activation(demoModeEnabled = true),
        )
    }

    @Test
    fun `folder activation precedes default slot launch`() {
        val folder = AppFolderConfig(
            id = "folder",
            orderedTargetKeys = listOf("one", "two"),
        )

        assertEquals(
            AppGridSlotActivation.OpenFolder,
            resolved(AppGridSlot.EXTRA, folder = folder).activation(demoModeEnabled = false),
        )
    }

    @Test
    fun `folder assignment suppresses unrelated default app pause state`() {
        val availability = resolveAppGridSlotAvailability(
            demoModeEnabled = false,
            hasFolder = true,
            assignedTargetPackage = null,
            assignedTargetAvailable = null,
            assignedTargetPaused = null,
            defaultTargetPackage = "example.default.messaging",
            defaultTargetPaused = true,
        )

        assertEquals(null, availability.pausedTargetPackage)
        assertEquals(false, availability.appUnavailable)
        assertEquals(false, availability.appPaused)
    }

    @Test
    fun `demo mode suppresses real target availability and pause state`() {
        val availability = resolveAppGridSlotAvailability(
            demoModeEnabled = true,
            hasFolder = false,
            assignedTargetPackage = "example.real.assignment",
            assignedTargetAvailable = false,
            assignedTargetPaused = true,
            defaultTargetPackage = "example.real.messaging",
            defaultTargetPaused = true,
        )

        assertEquals(null, availability.pausedTargetPackage)
        assertEquals(false, availability.appUnavailable)
        assertEquals(false, availability.appPaused)
    }

    @Test
    fun `normal default target retains its paused state`() {
        val availability = resolveAppGridSlotAvailability(
            demoModeEnabled = false,
            hasFolder = false,
            assignedTargetPackage = null,
            assignedTargetAvailable = null,
            assignedTargetPaused = null,
            defaultTargetPackage = "example.default.messaging",
            defaultTargetPaused = true,
        )

        assertEquals("example.default.messaging", availability.pausedTargetPackage)
        assertEquals(false, availability.appUnavailable)
        assertEquals(true, availability.appPaused)
    }

    @Test
    fun `empty extra slot opens its editor`() {
        assertEquals(
            AppGridSlotActivation.EditSelection,
            resolved(AppGridSlot.EXTRA).activation(demoModeEnabled = false),
        )
    }

    @Test
    fun `paused slot reports the resolved package`() {
        val activation = resolved(
            slot = AppGridSlot.MESSAGE,
            appPaused = true,
            pausedTargetPackage = "example.media",
        ).activation(demoModeEnabled = false)

        assertTrue(activation is AppGridSlotActivation.ShowPaused)
        assertEquals(
            "example.media",
            (activation as AppGridSlotActivation.ShowPaused).packageName,
        )
    }

    @Test
    fun `drawer cannot be edited by long press`() {
        assertEquals(
            AppGridSlotActivation.None,
            resolved(AppGridSlot.DRAWER).longPressActivation(demoModeEnabled = false),
        )
        assertEquals(
            AppGridSlotActivation.EditSelection,
            resolved(AppGridSlot.MESSAGE).longPressActivation(demoModeEnabled = false),
        )
    }

    private fun resolved(
        slot: AppGridSlot,
        folder: AppFolderConfig? = null,
        appPaused: Boolean = false,
        pausedTargetPackage: String? = null,
    ) = ResolvedAppGridSlot(
        slot = slot,
        folder = folder,
        assignedTargetKey = null,
        assignedTarget = null,
        hasAssignedTarget = false,
        pausedTargetPackage = pausedTargetPackage,
        appUnavailable = false,
        appPaused = appPaused,
        label = slot.name,
    )
}
