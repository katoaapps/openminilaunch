package com.katoaapps.openminilaunch.model

/** Saved initial freeform position for one launcher app target. */
enum class DesktopWindowPlacement {
    STANDARD,
    LEFT,
    RIGHT,
    CENTER,
    UPPER_CENTER,
    BOTTOM_CENTER,
}

internal fun parseDesktopWindowPlacement(storedPlacement: String?): DesktopWindowPlacement =
    storedPlacement
        ?.let { runCatching { enumValueOf<DesktopWindowPlacement>(it) }.getOrNull() }
        ?: DesktopWindowPlacement.STANDARD

internal fun desktopWindowPlacementsFor(
    widthClass: LauncherWindowWidthClass,
): List<DesktopWindowPlacement> = when (widthClass) {
    LauncherWindowWidthClass.COMPACT,
    LauncherWindowWidthClass.MEDIUM,
    -> listOf(
        DesktopWindowPlacement.STANDARD,
        DesktopWindowPlacement.LEFT,
        DesktopWindowPlacement.RIGHT,
    )
    LauncherWindowWidthClass.EXPANDED,
    LauncherWindowWidthClass.EXTRA_WIDE,
    -> DesktopWindowPlacement.entries
}

internal fun normalizeDesktopWindowPlacement(
    placement: DesktopWindowPlacement,
    widthClass: LauncherWindowWidthClass,
): DesktopWindowPlacement = placement.takeIf {
    it in desktopWindowPlacementsFor(widthClass)
} ?: DesktopWindowPlacement.STANDARD
