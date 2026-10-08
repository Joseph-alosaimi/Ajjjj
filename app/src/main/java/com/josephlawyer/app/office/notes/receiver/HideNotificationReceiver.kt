package com.josephlawyer.app.office.notes.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.josephlawyer.app.office.notes.notification.OngoingNotificationHelper

/**
 * === زر «إخفاء الإشعار» في الإشعار الدائم ===
 * يربط بمفتاح الإشعار الدائم في الإعدادات: يُعطّل الميزة ويُزيل الإشعار ويلغي منبّه منتصف الليل.
 */
class HideNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == OngoingNotificationHelper.ACTION_HIDE_NOTIFICATION) {
            OngoingNotificationHelper.setEnabled(context, false)
        }
    }
}
