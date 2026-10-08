package com.josephlawyer.app.office.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.josephlawyer.app.core.data.Alert
import com.josephlawyer.app.core.data.Execution
import com.josephlawyer.app.core.data.Judgment
import com.josephlawyer.app.core.data.LawyerSettings
import com.josephlawyer.app.core.di.AppContainer
import com.josephlawyer.app.core.util.NotificationHelper
import com.josephlawyer.app.core.util.formatCaseNumber
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * ViewModel متخصص بعمليات الأحكام (Judgments) والتنفيذات (Executions).
 * يفصل منطق الأحكام عن [AppViewModel] لتسهيل الصيانة وتقليل حجم إعادة التجميع.
 */
class JudgmentsViewModel(app: Application) : AndroidViewModel(app) {

    private val app: Application get() = getApplication()
    private val repo = AppContainer.get(app).officeRepository

    val judgmentDraft = JudgmentFormState()
    val executionDraft = ExecutionFormState()

    fun clearDraftJudgment() = judgmentDraft.clear()
    fun clearDraftExecution() = executionDraft.clear()

    val judgments: StateFlow<List<Judgment>> = repo.judgmentDao.all()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val executions: StateFlow<List<Execution>> = repo.executionDao.all()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun judgmentsByCase(caseId: Long): Flow<List<Judgment>> = repo.judgmentDao.byCase(caseId)
    fun executionsByCase(caseId: Long): Flow<List<Execution>> = repo.executionDao.byCase(caseId)

    suspend fun judgmentsFor(caseId: Long) = repo.judgmentDao.byCaseOnce(caseId)
    suspend fun executionsFor(caseId: Long) = repo.executionDao.byCaseOnce(caseId)

    private suspend fun noteDataChanged() {
        LawyerSettings.markDataChanged(app)
    }

    fun saveJudgment(j: Judgment) = viewModelScope.launch {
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
        SharedState.invalidateSuggestionCache()
        SharedState.toast("تم حفظ الحكم")
    }

    fun deleteJudgment(j: Judgment) = viewModelScope.launch {
        // حذف كل تنبيهات موعد الاستئناف المرتبطة بالحكم قبل حذف الحكم نفسه
        if (j.appealDeadline > 0L) {
            repo.alertDao.byCaseOnce(j.caseId)
                .filter { it.title == "موعد استئناف الحكم" && it.date == j.appealDeadline }
                .forEach { alert ->
                    NotificationHelper.cancelAlertNotification(app, alert.id)
                    repo.alertDao.delete(alert)
                }
        }
        repo.judgmentDao.delete(j)
        SharedState.invalidateSuggestionCache()
        SharedState.toast("تم حذف الحكم والتنبيه المرتبط به")
    }

    fun saveExecution(e: Execution) = viewModelScope.launch {
        repo.executionDao.upsert(e)
        SharedState.toast("تم حفظ التنفيذ")
    }

    fun deleteExecution(e: Execution) = viewModelScope.launch {
        repo.executionDao.delete(e)
        SharedState.toast("تم الحذف")
    }
}