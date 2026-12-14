package com.katoaapps.openminilaunch.ui.conversations

import android.content.Context
import android.widget.Toast
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.platform.DeviceActions

/** A stale provider shortcut is recoverable route loss, never permission to guess another thread. */
internal fun showConversationShortcutUnavailable(
    context: Context,
    actions: DeviceActions,
    providerLabel: String,
) {
    actions.refreshLauncherShortcuts()
    Toast.makeText(
        context,
        context.getString(R.string.provider_conversation_unavailable, providerLabel),
        Toast.LENGTH_LONG,
    ).show()
}
