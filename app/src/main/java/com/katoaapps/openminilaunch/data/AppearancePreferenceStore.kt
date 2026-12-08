package com.katoaapps.openminilaunch.data

import android.content.Context
import android.content.SharedPreferences
import android.text.format.DateFormat
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.model.HomeWallpaperAppearance
import com.katoaapps.openminilaunch.model.PalettePreference
import com.katoaapps.openminilaunch.model.ThemePreference
import com.katoaapps.openminilaunch.model.normalizeHomePanelTransparency

internal class AppearancePreferenceStore(
    context: Context,
    private val prefs: SharedPreferences,
    isFreshInstall: Boolean,
) {
    private val defaultUse24HourClock = DateFormat.is24HourFormat(context)
    private val defaultHomePanelColorArgb =
        ContextCompat.getColor(context, R.color.home_panel_mink)

    var palettePreference by mutableStateOf(
        runCatching {
            PalettePreference.valueOf(
                prefs.getString(PALETTE_PREFERENCE_KEY, PalettePreference.MINK.name)
                    ?: PalettePreference.MINK.name,
            )
        }.getOrDefault(PalettePreference.MINK),
    )
        private set
    var themePreference by mutableStateOf(
        runCatching {
            ThemePreference.valueOf(
                prefs.getString(THEME_PREFERENCE_KEY, ThemePreference.SYSTEM.name)
                    ?: ThemePreference.SYSTEM.name,
            )
        }.getOrDefault(ThemePreference.SYSTEM),
    )
        private set
    var hideStatusBar by mutableStateOf(prefs.getBoolean(HIDE_STATUS_BAR_KEY, true))
        private set
    var alignHomePanelBottom by mutableStateOf(prefs.getBoolean(ALIGN_HOME_PANEL_BOTTOM_KEY, false))
        private set
    var twoPanelModeForLargeDisplays by mutableStateOf(
        prefs.getBoolean(TWO_PANEL_MODE_FOR_LARGE_DISPLAYS_KEY, false),
    )
        private set
    var showClock by mutableStateOf(prefs.getBoolean(SHOW_CLOCK_KEY, false))
        private set
    var showDate by mutableStateOf(prefs.getBoolean(SHOW_DATE_KEY, true))
        private set
    var showBatteryPercentage by mutableStateOf(prefs.getBoolean(SHOW_BATTERY_PERCENTAGE_KEY, false))
        private set
    var use24HourClock by mutableStateOf(
        prefs.getBoolean(USE_24_HOUR_CLOCK_KEY, defaultUse24HourClock),
    )
        private set
    var homePanelColorArgb by mutableIntStateOf(
        prefs.getInt(HOME_PANEL_COLOR_KEY, defaultHomePanelColorArgb),
    )
        private set
    var watermelonModeEnabled by mutableStateOf(prefs.getBoolean(WATERMELON_MODE_KEY, false))
        private set
    var homePanelTransparency by mutableStateOf(
        normalizeHomePanelTransparency(prefs.getFloat(HOME_PANEL_TRANSPARENCY_KEY, 0f)),
    )
        private set
    var appBackgroundColorArgb by mutableStateOf(
        if (prefs.contains(APP_BACKGROUND_COLOR_KEY)) prefs.getInt(APP_BACKGROUND_COLOR_KEY, 0) else null,
    )
        private set
    var appBackgroundImageEnabled by mutableStateOf(prefs.getBoolean(APP_BACKGROUND_IMAGE_ENABLED_KEY, false))
        private set
    var appBackgroundImageRevision by mutableIntStateOf(0)
        private set
    var appBackgroundImageAppearance by mutableStateOf(
        prefs.homeWallpaperAppearanceOrNull(
            APP_BACKGROUND_IMAGE_AVERAGE_COLOR_KEY,
            APP_BACKGROUND_IMAGE_HEADER_COLOR_KEY,
        ),
    )
        private set
    var appBackgroundPresetId by mutableStateOf(prefs.getString(APP_BACKGROUND_PRESET_ID_KEY, null))
        private set
    var appBackgroundPresetAppearance by mutableStateOf(
        prefs.homeWallpaperAppearanceOrNull(
            APP_BACKGROUND_PRESET_AVERAGE_COLOR_KEY,
            APP_BACKGROUND_PRESET_HEADER_COLOR_KEY,
        ),
    )
        private set
    var useSystemHomeWallpaper by mutableStateOf(
        prefs.getBoolean(
            USE_SYSTEM_HOME_WALLPAPER_KEY,
            isFreshInstall &&
                !prefs.contains(APP_BACKGROUND_COLOR_KEY) &&
                !prefs.getBoolean(APP_BACKGROUND_IMAGE_ENABLED_KEY, false),
        ),
    )
        private set

    init {
        if (!prefs.contains(USE_SYSTEM_HOME_WALLPAPER_KEY)) {
            prefs.edit().putBoolean(USE_SYSTEM_HOME_WALLPAPER_KEY, useSystemHomeWallpaper).apply()
        }
        if (!prefs.contains(TWO_PANEL_MODE_FOR_LARGE_DISPLAYS_KEY) &&
            (isFreshInstall || prefs.getBoolean(TWO_PANEL_AUTO_PENDING_KEY, false))
        ) {
            // A cover-screen first launch can defer the default until the device is opened.
            prefs.edit().putBoolean(TWO_PANEL_AUTO_PENDING_KEY, true).apply()
            maybeEnableTwoPanelForDisplay(context)
        }
    }

    fun setTheme(preference: ThemePreference) {
        themePreference = preference
        prefs.edit().putString(THEME_PREFERENCE_KEY, preference.name).apply()
    }

    fun setPalette(preference: PalettePreference) {
        palettePreference = preference
        prefs.edit().putString(PALETTE_PREFERENCE_KEY, preference.name).apply()
    }

    fun updateHideStatusBar(enabled: Boolean) {
        hideStatusBar = enabled
        prefs.edit().putBoolean(HIDE_STATUS_BAR_KEY, enabled).apply()
    }

    fun updateAlignHomePanelBottom(enabled: Boolean) {
        alignHomePanelBottom = enabled
        prefs.edit().putBoolean(ALIGN_HOME_PANEL_BOTTOM_KEY, enabled).apply()
    }

    fun updateTwoPanelModeForLargeDisplays(enabled: Boolean) {
        twoPanelModeForLargeDisplays = enabled
        prefs.edit()
            .putBoolean(TWO_PANEL_MODE_FOR_LARGE_DISPLAYS_KEY, enabled)
            .remove(TWO_PANEL_AUTO_PENDING_KEY)
            .apply()
    }

    fun maybeEnableTwoPanelForDisplay(context: Context) {
        if (prefs.contains(TWO_PANEL_MODE_FOR_LARGE_DISPLAYS_KEY) ||
            !prefs.getBoolean(TWO_PANEL_AUTO_PENDING_KEY, false)
        ) return
        if (defaultTwoPanelModeForDisplay(context)) updateTwoPanelModeForLargeDisplays(true)
    }

    fun maybeEnableTwoPanelForUnfoldedBookDisplay(unfoldedBookDisplay: Boolean) {
        if (!unfoldedBookDisplay || prefs.contains(TWO_PANEL_MODE_FOR_LARGE_DISPLAYS_KEY) ||
            !prefs.getBoolean(TWO_PANEL_AUTO_PENDING_KEY, false)
        ) return
        updateTwoPanelModeForLargeDisplays(true)
    }

    fun updateShowClock(enabled: Boolean) {
        showClock = enabled
        prefs.edit().putBoolean(SHOW_CLOCK_KEY, enabled).apply()
    }

    fun updateShowDate(enabled: Boolean) {
        showDate = enabled
        prefs.edit().putBoolean(SHOW_DATE_KEY, enabled).apply()
    }

    fun updateShowBatteryPercentage(enabled: Boolean) {
        showBatteryPercentage = enabled
        prefs.edit().putBoolean(SHOW_BATTERY_PERCENTAGE_KEY, enabled).apply()
    }

    fun updateUse24HourClock(enabled: Boolean) {
        use24HourClock = enabled
        prefs.edit().putBoolean(USE_24_HOUR_CLOCK_KEY, enabled).apply()
    }

    /**
     * Restores launcher appearance defaults while keeping Android's own wallpaper untouched.
     * The retained gallery file is deleted separately by [HomeWallpaperRepository].
     */
    fun reset() {
        palettePreference = PalettePreference.MINK
        themePreference = ThemePreference.SYSTEM
        hideStatusBar = true
        alignHomePanelBottom = false
        twoPanelModeForLargeDisplays = false
        showClock = false
        showDate = true
        showBatteryPercentage = false
        use24HourClock = defaultUse24HourClock
        homePanelColorArgb = defaultHomePanelColorArgb
        watermelonModeEnabled = false
        homePanelTransparency = 0f
        appBackgroundColorArgb = null
        appBackgroundImageEnabled = false
        appBackgroundImageAppearance = null
        appBackgroundPresetId = null
        appBackgroundPresetAppearance = null
        useSystemHomeWallpaper = true
        appBackgroundImageRevision++
        prefs.edit()
            .remove(PALETTE_PREFERENCE_KEY)
            .remove(THEME_PREFERENCE_KEY)
            .remove(HIDE_STATUS_BAR_KEY)
            .remove(ALIGN_HOME_PANEL_BOTTOM_KEY)
            .remove(TWO_PANEL_MODE_FOR_LARGE_DISPLAYS_KEY)
            .remove(TWO_PANEL_AUTO_PENDING_KEY)
            .remove(SHOW_CLOCK_KEY)
            .remove(SHOW_DATE_KEY)
            .remove(SHOW_BATTERY_PERCENTAGE_KEY)
            .remove(USE_24_HOUR_CLOCK_KEY)
            .remove(HOME_PANEL_COLOR_KEY)
            .remove(WATERMELON_MODE_KEY)
            .remove(HOME_PANEL_TRANSPARENCY_KEY)
            .remove(APP_BACKGROUND_COLOR_KEY)
            .remove(APP_BACKGROUND_IMAGE_ENABLED_KEY)
            .remove(APP_BACKGROUND_IMAGE_AVERAGE_COLOR_KEY)
            .remove(APP_BACKGROUND_IMAGE_HEADER_COLOR_KEY)
            .remove(APP_BACKGROUND_PRESET_ID_KEY)
            .remove(APP_BACKGROUND_PRESET_AVERAGE_COLOR_KEY)
            .remove(APP_BACKGROUND_PRESET_HEADER_COLOR_KEY)
            .remove(THEME_WALLPAPER_DECOUPLED_KEY)
            .putBoolean(USE_SYSTEM_HOME_WALLPAPER_KEY, true)
            .apply()
    }

    fun setHomePanelColor(argb: Int, watermelonMode: Boolean = false) {
        homePanelColorArgb = argb or 0xFF000000.toInt()
        watermelonModeEnabled = watermelonMode
        prefs.edit()
            .putInt(HOME_PANEL_COLOR_KEY, homePanelColorArgb)
            .putBoolean(WATERMELON_MODE_KEY, watermelonMode)
            .apply()
    }

    /** Applies theme colors without changing whichever wallpaper source is currently visible. */
    fun applyHomeTheme(backgroundColorArgb: Int, panelColorArgb: Int) {
        updateAppBackgroundColor(backgroundColorArgb)
        setHomePanelColor(panelColorArgb)
    }

    /** Materializes colors that older builds derived implicitly from a wallpaper preset. */
    fun migrateLegacyCombinedTheme(backgroundColorArgb: Int?, panelColorArgb: Int?) {
        if (prefs.getBoolean(THEME_WALLPAPER_DECOUPLED_KEY, false)) return
        if (backgroundColorArgb != null && panelColorArgb != null) {
            applyHomeTheme(backgroundColorArgb, panelColorArgb)
        }
        prefs.edit().putBoolean(THEME_WALLPAPER_DECOUPLED_KEY, true).apply()
    }

    fun updateHomePanelTransparency(transparency: Float) {
        homePanelTransparency = normalizeHomePanelTransparency(transparency)
        prefs.edit().putFloat(HOME_PANEL_TRANSPARENCY_KEY, homePanelTransparency).apply()
    }

    fun setAppBackgroundColor(argb: Int?) {
        updateAppBackgroundColor(argb)
        appBackgroundImageEnabled = false
        appBackgroundPresetId = null
        appBackgroundPresetAppearance = null
        useSystemHomeWallpaper = false
        prefs.edit().apply {
            putBoolean(APP_BACKGROUND_IMAGE_ENABLED_KEY, false)
            remove(APP_BACKGROUND_PRESET_ID_KEY)
            remove(APP_BACKGROUND_PRESET_AVERAGE_COLOR_KEY)
            remove(APP_BACKGROUND_PRESET_HEADER_COLOR_KEY)
            putBoolean(USE_SYSTEM_HOME_WALLPAPER_KEY, false)
        }.apply()
    }

    /** Returns Home to the device wallpaper without deleting the user's saved custom photo. */
    fun useSystemHomeWallpaper() {
        appBackgroundImageEnabled = false
        appBackgroundPresetId = null
        appBackgroundPresetAppearance = null
        useSystemHomeWallpaper = true
        prefs.edit()
            .putBoolean(APP_BACKGROUND_IMAGE_ENABLED_KEY, false)
            .remove(APP_BACKGROUND_PRESET_ID_KEY)
            .remove(APP_BACKGROUND_PRESET_AVERAGE_COLOR_KEY)
            .remove(APP_BACKGROUND_PRESET_HEADER_COLOR_KEY)
            .putBoolean(USE_SYSTEM_HOME_WALLPAPER_KEY, true)
            .apply()
    }

    /** Shows the selected theme's solid background while preserving saved wallpaper files. */
    fun useThemeHomeBackground() {
        appBackgroundImageEnabled = false
        appBackgroundPresetId = null
        appBackgroundPresetAppearance = null
        useSystemHomeWallpaper = false
        prefs.edit()
            .putBoolean(APP_BACKGROUND_IMAGE_ENABLED_KEY, false)
            .remove(APP_BACKGROUND_PRESET_ID_KEY)
            .remove(APP_BACKGROUND_PRESET_AVERAGE_COLOR_KEY)
            .remove(APP_BACKGROUND_PRESET_HEADER_COLOR_KEY)
            .putBoolean(USE_SYSTEM_HOME_WALLPAPER_KEY, false)
            .apply()
    }

    /** Updates the custom-theme base color without replacing its saved wallpaper. */
    fun updateAppBackgroundColor(argb: Int?) {
        appBackgroundColorArgb = argb?.or(0xFF000000.toInt())
        prefs.edit().apply {
            appBackgroundColorArgb?.let { putInt(APP_BACKGROUND_COLOR_KEY, it) }
                ?: remove(APP_BACKGROUND_COLOR_KEY)
        }.apply()
    }

    /** Retains the latest gallery crop without changing which Home wallpaper source is active. */
    fun rememberAppBackgroundImage(appearance: HomeWallpaperAppearance) {
        val savedAppearance = appearance.copy(
            averageColorArgb = appearance.averageColorArgb or 0xFF000000.toInt(),
            headerColorArgb = appearance.headerColorArgb or 0xFF000000.toInt(),
        )
        appBackgroundImageRevision++
        appBackgroundImageAppearance = savedAppearance
        prefs.edit()
            .putInt(APP_BACKGROUND_IMAGE_AVERAGE_COLOR_KEY, savedAppearance.averageColorArgb)
            .putInt(APP_BACKGROUND_IMAGE_HEADER_COLOR_KEY, savedAppearance.headerColorArgb)
            .apply()
    }

    fun useAppBackgroundPreset(id: String, appearance: HomeWallpaperAppearance) {
        val savedAppearance = appearance.copy(
            averageColorArgb = appearance.averageColorArgb or 0xFF000000.toInt(),
            headerColorArgb = appearance.headerColorArgb or 0xFF000000.toInt(),
        )
        appBackgroundImageEnabled = false
        appBackgroundPresetId = id
        appBackgroundPresetAppearance = savedAppearance
        useSystemHomeWallpaper = false
        prefs.edit()
            .putBoolean(APP_BACKGROUND_IMAGE_ENABLED_KEY, false)
            .putString(APP_BACKGROUND_PRESET_ID_KEY, id)
            .putInt(APP_BACKGROUND_PRESET_AVERAGE_COLOR_KEY, savedAppearance.averageColorArgb)
            .putInt(APP_BACKGROUND_PRESET_HEADER_COLOR_KEY, savedAppearance.headerColorArgb)
            .putBoolean(USE_SYSTEM_HOME_WALLPAPER_KEY, false)
            .apply()
    }

    private companion object {
        const val ALIGN_HOME_PANEL_BOTTOM_KEY = "align_home_panel_bottom"
        const val APP_BACKGROUND_COLOR_KEY = "app_background_color"
        const val APP_BACKGROUND_IMAGE_ENABLED_KEY = "app_background_image_enabled"
        const val APP_BACKGROUND_IMAGE_AVERAGE_COLOR_KEY = "app_background_image_average_color"
        const val APP_BACKGROUND_IMAGE_HEADER_COLOR_KEY = "app_background_image_header_color"
        const val APP_BACKGROUND_PRESET_ID_KEY = "app_background_preset_id"
        const val APP_BACKGROUND_PRESET_AVERAGE_COLOR_KEY = "app_background_preset_average_color"
        const val APP_BACKGROUND_PRESET_HEADER_COLOR_KEY = "app_background_preset_header_color"
        const val HIDE_STATUS_BAR_KEY = "hide_status_bar"
        const val PALETTE_PREFERENCE_KEY = "palette_preference"
        const val HOME_PANEL_COLOR_KEY = "home_panel_color"
        const val HOME_PANEL_TRANSPARENCY_KEY = "home_panel_transparency"
        const val SHOW_CLOCK_KEY = "show_clock"
        const val SHOW_DATE_KEY = "show_date"
        const val SHOW_BATTERY_PERCENTAGE_KEY = "show_battery_percentage"
        const val THEME_PREFERENCE_KEY = "theme_preference"
        const val THEME_WALLPAPER_DECOUPLED_KEY = "theme_wallpaper_decoupled"
        const val TWO_PANEL_AUTO_PENDING_KEY = "two_panel_auto_pending"
        const val TWO_PANEL_MODE_FOR_LARGE_DISPLAYS_KEY = "two_panel_mode_for_large_displays"
        const val USE_SYSTEM_HOME_WALLPAPER_KEY = "use_system_home_wallpaper"
        const val USE_24_HOUR_CLOCK_KEY = "use_24_hour_clock"
        const val WATERMELON_MODE_KEY = "watermelon_mode"
    }
}

private fun SharedPreferences.homeWallpaperAppearanceOrNull(
    averageColorKey: String,
    headerColorKey: String,
): HomeWallpaperAppearance? {
    if (!contains(averageColorKey) || !contains(headerColorKey)) {
        return null
    }
    return HomeWallpaperAppearance(
        averageColorArgb = getInt(averageColorKey, 0),
        headerColorArgb = getInt(headerColorKey, 0),
    )
}
