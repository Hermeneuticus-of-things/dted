package com.dted.android

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Stocare 100% locală pentru Clipboard (istoric + fixare/pin) și Text Shortcuts (șabloane).
 * Respectă modul Incognito și nu sincronizează nimic în cloud.
 */
object ClipboardStore {

    private const val PREFS = "dted_clipboard_store"
    private const val KEY_ITEMS = "items_json"
    private const val KEY_SHORTCUTS = "shortcuts_json"
    private const val MAX_HISTORY = 25

    data class ClipItem(
        val text: String,
        val pinned: Boolean = false,
        val timestampMs: Long = System.currentTimeMillis(),
    )

    fun getItems(context: Context): List<ClipItem> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_ITEMS, "[]") ?: "[]"
        return parseItems(raw)
    }

    fun recordClip(context: Context, text: String) {
        if (DtedPrefs.isIncognito(context)) return
        val clean = text.trim()
        if (clean.isEmpty()) return
        val current = getItems(context).toMutableList()
        val existingIdx = current.indexOfFirst { it.text == clean }
        val wasPinned = if (existingIdx >= 0) current.removeAt(existingIdx).pinned else false
        current.add(0, ClipItem(clean, pinned = wasPinned, timestampMs = System.currentTimeMillis()))
        val pinned = current.filter { it.pinned }
        val unpinned = current.filter { !it.pinned }.take(MAX_HISTORY)
        saveItems(context, pinned + unpinned)
    }

    fun togglePin(context: Context, text: String) {
        val updated = getItems(context).map {
            if (it.text == text) it.copy(pinned = !it.pinned) else it
        }.sortedWith(compareByDescending<ClipItem> { it.pinned }.thenByDescending { it.timestampMs })
        saveItems(context, updated)
    }

    fun deleteItem(context: Context, text: String) {
        saveItems(context, getItems(context).filterNot { it.text == text })
    }

    fun clearUnpinned(context: Context) {
        saveItems(context, getItems(context).filter { it.pinned })
    }

    fun clearAll(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }

    fun getShortcuts(context: Context): Map<String, String> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_SHORTCUTS, "{}") ?: "{}"
        return parseShortcuts(raw)
    }

    fun setShortcut(context: Context, trigger: String, expansion: String) {
        val key = trigger.trim().lowercase()
        val value = expansion.trim()
        if (key.isEmpty() || value.isEmpty()) return
        val map = getShortcuts(context).toMutableMap()
        map[key] = value
        saveShortcuts(context, map)
    }

    fun removeShortcut(context: Context, trigger: String) {
        val map = getShortcuts(context).toMutableMap()
        map.remove(trigger.trim().lowercase())
        saveShortcuts(context, map)
    }

    fun expandShortcut(shortcuts: Map<String, String>, lastWord: String): String? =
        shortcuts[lastWord.trim().lowercase()]

    internal fun parseItems(json: String): List<ClipItem> {
        return try {
            val arr = JSONArray(json)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val text = obj.optString("text", "")
                if (text.isEmpty()) null else ClipItem(
                    text = text,
                    pinned = obj.optBoolean("pinned", false),
                    timestampMs = obj.optLong("ts", 0L),
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveItems(context: Context, items: List<ClipItem>) {
        val arr = JSONArray()
        for (it in items) {
            arr.put(
                JSONObject()
                    .put("text", it.text)
                    .put("pinned", it.pinned)
                    .put("ts", it.timestampMs),
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ITEMS, arr.toString())
            .apply()
    }

    internal fun parseShortcuts(json: String): Map<String, String> {
        return try {
            val obj = JSONObject(json)
            val map = linkedMapOf<String, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                map[k] = obj.optString(k, "")
            }
            map
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun saveShortcuts(context: Context, map: Map<String, String>) {
        val obj = JSONObject()
        for ((k, v) in map) obj.put(k, v)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SHORTCUTS, obj.toString())
            .apply()
    }
}
