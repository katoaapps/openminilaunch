package com.katoaapps.openminilaunch.ui.apps

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.features.apps.DesktopFreeformCapability
import com.katoaapps.openminilaunch.features.apps.DesktopFreeformGuidanceDestination
import com.katoaapps.openminilaunch.features.apps.DesktopFreeformSetupStep
import com.katoaapps.openminilaunch.features.apps.guidanceContinuationMode
import com.katoaapps.openminilaunch.features.apps.guidanceDestination
import com.katoaapps.openminilaunch.platform.DeviceActions

/** Shows the current Desktop app-window guidance once, in the Activity that requested the launch. */
@Composable
internal fun DesktopFreeformGuidanceDialog(
    actions: DeviceActions,
    openLauncherSettings: () -> Unit,
) {
    val status by actions.desktopFreeformGuidanceRequest.collectAsState()
    val request = status ?: return
    val setupStep = request.setupStep
    val description = stringResource(
        when (request.capability) {
            DesktopFreeformCapability.READY -> return
            DesktopFreeformCapability.SETUP_REQUIRED -> when (setupStep) {
                DesktopFreeformSetupStep.REVEAL_DEVELOPER_OPTIONS ->
                    R.string.desktop_window_capability_reveal_developer_options
                DesktopFreeformSetupStep.ENABLE_FREEFORM_WINDOWS, null ->
                    R.string.desktop_window_capability_setup_required
            }
            DesktopFreeformCapability.UNAVAILABLE ->
                R.string.desktop_window_capability_unavailable
        },
    )
    val destination = request.guidanceDestination()
    val canContinue = request.guidanceContinuationMode() != null
    AlertDialog(
        onDismissRequest = actions::cancelDesktopFreeformGuidance,
        title = { Text(stringResource(R.string.desktop_window_capability_title)) },
        text = { Text(description) },
        confirmButton = {
            TextButton(
                onClick = {
                    if (canContinue) {
                        actions.continueDesktopFreeformGuidance()
                    } else {
                        actions.dismissDesktopFreeformGuidance()
                        when (destination) {
                            DesktopFreeformGuidanceDestination.LAUNCHER_SETTINGS ->
                                openLauncherSettings()
                            DesktopFreeformGuidanceDestination.SYSTEM_SETTINGS -> when (setupStep) {
                                DesktopFreeformSetupStep.REVEAL_DEVELOPER_OPTIONS ->
                                    actions.openSystemSettings()
                                DesktopFreeformSetupStep.ENABLE_FREEFORM_WINDOWS, null ->
                                    actions.openDesktopDeveloperOptions()
                            }
                        }
                    }
                },
            ) {
                Text(
                    stringResource(
                        if (canContinue) R.string.continue_action else when (destination) {
                            DesktopFreeformGuidanceDestination.LAUNCHER_SETTINGS ->
                                R.string.open_launcher_settings
                            DesktopFreeformGuidanceDestination.SYSTEM_SETTINGS ->
                                R.string.open_system_settings
                        },
                    ),
                )
            }
        },
        dismissButton = if (canContinue) {
            {
                TextButton(
                    onClick = {
                        actions.dismissDesktopFreeformGuidance()
                        openLauncherSettings()
                    },
                ) {
                    Text(stringResource(R.string.open_launcher_settings))
                }
            }
        } else {
            null
        },
    )
}
