package com.katoaapps.openminilaunch.ui.magic.communication

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.model.CommunicationRecipient
import com.katoaapps.openminilaunch.model.looksLikePhoneRecipient
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.platform.isPermanentlyDenied
import com.katoaapps.openminilaunch.platform.supportsDirectCalls

@Stable
internal class MagicCallFlow internal constructor() {
    var recipientToConfirm by mutableStateOf<CommunicationRecipient?>(null)
        internal set
    var callAutomatically by mutableStateOf(false)
        internal set

    internal var pendingPermissionRecipient: CommunicationRecipient? = null
    internal var callNowAction: () -> Unit = {}
    internal var chooseCallingAppAction: () -> Unit = {}
    internal var dismissAction: () -> Unit = {}

    fun requestConfirmation(recipient: CommunicationRecipient) {
        recipientToConfirm = recipient
    }

    fun callNow() = callNowAction()

    fun chooseCallingApp() = chooseCallingAppAction()

    fun dismiss() = dismissAction()
}

/** Owns direct-call permission handling and the call confirmation lifecycle. */
@Composable
internal fun rememberMagicCallFlow(
    actions: DeviceActions,
    callAutomatically: Boolean,
    preferredCallingPackage: String?,
    onSessionComplete: () -> Unit,
): MagicCallFlow {
    val context = LocalContext.current
    val currentOnSessionComplete by rememberUpdatedState(onSessionComplete)
    val currentCallAutomatically by rememberUpdatedState(callAutomatically)
    val currentPreferredCallingPackage by rememberUpdatedState(preferredCallingPackage)
    val flow = remember { MagicCallFlow() }
    flow.callAutomatically = callAutomatically

    fun openCallingApp(recipient: CommunicationRecipient) {
        if (!actions.chooseCallingApp(recipient.address)) {
            Toast.makeText(
                context,
                context.getString(R.string.no_compatible_calling_app),
                Toast.LENGTH_LONG,
            ).show()
        }
        currentOnSessionComplete()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val recipient = flow.pendingPermissionRecipient
        flow.pendingPermissionRecipient = null
        if (granted && recipient != null) {
            actions.placeCall(recipient.address, currentPreferredCallingPackage)
        } else if (!granted && isPermanentlyDenied(context, Manifest.permission.CALL_PHONE)) {
            actions.openAppPermissionSettings()
        } else if (recipient != null) {
            actions.dial(recipient.address, currentPreferredCallingPackage)
        }
        currentOnSessionComplete()
    }

    flow.callNowAction = {
        flow.recipientToConfirm?.let { recipient ->
            flow.recipientToConfirm = null
            if (recipient.userEntered && !recipient.address.looksLikePhoneRecipient()) {
                openCallingApp(recipient)
            } else if (!currentCallAutomatically) {
                if (!actions.dial(recipient.address, currentPreferredCallingPackage)) {
                    Toast.makeText(
                        context,
                        context.getString(R.string.could_not_open_calling_app),
                        Toast.LENGTH_LONG,
                    ).show()
                }
                currentOnSessionComplete()
            } else if (
                !supportsDirectCalls(context) ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) ==
                    PackageManager.PERMISSION_GRANTED
            ) {
                actions.placeCall(recipient.address, currentPreferredCallingPackage)
                currentOnSessionComplete()
            } else {
                flow.pendingPermissionRecipient = recipient
                permissionLauncher.launch(Manifest.permission.CALL_PHONE)
            }
        }
    }
    flow.chooseCallingAppAction = {
        flow.recipientToConfirm?.let { recipient ->
            flow.recipientToConfirm = null
            openCallingApp(recipient)
        }
    }
    flow.dismissAction = {
        flow.recipientToConfirm = null
        currentOnSessionComplete()
    }
    return flow
}
