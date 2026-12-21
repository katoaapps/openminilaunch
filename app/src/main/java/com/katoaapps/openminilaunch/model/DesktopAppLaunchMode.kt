package com.katoaapps.openminilaunch.model

/** Controls how ordinary app targets leave Desktop Home. */
enum class DesktopAppLaunchMode {
    WINDOW,
    APP_BUBBLE,
    FULL_SCREEN,
}

internal fun parseDesktopAppLaunchMode(storedMode: String?): DesktopAppLaunchMode =
    storedMode
        ?.let { runCatching { enumValueOf<DesktopAppLaunchMode>(it) }.getOrNull() }
        ?: DesktopAppLaunchMode.APP_BUBBLE

internal fun resolveDefaultDesktopAppLaunchMode(
    freeformReady: Boolean,
    appBubblesSupported: Boolean,
): DesktopAppLaunchMode = when {
    freeformReady -> DesktopAppLaunchMode.WINDOW
    appBubblesSupported -> DesktopAppLaunchMode.APP_BUBBLE
    else -> DesktopAppLaunchMode.FULL_SCREEN
}
