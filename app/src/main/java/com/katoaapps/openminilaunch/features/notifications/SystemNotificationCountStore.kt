package com.katoaapps.openminilaunch.features.notifications

import android.app.Notification
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

/** Live, process-local projection of the notifications Android currently exposes to Mink. */
internal object SystemNotificationCountStore {
    private val activeKeys = linkedSetOf<String>()

    var count by mutableIntStateOf(0)
        private set

    internal fun replace(keys: Collection<String>) {
        activeKeys.clear()
        activeKeys.addAll(keys.filter(String::isNotBlank))
        count = activeKeys.size
    }

    internal fun upsert(key: String) {
        if (key.isBlank()) return
        activeKeys += key
        count = activeKeys.size
    }

    internal fun remove(key: String) {
        activeKeys -= key
        count = activeKeys.size
    }

    internal fun clear() {
        activeKeys.clear()
        count = 0
    }
}

internal fun isCountedSystemNotification(flags: Int): Boolean =
    flags and Notification.FLAG_GROUP_SUMMARY == 0
