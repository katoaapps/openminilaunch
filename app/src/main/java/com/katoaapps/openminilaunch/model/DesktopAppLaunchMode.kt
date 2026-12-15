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
        ?: DesktopAppLaunchMode.FULL_SCREEN
