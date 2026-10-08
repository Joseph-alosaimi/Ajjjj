package com.josephlawyer.app.core.util

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.josephlawyer.app.R
import com.josephlawyer.app.core.data.Alert
import com.josephlawyer.app.core.data.AppDatabase
import com.josephlawyer.app.core.data.LawyerSettings
import java.security.MessageDigest
import java.util.Calendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * NotificationHelper - مساعد الإشعارات
 *
 * يدير جميع الإشعارات والتنبيهات في التطبيق.
 * المصدر الوحيد للإشعارات هو جدول alerts في قاعدة البيانات.
 * لا توجد إشعارات مباشرة منفصلة للجلسات — كل إشعار ينبع من تنبيه في DB.
 *
 * آلية العمل:
 * 1. عند إنشاء/تعديل/حذف تنبيه في DB، يتم جدولة/إلغاء الإشعار المقابل.
 * 2. عند إعادة تشغيل الجهاز أو تحديث التطبيق، تُعاد جدولة جميع التنبيهات غير المنجزة.
 * 3. عند عرض الإشعار، يُحدَّث حالة التنبيه إلى "منجز" تلقائياً.
 */
object NotificationHelper {
    const val CHANNEL_ALERTS = "alerts_channel"
    const val CHANNEL_GENERAL = "general_channel"
    const val NOTIFICATION_GROUP_KEY = "com.josephlawyer.app.NOTIFICATIONS_GROUP"
    const val SUMMARY_NOTIFICATION_ID = -1

    const val ACTION_ALERT = "com.josephlawyer.app.ALERT_NOTIFICATION"
    private const val LEGACY_ACTION_SESSION = "com.josephlawyer.app.SESSION_NOTIFICATION"

    const val EXTRA_ALERT_ID = "alert_id"
    const val EXTRA_TITLE = "title"
    const val EXTRA_MESSAGE = "message"
    const val EXTRA_CASE_ID = "case_id"
    const val EXTRA_NOTIFY_TIME = "notify_time"
    const val EXTRA_IS_ADVANCE = "is_advance"

    /**
     * === إصلاح تصادم requestCode ===
     * كانت الرموز القديمة (id + 10000 للإشعار الرئيسي و id + 20000 للمسبق) تتصادم عند
     * تجاوز المعرّفات 10000 (مثلًا مسبق التنبيه 1 = رئيسي التنبيه 10001 = 20001)، فيستبدل
     * أحدهما الآخر بصمت ويضيع إشعار. الرموز الجديدة في نطاق سالب منفصل لا يتصادم أبدًا
     * مع أي رمز آخر في التطبيق (النسخ الاحتياطي/الملاحظات تستخدم أرقامًا موجبة).
     */
    private fun mainRequestCode(alertId: Long): Int = (-(alertId * 2L) - 100_000L).toInt()
    private fun advanceRequestCode(alertId: Long): Int = (-(alertId * 2L) - 100_001L).toInt()

    /** سجل الإشعارات الرئيسية التي عُرضت فعلًا (id|notifyTime) — لتعويض ما فات أثناء إطفاء الجهاز دون تكرار. */
    private const val DELIVERED_KEY = "delivered_main"
    /** أقصى مدة لتعويض إشعار فائت بعد إعادة التشغيل (12 ساعة). */
    private const val MISSED_CATCH_UP_WINDOW_MS = 12L * 60L * 60L * 1000L

    /**
     * سجل مستقل عن قاعدة البيانات لمعرّفات المنبهات التي جرى جدولتها فعليًا.
     * وجوده مهم لأن مسح/استعادة قاعدة البيانات قد يزيل صف Alert قبل أن نتمكن من
     * معرفة requestCode الخاص بمنبهه، فيبقى PendingIntent يتلقى البث لاحقًا.
     */
    private const val SCHEDULED_ALERTS_PREFS = "scheduled_alerts_registry"
    private const val SCHEDULED_ALERT_IDS_KEY = "alert_ids"
    private const val SCHEDULED_ALERT_SPECS_KEY = "alert_specs"
    private const val MAX_ALERT_ID_KEY = "max_alert_id"
    private const val SCHEDULE_SCHEMA_KEY = "schedule_schema"
    private const val LEGACY_SWEEP_DONE_KEY = "legacy_sweep_done_v2"
    private const val CURRENT_SCHEDULE_SCHEMA = 3
    private const val LEGACY_SWEEP_FALLBACK_MAX_ID = 5_000L
    private const val LEGACY_SWEEP_HARD_LIMIT = 200_000L

    private fun schedulePrefs(context: Context) =
        context.getSharedPreferences(SCHEDULED_ALERTS_PREFS, Context.MODE_PRIVATE)

    private fun scheduledAlertIds(context: Context): Set<Long> =
        schedulePrefs(context).getStringSet(SCHEDULED_ALERT_IDS_KEY, emptySet())
            .orEmpty().mapNotNull(String::toLongOrNull).toSet()

    private fun scheduledAlertSpecs(context: Context): Map<Long, String> =
        schedulePrefs(context).getStringSet(SCHEDULED_ALERT_SPECS_KEY, emptySet())
            .orEmpty().mapNotNull { row ->
                val separator = row.indexOf('|')
                if (separator <= 0) null
                else row.substring(0, separator).toLongOrNull()?.let { it to row.substring(separator + 1) }
            }.toMap()

    @Synchronized
    private fun rememberScheduledAlert(context: Context, alertId: Long, fingerprint: String) {
        val prefs = schedulePrefs(context)
        val ids = prefs.getStringSet(SCHEDULED_ALERT_IDS_KEY, emptySet()).orEmpty().toMutableSet()
        ids += alertId.toString()
        val specs = prefs.getStringSet(SCHEDULED_ALERT_SPECS_KEY, emptySet()).orEmpty()
            .filterNot { it.startsWith("$alertId|") }.toMutableSet()
        specs += "$alertId|$fingerprint"
        prefs.edit()
            .putStringSet(SCHEDULED_ALERT_IDS_KEY, ids)
            .putStringSet(SCHEDULED_ALERT_SPECS_KEY, specs)
            .putLong(MAX_ALERT_ID_KEY, maxOf(prefs.getLong(MAX_ALERT_ID_KEY, 0L), alertId))
            .apply()
    }

    @Synchronized
    private fun forgetScheduledAlertId(context: Context, alertId: Long) {
        val prefs = schedulePrefs(context)
        val ids = prefs.getStringSet(SCHEDULED_ALERT_IDS_KEY, emptySet()).orEmpty().toMutableSet()
        ids -= alertId.toString()
        val specs = prefs.getStringSet(SCHEDULED_ALERT_SPECS_KEY, emptySet()).orEmpty()
            .filterNot { it.startsWith("$alertId|") }.toSet()
        prefs.edit()
            .putStringSet(SCHEDULED_ALERT_IDS_KEY, ids)
            .putStringSet(SCHEDULED_ALERT_SPECS_KEY, specs)
            .apply()
    }

    private fun clearScheduledAlerts(context: Context) {
        schedulePrefs(context).edit()
            .remove(SCHEDULED_ALERT_IDS_KEY)
            .remove(SCHEDULED_ALERT_SPECS_KEY)
            .apply()
    }

    @Synchronized
    fun markDelivered(context: Context, alertId: Long, notifyTime: Long) {
        val prefs = schedulePrefs(context)
        val cutoff = System.currentTimeMillis() - 3L * 24L * 60L * 60L * 1000L
        val set = prefs.getStringSet(DELIVERED_KEY, emptySet()).orEmpty()
            .filter { row -> (row.substringAfter('|').toLongOrNull() ?: 0L) >= cutoff }
            .toMutableSet()
        set += "$alertId|$notifyTime"
        prefs.edit().putStringSet(DELIVERED_KEY, set).apply()
    }

    private fun wasDelivered(context: Context, alertId: Long, notifyTime: Long): Boolean =
        schedulePrefs(context).getStringSet(DELIVERED_KEY, emptySet()).orEmpty()
            .contains("$alertId|$notifyTime")

    private fun markScheduleSchemaCurrent(context: Context) {
        schedulePrefs(context).edit().putInt(SCHEDULE_SCHEMA_KEY, CURRENT_SCHEDULE_SCHEMA).apply()
    }

    /** أيقونة كبيرة مشتركة (Bitmap) للأشعارات — تُفك تشفيرها مرة واحدة وتُخزّن */
    @Volatile
    private var cachedLargeIcon: Bitmap? = null

    /** الحصول على أيقونة لوجو التطبيق (شعار المكتب) كـ Bitmap لاستخدامها كأيقونة كبيرة في الإشعارات */
    private fun getLargeIcon(context: Context): Bitmap? {
        cachedLargeIcon?.let { return it }
        return try {
            BitmapFactory.decodeResource(context.resources, R.drawable.app_notification_large)
                ?.let { bmp ->
                    Bitmap.createScaledBitmap(bmp, 128, 128, true).also {
                        if (it !== bmp) bmp.recycle()
                        cachedLargeIcon = it
                    }
                }
        } catch (_: Exception) { null }
    }

    /**
     * التحقق مما إذا كانت إشعارات التطبيق مفعّلة من إعدادات النظام.
     * تُرجع false إذا عطّل المستخدم الإشعارات، فلا تظهر أي تنبيهات رغم جدولتها.
     */
    fun areNotificationsEnabled(context: Context): Boolean {
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    /**
     * فتح شاشة إعدادات إشعارات التطبيق مباشرةً ليُفعّلها المستخدم بضغطة واحدة.
     * في حال تعذّر فتح شاشة الإشعارات المخصصة، تُفتح شاشة معلومات التطبيق كبديل.
     */
    fun openNotificationSettings(context: Context) {
        try {
            val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
            } else {
                Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    .setData(android.net.Uri.parse("package:${context.packageName}"))
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (_: Exception) {
            try {
                val fallback = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    .setData(android.net.Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(fallback)
            } catch (_: Exception) {}
        }
    }

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val alertsChannel = NotificationChannel(
                CHANNEL_ALERTS,
                "التنبيهات والمواعيد",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "إشعارات التنبيهات والمواعيد المهمة والجلسات القضائية"
                enableVibration(true)
                enableLights(true)
            }
            manager.createNotificationChannel(alertsChannel)

            val generalChannel = NotificationChannel(
                CHANNEL_GENERAL,
                "إشعارات عامة",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "إشعارات عامة للتطبيق"
            }
            manager.createNotificationChannel(generalChannel)
        }
    }

    /**
     * حساب وقت التنبيه بناءً على تاريخ الحدث ووقت التذكير المحدد في الإعدادات.
     *
     * 1. يُطبّع تاريخ الحدث إلى منتصف الليل بالتوقيت المحلي.
     * 2. يضبط ساعة ودقيقة التذكير على نفس يوم الحدث.
     * 3. إذا كان وقت التذكير في الماضي (نفس اليوم)، يُرجع قيمة ≤ now.
     */
    fun computeNotifyTime(eventDate: Long, reminderHour: Int, reminderMinute: Int): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = eventDate
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        cal.set(Calendar.HOUR_OF_DAY, reminderHour)
        cal.set(Calendar.MINUTE, reminderMinute)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    /**
     * قراءة وقت التذكير من الإعدادات (suspend).
     */
    suspend fun readReminderTime(context: Context): Pair<Int, Int> {
        val hour = LawyerSettings.getReminderHourOnce(context)
        val minute = LawyerSettings.getReminderMinuteOnce(context)
        return Pair(hour, minute)
    }

    private data class SchedulePayload(
        val notifyTime: Long,
        val advanceTime: Long?,
        val title: String,
        val message: String,
        val caseId: Long,
        val fingerprint: String,
    )

    private fun sha256(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }

    private suspend fun buildSchedulePayload(
        context: Context,
        alert: Alert,
        reminderHour: Int,
        reminderMinute: Int,
        now: Long = System.currentTimeMillis(),
    ): SchedulePayload? {
        if (alert.date <= 0L || alert.done) return null
        val notifyTime = computeNotifyTime(alert.date, reminderHour, reminderMinute)
        if (notifyTime <= now) return null
        return buildPayloadFor(context, alert, notifyTime, now)
    }

    private suspend fun buildPayloadFor(
        context: Context,
        alert: Alert,
        notifyTime: Long,
        now: Long,
    ): SchedulePayload {

        val caseDetails = alert.caseId?.let { caseId ->
            val case = AppDatabase.get(context).caseDao().byIdOnce(caseId)
            val clientName = case?.clientId?.let { clientId ->
                AppDatabase.get(context).clientDao().byIdOnce(clientId)?.name
            }.orEmpty()
            when {
                case == null -> ""
                clientName.isNotBlank() -> "$clientName — ${case.title}"
                else -> case.title
            }
        }.orEmpty()
        val message = when {
            caseDetails.isNotBlank() -> caseDetails
            alert.description.isNotBlank() -> "${alert.title} — ${alert.description}"
            else -> alert.title
        }
        val title = alert.type.ifBlank { "تنبيه" }
        val advance = (notifyTime - 12L * 60L * 60L * 1000L).takeIf { it > now }
        val fingerprint = sha256(
            listOf(
                alert.id,
                notifyTime,
                advance ?: 0L,
                title,
                message,
                alert.caseId ?: 0L,
                canScheduleExactAlarms(context),
            ).joinToString("\u001F"),
        )
        return SchedulePayload(
            notifyTime = notifyTime,
            advanceTime = advance,
            title = title,
            message = message,
            caseId = alert.caseId ?: 0L,
            fingerprint = fingerprint,
        )
    }

    /**
     * التحقق من إمكانية جدولة منبهات دقيقة.
     *
     * - قبل أندرويد 12 (API 31): متاحة دائمًا دون إذن.
     * - أندرويد 12/13: إذن SCHEDULE_EXACT_ALARM ممنوح افتراضيًا (قابل للسحب من المستخدم).
     * - أندرويد 14+ (API 34): الإذن **مرفوض افتراضيًا** للتطبيقات المثبتة حديثًا،
     *   ويجب على المستخدم تفعيله يدويًا من إعدادات النظام.
     */
    fun canScheduleExactAlarms(context: Context): Boolean {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                alarmManager.canScheduleExactAlarms()
            } catch (_: Exception) {
                false
            }
        } else {
            true
        }
    }

    /**
     * فتح شاشة إعدادات "المنبهات والتذكيرات" ليمنح المستخدم إذن المنبهات الدقيقة
     * بضغطة واحدة (أندرويد 12+). عند التعذر تُفتح شاشة معلومات التطبيق كبديل.
     */
    fun openExactAlarmSettings(context: Context) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val intent = Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                    .setData(android.net.Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
            }
        } catch (_: Exception) {
            try {
                val fallback = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    .setData(android.net.Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(fallback)
            } catch (_: Exception) {}
        }
    }

    /**
     * جدولة منبه دقيق باستخدام setAlarmClock، مع مسار بديل آمن.
     *
     * === إصلاح انهيار أندرويد 14+ ===
     * setAlarmClock (وكل المنبهات الدقيقة) تتطلب إذن SCHEDULE_EXACT_ALARM على
     * أندرويد 12+ (API 31)، وهذا الإذن **مرفوض افتراضيًا** على أندرويد 14+ للتطبيقات
     * المثبتة حديثًا. الاستدعاء المباشر دون فحص كان يرمي SecurityException غير
     * مُلتقطة داخل viewModelScope فيتعطل التطبيق عند أي حفظ تنبيه/جلسة.
     *
     * آلية العمل الآن:
     * 1. إذا كان إذن المنبهات الدقيقة ممنوحًا ← setAlarmClock (دقيق، يوقظ الجهاز، يعمل في Doze).
     * 2. إذا كان مرفوضًا ← setAndAllowWhileIdle كمسار بديل (لا يتطلب أي إذن؛ قد
     *    يتأخر دقائق معدودة في وضع Doze لكنه يضمن وصول التنبيه دون انهيار).
     * 3. أي SecurityException (سباق سحب الإذن بين الفحص والاستدعاء) تُلتقط
     *    ويُعاد المحاولة بالمسار البديل غير الدقيق بدل تعطيل التطبيق.
     */
    private fun scheduleExactAlarm(context: Context, triggerAtMillis: Long, pendingIntent: PendingIntent): Boolean {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return try {
            if (canScheduleExactAlarms(context)) {
                val alarmClockInfo = AlarmManager.AlarmClockInfo(triggerAtMillis, null)
                alarmManager.setAlarmClock(alarmClockInfo, pendingIntent)
            } else {
                // الإذن مرفوض (الوضع الافتراضي على أندرويد 14+ للتثبيت الجديد):
                // منبه غير دقيق لا يتطلب إذنًا — أفضل من لا شيء ومن الانهيار.
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            }
            true
        } catch (e: SecurityException) {
            // سباق نادر: سُحب الإذن بين الفحص والاستدعاء — نلجأ للمسار البديل الآمن
            Log.w("NotificationHelper", "إذن المنبهات الدقيقة مرفوض، استخدام منبه غير دقيق", e)
            try {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                true
            } catch (e2: Exception) {
                Log.e("NotificationHelper", "تعذرت جدولة التنبيه نهائيًا", e2)
                false
            }
        }
    }

    /**
     * جدولة إشعار لتنبيه في قاعدة البيانات.
     * المصدر الوحيد للإشعارات — لا توجد إشعارات مباشرة منفصلة.
     */
    suspend fun scheduleAlertNotification(context: Context, alert: Alert) {
        val (reminderHour, reminderMinute) = readReminderTime(context)
        val payload = buildSchedulePayload(context, alert, reminderHour, reminderMinute)
        if (payload == null) {
            cancelAlertNotification(context, alert.id)
            return
        }
        schedulePayload(context, alert.id, payload)
    }

    private fun schedulePayload(context: Context, alertId: Long, payload: SchedulePayload) {
        val intent = Intent(context, NotificationReceiver::class.java).apply {
            action = ACTION_ALERT
            putExtra(EXTRA_ALERT_ID, alertId)
            putExtra(EXTRA_TITLE, payload.title)
            putExtra(EXTRA_MESSAGE, payload.message)
            putExtra(EXTRA_CASE_ID, payload.caseId)
            putExtra(EXTRA_NOTIFY_TIME, payload.notifyTime)
            putExtra(EXTRA_IS_ADVANCE, false)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            mainRequestCode(alertId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        var scheduled = scheduleExactAlarm(context, payload.notifyTime, pendingIntent)
        payload.advanceTime?.let { advanceTime ->
            val advanceIntent = Intent(intent)
                .putExtra(EXTRA_MESSAGE, "تذكير قبل 12 ساعة: ${payload.message}")
                .putExtra(EXTRA_IS_ADVANCE, true)
            val advancePendingIntent = PendingIntent.getBroadcast(
                context,
                advanceRequestCode(alertId),
                advanceIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            scheduled = scheduleExactAlarm(context, advanceTime, advancePendingIntent) || scheduled
        }
        if (scheduled) rememberScheduledAlert(context, alertId, payload.fingerprint)
    }

    private fun pendingIntentExists(context: Context, requestCode: Int): Boolean {
        val intent = Intent(context, NotificationReceiver::class.java).apply { action = ACTION_ALERT }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) != null
    }

    private fun payloadIsActuallyScheduled(context: Context, alertId: Long, payload: SchedulePayload): Boolean {
        val mainExists = pendingIntentExists(context, mainRequestCode(alertId))
        val advanceExists = payload.advanceTime == null ||
            pendingIntentExists(context, advanceRequestCode(alertId))
        return mainExists && advanceExists
    }

    private fun cancelAlarmPendingIntents(context: Context, alertId: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val flags = PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        val requestCodes = intArrayOf(
            alertId.toInt(), // صيغة قديمة للجلسات
            alertId.toInt() + 10000,
            alertId.toInt() + 20000,
            mainRequestCode(alertId),
            advanceRequestCode(alertId),
        )
        val actions = arrayOf<String?>(ACTION_ALERT, LEGACY_ACTION_SESSION, null)
        actions.forEach { pendingAction ->
            val intent = Intent(context, NotificationReceiver::class.java).apply { action = pendingAction }
            requestCodes.forEach { requestCode ->
                PendingIntent.getBroadcast(context, requestCode, intent, flags)?.let { pending ->
                    alarmManager.cancel(pending)
                    pending.cancel()
                }
            }
        }
    }

    /**
     * إلغاء إشعار تنبيه محدد.
     */
    fun cancelAlertNotification(context: Context, alertId: Long) {
        cancelAlarmPendingIntents(context, alertId)
        forgetScheduledAlertId(context, alertId)
        NotificationManagerCompat.from(context).cancel(alertId.toInt() + 10000)
    }

    private fun maxAllocatedAlertId(context: Context): Long {
        val sqliteMax = runCatching {
            AppDatabase.get(context).openHelper.readableDatabase
                .query("SELECT seq FROM sqlite_sequence WHERE name = 'alerts'")
                .use { cursor -> if (cursor.moveToFirst()) cursor.getLong(0) else 0L }
        }.getOrDefault(0L)
        return maxOf(sqliteMax, schedulePrefs(context).getLong(MAX_ALERT_ID_KEY, 0L))
    }

    /**
     * تنظيف انتقالي للمنبهات اليتيمة التي أنشأتها إصدارات قديمة قبل وجود سجل
     * alert_ids. على Android 14+ يوفر النظام cancelAll() تنظيفًا كاملًا؛ وعلى
     * الإصدارات الأقدم نفحص requestCode التاريخي حتى أعلى id معروف (مع حد أمان).
     */
    private fun sweepLegacyOrphanAlarms(context: Context) {
        val prefs = schedulePrefs(context)
        if (prefs.getBoolean(LEGACY_SWEEP_DONE_KEY, false)) return
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            alarmManager.cancelAll()
            // cancelAll يشمل منبه النسخة اليومية ومنبّهات الإشعار الدائم؛ نعيدها فورًا.
            AutomaticBackupManager.scheduleNext(context)
            runCatching {
                com.josephlawyer.app.office.notes.notification.OngoingNotificationHelper.scheduleDailyMidnightAlarm(context)
                KeepAliveScheduler.schedule(context)
            }
        } else {
            val upper = maxOf(maxAllocatedAlertId(context), LEGACY_SWEEP_FALLBACK_MAX_ID)
                .coerceAtMost(LEGACY_SWEEP_HARD_LIMIT)
            var id = 1L
            while (id <= upper) {
                cancelAlarmPendingIntents(context, id)
                id++
            }
        }
        prefs.edit().putBoolean(LEGACY_SWEEP_DONE_KEY, true).apply()
    }

    /**
     * إلغاء جميع الإشعارات المجدولة. includeLegacySweep ينظف كذلك المنبهات التي
     * فقدت صفوفها في إصدارات قديمة، ويُنفّذ مرة واحدة فقط لكل تثبيت.
     */
    suspend fun cancelAllAlarms(context: Context, includeLegacySweep: Boolean = true) =
        withContext(Dispatchers.IO) {
            if (includeLegacySweep) sweepLegacyOrphanAlarms(context)
            val dbIds = AppDatabase.get(context).alertDao().allOnce().map { it.id }
            val allIds = (dbIds + scheduledAlertIds(context) + scheduledAlertSpecs(context).keys).toSet()
            allIds.forEach { cancelAlarmPendingIntents(context, it) }
            clearScheduledAlerts(context)
            // === إصلاح اختفاء الإشعار الدائم ===
            // كان cancelAll() يمسح كل إشعارات التطبيق بما فيها الإشعار الدائم للملاحظات
            // (مع كل إعادة إقلاع/تحديث/استعادة). الآن تُمسح إشعارات التنبيهات فقط.
            val manager = NotificationManagerCompat.from(context)
            allIds.forEach { runCatching { manager.cancel(it.toInt() + 10000) } }
            runCatching { manager.cancel(SUMMARY_NOTIFICATION_ID) }
        }

    /**
     * عرض إشعار على الشاشة.
     */
    fun showNotification(
        context: Context,
        id: Int,
        title: String,
        message: String,
        channelId: String = CHANNEL_ALERTS,
        caseId: Long = 0L
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (NotificationManagerCompat.from(context).areNotificationsEnabled().not()) {
                Log.w("NotificationHelper", "إشعارات التطبيق غير مفعّلة")
                return
            }
        }
        // ضمان وجود القناة حتى لو لم يُفتح التطبيق بعد مسح بياناته/تثبيته (الإشعار من الخلفية)
        runCatching { createChannels(context) }

        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
            putExtra("open_case", caseId)
            // فتح قائمة التنبيهات مباشرةً عند النقر على الإشعار (بدل القائمة الرئيسية)
            putExtra("open_alerts", true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification_silhouette)
            .setLargeIcon(getLargeIcon(context))
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            // لون أيقونة/شارة الإشعار: أزرق داكن (لون هوية التطبيق) بدل الافتراضي
            .setColor(0xFF1A2B4A.toInt())
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setGroup(NOTIFICATION_GROUP_KEY)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(id, notification)
            showSummaryNotification(context, channelId)
        } catch (e: SecurityException) {
            Log.w("NotificationHelper", "تعذر إظهار الإشعار: إذن الإشعارات غير ممنوح", e)
        }
    }

    /**
     * إنشاء إشعار ملخص (Summary Notification) يجمّع جميع الإشعارات الفردية.
     */
    private fun showSummaryNotification(context: Context, channelId: String) {
        val summaryIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
            // فتح قائمة التنبيهات مباشرةً عند النقر على الإشعار المجمّع
            putExtra("open_alerts", true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val summaryPendingIntent = PendingIntent.getActivity(
            context,
            SUMMARY_NOTIFICATION_ID,
            summaryIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val summaryNotification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification_silhouette)
            .setLargeIcon(getLargeIcon(context))
            .setContentTitle("التنبيهات والمواعيد")
            .setContentText("لديك تنبيهات جديدة")
            .setStyle(NotificationCompat.InboxStyle()
                .setBigContentTitle("التنبيهات والمواعيد")
                .setSummaryText("تنبيهات ومواعيد"))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            // خلفية/لون أيقونة الإشعار المجمّع: أزرق داكن بدل البني/الأحمر الافتراضي
            .setColor(0xFF1A2B4A.toInt())
            .setAutoCancel(true)
            .setContentIntent(summaryPendingIntent)
            .setGroup(NOTIFICATION_GROUP_KEY)
            .setGroupSummary(true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(SUMMARY_NOTIFICATION_ID, summaryNotification)
        } catch (e: SecurityException) {
            Log.w("NotificationHelper", "تعذر إظهار إشعار الملخص", e)
        }
    }

    private fun startOfTodayMillis(): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    /**
     * إعادة كاملة: تستخدم فقط بعد Boot/Update/Restore أو تغيير وقت التذكير.
     */
    suspend fun rescheduleAllNotifications(context: Context) = withContext(Dispatchers.IO) {
        // التنبيهات التي كانت مجدولة قبل الإلغاء — لتعويض ما فات منها أثناء إطفاء الجهاز
        val previouslyScheduled = scheduledAlertIds(context) + scheduledAlertSpecs(context).keys
        cancelAllAlarms(context, includeLegacySweep = true)
        val now = System.currentTimeMillis()
        val (hour, minute) = readReminderTime(context)
        AppDatabase.get(context).alertDao().futureUndoneOnce(startOfTodayMillis() - 24L * 60L * 60L * 1000L)
            .forEach { alert ->
                val payload = buildSchedulePayload(context, alert, hour, minute, now)
                if (payload != null) {
                    schedulePayload(context, alert.id, payload)
                } else if (!alert.done && alert.date > 0L && alert.id in previouslyScheduled) {
                    // === تعويض إشعار فات موعده (الجهاز كان مطفأً وقت التنبيه) ===
                    val notifyTime = computeNotifyTime(alert.date, hour, minute)
                    if (notifyTime <= now && now - notifyTime <= MISSED_CATCH_UP_WINDOW_MS &&
                        !wasDelivered(context, alert.id, notifyTime)
                    ) {
                        val missed = buildPayloadFor(context, alert, notifyTime, now)
                        showNotification(
                            context = context,
                            id = alert.id.toInt() + 10000,
                            title = missed.title,
                            message = missed.message,
                            channelId = CHANNEL_ALERTS,
                            caseId = missed.caseId,
                        )
                        markDelivered(context, alert.id, notifyTime)
                    }
                }
            }
        markScheduleSchemaCurrent(context)
    }

    /**
     * مزامنة تفاضلية عند الفتح العادي للتطبيق:
     * - تلغي المعرفات التي لم تعد موجودة أو أصبحت منجزة/منقضية.
     * - تعيد فقط المنبه المفقود أو الذي تغير وقته/نصه/قضيته.
     * - لا تمس المنبهات الصحيحة القائمة.
     * أول تشغيل بعد ترقية مخطط الجدولة ينفذ إعادة كاملة مرة واحدة لتنظيف الإرث القديم.
     */
    suspend fun synchronizeNotificationsOnAppStart(context: Context) = withContext(Dispatchers.IO) {
        val prefs = schedulePrefs(context)
        if (prefs.getInt(SCHEDULE_SCHEMA_KEY, 0) != CURRENT_SCHEDULE_SCHEMA ||
            !prefs.getBoolean(LEGACY_SWEEP_DONE_KEY, false)
        ) {
            rescheduleAllNotifications(context)
            return@withContext
        }

        val now = System.currentTimeMillis()
        val (hour, minute) = readReminderTime(context)
        val desired = LinkedHashMap<Long, SchedulePayload>()
        AppDatabase.get(context).alertDao().futureUndoneOnce(startOfTodayMillis())
            .forEach { alert ->
                buildSchedulePayload(context, alert, hour, minute, now)?.let {
                    desired[alert.id] = it
                }
            }

        val registered = scheduledAlertIds(context) + scheduledAlertSpecs(context).keys
        (registered - desired.keys).forEach { staleId ->
            cancelAlertNotification(context, staleId)
        }

        val storedSpecs = scheduledAlertSpecs(context)
        desired.forEach { (id, payload) ->
            val unchanged = storedSpecs[id] == payload.fingerprint &&
                payloadIsActuallyScheduled(context, id, payload)
            if (!unchanged) {
                cancelAlertNotification(context, id)
                schedulePayload(context, id, payload)
            }
        }
        markScheduleSchemaCurrent(context)
    }
}
