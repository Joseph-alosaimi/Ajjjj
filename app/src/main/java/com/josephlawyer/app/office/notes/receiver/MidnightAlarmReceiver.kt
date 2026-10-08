package com.josephlawyer.app.office.notes.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.josephlawyer.app.office.notes.notification.OngoingNotificationHelper

class MidnightAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action == OngoingNotificationHelper.ACTION_MIDNIGHT_UPDATE ||
            action == Intent.ACTION_DATE_CHANGED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED
        ) {
            OngoingNotificationHelper.showOrUpdateNotification(context)
            OngoingNotificationHelper.scheduleDailyMidnightAlarm(context)
        }
    }
}
