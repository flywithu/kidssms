package com.flywithu.kidssmsandunknownphoneblocker.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class ForwardLogRepository(context: Context) {
    private val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun loadLogs(): List<ForwardLogEntry> {
        val raw = prefs.getString(KEY_LOGS, "[]") ?: "[]"
        val array = runCatching { JSONArray(raw) }.getOrNull() ?: JSONArray()
        val logs = mutableListOf<ForwardLogEntry>()

        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            logs += ForwardLogEntry(
                timestamp = item.optLong("timestamp"),
                sender = item.optString("sender"),
                preview = item.optString("preview"),
                decision = item.optString("decision"),
                smsResult = item.optString("smsResult"),
                emailResult = item.optString("emailResult"),
            )
        }

        return logs.sortedByDescending { it.timestamp }
    }

    fun appendLog(entry: ForwardLogEntry) {
        val current = loadLogs().toMutableList()
        current += entry

        val trimmed = current
            .sortedByDescending { it.timestamp }
            .take(MAX_LOG_SIZE)

        val array = JSONArray()
        trimmed.forEach { log ->
            array.put(
                JSONObject()
                    .put("timestamp", log.timestamp)
                    .put("sender", log.sender)
                    .put("preview", log.preview)
                    .put("decision", log.decision)
                    .put("smsResult", log.smsResult)
                    .put("emailResult", log.emailResult)
            )
        }

        prefs.edit().putString(KEY_LOGS, array.toString()).apply()
    }

    fun clear() {
        prefs.edit().remove(KEY_LOGS).apply()
    }

    companion object {
        private const val PREF_NAME = "forward_logs"
        private const val KEY_LOGS = "logs"
        private const val MAX_LOG_SIZE = 100
    }
}
