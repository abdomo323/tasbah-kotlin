package com.habit.app

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat

/**
 * خدمة أمامية: تشغّل صوت المنبه (قناة STREAM_ALARM) + الاهتزاز + إشعار بملء الشاشة،
 * فيعمل الرنين والشاشة مقفلة. تتوقف تلقائياً بعد دقيقتين.
 */
class AlarmService : Service() {
    companion object {
        const val ACTION_RING = "com.habit.app.RING"
        const val ACTION_STOP = "com.habit.app.STOP"
        const val ACTION_SNOOZE = "com.habit.app.SNOOZE"
        const val ACTION_DONE = "com.habit.app.DONE"
        const val ACTION_RING_ENDED = "com.habit.app.RING_ENDED"
        private const val MAX_RING_MS = 120_000L

        fun ring(c: Context, item: AlarmItem) {
            try {
                ContextCompat.startForegroundService(
                    c, Intent(c, AlarmService::class.java).setAction(ACTION_RING)
                        .putExtra("item", item.toJson().toString())
                )
            } catch (e: Exception) {
                NotificationHelper.postMissed(c, item)   // احتياط إن مُنع تشغيل الخدمة
            }
        }

        fun action(c: Context, a: String): PendingIntent = PendingIntent.getService(
            c, a.hashCode(), Intent(c, AlarmService::class.java).setAction(a),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private var player: MediaPlayer? = null
    private var wl: PowerManager.WakeLock? = null
    private var item: AlarmItem? = null
    private val h = Handler(Looper.getMainLooper())
    private val timeout = Runnable { finishRing("stop") }

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, flags: Int, startId: Int): Int {
        when (i?.action) {
            ACTION_STOP -> finishRing("stop")
            ACTION_SNOOZE -> snooze()
            ACTION_DONE -> finishRing("done")
            else -> AlarmItem.fromIntent(i)?.let { startRinging(it) } ?: stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun startRinging(it: AlarmItem) {
        item = it
        NotificationHelper.ensureChannels(this)
        if (wl?.isHeld != true) {
            wl = getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "habit:alarm").apply { acquire(MAX_RING_MS + 5000) }
        }

        val screen = PendingIntent.getActivity(
            this, 3, Intent(this, AlarmActivity::class.java)
                .putExtra("item", it.toJson().toString())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val b = NotificationCompat.Builder(this, NotificationHelper.CH_RING)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle(it.title).setContentText(it.msg)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true).setAutoCancel(false)
            .setContentIntent(screen).setFullScreenIntent(screen, true)
            .addAction(0, "إيقاف", action(this, ACTION_STOP))
        if (it.kind != "test") b.addAction(0, "تأجيل ${it.snz} د", action(this, ACTION_SNOOZE))
        if (it.kind == "task") b.addAction(0, "تمت ✅", action(this, ACTION_DONE))

        ServiceCompat.startForeground(
            this, NotificationHelper.ID_RING, b.build(),
            if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
        )
        playSound(); vibrate()
        try { startActivity(Intent(this, AlarmActivity::class.java)
            .putExtra("item", it.toJson().toString())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)) } catch (_: Exception) {}
        h.removeCallbacks(timeout); h.postDelayed(timeout, MAX_RING_MS)
    }

    // صوت التطبيق نفسه (res/raw/alarm.wav) — نفس نغمة برنامج habit، وليس نغمة منبه الموبايل
    private fun playSound() {
        try {
            player?.release()
            player = MediaPlayer().apply {
                setAudioAttributes(AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                val afd = resources.openRawResourceFd(R.raw.alarm)
                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
                isLooping = true; prepare(); start()
            }
        } catch (_: Exception) {}
    }

    private fun vibrator(): Vibrator = if (Build.VERSION.SDK_INT >= 31)
        getSystemService(VibratorManager::class.java).defaultVibrator
    else @Suppress("DEPRECATION") getSystemService(VIBRATOR_SERVICE) as Vibrator

    private fun vibrate() {
        try { vibrator().vibrate(VibrationEffect.createWaveform(longArrayOf(0, 500, 150, 500, 150, 500, 150, 800, 2000), 0)) } catch (_: Exception) {}
    }

    private fun snooze() {
        val it = item ?: return finishRing(null)
        if (it.kind != "test") {
            val at = System.currentTimeMillis() + it.snz.coerceAtLeast(1) * 60_000L
            val base = it.id.removeSuffix("#s")
            val s = it.copy(id = "$base#s", at = at, rep = false)
            AlarmScheduler.schedule(this, s); AlarmStore.upsert(this, s)
            if (it.kind == "timer") NotificationHelper.updateTimer(this, s)
            AlarmStore.addEvent(this, base, "snooze", it.at, at, it.focus)
        }
        finishRing(null)
    }

    /** eventType: يُسجَّل للـ HTML ليحدّث حالته عند الفتح. */
    private fun finishRing(eventType: String?) {
        item?.let { if (eventType != null && it.kind != "test")
            AlarmStore.addEvent(this, it.id, eventType, it.at, 0, it.focus) }
        h.removeCallbacks(timeout)
        try { player?.stop() } catch (_: Exception) {}
        player?.release(); player = null
        try { vibrator().cancel() } catch (_: Exception) {}
        if (wl?.isHeld == true) wl?.release()
        sendBroadcast(Intent(ACTION_RING_ENDED).setPackage(packageName))
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        item = null
        stopSelf()
    }

    override fun onDestroy() {
        h.removeCallbacks(timeout)
        try { player?.release() } catch (_: Exception) {}
        if (wl?.isHeld == true) wl?.release()
        super.onDestroy()
    }
}
