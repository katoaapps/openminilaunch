package com.katoaapps.openminilaunch.data

import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateMapOf
import com.katoaapps.openminilaunch.model.DesktopWindowPlacement
import com.katoaapps.openminilaunch.model.parseDesktopWindowPlacement
import org.json.JSONObject

/** Persists per-app Desktop window presets without observing the user's windows. */
internal class DesktopWindowPlacementStore(private val prefs: SharedPreferences) {
    val placements = mutableStateMapOf<String, DesktopWindowPlacement>()

    init {
        placements.putAll(load())
    }

    fun placement(selectionKey: String): DesktopWindowPlacement =
        placements[selectionKey] ?: DesktopWindowPlacement.STANDARD

    fun set(selectionKey: String, placement: DesktopWindowPlacement) {
        if (selectionKey.isBlank()) return
        val changed = if (placement == DesktopWindowPlacement.STANDARD) {
            placements.remove(selectionKey) != null
        } else {
            placements.put(selectionKey, placement) != placement
        }
        if (changed) save()
    }

    fun replace(restored: Map<String, DesktopWindowPlacement>) {
        val normalized = restored.entries
            .asSequence()
            .filter { (key, placement) ->
                key.isNotBlank() && placement != DesktopWindowPlacement.STANDARD
            }
            .take(MAX_PLACEMENTS)
            .associate { entry -> entry.key to entry.value }
        if (placements != normalized) {
            placements.clear()
            placements.putAll(normalized)
        }
        save()
    }

    fun clear() {
        placements.clear()
        prefs.edit().remove(PREF_KEY).apply()
    }

    fun prune(shouldRemove: (String) -> Boolean): Boolean {
        val removed = placements.keys.removeAll(shouldRemove)
        if (removed) save()
        return removed
    }

    private fun load(): Map<String, DesktopWindowPlacement> = runCatching {
        val root = JSONObject(prefs.getString(PREF_KEY, null) ?: return emptyMap())
        buildMap {
            val keys = root.keys()
            while (keys.hasNext() && size < MAX_PLACEMENTS) {
                val selectionKey = keys.next()
                val placement = parseDesktopWindowPlacement(root.optString(selectionKey))
                if (selectionKey.isNotBlank() && placement != DesktopWindowPlacement.STANDARD) {
                    put(selectionKey, placement)
                }
            }
        }
    }.getOrDefault(emptyMap())

    private fun save() {
        val root = JSONObject()
        placements.entries.take(MAX_PLACEMENTS).forEach { (selectionKey, placement) ->
            root.put(selectionKey, placement.name)
        }
        prefs.edit().putString(PREF_KEY, root.toString()).apply()
    }

    private companion object {
        const val PREF_KEY = "desktop_window_placements"
        const val MAX_PLACEMENTS = 1_000
    }
}
