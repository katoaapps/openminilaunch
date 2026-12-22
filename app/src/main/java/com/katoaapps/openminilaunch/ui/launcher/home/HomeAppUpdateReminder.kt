package com.katoaapps.openminilaunch.ui.launcher.home

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.katoaapps.openminilaunch.BuildConfig
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.data.LauncherStore
import com.katoaapps.openminilaunch.features.updates.GitHubReleaseChecker
import com.katoaapps.openminilaunch.features.updates.isNewerRelease
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.ui.updates.GitHubUpdateDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Stable
internal class HomeReleaseUpdatePrompt {
    var visible by mutableStateOf(false)
        private set

    fun show() {
        visible = true
    }

    fun dismiss(snooze: () -> Unit) {
        snooze()
        visible = false
    }

    fun openDestination(open: () -> Boolean, snooze: () -> Unit, onUnavailable: () -> Unit) {
        if (open()) dismiss(snooze) else onUnavailable()
    }
}

internal class HomeAppUpdateReminder(
    val available: Boolean,
    val prompt: HomeReleaseUpdatePrompt,
)

@Composable
internal fun rememberHomeAppUpdateReminder(
    store: LauncherStore,
    homeRequestToken: Int,
): HomeAppUpdateReminder {
    val releaseChecker = remember { GitHubReleaseChecker() }
    val prompt = remember { HomeReleaseUpdatePrompt() }
    val updateAvailable = store.githubUpdateChecksEnabled &&
        store.latestGitHubReleaseTag?.let { isNewerRelease(BuildConfig.VERSION_NAME, it) } == true

    LaunchedEffect(homeRequestToken, store.onboardingComplete, store.githubUpdateChecksEnabled) {
        if (store.onboardingComplete && store.shouldCheckGitHubRelease()) {
            store.markGitHubReleaseCheckStarted()
            withContext(Dispatchers.IO) { releaseChecker.latestReleaseTag() }
                ?.let(store::cacheLatestGitHubReleaseTag)
        }
    }
    LaunchedEffect(updateAvailable, store.latestGitHubReleaseTag, homeRequestToken) {
        val releaseTag = store.latestGitHubReleaseTag
        if (
            updateAvailable && releaseTag != null &&
            store.shouldShowGitHubUpdateReminder(releaseTag)
        ) {
            prompt.show()
        }
    }

    return HomeAppUpdateReminder(updateAvailable, prompt)
}

@Composable
internal fun HomeAppUpdateReminderDialog(
    store: LauncherStore,
    actions: DeviceActions,
    prompt: HomeReleaseUpdatePrompt,
) {
    if (!prompt.visible) return
    val context = LocalContext.current
    val snooze: () -> Unit = { store.latestGitHubReleaseTag?.let(store::snoozeGitHubUpdateReminder) }
    val onUnavailable = {
        Toast.makeText(context, R.string.no_browser_available, Toast.LENGTH_SHORT).show()
    }
    GitHubUpdateDialog(
        currentVersion = BuildConfig.VERSION_NAME,
        availableVersion = store.latestGitHubReleaseTag.orEmpty().removePrefix("v"),
        onOpenGitHub = {
            prompt.openDestination(actions::openLatestGitHubReleaseDownload, snooze, onUnavailable)
        },
        onOpenFdroid = {
            prompt.openDestination(actions::openFdroidPackagePage, snooze, onUnavailable)
        },
        onDismiss = { prompt.dismiss(snooze) },
    )
}
