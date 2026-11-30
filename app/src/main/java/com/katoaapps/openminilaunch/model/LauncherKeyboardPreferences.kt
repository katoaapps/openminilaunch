package com.katoaapps.openminilaunch.model

import androidx.annotation.StringRes
import com.katoaapps.openminilaunch.R

internal enum class LauncherKeyboardStyle(@param:StringRes val labelRes: Int) {
    FLAT_PRIMARY(R.string.keyboard_style_flat_primary),
    FLAT_SECONDARY(R.string.keyboard_style_flat_secondary),
    RAISED_PRIMARY(R.string.keyboard_style_raised_primary),
    RAISED_SECONDARY(R.string.keyboard_style_raised_secondary),
    OUTLINED_PRIMARY(R.string.keyboard_style_outlined_primary),
    OUTLINED_SECONDARY(R.string.keyboard_style_outlined_secondary),
}

internal val launcherKeyboardStyleOptions = listOf(
    LauncherKeyboardStyle.FLAT_PRIMARY,
    LauncherKeyboardStyle.RAISED_PRIMARY,
    LauncherKeyboardStyle.OUTLINED_PRIMARY,
    LauncherKeyboardStyle.FLAT_SECONDARY,
    LauncherKeyboardStyle.RAISED_SECONDARY,
    LauncherKeyboardStyle.OUTLINED_SECONDARY,
)

internal enum class LauncherKeyboardLayout(
    @param:StringRes val labelRes: Int,
    val supportsCase: Boolean,
) {
    QWERTY(R.string.keyboard_layout_qwerty, true),
    AZERTY(R.string.keyboard_layout_azerty, true),
    QWERTZ(R.string.keyboard_layout_qwertz, true),
    DVORAK(R.string.keyboard_layout_dvorak, true),
    PINYIN(R.string.keyboard_layout_pinyin, true),
    CANGJIE(R.string.keyboard_layout_cangjie, false),
    HANGUL(R.string.keyboard_layout_hangul, false),
    ABUGIDA(R.string.keyboard_layout_abugida, false),
}

internal enum class LauncherKeyboardColorSource(@param:StringRes val labelRes: Int) {
    THEME(R.string.keyboard_colors_theme),
    CUSTOM(R.string.keyboard_colors_custom),
}

internal enum class LauncherKeyboardHeightPreset(val portraitFraction: Float) {
    COMPACT(.3f),
    BALANCED(.4f),
    TALL(.5f),
    ;

    companion object {
        fun nearest(fraction: Float): LauncherKeyboardHeightPreset = entries.minBy { preset ->
            kotlin.math.abs(preset.portraitFraction - fraction)
        }
    }
}

internal data class LauncherKeyboardPreferences(
    val useMinkKeyboard: Boolean = true,
    val style: LauncherKeyboardStyle = LauncherKeyboardStyle.FLAT_PRIMARY,
    val layout: LauncherKeyboardLayout = LauncherKeyboardLayout.QWERTY,
    val colorSource: LauncherKeyboardColorSource = LauncherKeyboardColorSource.THEME,
    val customPrimaryArgb: Int = DEFAULT_KEYBOARD_PRIMARY_ARGB,
    val customSecondaryArgb: Int = DEFAULT_KEYBOARD_SECONDARY_ARGB,
    val keyColorOverrideArgb: Int? = null,
    val splitOnWideDisplays: Boolean = true,
    val hapticFeedbackEnabled: Boolean = true,
    val heightDp: Float = DEFAULT_KEYBOARD_HEIGHT_DP,
    val portraitHeightPreset: LauncherKeyboardHeightPreset = LauncherKeyboardHeightPreset.BALANCED,
)

internal fun normalizeLauncherKeyboardHeight(heightDp: Float): Float =
    heightDp.coerceIn(MIN_KEYBOARD_HEIGHT_DP, MAX_KEYBOARD_HEIGHT_DP)

internal fun resolveLauncherKeyboardHeightDp(
    preferences: LauncherKeyboardPreferences,
    screenWidthDp: Int,
    screenHeightDp: Int,
): Float {
    return if (screenHeightDp > screenWidthDp) {
        (screenHeightDp * preferences.portraitHeightPreset.portraitFraction)
            .coerceAtLeast(MIN_KEYBOARD_HEIGHT_DP)
    } else if (isMidSizedLandscapeWindow(screenWidthDp, screenHeightDp)) {
        (screenHeightDp * MID_SIZED_LANDSCAPE_KEYBOARD_FRACTION).coerceIn(
            MID_SIZED_LANDSCAPE_KEYBOARD_MIN_DP,
            MID_SIZED_LANDSCAPE_KEYBOARD_MAX_DP,
        )
    } else {
        normalizeLauncherKeyboardHeight(preferences.heightDp)
    }
}

private fun isMidSizedLandscapeWindow(screenWidthDp: Int, screenHeightDp: Int): Boolean =
    screenWidthDp in EXPANDED_WIDTH_MIN_DP until LARGE_WIDTH_MIN_DP &&
        screenHeightDp in MEDIUM_HEIGHT_MIN_DP until EXPANDED_HEIGHT_MIN_DP

internal const val MIN_KEYBOARD_HEIGHT_DP = 210f
internal const val MAX_KEYBOARD_HEIGHT_DP = 360f
internal const val DEFAULT_KEYBOARD_HEIGHT_DP = 276f
private const val EXPANDED_WIDTH_MIN_DP = 840
private const val LARGE_WIDTH_MIN_DP = 1_200
private const val MEDIUM_HEIGHT_MIN_DP = 480
private const val EXPANDED_HEIGHT_MIN_DP = 900
private const val MID_SIZED_LANDSCAPE_KEYBOARD_FRACTION = .45f
private const val MID_SIZED_LANDSCAPE_KEYBOARD_MIN_DP = 300f
private const val MID_SIZED_LANDSCAPE_KEYBOARD_MAX_DP = 330f
internal const val DEFAULT_KEYBOARD_PRIMARY_ARGB: Int = 0xFF4B250F.toInt()
internal const val DEFAULT_KEYBOARD_SECONDARY_ARGB: Int = 0xFFFFE9CB.toInt()
