package com.habit.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** تخزين المنبهات المجدولة وطابور الأحداث (لتُقرأ من الـ HTML عند فتح التطبيق). */
object AlarmStore {
    private fun p(c: Context) = c.getSharedPreferences("alarm_store", Context.MODE_PRIVATE)

    @Synchronized
    fun items(c: Context): List<AlarmItem> = try {
        val a = JSONArray(p(c).getString("items", "[]"))
        (0 until a.length()).map { AlarmItem.fromJson(a.getJSONObject(it)) }
    } catch (e: Exception) { emptyList() }

    @Synchronized
    fun setItems(c: Context, list: List<AlarmItem>) {
        val a = JSONArray(); list.forEach { a.put(it.toJson()) }
        p(c).edit().putString("items", a.toString()).apply()
    }

    @Synchronized
    fun upsert(c: Context, item: AlarmItem) =
        setItems(c, items(c).filter { it.id != item.id } + item)

    @Synchronized
    fun remove(c: Context, id: String) = setItems(c, items(c).filter { it.id != id })

    /** type: fired | stop | snooze | done */
    @Synchronized
    fun addEvent(c: Context, id: String, type: String, at: Long, at2: Long = 0, focus: Boolean = false) {
        val a = try { JSONArray(p(c).getString("events", "[]")) } catch (e: Exception) { JSONArray() }
        a.put(JSONObject().put("id", id).put("type", type).put("at", at).put("at2", at2).put("f", focus))
        val keep = JSONArray()
        for (i in maxOf(0, a.length() - 200) until a.length()) keep.put(a.get(i))
        p(c).edit().putString("events", keep.toString()).apply()
    }

    @Synchronized
    fun takeEvents(c: Context): String {
        val s = p(c).getString("events", "[]") ?: "[]"
        if (s != "[]") p(c).edit().putString("events", "[]").apply()
        return s
    }
}
