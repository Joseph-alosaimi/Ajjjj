package com.josephlawyer.app.office.viewmodel

import android.app.Application
import com.josephlawyer.app.core.data.Alert
import com.josephlawyer.app.core.data.Repository
import com.josephlawyer.app.core.data.Session
import com.josephlawyer.app.core.util.NotificationHelper
import com.josephlawyer.app.core.util.formatCaseNumber

/**
 * عمليات كتابة الجلسات (حفظ/حذف) مع كامل منطق التنبيهات المرتبطة بها.
 *
 * === تجزئة AppViewModel ===
 * المنطق هنا منقول حرفيًا من [AppViewModel] بلا أي تغيير سلوكي؛ [AppViewModel]
 * يحتفظ بدوال بنفس الأسماء والتواقيع تُفوّض إلى هذه الفئة، فلا تتأثر أي شاشة.
 */
internal class SessionWriteOps(
    private val repo: Repository,
    private val app: Application,
    private val drafts: FormDrafts,
    private val toast: (String) -> Unit,
    private val noteDataChanged: suspend () -> Unit,
    private val invalidateSuggestions: () -> Unit,
) {
        suspend fun saveSession(s: Session) {
        val oldSession = repo.sessionDao.byIdOnce(s.id)

        // === حذف التنبيهات القديمة المرتبطة بالجلسة (تاريخ الجلسة + الجلسة القادمة) ===
        if (oldSession != null) {
            if (oldSession.date > 0L) {
                val oldSessionAlert = repo.alertDao.getByCaseAndDate(oldSession.caseId, oldSession.date, "جلسة")
                if (oldSessionAlert != null) {
                    NotificationHelper.cancelAlertNotification(app, oldSessionAlert.id)
                    repo.alertDao.delete(oldSessionAlert)
                }
            }
            if (oldSession.nextDate > 0L) {
                val oldNextAlert = repo.alertDao.getByCaseAndDate(oldSession.caseId, oldSession.nextDate, "جلسة قادمة")
                if (oldNextAlert != null) {
                    NotificationHelper.cancelAlertNotification(app, oldNextAlert.id)
                    repo.alertDao.delete(oldNextAlert)
                }
            }
        }

        // upsert: تعديل الجلسة في مكانها دون REPLACE (الذي يحذف ثم يُدرج ويُشغّل قيود FK)
        val sessionId = repo.sessionDao.upsert(s)
        val savedSession = s.copy(id = sessionId)
        val case = repo.caseDao.byIdOnce(s.caseId)
        val caseTitle = case?.let { "${formatCaseNumber(it.caseNumber, it.caseYear)} - ${it.title}" } ?: ""

        // بداية اليوم الحالي (منتصف الليل) — يُستخدم للتحقق من أن التاريخ ليس في الماضي
        val cal = java.util.Calendar.getInstance()
        cal.set(java.util.Calendar.HOUR_OF_DAY, 0)
        cal.set(java.util.Calendar.MINUTE, 0)
        cal.set(java.util.Calendar.SECOND, 0)
        cal.set(java.util.Calendar.MILLISECOND, 0)
        val startOfToday = cal.timeInMillis

        // === تطبيع التواريخ إلى بداية اليوم (منتصف الليل) لمقارنة دقيقة بين تاريخ الجلسة وتاريخ الجلسة القادمة ===
        fun normalizeToDay(millis: Long): Long {
            if (millis <= 0L) return 0L
            val c = java.util.Calendar.getInstance()
            c.timeInMillis = millis
            c.set(java.util.Calendar.HOUR_OF_DAY, 0)
            c.set(java.util.Calendar.MINUTE, 0)
            c.set(java.util.Calendar.SECOND, 0)
            c.set(java.util.Calendar.MILLISECOND, 0)
            return c.timeInMillis
        }

        val sameDate = savedSession.date > 0L && savedSession.nextDate > 0L &&
            normalizeToDay(savedSession.date) == normalizeToDay(savedSession.nextDate)

        // === وصف التنبيهات التلقائية للجلسات ===
        // تنبيه تاريخ الجلسة: الوصف هو الغرض من الجلسة (وليس رقم القضية وموضوعها).
        // تنبيه تاريخ الجلسة القادمة: الوصف هو قرار المحكمة.
        // عند خلو الحقل يُستخدم عنوان القضية كبديل حتى لا يظهر التنبيه بلا وصف.
        val sessionAlertDescription = savedSession.purpose.trim().ifBlank { caseTitle }
        val nextAlertDescription = savedSession.decision.trim().ifBlank { caseTitle }

        if (!savedSession.done) {
            // === الجلسة غير منعقدة (لم تتم بعد) ===
            // تنبيه لتاريخ الجلسة نفسها إذا كان مستقبليًا أو في نفس اليوم،
            // إلا إذا كان تاريخ الجلسة القادمة مطابقًا لتاريخ الجلسة — عندها يُكتفى بتنبيه الجلسة القادمة فقط
            if (savedSession.date > 0L && savedSession.date >= startOfToday && !sameDate) {
                val sessionAlertId = repo.alertDao.insert(Alert(title = "جلسة", description = sessionAlertDescription, date = savedSession.date, caseId = savedSession.caseId, type = "جلسة"))
                val savedSessionAlert = Alert(id = sessionAlertId, title = "جلسة", description = sessionAlertDescription, date = savedSession.date, caseId = savedSession.caseId, type = "جلسة")
                NotificationHelper.scheduleAlertNotification(app, savedSessionAlert)
            }

            // تنبيه لتاريخ الجلسة القادمة إذا كان مستقبليًا أو في نفس اليوم
            if (savedSession.nextDate > 0L && savedSession.nextDate >= startOfToday) {
                val nextAlertId = repo.alertDao.insert(Alert(title = "جلسة قادمة", description = nextAlertDescription, date = savedSession.nextDate, caseId = savedSession.caseId, type = "جلسة"))
                val savedNextAlert = Alert(id = nextAlertId, title = "جلسة قادمة", description = nextAlertDescription, date = savedSession.nextDate, caseId = savedSession.caseId, type = "جلسة")
                NotificationHelper.scheduleAlertNotification(app, savedNextAlert)
            }
        } else {
            // === الجلسة منعقدة (تمت) ===
            // لا يُنشأ تنبيه لتاريخ الجلسة نفسها أبدًا
            // يُنشأ تنبيه لتاريخ الجلسة القادمة دائمًا إذا كان مستقبليًا أو في نفس اليوم
            if (savedSession.nextDate > 0L && savedSession.nextDate >= startOfToday) {
                val nextAlertId = repo.alertDao.insert(Alert(title = "جلسة قادمة", description = nextAlertDescription, date = savedSession.nextDate, caseId = savedSession.caseId, type = "جلسة"))
                val savedNextAlert = Alert(id = nextAlertId, title = "جلسة قادمة", description = nextAlertDescription, date = savedSession.nextDate, caseId = savedSession.caseId, type = "جلسة")
                NotificationHelper.scheduleAlertNotification(app, savedNextAlert)
            }
        }

        drafts.sessionDraft.clear()
        invalidateSuggestions()
        noteDataChanged()
        toast("تم حفظ الجلسة")
    }

    suspend fun deleteSession(s: Session) {
        // حذف تنبيه تاريخ الجلسة نفسها
        if (s.date > 0L) {
            val sessionAlert = repo.alertDao.getByCaseAndDate(s.caseId, s.date, "جلسة")
            if (sessionAlert != null) {
                NotificationHelper.cancelAlertNotification(app, sessionAlert.id)
                repo.alertDao.delete(sessionAlert)
            }
        }

        // حذف التنبيه المرتبط بتاريخ الجلسة القادمة
        if (s.nextDate > 0L) {
            val alert = repo.alertDao.getByCaseAndDate(s.caseId, s.nextDate, "جلسة قادمة")
            if (alert != null) {
                NotificationHelper.cancelAlertNotification(app, alert.id)
                repo.alertDao.delete(alert)
            }
        }

        repo.sessionDao.delete(s)
        invalidateSuggestions()
        toast("تم حذف الجلسة")
    }

}
