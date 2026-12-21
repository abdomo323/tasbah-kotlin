package com.habit.app

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationManagerCompat
import org.json.JSONObject

/** ميزة «فحص المنبه»: تجمع حالة كل ما يؤثر على رنين المنبه والشاشة مقفلة. */
object AlarmDiagnostics {
    private val aggressive = listOf("huawei", "honor", "xiaomi", "redmi", "poco", "oppo", "realme",
        "vivo", "oneplus", "samsung", "tecno", "infinix", "itel", "meizu", "asus")

    fun status(c: Context): JSONObject {
        val nm = c.getSystemService(NotificationManager::class.java)
        var notif = NotificationManagerCompat.from(c).areNotificationsEnabled()
        if (Build.VERSION.SDK_INT >= 26) {
            val ch = nm.getNotificationChannel(NotificationHelper.CH_RING)
            if (ch != null && ch.importance == NotificationManager.IMPORTANCE_NONE) notif = false
        }
        val battery = c.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(c.packageName)
        val am = c.getSystemService(AlarmManager::class.java)
        val exact = if (Build.VERSION.SDK_INT >= 31) am.canScheduleExactAlarms() else true
        val full = if (Build.VERSION.SDK_INT >= 34) nm.canUseFullScreenIntent() else true

        val now = System.currentTimeMillis()
        val upcoming = AlarmStore.items(c).filter { it.at > now }
        val inSystem = upcoming.filter { AlarmScheduler.isScheduled(c, it.id) }
        val man = Build.MANUFACTURER ?: ""
        return JSONObject()
            .put("notif", notif).put("battery", battery).put("exact", exact).put("full", full)
            .put("scheduled", inSystem.size)
            .put("missing", upcoming.size - inSystem.size)
            .put("next", inSystem.minOfOrNull { it.at } ?: 0L)
            .put("device", man.uppercase() + " " + (Build.MODEL ?: ""))
            .put("aggressive", aggressive.any { man.lowercase().contains(it) })
            .put("sdk", Build.VERSION.SDK_INT)
    }
}
