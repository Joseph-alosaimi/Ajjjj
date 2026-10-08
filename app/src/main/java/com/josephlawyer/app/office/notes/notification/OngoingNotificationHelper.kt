package com.josephlawyer.app.office.notes.notification

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.josephlawyer.app.R
import com.josephlawyer.app.office.notes.receiver.HideNotificationReceiver
import com.josephlawyer.app.office.notes.receiver.MidnightAlarmReceiver
import com.josephlawyer.app.office.notes.ui.quicknote.QuickNoteActivity
import com.josephlawyer.app.office.notes.util.DateUtils
import java.util.Calendar

object OngoingNotificationHelper {

    const val CHANNEL_ID = "ongoing_date_notes_channel"
    const val NOTIFICATION_ID = 1001
    const val ACTION_MIDNIGHT_UPDATE = "com.josephlawyer.app.office.notes.ACTION_MIDNIGHT_UPDATE"
    /** إجراء زر «إخفاء» — يُزيل الإشعار فقط دون تعطيل الميزة أو إلغاء منبّه منتصف الليل. */
    const val ACTION_HIDE_NOTIFICATION = "com.josephlawyer.app.office.notes.ACTION_HIDE_NOTIFICATION"

    private const val REQUEST_CODE_ADD_NOTE = 2001
    private const val REQUEST_CODE_OPEN_APP = 2002
    private const val REQUEST_CODE_CONTENT = 2003
    private const val REQUEST_CODE_MIDNIGHT_ALARM = 2004
    private const val REQUEST_CODE_OPEN_NOTES = 2005
    private const val REQUEST_CODE_HIDE_NOTIFICATION = 2006

    /** إصلاح 15: الإشعار الدائم اختياري من الإعدادات (الافتراضي: مفعّل). يُحفظ في SharedPreferences لقراءة متزامنة من المستقبِلات. */
    private const val PREFS_NAME = "ongoing_notes_notification"
    private const val KEY_ENABLED = "enabled"

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, true)

    /** تفعيل/تعطيل الإشعار الدائم؛ عند التعطيل يُزال الإشعار ويُلغى منبّه منتصف الليل فورًا. */
    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putBoolean(KEY_ENABLED, enabled).apply()
        if (enabled) {
            showOrUpdateNotification(context)
        } else {
            cancelNotification(context)
        }
    }

    /** إخفاء مرتبط بمفتاح الإعدادات: يعطّل الإشعار الدائم نفسه. */
    fun hideNotificationOnly(context: Context) {
        setEnabled(context, false)
    }

    /** إزالة الإشعار الدائم وإلغاء منبّه التحديث اليومي. */
    fun cancelNotification(context: Context) {
        try { NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID) } catch (_: Exception) {}
        try {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(context, MidnightAlarmReceiver::class.java).apply { action = ACTION_MIDNIGHT_UPDATE }
            val pendingIntent = PendingIntent.getBroadcast(
                context, REQUEST_CODE_MIDNIGHT_ALARM, intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            ) ?: return
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        } catch (_: Exception) {}
    }

    /**
     * Creates or updates the notification channel (Android 8.0+).
     */
    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = context.getString(R.string.ongoing_notification_channel_name)
            val descriptionText = context.getString(R.string.ongoing_notification_channel_desc)
            val importance = NotificationManager.IMPORTANCE_LOW

            val channel = NotificationChannel(CHANNEL_ID, name, importance).apply {
                description = descriptionText
                setShowBadge(false)
                enableLights(false)
                enableVibration(false)
            }

            val notificationManager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    /**
     * Posts or updates the ongoing notification using the fixed NOTIFICATION_ID.
     */
    fun showOrUpdateNotification(context: Context) {
        // إصلاح 15: لا يُعرض الإشعار إذا عطّله المستخدم من الإعدادات
        if (!isEnabled(context)) {
            cancelNotification(context)
            return
        }
        createNotificationChannel(context)

        // Permission check for Android 13+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                return
            }
        }

        val gregorianDate = DateUtils.getGregorianCompact(context = context)
        val hijriDate = DateUtils.getHijriCompact(context = context)
        // === استبدال كلمة "اليوم" باسم اليوم الفعلي (السبت، الأحد، الإثنين، ...) ===
        // كان الشريط يعرض النص الثابت "اليوم"، والآن يعرض اسم يوم الأسبوع الحالي بالعربية
        // عبر DateUtils.getDayName()، ويتحدّث تلقائيًا مع منبّه منتصف الليل كباقي التاريخ.
        // يبقى النص القديم "اليوم" كخيار احتياطي فقط إن تعذّر تحديد اسم اليوم لأي سبب.
        val todayLabel = DateUtils.getDayName(context = context).ifBlank {
            context.getString(R.string.ongoing_notification_today_label)
        }

        // Intent for «إضافة ملاحظة» (Quick Note Dialog Activity)
        val addNoteIntent = Intent(context, QuickNoteActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
        }
        val addNotePendingIntent = PendingIntent.getActivity(
            context,
            REQUEST_CODE_ADD_NOTE,
            addNoteIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // === زر «فتح التطبيق»: يفتح التطبيق الرئيسي بالكامل (وليس نافذة الملاحظات فقط) ===
        // الإشعار الدائم مرتبط بالتطبيق كاملاً، فزر «فتح التطبيق» يفتح نشاط التطبيق
        // الرئيسي (com.josephlawyer.app.MainActivity) وليس نشاط الملاحظات المنفصل.
        val openAppIntent = Intent(context, com.josephlawyer.app.MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            context,
            REQUEST_CODE_OPEN_APP,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val openNotesIntent = Intent(context, com.josephlawyer.app.MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("open_notes", true)
        }
        val openNotesPendingIntent = PendingIntent.getActivity(
            context,
            REQUEST_CODE_OPEN_NOTES,
            openNotesIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // === زر «إخفاء الإشعار»: مرتبط بمفتاح الإشعار الدائم في الإعدادات ===
        val hideNotificationIntent = Intent(context, HideNotificationReceiver::class.java).apply {
            action = ACTION_HIDE_NOTIFICATION
        }
        val hideNotificationPendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_HIDE_NOTIFICATION,
            hideNotificationIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dateLine = "$todayLabel: $hijriDate | $gregorianDate"

        // === إصلاح التفاف التسميات في الشريط المطوي ===
        // العرض المطوي (Collapsed) يستعمل ongoing_notification.xml المضغوط (خط 9sp + هوامش 1dp)،
        // والعرض الموسّع يستعمل ongoing_notification_expanded.xml (خط 10sp مريح للقراءة).
        // كلا التخطيطين يفرض سطرًا واحدًا (singleLine + maxLines=1 + ellipsize=end)،
        // فيبقى كل زر — ملاحظة سريعة، فتح الملاحظات، فتح التطبيق، إخفاء الإشعار — في سطر واحد دائمًا.
        fun populateActionsView(actionsView: RemoteViews) {
            actionsView.setTextViewText(R.id.ongoing_notification_date, dateLine)
            actionsView.setTextViewText(R.id.ongoing_action_quick_note, context.getString(R.string.notification_action_add_note))
            actionsView.setTextViewText(R.id.ongoing_action_open_notes, context.getString(R.string.notification_action_open_notes))
            actionsView.setTextViewText(R.id.ongoing_action_open_app, context.getString(R.string.notification_action_open_app))
            actionsView.setTextViewText(R.id.ongoing_action_hide, context.getString(R.string.notification_action_hide))
            actionsView.setOnClickPendingIntent(R.id.ongoing_action_quick_note, addNotePendingIntent)
            actionsView.setOnClickPendingIntent(R.id.ongoing_action_open_notes, openNotesPendingIntent)
            actionsView.setOnClickPendingIntent(R.id.ongoing_action_open_app, openAppPendingIntent)
            actionsView.setOnClickPendingIntent(R.id.ongoing_action_hide, hideNotificationPendingIntent)
        }

        val collapsedView = RemoteViews(context.packageName, R.layout.ongoing_notification).apply {
            populateActionsView(this)
        }
        val expandedView = RemoteViews(context.packageName, R.layout.ongoing_notification_expanded).apply {
            populateActionsView(this)
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_silhouette)
            .setContentTitle("")
            .setContentText(dateLine)
            .setCustomContentView(collapsedView)
            .setCustomBigContentView(expandedView)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(addNotePendingIntent)
            // إن أزاله المستخدم بالسحب/المسح الجماعي (ممكن على أندرويد 14+) يُعاد إظهاره فورًا
            .setDeleteIntent(com.josephlawyer.app.core.util.KeepAliveScheduler.repostPendingIntent(context))
            .build()
            .apply { flags = flags or android.app.Notification.FLAG_NO_CLEAR or android.app.Notification.FLAG_ONGOING_EVENT }

        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Handled if permission revoked
        }

        // Schedule next midnight alarm to auto-update dates at 00:00
        scheduleDailyMidnightAlarm(context)
    }

    /**
     * Schedules an alarm to wake up and refresh the notification at midnight.
     */
    fun scheduleDailyMidnightAlarm(context: Context) {
        if (!isEnabled(context)) return
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, MidnightAlarmReceiver::class.java).apply {
            action = ACTION_MIDNIGHT_UPDATE
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_MIDNIGHT_ALARM,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val calendar = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 5)
            set(Calendar.MILLISECOND, 0)
        }

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC,
                    calendar.timeInMillis,
                    pendingIntent
                )
            } else {
                alarmManager.set(
                    AlarmManager.RTC,
                    calendar.timeInMillis,
                    pendingIntent
                )
            }
        } catch (_: Exception) {
            try {
                alarmManager.set(
                    AlarmManager.RTC,
                    calendar.timeInMillis,
                    pendingIntent
                )
            } catch (_: Exception) {}
        }
    }
}
