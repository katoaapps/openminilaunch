package com.katoaapps.openminilaunch.model

/**
 * Mink's presentation classes follow the current window, not the physical device model.
 * A foldable or tablet can therefore move between classes during folding, rotation, or resize.
 */
internal enum class LauncherWindowWidthClass {
    COMPACT,
    MEDIUM,
    EXPANDED,
    EXTRA_WIDE,
}

internal fun launcherWindowWidthClass(widthDp: Float): LauncherWindowWidthClass = when {
    widthDp < 600f -> LauncherWindowWidthClass.COMPACT
    widthDp < 840f -> LauncherWindowWidthClass.MEDIUM
    widthDp < 1_200f -> LauncherWindowWidthClass.EXPANDED
    else -> LauncherWindowWidthClass.EXTRA_WIDE
}

internal fun LauncherWindowWidthClass.supportsDesktopHome(): Boolean =
    this != LauncherWindowWidthClass.COMPACT
