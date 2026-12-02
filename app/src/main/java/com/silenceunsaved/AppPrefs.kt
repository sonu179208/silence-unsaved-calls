package com.silenceunsaved

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

data class ScreenedCallEntry(
    val timestampMs: Long,
    val numberLabel: String,
    val silenced: Boolean,
    val reason: ScreenReason
)

class AppPrefs(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var isServiceEnabled: Boolean
        get() = prefs.getBoolean(KEY_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_ENABLED, value).apply()

    var silenceHiddenNumbers: Boolean
        get() = prefs.getBoolean(KEY_SILENCE_HIDDEN, true)
        set(value) = prefs.edit().putBoolean(KEY_SILENCE_HIDDEN, value).apply()

    var silencedCount: Int
        get() = prefs.getInt(KEY_SILENCED_COUNT, 0)
        private set(value) = prefs.edit().putInt(KEY_SILENCED_COUNT, value).apply()

    var fallbackModeEnabled: Boolean
        get() = prefs.getBoolean(KEY_FALLBACK_MODE, false)
        set(value) = prefs.edit().putBoolean(KEY_FALLBACK_MODE, value).apply()

    var savedRingerMode: Int
        get() = prefs.getInt(KEY_SAVED_RINGER_MODE, NO_SAVED_RINGER_MODE)
        set(value) = prefs.edit().putInt(KEY_SAVED_RINGER_MODE, value).apply()

    var ringSessionId: Long
        get() = prefs.getLong(KEY_RING_SESSION_ID, 0L)
        set(value) = prefs.edit().putLong(KEY_RING_SESSION_ID, value).apply()

    var ringSessionGotNumberId: Long
        get() = prefs.getLong(KEY_RING_GOT_NUMBER_ID, -1L)
        set(value) = prefs.edit().putLong(KEY_RING_GOT_NUMBER_ID, value).apply()

    fun recordCall(numberLabel: String, decision: ScreeningDecision, timestampMs: Long = System.currentTimeMillis()) {
        val silenced = decision.action == CallAction.SILENCE
        val nextCount = if (silenced) silencedCount + 1 else silencedCount

        val existing = getRecentCalls()
        val updated = listOf(
            ScreenedCallEntry(
                timestampMs = timestampMs,
                numberLabel = numberLabel,
                silenced = silenced,
                reason = decision.reason
            )
        ) + existing.take(MAX_LOG_ENTRIES - 1)

        val array = JSONArray()
        for (entry in updated) {
            array.put(
                JSONObject().apply {
                    put("ts", entry.timestampMs)
                    put("num", entry.numberLabel)
                    put("silenced", entry.silenced)
                    put("reason", entry.reason.name)
                }
            )
        }

        prefs.edit()
            .putInt(KEY_SILENCED_COUNT, nextCount)
            .putString(KEY_RECENT_LOGS, array.toString())
            .apply()
    }

    fun getRecentCalls(): List<ScreenedCallEntry> {
        val raw = prefs.getString(KEY_RECENT_LOGS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val reasonName = obj.optString("reason", ScreenReason.UNSAVED_NUMBER_SILENCED.name)
                    val reason = runCatching { ScreenReason.valueOf(reasonName) }
                        .getOrDefault(ScreenReason.UNSAVED_NUMBER_SILENCED)
                    add(
                        ScreenedCallEntry(
                            timestampMs = obj.optLong("ts", 0L),
                            numberLabel = obj.optString("num", "Unknown"),
                            silenced = obj.optBoolean("silenced", false),
                            reason = reason
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun clearLogs() {
        prefs.edit()
            .remove(KEY_RECENT_LOGS)
            .putInt(KEY_SILENCED_COUNT, 0)
            .apply()
    }

    fun registerChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
    }

    companion object {
        const val NO_SAVED_RINGER_MODE = -1
        private const val PREFS_NAME = "silence_unsaved_prefs"
        private const val KEY_ENABLED = "service_enabled"
        private const val KEY_SILENCE_HIDDEN = "silence_hidden_numbers"
        private const val KEY_SILENCED_COUNT = "silenced_count"
        private const val KEY_RECENT_LOGS = "recent_logs"
        private const val KEY_FALLBACK_MODE = "fallback_mode_enabled"
        private const val KEY_SAVED_RINGER_MODE = "saved_ringer_mode"
        private const val KEY_RING_SESSION_ID = "ring_session_id"
        private const val KEY_RING_GOT_NUMBER_ID = "ring_got_number_id"
        private const val MAX_LOG_ENTRIES = 30
    }
}
