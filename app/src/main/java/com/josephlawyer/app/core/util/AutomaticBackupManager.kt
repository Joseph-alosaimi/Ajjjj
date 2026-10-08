package com.josephlawyer.app.core.util

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.josephlawyer.app.core.data.LawyerSettings
import com.josephlawyer.app.core.data.Repository
import com.josephlawyer.app.office.viewmodel.AppViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** ينشئ نسخة JSON تلقائية يوميًا عند الساعة 03:00 فجرًا في Download/Lawyer/Backup. */
object AutomaticBackupManager {
    const val ACTION_AUTOMATIC_BACKUP = "com.josephlawyer.app.AUTOMATIC_BACKUP"
    private const val REQUEST_CODE = 31415

    /** رمز منبّه إعادة المحاولة بعد فشل نسخة يومية (يُنفَّذ بعد نصف ساعة من الفشل). */
    private const val RETRY_REQUEST_CODE = 31417

    /** مهلة إعادة المحاولة بعد فشل نسخة الساعة 03:00 (نصف ساعة). */
    private const val RETRY_DELAY_MS = 30L * 60L * 1000L

    /** بادئة اسم كل نسخة احتياطية تلقائية — مشتركة مع [FileManager.pruneAutomaticBackups] لمطابقة الملفات المطلوب تقليمها فقط. */
    private const val BACKUP_NAME_PREFIX = "أجندة_المحامي_نسخة_تلقائية_"

    /** العبارة الثابتة في أسماء النسخ التلقائية الجديدة ("2026-09-17م نسخة احتياطية تلقائية.json"). */
    private const val AUTO_BACKUP_NAME_MARKER = "م نسخة احتياطية تلقائية"

    /**
     * === إصلاح: تراكم لا نهائي لملفات النسخ الاحتياطي التلقائي اليومية ===
     * الحد الأقصى لعدد النسخ الاحتياطية التلقائية المحتفَظ بها في آنٍ واحد. بعد كل
     * نسخة جديدة ناجحة، تُحذف أي نسخة زائدة عن هذا الحد (الأقدم فالأقدم) عبر
     * [FileManager.pruneAutomaticBackups] — فلا يتراكم عدد الملفات في مجلد
     * Download/Lawyer العام إلى ما لا نهاية (كان يصل إلى ~365 ملفًا بعد سنة واحدة
     * من الاستخدام اليومي بدون هذا الحد).
     */
    private const val MAX_BACKUPS_TO_KEEP = 14

    fun scheduleNext(context: Context) {
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            runCatching { catchUpIfMissed(appContext) }
        }
        scheduleAlarmOnly(appContext)
    }

    /**
     * جدولة منبّه الساعة 03:00 القادم فقط (دون فحص التعويض). setAlarmClock يُطلق المستقبِل
     * حتى والتطبيق مغلق والجهاز في وضع Doze، ويُعاد ضبطه بعد كل تنفيذ وبعد الإقلاع والتحديث
     * وتغيّر المنطقة الزمنية، ومن المراقب الدوري [KeepAliveScheduler] كل ربع ساعة تقريبًا.
     */
    fun scheduleAlarmOnly(context: Context) {
        val appContext = context.applicationContext
        val now = Calendar.getInstance()
        val next = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 3)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= now.timeInMillis) add(Calendar.DAY_OF_YEAR, 1)
        }
        val intent = Intent(appContext, AutomaticBackupReceiver::class.java).setAction(ACTION_AUTOMATIC_BACKUP)
        val pending = PendingIntent.getBroadcast(appContext, REQUEST_CODE, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val manager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        // منبّه الساعة 03:00: setAlarmClock أكثر موثوقية مع Doze، ثم exact، ثم المسار غير الدقيق.
        try {
            val show = PendingIntent.getActivity(
                appContext,
                REQUEST_CODE + 1,
                appContext.packageManager.getLaunchIntentForPackage(appContext.packageName)
                    ?: Intent(appContext, com.josephlawyer.app.MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            manager.setAlarmClock(AlarmManager.AlarmClockInfo(next.timeInMillis, show), pending)
        } catch (_: Exception) {
            try {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()) {
                    manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.timeInMillis, pending)
                } else {
                    manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.timeInMillis, pending)
                }
            } catch (_: SecurityException) {
                try { manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.timeInMillis, pending) } catch (_: Exception) {}
            } catch (_: Exception) {
                try { manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.timeInMillis, pending) } catch (_: Exception) {}
            }
        }
    }

    /**
     * === إصلاح: نسخة يومية دون أخطاء ===
     * إن فشلت نسخة الساعة 03:00 لسبب عارض (التخزين مشغول/غير جاهز لحظة الإقلاع مثلًا)
     * تُعاد المحاولة تلقائيًا بعد نصف ساعة بدل انتظار اليوم التالي.
     */
    fun scheduleRetryAfterFailure(context: Context) {
        try {
            val appContext = context.applicationContext
            val intent = Intent(appContext, AutomaticBackupReceiver::class.java).setAction(ACTION_AUTOMATIC_BACKUP)
            val pending = PendingIntent.getBroadcast(
                appContext,
                RETRY_REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val manager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            manager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                System.currentTimeMillis() + RETRY_DELAY_MS,
                pending,
            )
        } catch (_: Exception) {
        }
    }

    /** إن فُوِّتت ساعة الثالثة (الجهاز كان مغلقًا/في وضع الخمول) تُنشأ النسخة فور عودة الجدولة. */
    suspend fun catchUpIfMissed(context: Context) {
        val todayAtThree = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 3)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        if (System.currentTimeMillis() < todayAtThree) return
        val lastAuto = LawyerSettings.getLastAutoBackupOnce(context)
        if (lastAuto < todayAtThree) {
            val ok = createBackup(context, force = true)
            if (!ok) scheduleRetryAfterFailure(context)
        }
    }

    /** إصلاح 11: إشعار فشل النسخ الاحتياطي التلقائي (بدل الفشل الصامت). */
    private const val FAILURE_NOTIFICATION_ID = 31416

    fun notifyBackupFailure(context: Context, reason: String) {
        try {
            NotificationHelper.createChannels(context)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                !androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled()
            ) return
            val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            val pending = launch?.let {
                PendingIntent.getActivity(context, FAILURE_NOTIFICATION_ID, it, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            }
            val message = context.getString(com.josephlawyer.app.R.string.auto_backup_failed_message, reason)
            val notification = androidx.core.app.NotificationCompat.Builder(context, NotificationHelper.CHANNEL_GENERAL)
                .setSmallIcon(com.josephlawyer.app.R.drawable.ic_notification_silhouette)
                .setContentTitle(context.getString(com.josephlawyer.app.R.string.auto_backup_failed_title))
                .setContentText(message)
                .setStyle(androidx.core.app.NotificationCompat.BigTextStyle().bigText(message))
                .setColor(0xFF1A2B4A.toInt())
                .setAutoCancel(true)
                .apply { if (pending != null) setContentIntent(pending) }
                .build()
            androidx.core.app.NotificationManagerCompat.from(context).notify(FAILURE_NOTIFICATION_ID, notification)
        } catch (_: Exception) {
        }
    }

    /** @return true عند نجاح الكتابة (أو عدم الحاجة لنسخة جديدة)، false عند فشل حفظ الملف. */
    suspend fun createBackup(context: Context, force: Boolean = false): Boolean = backupMutex.withLock {
        createBackupLocked(context, force)
    }

    /** يمنع تشغيل نسختين في الوقت نفسه (منبّه 03:00 + التعويض من المراقب/فتح التطبيق). */
    private val backupMutex = kotlinx.coroutines.sync.Mutex()

    private suspend fun createBackupLocked(context: Context, force: Boolean): Boolean {
        val lastAuto = LawyerSettings.getLastAutoBackupOnce(context)
        val lastChange = LawyerSettings.getLastDataChangeOnce(context)
        if (!force && lastAuto > 0L && lastChange <= lastAuto) return true
        val repo = com.josephlawyer.app.core.di.AppContainer.get(context).officeRepository
        // النسخة التلقائية تتضمن بيانات صفحات المكتب فقط (دون المكتبة والاختصارات
        // والأدوات والأونلاين)، وبصيغة JSON دون تضمين ملفات المرفقات لتفادي تراكم ملفات كبيرة.
        val office = com.josephlawyer.app.office.viewmodel.BackupFormat.collectOffice(context, repo)
        val json = com.josephlawyer.app.office.viewmodel.BackupFormat.prettyJson
            .encodeToString(com.josephlawyer.app.office.viewmodel.OfficeBackup.serializer(), office)
        // الاسم: "yyyy-MM-ddم نسخة احتياطية تلقائية.json" — التاريخ في البداية يجعل الترتيب
        // الأبجدي مطابقًا للترتيب الزمني، وهذا ما تعتمد عليه [FileManager.pruneAutomaticBackupsBySuffix].
        val written = FileManager.writeAutomaticBackupFile(
            context,
            com.josephlawyer.app.office.viewmodel.BackupFormat.automaticBackupFileName(),
            "application/json",
        ) { stream ->
            stream.write(json.toByteArray(Charsets.UTF_8))
        }
        // تنظيف النسخ الزائدة عن الحد الأقصى فقط بعد نجاح كتابة نسخة جديدة فعليًا —
        // لا داعي لأي محاولة تقليم إذا فشلت الكتابة (written == null) لأن عدد الملفات
        // الفعلي لم يتغيّر أصلًا في تلك الحالة.
        if (written != null) {
            FileManager.pruneAutomaticBackupsBySuffix(context, AUTO_BACKUP_NAME_MARKER, MAX_BACKUPS_TO_KEEP)
            LawyerSettings.saveAutoBackupTime(context, System.currentTimeMillis())
            return true
        }
        // إصلاح 11: لا نسجّل وقت نسخة لم تُكتب فعليًا، ونُبلغ المستخدم بسبب الفشل
        notifyBackupFailure(context, FileManager.lastWriteFailureMessage(context))
        return false
    }
}

class AutomaticBackupReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != AutomaticBackupManager.ACTION_AUTOMATIC_BACKUP) return
        val result = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val ok = AutomaticBackupManager.createBackup(context.applicationContext, force = true)
                // فشل عارض: إعادة المحاولة بعد نصف ساعة بدل انتظار اليوم التالي
                if (!ok) AutomaticBackupManager.scheduleRetryAfterFailure(context.applicationContext)
            } catch (e: Exception) {
                AutomaticBackupManager.scheduleRetryAfterFailure(context.applicationContext)
                // إصلاح 11: فشل غير متوقع (قاعدة البيانات/التسلسل) يُبلَّغ بإشعار بدل الصمت
                AutomaticBackupManager.notifyBackupFailure(context.applicationContext, e.javaClass.simpleName)
            } finally {
                AutomaticBackupManager.scheduleNext(context.applicationContext)
                result.finish()
            }
        }
    }
}
