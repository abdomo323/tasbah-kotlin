package com.habit.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri

object AlarmScheduler {
    const val ACTION_FIRE = "com.habit.app.FIRE"
    private const val DAY = 86_400_000L

    private fun fireIntent(c: Context, id: String) =
        Intent(c, AlarmReceiver::class.java).setAction(ACTION_FIRE)
            .setData(Uri.parse("habitalarm://" + Uri.encode(id)))

    private fun firePi(c: Context, item: AlarmItem) = PendingIntent.getBroadcast(
        c, 0, fireIntent(c, item.id).putExtra("item", item.toJson().toString()),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun existingPi(c: Context, id: String): PendingIntent? = PendingIntent.getBroadcast(
        c, 0, fireIntent(c, id), PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
    )

    fun isScheduled(c: Context, id: String) = existingPi(c, id) != null

    fun cancel(c: Context, id: String) {
        val am = c.getSystemService(AlarmManager::class.java)
        existingPi(c, id)?.let { am.cancel(it); it.cancel() }
    }

    /** setAlarmClock: الأكثر موثوقية؛ يعمل في Doze ويوقظ الجهاز ويظهر أيقونة المنبه. */
    fun schedule(c: Context, item: AlarmItem) {
        val am = c.getSystemService(AlarmManager::class.java)
        val show = PendingIntent.getActivity(
            c, 1, Intent(c, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val pi = firePi(c, item)
        try {
            am.setAlarmClock(AlarmManager.AlarmClockInfo(item.at, show), pi)
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, item.at, pi)
        }
    }

    /** مزامنة كاملة: ما يرسله الـ HTML هو الحقيقة. منبهات الاختبار تبقى. */
    fun syncAll(c: Context, incoming: List<AlarmItem>) {
        val now = System.currentTimeMillis()
        val old = AlarmStore.items(c)
        old.filter { it.kind != "test" }.forEach { cancel(c, it.id) }
        val fresh = incoming.filter { it.at > now }
        fresh.forEach { schedule(c, it) }
        AlarmStore.setItems(c, fresh + old.filter { it.kind == "test" && it.at > now })
        NotificationHelper.updateTimer(c, fresh.firstOrNull { it.kind == "timer" })
    }

    fun nextRepeat(at: Long): Long {
        var n = at; val now = System.currentTimeMillis()
        while (n <= now) n += DAY
        return n
    }

    fun test(c: Context, seconds: Int) {
        val item = AlarmItem(
            "test", "test", System.currentTimeMillis() + seconds * 1000L,
            "🔔 اختبار المنبه", "المنبه يعمل بشكل صحيح ✅ حتى والشاشة مقفلة", snz = 1
        )
        schedule(c, item); AlarmStore.upsert(c, item)
    }

    /** بعد إعادة التشغيل أو تغيير الوقت. */
    fun restoreAll(c: Context) {
        val now = System.currentTimeMillis()
        val keep = ArrayList<AlarmItem>()
        for (it in AlarmStore.items(c)) {
            when {
                it.at > now -> { schedule(c, it); keep.add(it) }
                it.rep -> {
                    AlarmStore.addEvent(c, it.id, "fired", it.at)
                    NotificationHelper.postMissed(c, it)
                    val n = it.copy(at = nextRepeat(it.at)); schedule(c, n); keep.add(n)
                }
                it.kind != "test" -> {
                    AlarmStore.addEvent(c, it.id, "fired", it.at)
                    NotificationHelper.postMissed(c, it)
                }
            }
        }
        AlarmStore.setItems(c, keep)
        NotificationHelper.updateTimer(c, keep.firstOrNull { it.kind == "timer" })
    }
}
