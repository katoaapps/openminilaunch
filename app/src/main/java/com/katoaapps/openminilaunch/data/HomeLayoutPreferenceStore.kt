package com.katoaapps.openminilaunch.data

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import com.katoaapps.openminilaunch.model.AppGridSlot
import com.katoaapps.openminilaunch.model.CompactHomeLayoutStyle
import com.katoaapps.openminilaunch.model.DefaultDesktopMiniAppBarPlacement
import com.katoaapps.openminilaunch.model.DefaultDesktopMinkBarPlacement
import com.katoaapps.openminilaunch.model.DesktopAppLaunchMode
import com.katoaapps.openminilaunch.model.DesktopEdgeBarPlacement
import com.katoaapps.openminilaunch.model.HomeLayoutStyle
import com.katoaapps.openminilaunch.model.appGridSlotFromStoredName
import com.katoaapps.openminilaunch.model.configurableAppGridSlots
import com.katoaapps.openminilaunch.model.defaultCompactHomeLayoutStyle
import com.katoaapps.openminilaunch.model.parseDesktopAppLaunchMode
import com.katoaapps.openminilaunch.model.parseDesktopEdgeBarPlacement
import com.katoaapps.openminilaunch.model.parseCompactHomeLayoutStyle
import com.katoaapps.openminilaunch.model.parseHomeLayoutStyle

/** Persists separate compact and larger Home layouts over the same launcher content. */
internal class HomeLayoutPreferenceStore(private val prefs: SharedPreferences) {
    private val initialStyle = parseHomeLayoutStyle(prefs.getString(HOME_LAYOUT_STYLE_KEY, null))
    private var defaultDesktopAppLaunchMode = DesktopAppLaunchMode.APP_BUBBLE
    private var desktopAppLaunchModeUserSelected = prefs.getBoolean(
        DESKTOP_APP_LAUNCH_MODE_USER_SELECTED_KEY,
        prefs.contains(DESKTOP_APP_LAUNCH_MODE_KEY),
    )
    var style by mutableStateOf(initialStyle)
        private set
    var compactStyle by mutableStateOf(
        parseCompactHomeLayoutStyle(
            storedStyle = prefs.getString(COMPACT_HOME_LAYOUT_STYLE_KEY, null),
            fallback = defaultCompactHomeLayoutStyle(initialStyle),
        ),
    )
        private set
    var desktopAppLaunchMode by mutableStateOf(
        parseDesktopAppLaunchMode(prefs.getString(DESKTOP_APP_LAUNCH_MODE_KEY, null)),
    )
        private set
    val desktopAppLaunchModeForBackup: DesktopAppLaunchMode?
        get() = desktopAppLaunchMode.takeIf { desktopAppLaunchModeUserSelected }
    var desktopMiniAppBarPlacement by mutableStateOf(
        parseDesktopEdgeBarPlacement(
            sideName = prefs.getString(DESKTOP_MINI_APP_BAR_SIDE_KEY, null),
            anchorName = prefs.getString(DESKTOP_MINI_APP_BAR_ANCHOR_KEY, null),
            fallback = DefaultDesktopMiniAppBarPlacement,
        ),
    )
        private set
    var desktopMinkBarPlacement by mutableStateOf(
        parseDesktopEdgeBarPlacement(
            sideName = prefs.getString(DESKTOP_MINK_BAR_SIDE_KEY, null),
            anchorName = prefs.getString(DESKTOP_MINK_BAR_ANCHOR_KEY, null),
            fallback = DefaultDesktopMinkBarPlacement,
        ),
    )
        private set
    var classicHomeSlot by mutableStateOf(
        prefs.getString(CLASSIC_HOME_SLOT_KEY, null)
            ?.let(::appGridSlotFromStoredName)
            ?.takeIf(configurableAppGridSlots::contains),
    )
        private set

    fun update(style: HomeLayoutStyle) {
        updateLayouts(style, compactStyle)
    }

    fun updateCompact(style: CompactHomeLayoutStyle) {
        if (compactStyle == style) return
        compactStyle = style
        prefs.edit { putString(COMPACT_HOME_LAYOUT_STYLE_KEY, style.name) }
    }

    fun updateAllScreenSizes(style: HomeLayoutStyle) {
        updateLayouts(style, defaultCompactHomeLayoutStyle(style))
    }

    private fun updateLayouts(style: HomeLayoutStyle, compactStyle: CompactHomeLayoutStyle) {
        if (this.style == style && this.compactStyle == compactStyle) return
        this.style = style
        this.compactStyle = compactStyle
        prefs.edit {
            putString(HOME_LAYOUT_STYLE_KEY, style.name)
            // Persist inherited compact choices before a new larger layout can change the fallback.
            putString(COMPACT_HOME_LAYOUT_STYLE_KEY, compactStyle.name)
        }
    }

    fun updateDesktopAppLaunchMode(mode: DesktopAppLaunchMode) {
        desktopAppLaunchModeUserSelected = true
        desktopAppLaunchMode = mode
        prefs.edit {
            putString(DESKTOP_APP_LAUNCH_MODE_KEY, mode.name)
            putBoolean(DESKTOP_APP_LAUNCH_MODE_USER_SELECTED_KEY, true)
        }
    }

    fun applyDefaultDesktopAppLaunchMode(mode: DesktopAppLaunchMode) {
        defaultDesktopAppLaunchMode = mode
        if (!desktopAppLaunchModeUserSelected) desktopAppLaunchMode = mode
    }

    fun updateDesktopMiniAppBarPlacement(placement: DesktopEdgeBarPlacement) {
        if (desktopMiniAppBarPlacement == placement) return
        desktopMiniAppBarPlacement = placement
        prefs.edit {
            putString(DESKTOP_MINI_APP_BAR_SIDE_KEY, placement.side.name)
            putString(DESKTOP_MINI_APP_BAR_ANCHOR_KEY, placement.verticalAnchor.name)
        }
    }

    fun updateDesktopMinkBarPlacement(placement: DesktopEdgeBarPlacement) {
        if (desktopMinkBarPlacement == placement) return
        desktopMinkBarPlacement = placement
        prefs.edit {
            putString(DESKTOP_MINK_BAR_SIDE_KEY, placement.side.name)
            putString(DESKTOP_MINK_BAR_ANCHOR_KEY, placement.verticalAnchor.name)
        }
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
        compactStyle = defaultCompactHomeLayoutStyle(style)
        desktopAppLaunchModeUserSelected = false
        desktopAppLaunchMode = defaultDesktopAppLaunchMode
        desktopMiniAppBarPlacement = DefaultDesktopMiniAppBarPlacement
        desktopMinkBarPlacement = DefaultDesktopMinkBarPlacement
        classicHomeSlot = null
        prefs.edit {
            remove(HOME_LAYOUT_STYLE_KEY)
            remove(COMPACT_HOME_LAYOUT_STYLE_KEY)
            remove(DESKTOP_APP_LAUNCH_MODE_KEY)
            remove(DESKTOP_APP_LAUNCH_MODE_USER_SELECTED_KEY)
            remove(DESKTOP_MINI_APP_BAR_SIDE_KEY)
            remove(DESKTOP_MINI_APP_BAR_ANCHOR_KEY)
            remove(DESKTOP_MINK_BAR_SIDE_KEY)
            remove(DESKTOP_MINK_BAR_ANCHOR_KEY)
            remove(CLASSIC_HOME_SLOT_KEY)
        }
    }

    private companion object {
        const val HOME_LAYOUT_STYLE_KEY = "home_layout_style"
        const val COMPACT_HOME_LAYOUT_STYLE_KEY = "compact_home_layout_style"
        const val DESKTOP_APP_LAUNCH_MODE_KEY = "desktop_app_launch_mode"
        const val DESKTOP_APP_LAUNCH_MODE_USER_SELECTED_KEY =
            "desktop_app_launch_mode_user_selected"
        const val DESKTOP_MINI_APP_BAR_SIDE_KEY = "desktop_mini_app_bar_side"
        const val DESKTOP_MINI_APP_BAR_ANCHOR_KEY = "desktop_mini_app_bar_anchor"
        const val DESKTOP_MINK_BAR_SIDE_KEY = "desktop_mink_bar_side"
        const val DESKTOP_MINK_BAR_ANCHOR_KEY = "desktop_mink_bar_anchor"
        const val CLASSIC_HOME_SLOT_KEY = "classic_home_slot"
    }
}
