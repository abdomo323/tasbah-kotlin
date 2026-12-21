package com.habit.app

import android.content.Intent
import org.json.JSONObject

/**
 * عنصر منبه واحد (منبه بوقت / مؤقت تنازلي / مهمة / مؤقت المذاكرة / اختبار).
 * id: معرّف ثابت قادم من الـ HTML. المؤجَّل يأخذ اللاحقة "#s".
 */
data class AlarmItem(
    val id: String,
    val kind: String,          // clock | cd | task | timer | test
    val at: Long,              // وقت الرنين بالميلي ثانية
    val title: String,
    val msg: String,
    val rep: Boolean = false,  // يومياً
    val focus: Boolean = false,
    val snz: Int = 10          // مدة التأجيل بالدقائق
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("k", kind).put("at", at).put("t", title)
        .put("m", msg).put("rep", rep).put("f", focus).put("snz", snz)

    companion object {
        fun fromJson(o: JSONObject) = AlarmItem(
            id = o.getString("id"),
            kind = o.optString("k", "clock"),
            at = o.getLong("at"),
            title = o.optString("t", "⏰ المنبه"),
            msg = o.optString("m", ""),
            rep = o.optBoolean("rep", false),
            focus = o.optBoolean("f", false),
            snz = o.optInt("snz", 10)
        )

        fun fromIntent(i: Intent?): AlarmItem? {
            val raw = i?.getStringExtra("item") ?: return null
            return try {
                fromJson(JSONObject(raw))
            } catch (e: Exception) {
                null
            }
        }
    }
}
