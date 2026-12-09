package com.katoaapps.openminilaunch.data

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import com.katoaapps.openminilaunch.features.minkspace.MinkSpaceMiniApp

/** Owns MinkSpace ordering and visibility independently of its UI host. */
internal class MinkSpacePreferenceStore(private val prefs: SharedPreferences) {
    var order by mutableStateOf(loadOrder())
        private set

    var enabledMiniApps by mutableStateOf(loadEnabledMiniApps())
        private set

    var totalScreenShortcut by mutableStateOf(loadTotalScreenShortcut())
        private set

    var preferredMusicPackageName by mutableStateOf(
        prefs.getString(KEY_PREFERRED_MUSIC_PACKAGE, null),
    )
        private set

    var shouldStartOnManager by mutableStateOf(
        !prefs.getBoolean(KEY_INITIAL_MANAGER_SHOWN, false),
    )
        private set

    fun setEnabled(miniApp: MinkSpaceMiniApp, enabled: Boolean) {
        enabledMiniApps = if (enabled) {
            enabledMiniApps + miniApp
        } else {
            enabledMiniApps - miniApp
        }
        saveEnabledMiniApps()
    }

    fun updateOrder(visibleOrder: List<MinkSpaceMiniApp>) {
        val updatedOrder = mergeVisibleMinkSpaceMiniAppOrder(order, visibleOrder)
        if (updatedOrder == order) return

        order = updatedOrder
        saveOrder()
    }

    fun updateTotalScreenShortcut(miniApp: MinkSpaceMiniApp?) {
        totalScreenShortcut = miniApp
        prefs.edit { putString(KEY_TOTAL_SCREEN_SHORTCUT, miniApp?.stableId ?: TOTAL_SCREEN_OFF) }
    }

    fun updatePreferredMusicPackage(packageName: String?) {
        val normalizedPackage = packageName?.trim()?.takeIf(String::isNotEmpty)
        preferredMusicPackageName = normalizedPackage
        prefs.edit {
            if (normalizedPackage == null) {
                remove(KEY_PREFERRED_MUSIC_PACKAGE)
            } else {
                putString(KEY_PREFERRED_MUSIC_PACKAGE, normalizedPackage)
            }
        }
    }

    fun markInitialManagerShown() {
        if (!shouldStartOnManager) return
        shouldStartOnManager = false
        prefs.edit { putBoolean(KEY_INITIAL_MANAGER_SHOWN, true) }
    }

    fun replaceFromBackup(
        restoredOrder: List<MinkSpaceMiniApp>,
        restoredEnabledMiniApps: Set<MinkSpaceMiniApp>,
    ) {
        // Android widget bindings belong to this installation. Portable backups do not
        // contain the AppWidget ID or its provider configuration, so importing one must
        // not hide or reposition the widget that is already configured on this device.
        order = mergePortableMinkSpaceMiniAppOrder(order, restoredOrder)
        enabledMiniApps = mergePortableMinkSpaceEnabledMiniApps(
            currentEnabledMiniApps = enabledMiniApps,
            restoredEnabledMiniApps = restoredEnabledMiniApps,
        )

        prefs.edit {
            putString(KEY_ORDER, order.joinToString(",") { it.stableId })
            putStringSet(KEY_ENABLED, enabledMiniApps.mapTo(mutableSetOf()) { it.stableId })
        }
    }

    private fun loadOrder(): List<MinkSpaceMiniApp> {
        val saved = prefs.getString(KEY_ORDER, null)
            ?.split(',')
            .orEmpty()
            .mapNotNull(MinkSpaceMiniApp::fromStableId)
            .distinct()
        return saved + MinkSpaceMiniApp.defaultOrder.filterNot(saved::contains)
    }

    private fun loadEnabledMiniApps(): Set<MinkSpaceMiniApp> {
        val savedStableIds = prefs.getStringSet(KEY_ENABLED, null)
        val enabled = enabledMinkSpaceMiniAppsFromStableIds(savedStableIds)
        if (savedStableIds == null) {
            prefs.edit { putBoolean(KEY_VCARD_MINI_APP_MIGRATED, true) }
            return enabled
        }
        if (!prefs.getBoolean(KEY_VCARD_MINI_APP_MIGRATED, false)) {
            val migrated = enabled + MinkSpaceMiniApp.VCARD
            prefs.edit {
                putStringSet(KEY_ENABLED, migrated.mapTo(mutableSetOf()) { it.stableId })
                putBoolean(KEY_VCARD_MINI_APP_MIGRATED, true)
            }
            return migrated
        }
        return enabled
    }

    private fun loadTotalScreenShortcut(): MinkSpaceMiniApp? {
        if (!prefs.contains(KEY_TOTAL_SCREEN_SHORTCUT)) return MinkSpaceMiniApp.MEDIA
        return prefs.getString(KEY_TOTAL_SCREEN_SHORTCUT, null)
            ?.takeUnless { it == TOTAL_SCREEN_OFF }
            ?.let(MinkSpaceMiniApp::fromStableId)
    }

    private fun saveEnabledMiniApps() {
        prefs.edit {
            putStringSet(KEY_ENABLED, enabledMiniApps.mapTo(mutableSetOf()) { it.stableId })
        }
    }

    private fun saveOrder() {
        prefs.edit { putString(KEY_ORDER, order.joinToString(",") { it.stableId }) }
    }

    private companion object {
        const val KEY_ORDER = "mink_space_mini_app_order"
        const val KEY_ENABLED = "mink_space_enabled_mini_apps"
        const val KEY_VCARD_MINI_APP_MIGRATED = "mink_space_vcard_migration_complete"
        const val KEY_TOTAL_SCREEN_SHORTCUT = "mink_space_total_screen_shortcut"
        const val KEY_PREFERRED_MUSIC_PACKAGE = "mink_space_preferred_music_package"
        const val KEY_INITIAL_MANAGER_SHOWN = "mink_space_initial_manager_shown"
        const val TOTAL_SCREEN_OFF = "off"
    }
}

internal fun mergeVisibleMinkSpaceMiniAppOrder(
    currentOrder: List<MinkSpaceMiniApp>,
    requestedVisibleOrder: List<MinkSpaceMiniApp>,
): List<MinkSpaceMiniApp> {
    val completeCurrentOrder = currentOrder.distinct() +
        MinkSpaceMiniApp.entries.filterNot(currentOrder::contains)
    val requestedReadyOrder = requestedVisibleOrder
        .filter(MinkSpaceMiniApp::readyForHome)
        .distinct()
    val completeReadyOrder = requestedReadyOrder + MinkSpaceMiniApp.entries.filter { miniApp ->
        miniApp.readyForHome && miniApp !in requestedReadyOrder
    }
    val readyIterator = completeReadyOrder.iterator()
    return completeCurrentOrder.map { miniApp ->
        if (miniApp.readyForHome) readyIterator.next() else miniApp
    }
}

/**
 * Restores portable MinkSpace ordering without changing installation-local mini-apps.
 *
 * The Widget mini-app owns an Android AppWidget binding that cannot travel in a backup.
 * It therefore keeps both its current position and its current visibility on import.
 */
internal fun mergePortableMinkSpaceMiniAppOrder(
    currentOrder: List<MinkSpaceMiniApp>,
    restoredOrder: List<MinkSpaceMiniApp>,
): List<MinkSpaceMiniApp> {
    val completeCurrentOrder = currentOrder.distinct() +
        MinkSpaceMiniApp.entries.filterNot(currentOrder::contains)
    val requestedPortableOrder = restoredOrder
        .filter { it.readyForHome && it != MinkSpaceMiniApp.WIDGET }
        .distinct()
    val completePortableOrder = requestedPortableOrder + MinkSpaceMiniApp.entries.filter { miniApp ->
        miniApp.readyForHome &&
            miniApp != MinkSpaceMiniApp.WIDGET &&
            miniApp !in requestedPortableOrder
    }
    val portableIterator = completePortableOrder.iterator()

    return completeCurrentOrder.map { miniApp ->
        if (miniApp.readyForHome && miniApp != MinkSpaceMiniApp.WIDGET) {
            portableIterator.next()
        } else {
            miniApp
        }
    }
}

internal fun mergePortableMinkSpaceEnabledMiniApps(
    currentEnabledMiniApps: Set<MinkSpaceMiniApp>,
    restoredEnabledMiniApps: Set<MinkSpaceMiniApp>,
): Set<MinkSpaceMiniApp> = buildSet {
    addAll(
        restoredEnabledMiniApps.filter { miniApp ->
            miniApp.readyForHome && miniApp != MinkSpaceMiniApp.WIDGET
        },
    )
    if (MinkSpaceMiniApp.WIDGET in currentEnabledMiniApps) {
        add(MinkSpaceMiniApp.WIDGET)
    }
}

internal fun enabledMinkSpaceMiniAppsFromStableIds(
    savedStableIds: Set<String>?,
): Set<MinkSpaceMiniApp> = savedStableIds
    ?.mapNotNull(MinkSpaceMiniApp::fromStableId)
    ?.filterTo(mutableSetOf(), MinkSpaceMiniApp::readyForHome)
    ?: MinkSpaceMiniApp.defaultEnabled
