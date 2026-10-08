package com.josephlawyer.app.core.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.josephlawyer.app.office.notes.notification.OngoingNotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * مستقبل البث الوحيد بعد الإقلاع (إصلاح 16 + 17: توحيد BootReceivers).
 *
 * يعالج إعادة جدولة كل ما يضيع مع إعادة تشغيل الجهاز أو تحديث التطبيق:
 * 1. ACTION_BOOT_COMPLETED / QUICKBOOT_POWERON — بعد إعادة تشغيل الجهاز.
 * 2. ACTION_MY_PACKAGE_REPLACED — بعد تحديث التطبيق لإصدار جديد، حيث تُلغى جميع
 *    التنبيهات المجدولة عبر AlarmManager تلقائيًا.
 *
 * المهام الموحّدة:
 * - إعادة جدولة تنبيهات الجلسات/المواعيد (NotificationHelper).
 * - إعادة جدولة النسخة الاحتياطية اليومية (AutomaticBackupManager).
 * - استعادة الإشعار الدائم للملاحظات (كان في notes.receiver.BootReceiver المُصدَّر
 *   exported=true؛ أُلغي ودُمج هنا في مستقبل واحد exported=false مع فحص action صريح).
 *
 * يستخدم نمط goAsync() الذي يسمح للـ BroadcastReceiver بتنفيذ عمل غير متزامن
 * حتى 10 ثوانٍ دون الحاجة إلى WorkManager.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val isBootLike = action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == ACTION_QUICKBOOT_POWERON ||
            action == ACTION_HTC_QUICKBOOT_POWERON
        // تغيّر الوقت/المنطقة الزمنية أو منح إذن المنبهات الدقيقة: مزامنة تفاضلية للتنبيهات
        // (تُعيد فقط ما تغيّر وقته) + إعادة ضبط منبّه النسخة اليومية ليبقى على 03:00 محليًا.
        val isTimeOrPermissionChange = action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED ||
            action == ACTION_EXACT_ALARM_PERMISSION_CHANGED
        if (!isBootLike && !isTimeOrPermissionChange) return

        if (isTimeOrPermissionChange) {
            val pending = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    NotificationHelper.synchronizeNotificationsOnAppStart(context)
                    AutomaticBackupManager.scheduleAlarmOnly(context)
                    KeepAliveScheduler.schedule(context)
                } catch (_: Exception) {
                } finally {
                    pending.finish()
                }
            }
            return
        }

        // الإشعار الدائم للملاحظات (اختياري من الإعدادات — إصلاح 15؛ يُتجاهل إن كان معطّلًا)
        runCatching {
            OngoingNotificationHelper.showOrUpdateNotification(context)
            OngoingNotificationHelper.scheduleDailyMidnightAlarm(context)
        }

        // استخدام goAsync() للسماح بتنفيذ العمل في الخلفية ضمن المهلة المسموحة
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                NotificationHelper.rescheduleAllNotifications(context)
                AutomaticBackupManager.scheduleAlarmOnly(context)
                KeepAliveScheduler.schedule(context)
                // الإقلاع/التحديث قد يأتي بعد تفويت نسخة الساعة 03:00 — تعويضها فورًا
                AutomaticBackupManager.catchUpIfMissed(context)
                // ضمان ظهور الإشعار الدائم بعد انتهاء إعادة الجدولة
                KeepAliveScheduler.ensureOngoingVisible(context)
            } catch (e: Exception) {
                // تجاهل الأخطاء — سيتم إعادة المحاولة عند فتح التطبيق
            } finally {
                pendingResult.finish()
            }
        }
    }

    private companion object {
        const val ACTION_QUICKBOOT_POWERON = "android.intent.action.QUICKBOOT_POWERON"
        const val ACTION_HTC_QUICKBOOT_POWERON = "com.htc.intent.action.QUICKBOOT_POWERON"
        const val ACTION_EXACT_ALARM_PERMISSION_CHANGED = "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED"
    }
}
