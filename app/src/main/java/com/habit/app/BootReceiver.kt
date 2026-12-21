package com.habit.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** إعادة جدولة المنبهات بعد إعادة تشغيل الجهاز أو تحديث التطبيق أو تغيير الوقت/المنطقة. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        NotificationHelper.ensureChannels(c)
        AlarmScheduler.restoreAll(c)
    }
}
