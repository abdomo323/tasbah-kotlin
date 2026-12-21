package com.habit.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** يستيقظ عند الوقت المحدد من نظام التشغيل (حتى لو التطبيق مغلق والشاشة مقفلة). */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val item = AlarmItem.fromIntent(i) ?: return
        if (item.kind != "test") AlarmStore.addEvent(c, item.id, "fired", item.at)

        if (item.rep) {                         // منبه يومي: جدولة الغد فوراً
            val next = item.copy(at = AlarmScheduler.nextRepeat(item.at))
            AlarmScheduler.schedule(c, next); AlarmStore.upsert(c, next)
        } else {
            AlarmStore.remove(c, item.id)
        }
        if (item.kind == "timer") NotificationHelper.cancelTimer(c)
        AlarmService.ring(c, item)
    }
}
