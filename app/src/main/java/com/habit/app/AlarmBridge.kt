package com.habit.app

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.webkit.JavascriptInterface
import org.json.JSONArray

/** الجسر بين صفحة الـ HTML وكود Kotlin: window.AndroidAlarm.* */
class AlarmBridge(ctx: Context) {
    private val c = ctx.applicationContext

    private fun launch(i: Intent): Boolean = try {
        c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
    } catch (e: Exception) { false }

    private fun pkgUri() = Uri.parse("package:" + c.packageName)

    /** قائمة كل المنبهات الفعّالة من الـ HTML (تحل محل المجدول سابقاً). */
    @JavascriptInterface
    fun syncAll(json: String) {
        try {
            val a = JSONArray(json)
            val list = (0 until a.length()).map { AlarmItem.fromJson(a.getJSONObject(it)) }
            AlarmScheduler.syncAll(c, list)
        } catch (e: Exception) { Log.e("AlarmBridge", "syncAll failed", e) }
    }

    /** الأحداث التي حصلت بينما الصفحة مغلقة/مخفية (رنّ، تأجيل، تم). */
    @JavascriptInterface fun pullEvents(): String = AlarmStore.takeEvents(c)

    @JavascriptInterface fun status(): String = AlarmDiagnostics.status(c).toString()

    @JavascriptInterface fun test(seconds: Int) = AlarmScheduler.test(c, seconds.coerceIn(3, 120))

    @JavascriptInterface fun openNotificationSettings() {
        launch(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, c.packageName))
    }

    @JavascriptInterface fun requestBatteryExemption() {
        if (!launch(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkgUri())))
            launch(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
    }

    @JavascriptInterface fun openAppSettings() {
        launch(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri()))
    }

    @JavascriptInterface fun openExactAlarmSettings() {
        if (Build.VERSION.SDK_INT >= 31) launch(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkgUri()))
        else openAppSettings()
    }

    @JavascriptInterface fun openFullScreenSettings() {
        if (Build.VERSION.SDK_INT >= 34) launch(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, pkgUri()))
        else openAppSettings()
    }

    /** صفحة «التشغيل التلقائي / التشغيل في الخلفية» حسب الشركة المصنّعة (هونر، هواوي، شاومي...). */
    @JavascriptInterface fun openAutoStart() {
        val comps = listOf(
            "com.hihonor.systemmanager" to "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
            "com.huawei.systemmanager" to "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
            "com.huawei.systemmanager" to "com.huawei.systemmanager.optimize.process.ProtectActivity",
            "com.miui.securitycenter" to "com.miui.permcenter.autostart.AutoStartManagementActivity",
            "com.coloros.safecenter" to "com.coloros.safecenter.permission.startup.StartupAppListActivity",
            "com.oppo.safe" to "com.oppo.safe.permission.startup.StartupAppListActivity",
            "com.vivo.permissionmanager" to "com.vivo.permissionmanager.activity.BgStartUpManagerActivity",
            "com.iqoo.secure" to "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity",
            "com.samsung.android.lool" to "com.samsung.android.sm.ui.battery.BatteryActivity"
        )
        for ((p, cls) in comps) {
            try {
                c.startActivity(Intent().setComponent(ComponentName(p, cls)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return
            } catch (_: ActivityNotFoundException) {} catch (_: SecurityException) {} catch (_: Exception) {}
        }
        openAppSettings()
    }
}
