package com.katoaapps.openminilaunch.data

import android.content.SharedPreferences
import com.katoaapps.openminilaunch.model.AppGridSlot
import com.katoaapps.openminilaunch.model.CompactHomeLayoutStyle
import com.katoaapps.openminilaunch.model.DefaultDesktopMiniAppBarPlacement
import com.katoaapps.openminilaunch.model.DefaultDesktopMinkBarPlacement
import com.katoaapps.openminilaunch.model.DesktopAppLaunchMode
import com.katoaapps.openminilaunch.model.DesktopEdgeBarPlacement
import com.katoaapps.openminilaunch.model.DesktopEdgeBarSide
import com.katoaapps.openminilaunch.model.DesktopEdgeBarVerticalAnchor
import com.katoaapps.openminilaunch.model.HomeLayoutStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeLayoutPreferenceStoreTest {
    @Test fun `legacy layouts supply the compact default when it has never been stored`() {
        val legacyLayouts = mapOf(
            HomeLayoutStyle.MINK to CompactHomeLayoutStyle.MINK,
            HomeLayoutStyle.CLASSIC to CompactHomeLayoutStyle.CLASSIC,
            HomeLayoutStyle.DESKTOP to CompactHomeLayoutStyle.MINK,
        )

        for ((large, compact) in legacyLayouts) {
            val store = HomeLayoutPreferenceStore(
                LayoutTestPreferences(mapOf("home_layout_style" to large.name)),
            )
            assertEquals(large, store.style)
            assertEquals(compact, store.compactStyle)
        }
    }

    @Test fun `larger screen change keeps the inherited compact layout after reopening`() {
        val prefs = LayoutTestPreferences(mapOf("home_layout_style" to "CLASSIC"))
        HomeLayoutPreferenceStore(prefs).update(HomeLayoutStyle.DESKTOP)

        val reopened = HomeLayoutPreferenceStore(prefs)
        assertEquals(HomeLayoutStyle.DESKTOP, reopened.style)
        assertEquals(CompactHomeLayoutStyle.CLASSIC, reopened.compactStyle)
    }

    @Test fun `explicit compact choice stays independent of the larger screen choice`() {
        val prefs = LayoutTestPreferences()
        HomeLayoutPreferenceStore(prefs).apply {
            updateCompact(CompactHomeLayoutStyle.CLASSIC)
            update(HomeLayoutStyle.DESKTOP)
        }

        val reopened = HomeLayoutPreferenceStore(prefs)
        assertEquals(HomeLayoutStyle.DESKTOP, reopened.style)
        assertEquals(CompactHomeLayoutStyle.CLASSIC, reopened.compactStyle)
        reopened.updateCompact(CompactHomeLayoutStyle.MINK)
        assertEquals(HomeLayoutStyle.DESKTOP, HomeLayoutPreferenceStore(prefs).style)
        assertEquals(CompactHomeLayoutStyle.MINK, HomeLayoutPreferenceStore(prefs).compactStyle)
    }

    @Test fun `all-screen update deliberately replaces both choices`() {
        val prefs = LayoutTestPreferences()
        val store = HomeLayoutPreferenceStore(prefs)
        store.updateAllScreenSizes(HomeLayoutStyle.CLASSIC)
        assertEquals(CompactHomeLayoutStyle.CLASSIC, HomeLayoutPreferenceStore(prefs).compactStyle)

        store.updateAllScreenSizes(HomeLayoutStyle.DESKTOP)
        val reopened = HomeLayoutPreferenceStore(prefs)
        assertEquals(HomeLayoutStyle.DESKTOP, reopened.style)
        assertEquals(CompactHomeLayoutStyle.MINK, reopened.compactStyle)
    }

    @Test fun `automatic desktop mode is not backed up but an explicit choice survives reopening`() {
        val prefs = LayoutTestPreferences()
        val store = HomeLayoutPreferenceStore(prefs)
        store.applyDefaultDesktopAppLaunchMode(DesktopAppLaunchMode.WINDOW)
        assertEquals(DesktopAppLaunchMode.WINDOW, store.desktopAppLaunchMode)
        assertNull(store.desktopAppLaunchModeForBackup)
        store.applyDefaultDesktopAppLaunchMode(DesktopAppLaunchMode.APP_BUBBLE)
        assertEquals(DesktopAppLaunchMode.APP_BUBBLE, store.desktopAppLaunchMode)
        store.updateDesktopAppLaunchMode(DesktopAppLaunchMode.APP_BUBBLE)

        val reopened = HomeLayoutPreferenceStore(prefs)
        reopened.applyDefaultDesktopAppLaunchMode(DesktopAppLaunchMode.WINDOW)
        assertEquals(DesktopAppLaunchMode.APP_BUBBLE, reopened.desktopAppLaunchMode)
        assertEquals(DesktopAppLaunchMode.APP_BUBBLE, reopened.desktopAppLaunchModeForBackup)
    }

    @Test fun `stored desktop mode without a selection flag keeps its legacy explicit meaning`() {
        val prefs = LayoutTestPreferences(mapOf("desktop_app_launch_mode" to "FULL_SCREEN"))
        val store = HomeLayoutPreferenceStore(prefs)
        store.applyDefaultDesktopAppLaunchMode(DesktopAppLaunchMode.WINDOW)

        assertEquals(DesktopAppLaunchMode.FULL_SCREEN, store.desktopAppLaunchMode)
        assertEquals(DesktopAppLaunchMode.FULL_SCREEN, store.desktopAppLaunchModeForBackup)
    }

    @Test fun `reset restores automatic behavior and removes only layout settings`() {
        val prefs = LayoutTestPreferences(mapOf("unrelated_setting" to true))
        val store = HomeLayoutPreferenceStore(prefs)
        store.updateAllScreenSizes(HomeLayoutStyle.CLASSIC)
        store.updateDesktopAppLaunchMode(DesktopAppLaunchMode.FULL_SCREEN)
        store.applyDefaultDesktopAppLaunchMode(DesktopAppLaunchMode.WINDOW)
        val placement = DesktopEdgeBarPlacement(
            DesktopEdgeBarSide.LEFT,
            DesktopEdgeBarVerticalAnchor.TOP,
        )
        store.updateDesktopMiniAppBarPlacement(placement)
        store.updateDesktopMinkBarPlacement(placement)
        store.updateClassicHomeSlot(AppGridSlot.NOTE)

        store.reset()

        assertEquals(HomeLayoutStyle.MINK, store.style)
        assertEquals(CompactHomeLayoutStyle.MINK, store.compactStyle)
        assertEquals(DesktopAppLaunchMode.WINDOW, store.desktopAppLaunchMode)
        assertNull(store.desktopAppLaunchModeForBackup)
        assertEquals(DefaultDesktopMiniAppBarPlacement, store.desktopMiniAppBarPlacement)
        assertEquals(DefaultDesktopMinkBarPlacement, store.desktopMinkBarPlacement)
        assertNull(store.classicHomeSlot)
        assertEquals(mapOf("unrelated_setting" to true), prefs.all)
    }
}

/** In-memory preference values for testing store recreation without an Android runtime. */
private class LayoutTestPreferences(initial: Map<String, Any> = emptyMap()) : SharedPreferences {
    private val values = initial.toMutableMap()

    override fun getAll(): Map<String, *> = values.toMap()
    override fun contains(key: String): Boolean = values.containsKey(key)
    override fun getString(key: String, defValue: String?): String? =
        values[key]?.let { it as String } ?: defValue
    override fun getBoolean(key: String, defValue: Boolean): Boolean =
        values[key]?.let { it as Boolean } ?: defValue

    override fun edit(): SharedPreferences.Editor = Editor()

    private inner class Editor : SharedPreferences.Editor {
        private val changes = mutableMapOf<String, Any?>()

        override fun putString(key: String, value: String?) = apply { changes[key] = value }
        override fun putBoolean(key: String, value: Boolean) = apply { changes[key] = value }
        override fun remove(key: String) = apply { changes[key] = null }
        override fun apply() = changes.forEach { (key, value) ->
            if (value == null) values.remove(key) else values[key] = value
        }

        override fun commit(): Boolean = unsupported()
        override fun clear(): SharedPreferences.Editor = unsupported()
        override fun putInt(key: String, value: Int): SharedPreferences.Editor = unsupported()
        override fun putLong(key: String, value: Long): SharedPreferences.Editor = unsupported()
        override fun putFloat(key: String, value: Float): SharedPreferences.Editor = unsupported()
        override fun putStringSet(key: String, values: Set<String>?): SharedPreferences.Editor =
            unsupported()
    }

    override fun getInt(key: String, defValue: Int): Int = unsupported()
    override fun getLong(key: String, defValue: Long): Long = unsupported()
    override fun getFloat(key: String, defValue: Float): Float = unsupported()
    override fun getStringSet(key: String, defValues: Set<String>?): Set<String>? = unsupported()
    override fun registerOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener,
    ): Unit = unsupported()
    override fun unregisterOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener,
    ): Unit = unsupported()

    private fun unsupported(): Nothing = error("Not needed by HomeLayoutPreferenceStore")
}
