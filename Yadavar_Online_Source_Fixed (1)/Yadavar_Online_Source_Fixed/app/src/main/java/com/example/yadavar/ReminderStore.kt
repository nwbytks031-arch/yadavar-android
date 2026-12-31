package com.example.yadavar

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object ReminderStore {
    private const val PREFS = "yadavar_data"
    private const val KEY = "reminders"

    fun get(context: Context): MutableList<Reminder> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, "[]") ?: "[]"
        val result = mutableListOf<Reminder>()
        try {
            val array = JSONArray(raw)
            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)
                result.add(Reminder(
                    item.getInt("id"),
                    item.getString("title"),
                    item.getLong("time")
                ))
            }
        } catch (_: Exception) { }
        return result
    }

    fun save(context: Context, reminders: List<Reminder>) {
        val array = JSONArray()
        reminders.forEach {
            array.put(JSONObject().put("id", it.id).put("title", it.title).put("time", it.timeMillis))
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, array.toString()).apply()
    }
}
