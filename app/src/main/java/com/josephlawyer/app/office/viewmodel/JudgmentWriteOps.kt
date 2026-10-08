package com.josephlawyer.app.office.viewmodel

import android.app.Application
import com.josephlawyer.app.core.data.Alert
import com.josephlawyer.app.core.data.Execution
import com.josephlawyer.app.core.data.Judgment
import com.josephlawyer.app.core.data.Repository
import com.josephlawyer.app.core.util.NotificationHelper
import com.josephlawyer.app.core.util.formatCaseNumber

/**
 * عمليات كتابة الأحكام والتنفيذ مع تنبيهات مواعيد الاستئناف.
 * منقولة حرفيًا من [AppViewModel] ضمن تجزئة الملف، والسلوك كما هو تمامًا.
 */
internal class JudgmentWriteOps(
    private val repo: Repository,
    private val app: Application,
    private val toast: (String) -> Unit,
    private val invalidateSuggestions: () -> Unit,
) {
        suspend fun saveJudgment(j: Judgment) {
        val oldJudgment = repo.judgmentDao.byCaseOnce(j.caseId).find { it.id == j.id }

        // حذف التنبيه القديم المرتبط بالحكم إذا تغيّر موعد الاستئناف أو أصبح غير قابل للاستئناف
        if (oldJudgment != null && oldJudgment.appealable && oldJudgment.appealDeadline > 0L) {
            if (!j.appealable || j.appealDeadline != oldJudgment.appealDeadline) {
                val oldAlert = repo.alertDao.getByCaseAndDate(j.caseId, oldJudgment.appealDeadline, "موعد استئناف الحكم")
                if (oldAlert != null) {
                    NotificationHelper.cancelAlertNotification(app, oldAlert.id)
                    repo.alertDao.delete(oldAlert)
                }
            }
        }

        // upsert: تعديل الحكم في مكانه دون REPLACE (الذي يحذف ثم يُدرج ويُشغّل قيود FK)
        repo.judgmentDao.upsert(j)
        val now = System.currentTimeMillis()
        if (j.appealable && j.appealDeadline > now) {
            val existingAlert = repo.alertDao.getByCaseAndDate(j.caseId, j.appealDeadline, "موعد استئناف الحكم")
            if (existingAlert == null) {
                val case = repo.caseDao.byIdOnce(j.caseId)
                val caseTitleStr = case?.let { "${formatCaseNumber(it.caseNumber, it.caseYear)} - ${it.title}" } ?: "—"
                val alert = Alert(title = "موعد استئناف الحكم", description = caseTitleStr, date = j.appealDeadline, caseId = j.caseId, type = "حكم")
                val alertId = repo.alertDao.insert(alert)
                NotificationHelper.scheduleAlertNotification(app, alert.copy(id = alertId))
            }
        }
        invalidateSuggestions()
        toast("تم حفظ الحكم")
    }
    suspend fun deleteJudgment(j: Judgment) {
        // حذف كل تنبيهات موعد الاستئناف المرتبطة بالحكم قبل حذف الحكم نفسه؛
        // قد توجد أكثر من نسخة في قواعد قادمة من إصدارات قديمة.
        if (j.appealDeadline > 0L) {
            repo.alertDao.byCaseOnce(j.caseId)
                .filter { it.title == "موعد استئناف الحكم" && it.date == j.appealDeadline }
                .forEach { alert ->
                    NotificationHelper.cancelAlertNotification(app, alert.id)
                    repo.alertDao.delete(alert)
                }
        }
        repo.judgmentDao.delete(j)
        invalidateSuggestions()
        toast("تم حذف الحكم والتنبيه المرتبط به")
    }

        suspend fun saveExecution(e: Execution) { repo.executionDao.upsert(e); toast("تم حفظ التنفيذ") }
    suspend fun deleteExecution(e: Execution) { repo.executionDao.delete(e); toast("تم الحذف") }

}
