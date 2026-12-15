package com.katoaapps.openminilaunch.model

/**
 * Mink's Desktop form-factor classes follow the smallest available window dimension, not a
 * physical device model. This keeps a device in one class across portrait/landscape rotation while
 * still allowing folding and window resizing to change its class.
 */
internal enum class LauncherWindowWidthClass {
    COMPACT,
    MEDIUM,
    EXPANDED,
    EXTRA_WIDE,
}

internal fun launcherWindowWidthClass(widthDp: Float): LauncherWindowWidthClass = when {
    widthDp < 600f -> LauncherWindowWidthClass.COMPACT
    widthDp < 875f -> LauncherWindowWidthClass.MEDIUM
    widthDp < 1_200f -> LauncherWindowWidthClass.EXPANDED
    else -> LauncherWindowWidthClass.EXTRA_WIDE
}

internal fun LauncherWindowWidthClass.supportsDesktopHome(): Boolean =
    this != LauncherWindowWidthClass.COMPACT
