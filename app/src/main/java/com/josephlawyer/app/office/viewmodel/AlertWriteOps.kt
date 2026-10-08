package com.josephlawyer.app.office.viewmodel

import android.app.Application
import com.josephlawyer.app.core.data.Alert
import com.josephlawyer.app.core.data.Repository
import com.josephlawyer.app.core.util.AppClock
import com.josephlawyer.app.core.util.NotificationHelper

/**
 * عمليات كتابة التنبيهات وإعادة جدولة الإشعارات.
 * منقولة حرفيًا من [AppViewModel] ضمن تجزئة الملف، والسلوك كما هو تمامًا.
 */
internal class AlertWriteOps(
    private val repo: Repository,
    private val app: Application,
    private val toast: (String) -> Unit,
    private val noteDataChanged: suspend () -> Unit,
) {
        suspend fun saveAlertWithLinkedData(a: Alert, original: Alert) {
        if (original.adminTaskId != null) {
            val task = repo.adminTaskDao.byIdOnce(original.adminTaskId)
            if (task != null) repo.adminTaskDao.update(task.copy(title = a.title, description = a.description, dueDate = a.date, caseId = a.caseId))
        } else if (original.type == "جلسة" && original.caseId != null) {
            val session = repo.sessionDao.allOnce().firstOrNull {
                it.caseId == original.caseId && (it.date == original.date || it.nextDate == original.date)
            }
            if (session != null) {
                repo.sessionDao.update(if (session.nextDate == original.date && (original.title.contains("قادمة") || session.date != original.date))
                    session.copy(nextDate = a.date, decision = a.description)
                else session.copy(date = a.date, purpose = a.description))
            }
        }
        saveAlert(a)
    }

        suspend fun saveAlert(a: Alert) {
        // إذا كان تعديلًا لتنبيه موجود، نُلغي إشعاره المجدول القديم أولاً
        // (مهم في حال تغيّر التاريخ أثناء التعديل)
        if (a.id != 0L) {
            NotificationHelper.cancelAlertNotification(app, a.id)
        }
        // === إصلاح: تنبيه بلا تاريخ محدد يأخذ تاريخ اليوم (يوم إضافته) بدل تاريخ 1970 ===
        // عند إنشاء تنبيه جديد دون اختيار تاريخ، تكون قيمة التاريخ 0 فتُعرض كتاريخ 1/1/1970.
        // نضبطها على بداية اليوم الحالي حتى يظهر التنبيه بتاريخ يوم إضافته.
        val normalized = if (a.date <= 0L) a.copy(date = AppClock.startOfDay(System.currentTimeMillis())) else a
        // upsert: تعديل التنبيه في مكانه دون REPLACE (الذي يحذف ثم يُدرج ويُشغّل قيود FK)
        val alertId = repo.alertDao.upsert(normalized)
        val savedAlert = normalized.copy(id = alertId)
        if (!savedAlert.done) {
            val (reminderHour, reminderMinute) = NotificationHelper.readReminderTime(app)
            val notifyTime = NotificationHelper.computeNotifyTime(savedAlert.date, reminderHour, reminderMinute)
            if (notifyTime > System.currentTimeMillis()) {
                NotificationHelper.scheduleAlertNotification(app, savedAlert)
            }
        }
        noteDataChanged()
        toast("تم حفظ التنبيه")
    }
    suspend fun toggleAlert(a: Alert) {
        val newDone = !a.done
        // تسجيل وقت الإنجاز عند التعليم كمنجز، وتصفيره عند إلغاء الإنجاز
        val completedAt = if (newDone) System.currentTimeMillis() else 0L
        repo.alertDao.update(a.copy(done = newDone, completedAt = completedAt))
        if (newDone) {
            // تم الإكمال — إلغاء الإشعار
            NotificationHelper.cancelAlertNotification(app, a.id)
        } else {
            // تم إلغاء الإكمال — إعادة جدولة الإشعار
            val (reminderHour, reminderMinute) = NotificationHelper.readReminderTime(app)
            val notifyTime = NotificationHelper.computeNotifyTime(a.date, reminderHour, reminderMinute)
            if (notifyTime > System.currentTimeMillis()) {
                NotificationHelper.scheduleAlertNotification(app, a.copy(done = false))
            }
        }
    }
    suspend fun deleteAlert(a: Alert) { repo.alertDao.delete(a); NotificationHelper.cancelAlertNotification(app, a.id); noteDataChanged(); toast("تم الحذف") }

    /**
     * إعادة جدولة جميع الإشعارات المستقبلية.
     * تُستدعى بعد تغيير وقت التذكير في الإعدادات لتحديث جميع الإشعارات المجدولة مسبقًا.
     * تستخدم NotificationHelper.rescheduleAllNotifications الموحدة.
     */
    suspend fun rescheduleAllNotifications() {
                try {
            NotificationHelper.rescheduleAllNotifications(app)
            toast("تم تحديث مواعيد التنبيهات")
        } catch (_: Exception) {
            toast("فشل تحديث التنبيهات")
        }
    }

    /**
     * إعادة جدولة صامتة (بدون رسالة) — تُستدعى عند عودة المستخدم من إعدادات النظام
     * بعد منح إذن المنبهات الدقيقة (أندرويد 14+)، لترقية المنبهات المجدولة سابقًا
     * بالمسار غير الدقيق إلى منبهات دقيقة تصل في وقتها المحدد تمامًا.
     */
    suspend fun rescheduleAllNotificationsSilently() {
        try {
            // صلاحية الدقة جزء من fingerprint؛ ستُعاد فقط المنبهات التي تحتاج ترقية.
            NotificationHelper.synchronizeNotificationsOnAppStart(app)
        } catch (_: Exception) {
            // تجاهل — ستُعاد المحاولة تفاضليًا عند التشغيل التالي
        }
    }

}
