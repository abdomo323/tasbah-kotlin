package com.habit.app

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

object NotificationHelper {
    const val CH_RING = "ring_v1"
    const val CH_TIMER = "timer_v1"
    const val CH_MISSED = "missed_v1"
    const val ID_RING = 1001
    const val ID_TIMER = 1002
    private const val ID_MISSED = 1003

    fun ensureChannels(c: Context) {
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH_RING, "رنين المنبه", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "يظهر عند رنين المنبه أو انتهاء المؤقت (الصوت تتولاه الخدمة)"
            setSound(null, null); enableVibration(false)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            setBypassDnd(false)
        })
        nm.createNotificationChannel(NotificationChannel(CH_TIMER, "المؤقت الجاري", NotificationManager.IMPORTANCE_LOW).apply {
            description = "عدّاد تنازلي ظاهر أثناء عمل المؤقت"
            setSound(null, null)
        })
        nm.createNotificationChannel(NotificationChannel(CH_MISSED, "منبهات فائتة", NotificationManager.IMPORTANCE_DEFAULT))
    }

    private fun canPost(c: Context) =
        android.os.Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun openApp(c: Context) = PendingIntent.getActivity(
        c, 2, Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    /** إشعار دائم بعدّاد تنازلي حقيقي يعمل حتى والشاشة مقفلة. */
    fun updateTimer(c: Context, item: AlarmItem?) {
        val nm = NotificationManagerCompat.from(c)
        if (item == null || item.at <= System.currentTimeMillis()) { nm.cancel(ID_TIMER); return }
        if (!canPost(c)) return
        ensureChannels(c)
        val n = NotificationCompat.Builder(c, CH_TIMER)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle(if (item.focus) "⏳ جلسة التركيز جارية" else "☕ الاستراحة جارية")
            .setContentText("الوقت المتبقي")
            .setUsesChronometer(true).setChronometerCountDown(true).setWhen(item.at)
            .setOngoing(true).setOnlyAlertOnce(true).setShowWhen(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setContentIntent(openApp(c))
            .addExtras(android.os.Bundle().apply { putBoolean("android.requestPromotedOngoing", true) })
            .build()
        try { nm.notify(ID_TIMER, n) } catch (_: SecurityException) {}
    }

    fun cancelTimer(c: Context) = NotificationManagerCompat.from(c).cancel(ID_TIMER)

    fun postMissed(c: Context, item: AlarmItem) {
        if (!canPost(c)) return
        ensureChannels(c)
        val n = NotificationCompat.Builder(c, CH_MISSED)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle("⏰ منبه فاتك: " + item.title)
            .setContentText(item.msg).setAutoCancel(true)
            .setContentIntent(openApp(c)).build()
        try { NotificationManagerCompat.from(c).notify(ID_MISSED + (item.id.hashCode() and 0xFF), n) } catch (_: SecurityException) {}
    }
}
