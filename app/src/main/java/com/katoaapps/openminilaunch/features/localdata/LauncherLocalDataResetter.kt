package com.katoaapps.openminilaunch.features.localdata

import android.appwidget.AppWidgetHost
import android.content.Context
import com.katoaapps.minklauncher.todos.runtime.TodoFeatureRuntime
import com.katoaapps.openminilaunch.data.LauncherStore
import com.katoaapps.openminilaunch.features.conversations.ConversationNotificationStore
import com.katoaapps.openminilaunch.features.messaging.smartcompose.AndroidSmartComposeRouteRuntime
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRouteLedgerMutationResult
import com.katoaapps.openminilaunch.ui.widgets.MINK_WIDGET_HOST_ID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal enum class LauncherLocalDataCategory {
    CONVERSATIONS,
    FAVORITES,
    SMART_COMPOSE,
    WIDGETS,
    APPEARANCE,
    FOLDERS,
    BOARDS,
}

internal data class LauncherLocalDataInspectionItem(
    val title: String,
    val detail: String,
)

/**
 * Coordinates category resets without letting Settings know where each owner persists its data.
 * Android-owned contacts, notifications, wallpaper, apps, and widget-provider data are untouched.
 */
internal class LauncherLocalDataResetter(
    context: Context,
    private val store: LauncherStore,
    private val smartCompose: AndroidSmartComposeRouteRuntime,
    private val todos: TodoFeatureRuntime,
) {
    private val appContext = context.applicationContext

    suspend fun clear(category: LauncherLocalDataCategory): Boolean = when (category) {
        LauncherLocalDataCategory.CONVERSATIONS -> {
            ConversationNotificationStore.clearLocalData()
            true
        }
        LauncherLocalDataCategory.FAVORITES -> withContext(Dispatchers.IO) {
            store.clearFavoriteData()
        }
        LauncherLocalDataCategory.SMART_COMPOSE -> withContext(Dispatchers.IO) {
            smartCompose.clearLocalData() is SmartComposeRouteLedgerMutationResult.Persisted
        }
        LauncherLocalDataCategory.WIDGETS -> {
            val widgetIds = store.clearWidgetData()
            val host = AppWidgetHost(appContext, MINK_WIDGET_HOST_ID)
            widgetIds.forEach { appWidgetId ->
                runCatching { host.deleteAppWidgetId(appWidgetId) }
            }
            true
        }
        LauncherLocalDataCategory.APPEARANCE -> store.resetAppearanceData()
        LauncherLocalDataCategory.FOLDERS -> {
            store.clearFolderData()
            true
        }
        LauncherLocalDataCategory.BOARDS -> withContext(Dispatchers.IO) {
            todos.clearLocalBoards()
        }
    }
}
