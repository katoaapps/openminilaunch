package com.katoaapps.openminilaunch.model

import org.junit.Assert.assertEquals
import org.junit.Test

class AppFolderConfigTest {
    @Test
    fun `folder normalization trims values and removes duplicate targets`() {
        val normalized = AppFolderConfig(
            id = "  folder-1  ",
            customName = "  Travel  ",
            orderedTargetKeys = listOf(" maps ", "", "maps", " transit "),
            colorMode = AppFolderColorMode.CUSTOM,
            colorArgb = 0xFF123456.toInt(),
        ).normalized()

        assertEquals("folder-1", normalized.id)
        assertEquals("Travel", normalized.customName)
        assertEquals(listOf("maps", "transit"), normalized.orderedTargetKeys)
        assertEquals(AppFolderColorMode.CUSTOM, normalized.colorMode)
        assertEquals(0xFF123456.toInt(), normalized.colorArgb)
    }

    @Test
    fun `folder normalization keeps at most sixteen targets`() {
        val normalized = AppFolderConfig(
            id = "folder-1",
            orderedTargetKeys = (1..20).map { "target-$it" },
        ).normalized()

        assertEquals(MAX_APP_FOLDER_TARGETS, normalized.orderedTargetKeys.size)
        assertEquals("target-1", normalized.orderedTargetKeys.first())
        assertEquals("target-16", normalized.orderedTargetKeys.last())
    }

    @Test
    fun `custom appearance without a color safely returns to default`() {
        val normalized = AppFolderConfig(
            id = "folder-1",
            orderedTargetKeys = listOf("maps", "messages"),
            colorMode = AppFolderColorMode.CUSTOM,
        ).normalized()

        assertEquals(AppFolderColorMode.DEFAULT, normalized.colorMode)
        assertEquals(null, normalized.colorArgb)
    }

    @Test
    fun `restore keeps valid single and multi target folders with their metadata`() {
        val folders = listOf(
            AppFolderConfig(" valid ", "  ", listOf("maps", "messages")),
            AppFolderConfig("single", "Single", listOf("maps")),
            AppFolderConfig("empty", "Empty", emptyList()),
            AppFolderConfig("", "Missing id", listOf("maps", "messages")),
        ).normalizedAppFolders()

        assertEquals(listOf("valid", "single"), folders.map { it.id })
        assertEquals(null, folders.first().customName)
        assertEquals("Single", folders.last().customName)
        assertEquals(listOf("maps"), folders.last().orderedTargetKeys)
    }

    @Test
    fun `retained purpose container survives with no targets`() {
        val folder = AppFolderConfig(
            id = "fun",
            customName = "Fun",
            orderedTargetKeys = emptyList(),
            retainAsContainer = true,
        )

        assertEquals(listOf(folder), listOf(folder).normalizedAppFolders())
    }

    @Test
    fun `assignment normalization rejects invalid slots and missing folders`() {
        val normalized = mapOf<AppGridSlot, AppGridAssignment>(
            AppGridSlot.MESSAGE to AppGridAssignment.Target(" messages "),
            AppGridSlot.NOTE to AppGridAssignment.Folder(" saved-folder "),
            AppGridSlot.EVENT to AppGridAssignment.Folder("missing-folder"),
            AppGridSlot.CALL to AppGridAssignment.Target(""),
            AppGridSlot.EXTRA to AppGridAssignment.DefaultAction,
            AppGridSlot.DRAWER to AppGridAssignment.Target("drawer-cannot-be-reassigned"),
        ).normalizedAppGridAssignments(setOf("saved-folder"))

        assertEquals(
            mapOf(
                AppGridSlot.MESSAGE to AppGridAssignment.Target("messages"),
                AppGridSlot.NOTE to AppGridAssignment.Folder("saved-folder"),
            ),
            normalized,
        )
    }

    @Test
    fun `legacy target falls back to first folder item`() {
        val folder = AppFolderConfig(
            id = "folder-1",
            orderedTargetKeys = listOf("maps", "messages"),
        )

        assertEquals(
            "maps",
            AppGridAssignment.Folder(folder.id).legacyTargetKey { id ->
                folder.takeIf { it.id == id }
            },
        )
        assertEquals(
            "notes",
            AppGridAssignment.Target("notes").legacyTargetKey { null },
        )
        assertEquals(
            null,
            AppGridAssignment.Folder("missing").legacyTargetKey { null },
        )
    }
}
