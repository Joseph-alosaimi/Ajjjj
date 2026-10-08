package com.josephlawyer.app

import android.app.Application
import android.util.Log
import com.josephlawyer.app.core.util.SessionLocale
import kotlinx.coroutines.launch

/**
 * فئة التطبيق الرئيسية.
 * تحمّل لغة الواجهة المحفوظة وتهيّئ إشعار الملاحظات المثبت.
 */
class MainApplication : Application() {

    companion object {
        lateinit var instance: MainApplication
            private set
    }

    override fun onCreate() {
        super.onCreate()
        instance = this

        // تطبيق المنطقة الزمنية وطريقة الفرز المحفوظة (إن وُجدت)
        runCatching {
            val tzId = com.josephlawyer.app.core.data.LawyerSettings.getSelectedTimeZoneBlocking(this)
            com.josephlawyer.app.core.data.LawyerSettings.applyAppTimeZone(tzId)
            com.josephlawyer.app.core.data.LawyerSettings.getTimeZoneSortByOffsetSync(this)
        }

        // تهيئة بيئة تطبيق الشطرنج
        runCatching {
            org.petero.droidfish.DroidFishApp.init(this)
        }

        // استعادة لغة الواجهة قبل أي Activity (إصلاح 3.2)
        SessionLocale.bootstrap(this)

        // تحميل رمز عملة الأتعاب في الخلفية (بدون حجب الواجهة)
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            runCatching {
                val c = com.josephlawyer.app.core.data.LawyerSettings.getFeeCurrencyOnce(this@MainApplication)
                com.josephlawyer.app.core.util.FeeCurrencyCache.update(c)
            }
        }

        // إظهار الإشعار المثبت على شريط الإشعارات بمجرد فتح التطبيق
        // (إصلاح 15: اختياري من الإعدادات — الافتراضي مفعّل؛ يُتجاهل إن عطّله المستخدم)
        try {
            com.josephlawyer.app.office.notes.notification.OngoingNotificationHelper.createNotificationChannel(this)
            if (com.josephlawyer.app.office.notes.notification.OngoingNotificationHelper.isEnabled(this)) {
                com.josephlawyer.app.office.notes.notification.OngoingNotificationHelper.showOrUpdateNotification(this)
                com.josephlawyer.app.office.notes.notification.OngoingNotificationHelper.scheduleDailyMidnightAlarm(this)
            }
        } catch (e: Exception) {
            Log.e("MainApplication", "Ongoing notification init failed", e)
        }

        // المراقب الدوري ومنبّه النسخة اليومية: يُضبطان مع كل بدء لعملية التطبيق (حتى عند
        // تشغيلها في الخلفية بواسطة مستقبِل بث بعد التحديث/الإقلاع) دون الحاجة لفتح الواجهة.
        runCatching {
            com.josephlawyer.app.core.util.KeepAliveScheduler.schedule(this)
            com.josephlawyer.app.core.util.AutomaticBackupManager.scheduleAlarmOnly(this)
        }
    }
}
