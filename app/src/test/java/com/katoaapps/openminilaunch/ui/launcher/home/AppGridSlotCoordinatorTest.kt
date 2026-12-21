package com.katoaapps.openminilaunch.ui.launcher.home

import com.katoaapps.openminilaunch.model.AppFolderColorMode
import com.katoaapps.openminilaunch.model.AppFolderConfig
import com.katoaapps.openminilaunch.model.AppGridAssignment
import com.katoaapps.openminilaunch.model.AppGridSlot
import com.katoaapps.openminilaunch.model.LauncherShortcutTarget
import com.katoaapps.openminilaunch.model.LauncherTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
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
    fun `single target launches directly but the saved folder still owns editing metadata`() {
        val target = shortcut()
        val folder = retainedFolder(target)
        val slot = resolved(AppGridSlot.EXTRA, folder = folder, target = target)

        assertEquals(target.selectionKey, slot.contents.targetKey)
        assertSame(folder, slot.contents.savedFolder)
        assertNull(slot.contents.folderToOpen)
        assertEquals(AppGridSlotActivation.LaunchTarget(target), slot.activation(false))
        assertEquals(AppGridSlotActivation.EditSelection, slot.longPressActivation(false))
    }

    @Test
    fun `only target respects unavailability and pause rather than launching a default app`() {
        val unavailable = shortcut().copy(isAvailable = false)
        val unavailableSlot = resolved(
            AppGridSlot.MESSAGE,
            folder = retainedFolder(unavailable),
            target = unavailable,
            targetPaused = true,
        )
        assertEquals(
            AppGridSlotActivation.ShowUnavailable(unavailable),
            unavailableSlot.activation(demoModeEnabled = false),
        )

        val paused = shortcut()
        val pausedSlot = resolved(
            AppGridSlot.MESSAGE,
            folder = retainedFolder(paused),
            target = paused,
            targetPaused = true,
        )
        assertEquals(
            AppGridSlotActivation.ShowPaused(paused.packageName),
            pausedSlot.activation(demoModeEnabled = false),
        )
    }

    @Test
    fun `empty or repopulated saved folder opens normally`() {
        val target = shortcut()
        val folder = retainedFolder(target)
        for (targets in listOf(emptyList(), listOf(target.selectionKey, "another-saved-target"))) {
            val updatedFolder = folder.copy(orderedTargetKeys = targets)
            val slot = resolved(AppGridSlot.EXTRA, folder = updatedFolder, target = target)

            assertNull(slot.contents.targetKey)
            assertSame(updatedFolder, slot.contents.folderToOpen)
            assertEquals(AppGridSlotActivation.OpenFolder, slot.activation(false))
        }
    }

    @Test
    fun `ordinary direct slot still launches its exact target`() {
        val target = shortcut()
        val slot = resolved(AppGridSlot.EXTRA, target = target)

        assertNull(slot.contents.savedFolder)
        assertEquals(AppGridSlotActivation.LaunchTarget(target), slot.activation(false))
    }

    @Test
    fun `folder assignment suppresses unrelated default app pause state`() {
        val availability = resolveAppGridSlotAvailability(
            demoModeEnabled = false,
            opensFolder = true,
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
            opensFolder = false,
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
            opensFolder = false,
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
        target: LauncherTarget? = null,
        targetPaused: Boolean = false,
        appPaused: Boolean = false,
        pausedTargetPackage: String? = null,
    ): ResolvedAppGridSlot {
        val assignment = when {
            folder != null -> AppGridAssignment.Folder(folder.id)
            target != null -> AppGridAssignment.Target(target.selectionKey)
            else -> AppGridAssignment.DefaultAction
        }
        val contents = assignment.resolveSlotContents { id -> folder?.takeIf { it.id == id } }
        val assigned = target?.takeIf { it.selectionKey == contents.targetKey }
        val availability = resolveAppGridSlotAvailability(
            demoModeEnabled = false,
            opensFolder = contents.folderToOpen != null,
            assignedTargetPackage = assigned?.packageName,
            assignedTargetAvailable = assigned?.isAvailable,
            assignedTargetPaused = assigned?.let { targetPaused },
            defaultTargetPackage = pausedTargetPackage,
            defaultTargetPaused = appPaused,
        )
        return ResolvedAppGridSlot(
            slot = slot,
            contents = contents,
            assignedTarget = assigned,
            hasAssignedTarget = assigned != null,
            pausedTargetPackage = availability.pausedTargetPackage,
            appUnavailable = availability.appUnavailable,
            appPaused = availability.appPaused,
            label = assigned?.label ?: slot.name,
        )
    }

    private fun shortcut() = LauncherShortcutTarget(
        label = "Example shortcut",
        packageName = "example.shortcut",
        shortcutId = "open",
        userSerial = 13L,
        isWorkProfile = true,
    )

    private fun retainedFolder(target: LauncherTarget) = AppFolderConfig(
        id = "retained",
        customName = "My apps",
        orderedTargetKeys = listOf(target.selectionKey),
        colorMode = AppFolderColorMode.CUSTOM,
        colorArgb = 0xff336699.toInt(),
        retainAsContainer = true,
    )
}
