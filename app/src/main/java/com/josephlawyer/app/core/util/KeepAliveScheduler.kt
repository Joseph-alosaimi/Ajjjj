package com.josephlawyer.app.core.util

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import com.josephlawyer.app.office.notes.notification.OngoingNotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * مراقب دوري خفيف (كل ربع ساعة تقريبًا، دون إيقاظ الجهاز) يضمن دون فتح التطبيق:
 * 1. إعادة إظهار الإشعار الدائم إن اختفى لأي سبب (مسح جماعي، تنظيف النظام، تحديث...).
 * 2. بقاء منبّه النسخة الاحتياطية اليومية (03:00) مجدولًا، وتعويض نسخة اليوم فورًا إن فاتت.
 * 3. بقاء منبّه منتصف الليل لتحديث تاريخ الإشعار الدائم.
 *
 * كما يستقبل [ACTION_REPOST_ONGOING] من deleteIntent للإشعار الدائم: إذا أزاله المستخدم
 * بالسحب (ممكن على أندرويد 14+) يُعاد إظهاره فورًا ما دام الإشعار مفعّلًا في الإعدادات.
 */
object KeepAliveScheduler {
    const val ACTION_WATCHDOG = "com.josephlawyer.app.KEEP_ALIVE_WATCHDOG"
    const val ACTION_REPOST_ONGOING = "com.josephlawyer.app.REPOST_ONGOING_NOTIFICATION"
    private const val REQUEST_CODE_WATCHDOG = 31420
    const val REQUEST_CODE_REPOST = 31421

    fun schedule(context: Context) {
        try {
            val appContext = context.applicationContext
            val intent = Intent(appContext, KeepAliveReceiver::class.java).setAction(ACTION_WATCHDOG)
            val pending = PendingIntent.getBroadcast(
                appContext,
                REQUEST_CODE_WATCHDOG,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val manager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            manager.setInexactRepeating(
                AlarmManager.ELAPSED_REALTIME,
                SystemClock.elapsedRealtime() + AlarmManager.INTERVAL_FIFTEEN_MINUTES,
                AlarmManager.INTERVAL_FIFTEEN_MINUTES,
                pending,
            )
        } catch (_: Exception) {
        }
    }

    /** PendingIntent يُستخدم كـ deleteIntent للإشعار الدائم. */
    fun repostPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, KeepAliveReceiver::class.java).setAction(ACTION_REPOST_ONGOING)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_REPOST,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /** هل الإشعار الدائم ظاهر حاليًا في شريط الإشعارات؟ */
    fun isOngoingVisible(context: Context): Boolean = try {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.activeNotifications.any { it.id == OngoingNotificationHelper.NOTIFICATION_ID }
    } catch (_: Exception) {
        false
    }

    /** يعيد إظهار الإشعار الدائم إن كان مفعّلًا وغير ظاهر. */
    fun ensureOngoingVisible(context: Context) {
        runCatching {
            if (OngoingNotificationHelper.isEnabled(context) && !isOngoingVisible(context)) {
                OngoingNotificationHelper.showOrUpdateNotification(context)
            }
            OngoingNotificationHelper.scheduleDailyMidnightAlarm(context)
        }
    }
}

class KeepAliveReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        when (intent.action) {
            KeepAliveScheduler.ACTION_REPOST_ONGOING -> {
                runCatching {
                    if (OngoingNotificationHelper.isEnabled(appContext)) {
                        OngoingNotificationHelper.showOrUpdateNotification(appContext)
                    }
                }
            }
            KeepAliveScheduler.ACTION_WATCHDOG -> {
                KeepAliveScheduler.ensureOngoingVisible(appContext)
                AutomaticBackupManager.scheduleAlarmOnly(appContext)
                val result = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        AutomaticBackupManager.catchUpIfMissed(appContext)
                    } catch (_: Exception) {
                    } finally {
                        result.finish()
                    }
                }
            }
        }
    }
}
