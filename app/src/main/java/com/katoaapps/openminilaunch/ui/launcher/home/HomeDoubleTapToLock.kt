package com.katoaapps.openminilaunch.ui.launcher.home

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.ui.settings.LockAccessibilityDisclosureDialog

@Stable
internal class HomeLockPrompt {
    var visible by mutableStateOf(false)
        private set

    fun request(supported: Boolean, attemptLock: () -> Boolean, onUnsupported: () -> Unit) {
        if (!supported) {
            onUnsupported()
        } else if (!attemptLock()) {
            visible = true
        }
    }

    fun continueToSettings(openSettings: () -> Unit) {
        dismiss()
        openSettings()
    }

    fun dismiss() {
        visible = false
    }
}

internal class HomeDoubleTapToLock(
    val request: () -> Unit,
    val prompt: HomeLockPrompt,
    val openSettings: () -> Unit,
)

@Composable
internal fun rememberHomeDoubleTapToLock(actions: DeviceActions): HomeDoubleTapToLock {
    val context = LocalContext.current
    val prompt = remember { HomeLockPrompt() }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (actions.isLockServiceEnabled()) actions.lockDevice()
    }
    return HomeDoubleTapToLock(
        request = {
            prompt.request(
                supported = actions.supportsLockScreenAction(),
                attemptLock = actions::lockDevice,
                onUnsupported = {
                    Toast.makeText(
                        context,
                        context.getString(R.string.double_tap_lock_requires_android_9),
                        Toast.LENGTH_SHORT,
                    ).show()
                },
            )
        },
        prompt = prompt,
        openSettings = { launcher.launch(actions.lockAccessibilitySettingsIntent()) },
    )
}

@Composable
internal fun HomeLockDisclosure(action: HomeDoubleTapToLock) {
    if (action.prompt.visible) {
        LockAccessibilityDisclosureDialog(
            onContinue = { action.prompt.continueToSettings(action.openSettings) },
            onDismiss = action.prompt::dismiss,
        )
    }
}
