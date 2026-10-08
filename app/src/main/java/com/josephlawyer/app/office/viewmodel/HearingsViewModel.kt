package com.josephlawyer.app.office.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.josephlawyer.app.core.data.AdminTask
import com.josephlawyer.app.core.data.Attachment
import com.josephlawyer.app.core.data.CaseEntity
import com.josephlawyer.app.core.data.Client
import com.josephlawyer.app.core.data.LawyerSettings
import com.josephlawyer.app.core.data.Session
import com.josephlawyer.app.core.di.AppContainer
import com.josephlawyer.app.core.util.AppClock
import com.josephlawyer.app.core.util.NotificationHelper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * ViewModel متخصص بعمليات الجلسات (Hearings/Sessions) والأجندة.
 * يفصل منطق الجلسات عن [AppViewModel]، ويشمل الفلترة، التقسيم، الحفظ،
 * والحذف مع تنظيف التنبيهات المرتبطة.
 */
class HearingsViewModel(app: Application) : AndroidViewModel(app) {

    private val app: Application get() = getApplication()
    private val repo = AppContainer.get(app).officeRepository

    val sessionDraft = SessionFormState()
    fun clearDraftSession() = sessionDraft.clear()

    val sessions: StateFlow<List<Session>> = repo.sessionDao.all()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val cases: StateFlow<List<CaseEntity>> = repo.caseDao.all()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val clients: StateFlow<List<Client>> = repo.clientDao.all()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** فلتر الأجندة (الكل / قادمة / منتهية) */
    private val _agendaFilter = MutableStateFlow("الكل")
    private val _agendaPageLimit = MutableStateFlow(PAGE_SIZE)
    @Volatile private var lastAgendaCount = 0

    fun setAgendaFilter(f: String) {
        if (_agendaFilter.value != f) {
            _agendaFilter.value = f
            _agendaPageLimit.value = PAGE_SIZE
        }
    }

    fun loadMoreAgenda() {
        if (lastAgendaCount >= _agendaPageLimit.value) {
            _agendaPageLimit.value += PAGE_SIZE
        }
    }

    private fun startOfTodayMillis(): Long = AppClock.startOfDay(System.currentTimeMillis())

    val pagedAgendaSessions: Flow<List<Session>> =
        combine(_agendaFilter, _agendaPageLimit, repo.sessionDao.all()) { filter, limit, allSessions ->
            val now = startOfTodayMillis()
            allSessions.asSequence()
                .filter { session ->
                    when (filter) {
                        "قادمة" -> session.date >= now
                        "منتهية" -> session.date < now && session.date > 0L
                        else -> true
                    }
                }
                .sortedBy { if (it.date > 0L) it.date else Long.MAX_VALUE }
                .take(limit)
                .toList()
        }.onEach { lastAgendaCount = it.size }

    val agendaSessions: Flow<List<Session>> get() = pagedAgendaSessions

    fun attachmentsForSession(sessionId: Long): Flow<List<Attachment>> =
        repo.attachmentDao.bySession(sessionId)

    fun saveAttachment(a: Attachment) = viewModelScope.launch {
        repo.attachmentDao.insert(a)
        noteDataChanged()
        SharedState.toast("تم حفظ المرفق")
    }

    private suspend fun noteDataChanged() {
        LawyerSettings.markDataChanged(app)
    }

    fun sessionsByCase(caseId: Long): Flow<List<Session>> = repo.sessionDao.byCase(caseId)

    suspend fun sessionsFor(caseId: Long) = repo.sessionDao.byCaseOnce(caseId)

    suspend fun agendaSessionsForExport(filter: String): List<Session> {
        val all = repo.sessionDao.allOnce()
        val now = startOfTodayMillis()
        return when (filter) {
            "قادمة" -> all.filter { it.date >= now }
            "منتهية" -> all.filter { it.date < now && it.date > 0L }
            else -> all
        }.sortedBy { if (it.date > 0L) it.date else Long.MAX_VALUE }
    }

    fun saveSession(s: Session) = viewModelScope.launch {
        val oldSession = repo.sessionDao.byIdOnce(s.id)

        // حذف التنبيهات القديمة المرتبطة بالجلسة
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

        val sessionId = repo.sessionDao.insert(s)
        val savedSession = s.copy(id = sessionId)
        SharedState.invalidateSuggestionCache()
        SharedState.toast("تم حفظ الجلسة")
    }

    fun deleteSession(s: Session) = viewModelScope.launch {
        repo.sessionDao.delete(s)
        SharedState.invalidateSuggestionCache()
        SharedState.toast("تم حذف الجلسة")
    }

    /** اقتراحات موضوعات الجلسات */
    suspend fun purposeSuggestions(): List<String> =
        repo.sessionDao.distinctPurposes().map { it.trim() }
            .filter { it.isNotEmpty() }.distinct().sorted()

    /** اقتراحات قرارات الجلسات */
    suspend fun decisionSuggestions(): List<String> =
        repo.sessionDao.distinctDecisions().map { it.trim() }
            .filter { it.isNotEmpty() }.distinct().sorted()

    /** بحث مباشر على موضوعات الجلسات بالبادئة */
    suspend fun searchPurposes(prefix: String): List<String> =
        repo.sessionDao.searchPurposes(prefix).map { it.trim() }
            .filter { it.isNotEmpty() }.distinct().sorted()

    /** بحث مباشر على قرارات الجلسات بالبادئة */
    suspend fun searchDecisions(prefix: String): List<String> =
        repo.sessionDao.searchDecisions(prefix).map { it.trim() }
            .filter { it.isNotEmpty() }.distinct().sorted()

    companion object {
        private const val PAGE_SIZE = 20
    }
}