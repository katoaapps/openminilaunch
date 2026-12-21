package com.katoaapps.openminilaunch.model

/** Selects the medium-and-larger structural Home without changing launcher content. */
enum class HomeLayoutStyle {
    MINK,
    CLASSIC,
    DESKTOP,
}

/** Home structures that remain usable when the current window is compact. */
enum class CompactHomeLayoutStyle {
    MINK,
    CLASSIC,
    ;

    fun asHomeLayoutStyle(): HomeLayoutStyle = when (this) {
        MINK -> HomeLayoutStyle.MINK
        CLASSIC -> HomeLayoutStyle.CLASSIC
    }
}

internal fun parseHomeLayoutStyle(storedStyle: String?): HomeLayoutStyle =
    storedStyle
        ?.let { runCatching { enumValueOf<HomeLayoutStyle>(it) }.getOrNull() }
        ?: HomeLayoutStyle.MINK

internal fun defaultCompactHomeLayoutStyle(
    largerScreenStyle: HomeLayoutStyle,
): CompactHomeLayoutStyle = when (largerScreenStyle) {
    HomeLayoutStyle.CLASSIC -> CompactHomeLayoutStyle.CLASSIC
    HomeLayoutStyle.MINK,
    HomeLayoutStyle.DESKTOP,
    -> CompactHomeLayoutStyle.MINK
}

internal fun parseCompactHomeLayoutStyle(
    storedStyle: String?,
    fallback: CompactHomeLayoutStyle,
): CompactHomeLayoutStyle = storedStyle
    ?.let { runCatching { enumValueOf<CompactHomeLayoutStyle>(it) }.getOrNull() }
    ?: fallback

internal fun resolveHomeLayoutStyle(
    largerScreenStyle: HomeLayoutStyle,
    compactScreenStyle: CompactHomeLayoutStyle,
    widthClass: LauncherWindowWidthClass,
): HomeLayoutStyle = if (widthClass.supportsDesktopHome()) {
    largerScreenStyle
} else {
    compactScreenStyle.asHomeLayoutStyle()
}
