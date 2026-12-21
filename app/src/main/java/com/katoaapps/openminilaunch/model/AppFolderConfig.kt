package com.katoaapps.openminilaunch.model

internal const val MAX_APP_FOLDER_NAME_LENGTH = 80
internal const val MAX_APP_FOLDER_TARGETS = 16

enum class AppFolderColorMode {
    DEFAULT,
    THEME,
    CUSTOM,
}

/** Persisted definition for a user-owned or seeded collection shown from an App Grid slot. */
data class AppFolderConfig(
    val id: String,
    val customName: String? = null,
    val orderedTargetKeys: List<String>,
    val colorMode: AppFolderColorMode = AppFolderColorMode.DEFAULT,
    val colorArgb: Int? = null,
    /** Keeps an intentional purpose page even when its saved target list is empty. */
    val retainAsContainer: Boolean = false,
)

internal fun AppFolderConfig.normalized(): AppFolderConfig {
    val normalizedMode = if (colorMode == AppFolderColorMode.CUSTOM && colorArgb == null) {
        AppFolderColorMode.DEFAULT
    } else {
        colorMode
    }
    return copy(
        id = id.trim(),
        customName = customName?.trim()?.take(MAX_APP_FOLDER_NAME_LENGTH)?.takeIf(String::isNotEmpty),
        orderedTargetKeys = orderedTargetKeys
            .map(String::trim)
            .filter(String::isNotEmpty)
            .distinct()
            .take(MAX_APP_FOLDER_TARGETS),
        colorMode = normalizedMode,
        colorArgb = colorArgb.takeIf { normalizedMode == AppFolderColorMode.CUSTOM },
    )
}

/** A nonempty folder keeps its identity even when Home presents its only target directly. */
internal fun AppFolderConfig.withRetainedTargets(targetKeys: List<String>): AppFolderConfig? =
    if (targetKeys.isNotEmpty() || retainAsContainer) copy(orderedTargetKeys = targetKeys) else null

internal fun appFolderColorMode(
    storedMode: String?,
    colorArgb: Int?,
): AppFolderColorMode = storedMode
    ?.let { runCatching { enumValueOf<AppFolderColorMode>(it) }.getOrNull() }
    ?: if (colorArgb != null) AppFolderColorMode.CUSTOM else AppFolderColorMode.DEFAULT

internal fun Iterable<AppFolderConfig>.normalizedAppFolders(): List<AppFolderConfig> =
    map(AppFolderConfig::normalized)
        .filter { folder ->
            folder.id.isNotBlank() &&
                (folder.retainAsContainer || folder.orderedTargetKeys.isNotEmpty())
        }
        .distinctBy(AppFolderConfig::id)
