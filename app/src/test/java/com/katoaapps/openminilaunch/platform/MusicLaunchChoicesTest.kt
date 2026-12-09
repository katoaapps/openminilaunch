package com.katoaapps.openminilaunch.platform

import android.content.ComponentName
import com.katoaapps.openminilaunch.model.LaunchableApp
import com.katoaapps.openminilaunch.model.LauncherAppTarget
import org.junit.Assert.assertEquals
import org.junit.Test

class MusicLaunchChoicesTest {
    @Test
    fun keepsEveryAvailablePersonalAppAndSortsByLabel() {
        val audio = target("Zebra Player", "com.example.audio")
        val intentHandler = target("Alpha Player", "com.example.handler")
        val workAudio = target("Work Player", "com.example.work", workProfile = true)
        val unavailableAudio = target(
            "Missing Player",
            "com.example.missing",
            available = false,
        )
        val ordinaryApp = target("Notes", "com.example.notes")

        val result = musicLaunchChoices(
            listOf(audio, intentHandler, workAudio, unavailableAudio, ordinaryApp),
            selectedPackageName = audio.packageName,
        )

        assertEquals(
            listOf(
                LaunchableApp("Zebra Player", "com.example.audio"),
                LaunchableApp("Alpha Player", "com.example.handler"),
                LaunchableApp("Notes", "com.example.notes"),
            ),
            result,
        )
    }

    @Test
    fun listsOneChoicePerPackage() {
        val first = target("Player", "com.example.player", activity = "FirstActivity")
        val second = target("Player", "com.example.player", activity = "SecondActivity")

        val result = musicLaunchChoices(
            targets = listOf(first, second),
            selectedPackageName = "com.example.player",
        )

        assertEquals(listOf(LaunchableApp("Player", "com.example.player")), result)
    }

    private fun target(
        label: String,
        packageName: String,
        workProfile: Boolean = false,
        available: Boolean = true,
        activity: String = "MainActivity",
    ) = LauncherAppTarget(
        label = label,
        packageName = packageName,
        componentName = ComponentName(packageName, "$packageName.$activity"),
        userSerial = if (workProfile) 2L else 1L,
        isWorkProfile = workProfile,
        isAvailable = available,
        selectionKey = "$packageName/$activity/${if (workProfile) "work" else "personal"}",
    )
}
