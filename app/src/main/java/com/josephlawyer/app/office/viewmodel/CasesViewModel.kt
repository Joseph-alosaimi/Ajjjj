package com.josephlawyer.app.office.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.josephlawyer.app.core.data.Attachment
import com.josephlawyer.app.core.data.CaseEntity
import com.josephlawyer.app.core.data.CaseStatusKey
import com.josephlawyer.app.core.data.Client
import com.josephlawyer.app.core.data.Session
import com.josephlawyer.app.core.data.LawyerSettings
import com.josephlawyer.app.core.data.OfficeFile
import com.josephlawyer.app.core.di.AppContainer
import com.josephlawyer.app.core.util.NotificationHelper
import com.josephlawyer.app.core.util.formatCaseNumber
import com.josephlawyer.app.core.util.matchesArabicSearch
import com.josephlawyer.app.core.util.toArabicNumerals
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * ViewModel متخصص بعمليات القضايا (Cases).
 * يفصل منطق القضايا عن [AppViewModel] لتسهيل الصيانة وتقليل حجم إعادة التجميع،
 * مع مشاركة [SharedState] (snackbar + ذاكرة الاقتراحات) مع باقي الـ ViewModels.
 */
class CasesViewModel(app: Application) : AndroidViewModel(app) {

    private val app: Application get() = getApplication()
    private val repo = AppContainer.get(app).officeRepository

    companion object {
        private const val PAGE_SIZE = 20
    }

    val caseDraft = CaseFormState()
    fun clearDraftCase() = caseDraft.clear()

    val cases: StateFlow<List<CaseEntity>> = repo.caseDao.all()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val clients: StateFlow<List<Client>> = repo.clientDao.all()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sessions: StateFlow<List<Session>> = repo.sessionDao.all()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _caseQuery = MutableStateFlow("")
    private val _caseStatusFilter = MutableStateFlow("الكل")
    private val _casePageLimit = MutableStateFlow(PAGE_SIZE)
    @Volatile private var lastCaseCount = 0

    fun setCaseQuery(q: String) {
        if (_caseQuery.value != q) {
            _caseQuery.value = q
            _casePageLimit.value = PAGE_SIZE
        }
    }

    fun setCaseStatusFilter(s: String) {
        if (_caseStatusFilter.value != s) {
            _caseStatusFilter.value = s
            _casePageLimit.value = PAGE_SIZE
        }
    }

    fun loadMoreCases() {
        if (lastCaseCount >= _casePageLimit.value) {
            _casePageLimit.value += PAGE_SIZE
        }
    }

    val filteredCases: Flow<List<CaseEntity>> =
        combine(
            _caseQuery,
            _caseStatusFilter,
            _casePageLimit,
            repo.caseDao.all(),
            repo.clientDao.all(),
        ) { query, status, limit, allCases, allClients ->
            val clientsById = allClients.associateBy { it.id }
            allCases.asSequence()
                .filter { case -> status == "الكل" || case.status == status || CaseStatusKey.fromKey(case.status) == CaseStatusKey.fromKey(status) }
                .filter { case ->
                    val client = case.clientId?.let(clientsById::get)
                    matchesArabicSearch(
                        query,
                        case.title,
                        case.caseNumber,
                        case.caseYear,
                        case.opponent,
                        case.court,
                        case.judgeName,
                        case.caseType,
                        case.criminalType,
                        case.capacity,
                        case.status,
                        case.description,
                        client?.name.orEmpty(),
                        client?.phone.orEmpty(),
                    )
                }
                .take(limit)
                .toList()
        }.onEach { lastCaseCount = it.size }

    private suspend fun noteDataChanged() {
        LawyerSettings.markDataChanged(app)
    }

    fun caseById(cases: List<CaseEntity>, id: Long) = cases.firstOrNull { it.id == id }

    fun caseTitle(cases: List<CaseEntity>, id: Long) = caseById(cases, id)
        ?.let { "${formatCaseNumber(it.caseNumber, it.caseYear)} - ${it.title}" } ?: "—"

    suspend fun caseByIdOnce(id: Long) = repo.caseDao.byIdOnce(id)

    suspend fun casesForExport(query: String, status: String): List<CaseEntity> {
        val all = repo.caseDao.allOnce()
        val allClients = repo.clientDao.allOnce()
        val clientsById = allClients.associateBy { it.id }
        return all.filter { case ->
            (status == "الكل" || case.status == status || CaseStatusKey.fromKey(case.status) == CaseStatusKey.fromKey(status))
        }.filter { case ->
            val client = case.clientId?.let(clientsById::get)
            matchesArabicSearch(
                query,
                case.title,
                case.caseNumber,
                case.caseYear,
                case.opponent,
                case.court,
                case.judgeName,
                case.caseType,
                case.criminalType,
                case.capacity,
                case.status,
                case.description,
                client?.name.orEmpty(),
                client?.phone.orEmpty(),
            )
        }
    }

    suspend fun findDuplicateCase(caseNumber: String, caseYear: String, excludeId: Long): CaseEntity? {
        return repo.caseDao.findByNumber(caseNumber.trim(), caseYear.trim(), excludeId).firstOrNull()
    }

    suspend fun hasOfficeFilesForCase(caseId: Long): Boolean =
        repo.officeFileDao.byCaseId(caseId).isNotEmpty()

    fun saveCase(c: CaseEntity) = viewModelScope.launch {
        repo.caseDao.upsert(c)
        noteDataChanged()
        SharedState.invalidateSuggestionCache()
        SharedState.toast("تم حفظ القضية")
    }

    fun saveCaseAndUpdateOfficeFiles(c: CaseEntity, client: Client?) = viewModelScope.launch {
        val caseId = repo.caseDao.upsert(c)
        noteDataChanged()
        SharedState.invalidateSuggestionCache()
        SharedState.toast("تم حفظ القضية")
    }

    private suspend fun releaseAttachmentUriIfUnused(a: Attachment) {
        if (!a.uri.startsWith("content://")) return
        if (repo.attachmentDao.countOthersByUri(a.uri, a.id) > 0) return
        com.josephlawyer.app.core.util.FileManager.releasePersistableAccess(app, a.uri)
    }

    private suspend fun deleteCaseFully(c: CaseEntity) {
        repo.sessionDao.byCaseOnce(c.id).forEach { repo.sessionDao.delete(it) }
        repo.judgmentDao.byCaseOnce(c.id).forEach { repo.judgmentDao.delete(it) }
        repo.executionDao.byCaseOnce(c.id).forEach { repo.executionDao.delete(it) }
        repo.attachmentDao.byCaseOnce(c.id).forEach { attachment ->
            repo.attachmentDao.delete(attachment)
            releaseAttachmentUriIfUnused(attachment)
        }
        repo.alertDao.byCaseOnce(c.id).forEach {
            NotificationHelper.cancelAlertNotification(app, it.id)
            repo.alertDao.delete(it)
        }
        repo.caseDao.delete(c)
        noteDataChanged()
    }

    fun deleteCase(c: CaseEntity) = viewModelScope.launch {
        deleteCaseFully(c)
        SharedState.invalidateSuggestionCache()
        SharedState.toast("تم حذف القضية وجميع بياناتها")
    }

    fun deleteCases(selectedCases: List<CaseEntity>) = viewModelScope.launch {
        selectedCases.forEach { deleteCaseFully(it) }
        SharedState.invalidateSuggestionCache()
        SharedState.toast("تم حذف ${selectedCases.size.toString().toArabicNumerals()} قضية")
    }

    /** اقتراحات عناوين القضايا المخزّنة مؤقتًا */
    suspend fun caseTitleSuggestions(): List<String> =
        repo.caseDao.distinctTitles().map { it.trim() }
            .filter { it.isNotEmpty() }.distinct().sorted()

    /** بحث مباشر على عناوين القضايا بالبادئة */
    suspend fun searchCaseTitles(prefix: String): List<String> =
        repo.caseDao.searchTitles(prefix).map { it.trim() }
            .filter { it.isNotEmpty() }.distinct().sorted()

    /** اقتراحات الخصوم المخزّنة مؤقتًا */
    suspend fun opponentSuggestions(): List<String> =
        repo.caseDao.distinctOpponents().map { it.trim() }
            .filter { it.isNotEmpty() }.distinct().sorted()

    /** اقتراحات المحاكم المخزّنة مؤقتًا */
    suspend fun courtSuggestions(): List<String> =
        (repo.caseDao.distinctCourts() + repo.sessionDao.distinctCourts() + repo.judgmentDao.distinctCourts())
            .map { it.trim() }.filter { it.isNotEmpty() }.distinct().sorted()

    /** اقتراحات القضاة المخزّنة مؤقتًا */
    suspend fun judgeSuggestions(): List<String> =
        (repo.caseDao.distinctJudgeNames() + repo.sessionDao.distinctJudgeNames())
            .map { it.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
}