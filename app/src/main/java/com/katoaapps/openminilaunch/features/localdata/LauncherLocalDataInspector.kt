package com.katoaapps.openminilaunch.features.localdata

import android.content.Context
import com.katoaapps.minklauncher.todos.runtime.TodoFeatureRuntime
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.data.LauncherStore
import com.katoaapps.openminilaunch.features.contacts.FavoriteAndroidContactsRepository
import com.katoaapps.openminilaunch.features.conversations.ConversationNotificationStore
import com.katoaapps.openminilaunch.features.messaging.smartcompose.AndroidSmartComposeRouteRuntime
import com.katoaapps.openminilaunch.model.FontSource
import com.katoaapps.openminilaunch.model.HomeLayoutStyle
import com.katoaapps.openminilaunch.model.CompactHomeLayoutStyle
import com.katoaapps.openminilaunch.model.IconSource
import com.katoaapps.openminilaunch.model.WidgetEntry
import java.io.File
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** Builds read-only, human-facing summaries without exposing reset implementation to Settings. */
internal class LauncherLocalDataInspector(
    context: Context,
    private val store: LauncherStore,
    private val smartCompose: AndroidSmartComposeRouteRuntime,
    private val todos: TodoFeatureRuntime,
) {
    private val appContext = context.applicationContext

    suspend fun sizes(): Map<LauncherLocalDataCategory, Long> = withContext(Dispatchers.IO) {
        LauncherLocalDataCategory.entries.associateWith(::sizeBytes)
    }

    suspend fun items(category: LauncherLocalDataCategory): List<LauncherLocalDataInspectionItem> =
        withContext(Dispatchers.IO) {
            when (category) {
                LauncherLocalDataCategory.CONVERSATIONS -> conversationItems()
                LauncherLocalDataCategory.FAVORITES -> favoriteItems()
                LauncherLocalDataCategory.SMART_COMPOSE -> smartComposeItems()
                LauncherLocalDataCategory.WIDGETS -> widgetItems()
                LauncherLocalDataCategory.APPEARANCE -> appearanceItems()
                LauncherLocalDataCategory.FOLDERS -> folderItems()
                LauncherLocalDataCategory.BOARDS -> boardItems()
            }
        }

    private fun sizeBytes(category: LauncherLocalDataCategory): Long = when (category) {
        LauncherLocalDataCategory.CONVERSATIONS ->
            ConversationNotificationStore.estimatedLocalDataSizeBytes()
        LauncherLocalDataCategory.FAVORITES -> FAVORITE_DATA_FILES.sumOf(::noBackupFileSize)
        LauncherLocalDataCategory.SMART_COMPOSE -> noBackupFileSize(SMART_COMPOSE_FILE)
        LauncherLocalDataCategory.WIDGETS -> store.estimatedWidgetDataSizeBytes()
        LauncherLocalDataCategory.APPEARANCE ->
            store.estimatedAppearanceDataSizeBytes() + directorySize(
                File(appContext.filesDir, APPEARANCE_DIRECTORY),
            )
        LauncherLocalDataCategory.FOLDERS -> store.estimatedFolderDataSizeBytes()
        LauncherLocalDataCategory.BOARDS -> BOARD_DATABASE_FILES.sumOf(::databaseFileSize)
    }

    private fun conversationItems(): List<LauncherLocalDataInspectionItem> =
        ConversationNotificationStore.currentConversations().map { conversation ->
            LauncherLocalDataInspectionItem(
                title = conversation.name,
                detail = appContext.resources.getQuantityString(
                    R.plurals.message_count,
                    conversation.messages.size,
                    conversation.messages.size,
                ),
            )
        }

    private fun favoriteItems(): List<LauncherLocalDataInspectionItem> = buildList {
        FavoriteAndroidContactsRepository(appContext).use { repository ->
            repository.favorites().forEach { favorite ->
                add(
                    LauncherLocalDataInspectionItem(
                        title = favorite.displayName,
                        detail = appContext.getString(R.string.change_favorite_in_contacts),
                    ),
                )
            }
        }
        store.favoriteIntegratedContactStore.contacts().forEach { favorite ->
            add(
                LauncherLocalDataInspectionItem(
                    title = favorite.displayName,
                    detail = appContext.getString(R.string.integrated_contact),
                ),
            )
        }
    }

    private suspend fun smartComposeItems(): List<LauncherLocalDataInspectionItem> {
        val dateFormat = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
        return smartCompose.storedRouteSummaries().map { route ->
            val routeLabels = buildList {
                addAll(route.providerLabels)
                route.androidContactName?.let(::add)
            }.distinctBy { it.lowercase(Locale.ROOT) }
            val title = routeLabels.firstOrNull() ?: route.providerLabel
            LauncherLocalDataInspectionItem(
                title = title,
                detail = buildList {
                    add(route.providerLabel)
                    addAll(routeLabels.drop(1))
                    if (title == route.providerLabel) add(route.packageName)
                    if (route.isWorkProfile) add(appContext.getString(R.string.work_profile))
                    if (route.executable && route.valid) {
                        add(appContext.getString(R.string.status_active))
                    }
                    add(dateFormat.format(Date(route.lastObservedEpochMillis)))
                }.joinToString(" • "),
            )
        }
    }

    private fun widgetItems(): List<LauncherLocalDataInspectionItem> = buildList {
        store.widgetEntries.forEachIndexed { index, entry ->
            val provider = when (entry) {
                is WidgetEntry.Bound -> entry.provider
                is WidgetEntry.RestorePlaceholder -> entry.recipe.provider
            }
            val gridSize = entry.gridSize
            add(
                LauncherLocalDataInspectionItem(
                    title = provider?.widgetLabel
                        ?.takeIf(String::isNotBlank)
                        ?: provider?.appLabel?.takeIf(String::isNotBlank)
                        ?: "${appContext.getString(R.string.widgets)} ${index + 1}",
                    detail = gridSize?.let { size ->
                        appContext.getString(R.string.widget_grid_size, size.columns, size.rows)
                    }.orEmpty(),
                ),
            )
        }
        if (store.minkSpaceWidgetId != null) {
            add(
                LauncherLocalDataInspectionItem(
                    title = appContext.getString(R.string.settings_tab_mini_apps),
                    detail = appContext.getString(R.string.widgets),
                ),
            )
        }
    }

    private fun appearanceItems(): List<LauncherLocalDataInspectionItem> = listOf(
        LauncherLocalDataInspectionItem(
            title = appContext.getString(R.string.home_layout_compact_screens),
            detail = appContext.getString(
                if (store.compactHomeLayoutStyle == CompactHomeLayoutStyle.CLASSIC) {
                    R.string.home_layout_classic
                } else {
                    R.string.home_layout_mink
                },
            ),
        ),
        LauncherLocalDataInspectionItem(
            title = appContext.getString(R.string.home_layout_larger_screens),
            detail = appContext.getString(
                when (store.homeLayoutStyle) {
                    HomeLayoutStyle.MINK -> R.string.home_layout_mink
                    HomeLayoutStyle.CLASSIC -> R.string.home_layout_classic
                    HomeLayoutStyle.DESKTOP -> R.string.home_layout_desktop
                },
            ),
        ),
        LauncherLocalDataInspectionItem(
            title = appContext.getString(R.string.home_wallpaper),
            detail = when {
                store.useSystemHomeWallpaper -> appContext.getString(R.string.theme_system)
                store.hasSavedAppBackgroundImage -> appContext.getString(R.string.choose_home_wallpaper)
                else -> appContext.getString(R.string.theme_background)
            },
        ),
        LauncherLocalDataInspectionItem(
            title = appContext.getString(R.string.icons),
            detail = when (store.iconAppearance.source) {
                IconSource.MINK -> appContext.getString(R.string.mink_icons)
                IconSource.SYSTEM -> appContext.getString(R.string.system_icons)
                IconSource.ICON_PACK -> store.iconAppearance.iconPackPackage.orEmpty()
            },
        ),
        LauncherLocalDataInspectionItem(
            title = appContext.getString(R.string.fonts),
            detail = buildList {
                add(
                    store.fontAppearance.customFontName ?: appContext.getString(
                        when (store.fontAppearance.source) {
                            FontSource.DEFAULT -> R.string.font_default
                            FontSource.SERIF -> R.string.font_serif
                            FontSource.MONOSPACE -> R.string.font_monospace
                            FontSource.CUSTOM -> R.string.custom_font
                        },
                    ),
                )
                add("${(store.fontAppearance.sizeScale * 100).toInt()}%")
            }.joinToString(" • "),
        ),
        LauncherLocalDataInspectionItem(
            title = appContext.getString(R.string.home_panel_transparency),
            detail = appContext.getString(
                R.string.home_panel_transparency_value,
                store.homePanelTransparency,
            ),
        ),
    )

    private fun folderItems(): List<LauncherLocalDataInspectionItem> = buildList {
        store.appFolders.forEachIndexed { index, folder ->
            add(
                LauncherLocalDataInspectionItem(
                    title = folder.customName
                        ?: appContext.getString(R.string.classic_folder_number, index + 1),
                    detail = appContext.resources.getQuantityString(
                        R.plurals.apps_selected,
                        folder.orderedTargetKeys.size,
                        folder.orderedTargetKeys.size,
                    ),
                ),
            )
        }
        if (store.drawerTargets.isNotEmpty()) {
            add(
                LauncherLocalDataInspectionItem(
                    title = appContext.getString(R.string.quick_apps),
                    detail = appContext.resources.getQuantityString(
                        R.plurals.apps_selected,
                        store.drawerTargets.size,
                        store.drawerTargets.size,
                    ),
                ),
            )
        }
    }

    private suspend fun boardItems(): List<LauncherLocalDataInspectionItem> =
        todos.minkBoard.boards.observeBoardSummaries().first().map { summary ->
            LauncherLocalDataInspectionItem(
                title = summary.board.name,
                detail = "${summary.statusCount} • " + appContext.getString(
                    R.string.minkboard_status_card_count,
                    summary.cardCount,
                ),
            )
        }

    private fun noBackupFileSize(name: String): Long =
        File(appContext.noBackupFilesDir, name).takeIf(File::isFile)?.length() ?: 0L

    private fun databaseFileSize(suffix: String): Long {
        val database = appContext.getDatabasePath(BOARD_DATABASE_NAME)
        return File(database.parentFile, database.name + suffix)
            .takeIf(File::isFile)
            ?.length()
            ?: 0L
    }

    private fun directorySize(directory: File): Long = directory
        .listFiles()
        .orEmpty()
        .sumOf { file -> if (file.isDirectory) directorySize(file) else file.length() }

    private companion object {
        const val SMART_COMPOSE_FILE = "smart_compose_routes_v1.bin"
        const val APPEARANCE_DIRECTORY = "appearance"
        const val BOARD_DATABASE_NAME = "minkboard.db"
        val BOARD_DATABASE_FILES = listOf("", "-wal", "-journal")
        val FAVORITE_DATA_FILES = listOf(
            "favorite_integrated_contacts_v1.enc",
            "favorite_contact_order_v1.enc",
            "favorite_attention_colors_v1.enc",
            "favorite_person_action_routes_v1.enc",
            "pending_android_favorite_attention_v1.enc",
        )
    }
}
