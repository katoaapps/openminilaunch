package com.katoaapps.openminilaunch.data

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import com.katoaapps.openminilaunch.model.AppGridSlot
import com.katoaapps.openminilaunch.model.DesktopAppLaunchMode
import com.katoaapps.openminilaunch.model.HomeLayoutStyle
import com.katoaapps.openminilaunch.model.appGridSlotFromStoredName
import com.katoaapps.openminilaunch.model.configurableAppGridSlots
import com.katoaapps.openminilaunch.model.parseDesktopAppLaunchMode
import com.katoaapps.openminilaunch.model.parseHomeLayoutStyle

/** Persists which Home structure is active while both structures share the same content stores. */
internal class HomeLayoutPreferenceStore(private val prefs: SharedPreferences) {
    var style by mutableStateOf(parseHomeLayoutStyle(prefs.getString(HOME_LAYOUT_STYLE_KEY, null)))
        private set
    var desktopAppLaunchMode by mutableStateOf(
        parseDesktopAppLaunchMode(prefs.getString(DESKTOP_APP_LAUNCH_MODE_KEY, null)),
    )
        private set
    var classicHomeSlot by mutableStateOf(
        prefs.getString(CLASSIC_HOME_SLOT_KEY, null)
            ?.let(::appGridSlotFromStoredName)
            ?.takeIf(configurableAppGridSlots::contains),
    )
        private set

    fun update(style: HomeLayoutStyle) {
        if (this.style == style) return
        this.style = style
        prefs.edit { putString(HOME_LAYOUT_STYLE_KEY, style.name) }
    }

    fun updateDesktopAppLaunchMode(mode: DesktopAppLaunchMode) {
        if (desktopAppLaunchMode == mode) return
        desktopAppLaunchMode = mode
        prefs.edit { putString(DESKTOP_APP_LAUNCH_MODE_KEY, mode.name) }
    }

    fun updateClassicHomeSlot(slot: AppGridSlot?) {
        val normalized = slot?.takeIf(configurableAppGridSlots::contains)
        if (classicHomeSlot == normalized) return
        classicHomeSlot = normalized
        prefs.edit {
            if (normalized == null) remove(CLASSIC_HOME_SLOT_KEY)
            else putString(CLASSIC_HOME_SLOT_KEY, normalized.name)
        }
    }

    fun reset() {
        style = parseHomeLayoutStyle(null)
        desktopAppLaunchMode = parseDesktopAppLaunchMode(null)
        classicHomeSlot = null
        prefs.edit {
            remove(HOME_LAYOUT_STYLE_KEY)
            remove(DESKTOP_APP_LAUNCH_MODE_KEY)
            remove(CLASSIC_HOME_SLOT_KEY)
        }
    }

    private companion object {
        const val HOME_LAYOUT_STYLE_KEY = "home_layout_style"
        const val DESKTOP_APP_LAUNCH_MODE_KEY = "desktop_app_launch_mode"
        const val CLASSIC_HOME_SLOT_KEY = "classic_home_slot"
    }
}
