package com.josephlawyer.app.core.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * NotificationReceiver - مستقبل الإشعارات
 *
 * يستقبل البث المرسل من AlarmManager عند الوقت المحدد للتنبيه.
 * المصدر الوحيد للإشعارات هو جدول alerts في قاعدة البيانات.
 *
 * ملاحظة: لا يتم تحديث حالة التنبيه تلقائيًا إلى "منجز" عند عرض الإشعار.
 * يترك الأمر للمستخدم ليقرر متى يُعلّم التنبيه كمنجز يدويًا.
 */
class NotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(NotificationHelper.EXTRA_TITLE) ?: "تنبيه"
        val message = intent.getStringExtra(NotificationHelper.EXTRA_MESSAGE) ?: ""
        val caseId = intent.getLongExtra(NotificationHelper.EXTRA_CASE_ID, 0L)

        when (intent.action) {
            NotificationHelper.ACTION_ALERT -> {
                val alertId = intent.getLongExtra(NotificationHelper.EXTRA_ALERT_ID, 0L)
                if (alertId > 0L) {
                    val notifyTime = intent.getLongExtra(NotificationHelper.EXTRA_NOTIFY_TIME, 0L)
                    val isAdvance = intent.getBooleanExtra(NotificationHelper.EXTRA_IS_ADVANCE, false)
                    NotificationHelper.showNotification(
                        context = context,
                        id = alertId.toInt() + 10000,
                        title = title,
                        message = message,
                        channelId = NotificationHelper.CHANNEL_ALERTS,
                        caseId = caseId
                    )
                    // تسجيل عرض الإشعار الرئيسي حتى لا يُعاد عرضه كـ«فائت» بعد إعادة التشغيل
                    if (!isAdvance && notifyTime > 0L) {
                        runCatching { NotificationHelper.markDelivered(context, alertId, notifyTime) }
                    }
                }
            }
        }
    }
}
