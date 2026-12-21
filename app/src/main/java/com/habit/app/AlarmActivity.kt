package com.habit.app

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextClock
import android.widget.TextView
import androidx.core.content.ContextCompat

/** شاشة المنبه: تُشعل الشاشة وتظهر فوق القفل. */
class AlarmActivity : Activity() {
    private val ended = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) { finish() }
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true) }
        else @Suppress("DEPRECATION") window.addFlags(
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        ContextCompat.registerReceiver(this, ended, IntentFilter(AlarmService.ACTION_RING_ENDED),
            ContextCompat.RECEIVER_NOT_EXPORTED)
        build(intent)
    }

    override fun onNewIntent(i: Intent) { super.onNewIntent(i); setIntent(i); build(i) }

    override fun onDestroy() { try { unregisterReceiver(ended) } catch (_: Exception) {}; super.onDestroy() }

    @Deprecated("منع الرجوع أثناء الرنين")
    override fun onBackPressed() {}

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun tv(t: String, sp: Float, bold: Boolean = false, color: Int = Color.WHITE) = TextView(this).apply {
        text = t; textSize = sp; setTextColor(color); gravity = Gravity.CENTER
        if (bold) typeface = Typeface.DEFAULT_BOLD
        setPadding(dp(16), dp(6), dp(16), dp(6))
    }

    private fun btn(t: String, bg: Int, onClick: () -> Unit) = TextView(this).apply {
        text = t; textSize = 20f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER; setPadding(dp(16), dp(16), dp(16), dp(16))
        background = GradientDrawable().apply { setColor(bg); cornerRadius = dp(22).toFloat() }
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) }
        setOnClickListener { onClick() }
    }

    private fun send(a: String) = startService(Intent(this, AlarmService::class.java).setAction(a))

    private fun build(i: Intent) {
        val item = AlarmItem.fromIntent(i) ?: return finish()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(28), dp(40), dp(28), dp(40))
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#1B1850"), Color.parseColor("#0B0A1A")))
        }
        root.addView(tv("⏰", 72f))
        root.addView(TextClock(this).apply {
            format12Hour = "hh:mm a"; format24Hour = "HH:mm"; textSize = 44f
            setTextColor(Color.parseColor("#A5B4FC")); gravity = Gravity.CENTER; typeface = Typeface.DEFAULT_BOLD
        })
        root.addView(tv(item.title, 26f, true))
        if (item.msg.isNotBlank()) root.addView(tv(item.msg, 18f, false, Color.parseColor("#B4B9E8")))
        root.addView(btn("إيقاف", Color.parseColor("#DB2777")) { send(AlarmService.ACTION_STOP) })
        if (item.kind != "test")
            root.addView(btn("تأجيل ${item.snz} دقائق", Color.parseColor("#4F46E5")) { send(AlarmService.ACTION_SNOOZE) })
        if (item.kind == "task")
            root.addView(btn("تمت ✅", Color.parseColor("#059669")) { send(AlarmService.ACTION_DONE) })
        setContentView(root)
    }
}
