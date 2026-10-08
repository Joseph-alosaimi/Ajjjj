package com.josephlawyer.app.office.viewmodel
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.josephlawyer.app.core.data.AdminTask
import com.josephlawyer.app.core.data.Alert
import com.josephlawyer.app.core.data.Attachment
import com.josephlawyer.app.core.data.CaseEntity
import com.josephlawyer.app.core.data.Client
import com.josephlawyer.app.core.data.Execution
import com.josephlawyer.app.core.data.Judgment
import com.josephlawyer.app.core.data.OfficeFile
import com.josephlawyer.app.core.data.LawyerSettings
import com.josephlawyer.app.core.di.AppContainer
import com.josephlawyer.app.core.data.Session
import com.josephlawyer.app.core.util.NotificationHelper
import com.josephlawyer.app.core.util.formatCaseNumber
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * ===================== تجزئة AppViewModel (God Object) =====================
 *
 * كان هذا الملف يتجاوز 1200 سطر ويجمع كل مسؤوليات المكتب في صنف واحد: الاستعلامات
 * وتقسيم الصفحات، تدفّقات لوحة التحكم، الاقتراحات، وعمليات الكتابة لكل كيان
 * (موكلون/قضايا/جلسات/أحكام/تنفيذ/تنبيهات/أعمال إدارية/مرفقات/ملفات المكتب)
 * إضافة إلى النسخ الاحتياطي والصيانة — ما جعل تعديل أي جزء صغير يتطلّب التنقل في
 * ملف ضخم ويزيد احتمال المساس بمنطق غير ذي صلة.
 *
 * التقسيم المطبَّق (منطق منقول حرفيًا، بلا أي تغيير سلوكي):
 *  • [FormDrafts]           — كائنات حالة النماذج الثمانية.
 *  • [OfficeListPaging]     — البحث/الفلترة/حدود الصفحات وتدفّقاتها + جلب قوائم التصدير.
 *  • [DashboardFeeds]       — جلسات اليوم/الأسبوع/الشهر لشاشة لوحة التحكم.
 *  • [SuggestionsProvider]  — ذاكرة الاقتراحات المؤقتة والبحث بالبادئة.
 *  • [CaseWriteOps]         — حفظ/حذف القضايا ومزامنتها مع ملفات المكتب.
 *  • [SessionWriteOps]      — حفظ/حذف الجلسات وتنبيهاتها التلقائية.
 *  • [JudgmentWriteOps]     — الأحكام والتنفيذ وتنبيه موعد الاستئناف.
 *  • [AlertWriteOps]        — التنبيهات وإعادة جدولة الإشعارات.
 *  • [AdminTaskWriteOps]    — الأعمال الإدارية وتنبيهاتها.
 *  • [AttachmentWriteOps]   — المرفقات وتحرير صلاحيات URI الدائمة.
 *  • [OfficeFileWriteOps]   — أرشيف ملفات المكتب.
 *  • [MaintenanceOps]       — مسح البيانات والبيانات التجريبية.
 *  • [BackupWriter] / [AppViewModelRestore] — النسخ الاحتياطي والاستعادة (كانت مقسّمة سابقًا).
 *
 * هذا الصنف بقي **واجهة (Facade)** تكشف نفس الأسماء والتواقيع العامة بالكامل،
 * لذلك لم تتغيّر أي شاشة ولا أي استدعاء `vm.‎…‎` في المشروع.
 */
class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = AppContainer.get(app).officeRepository

    // ===== المتعاونون بعد التجزئة =====
    private val drafts = FormDrafts()
    private val paging = OfficeListPaging(repo)
    private val dashboard = DashboardFeeds(repo, viewModelScope)
    private val suggestionsProvider = SuggestionsProvider(repo)
    private val attachmentOps = AttachmentWriteOps(repo, app, ::toast, ::noteDataChanged)
    private val caseOps = CaseWriteOps(repo, app, drafts, attachmentOps, ::toast, ::noteDataChanged, ::invalidateSuggestionCache)
    private val sessionOps = SessionWriteOps(repo, app, drafts, ::toast, ::noteDataChanged, ::invalidateSuggestionCache)
    private val judgmentOps = JudgmentWriteOps(repo, app, ::toast, ::invalidateSuggestionCache)
    private val alertOps = AlertWriteOps(repo, app, ::toast, ::noteDataChanged)
    private val adminTaskOps = AdminTaskWriteOps(repo, app, ::toast)
    private val officeFileOps = OfficeFileWriteOps(repo, drafts, ::toast, ::noteDataChanged)
    private val maintenanceOps = MaintenanceOps(repo, app, ::toast)

    // ===== ربط نماذج العرض المتخصصة بعد التجزئة =====
    val casesViewModel: CasesViewModel by lazy { CasesViewModel(getApplication()) }
    val clientsViewModel: ClientsViewModel by lazy { ClientsViewModel(getApplication()) }
    val hearingsViewModel: HearingsViewModel by lazy { HearingsViewModel(getApplication()) }
    val judgmentsViewModel: JudgmentsViewModel by lazy { JudgmentsViewModel(getApplication()) }
    val notificationsViewModel: NotificationsViewModel by lazy { NotificationsViewModel(getApplication()) }
    val backupViewModel: BackupViewModel by lazy { BackupViewModel(getApplication()) }

    init {
        NotificationHelper.createChannels(app)
        viewModelScope.launch {
            // ترحيل حالة القضايا — يُنفّذ مرة واحدة فقط (عند التحديث)، وليس في كل تشغيل
            if (!LawyerSettings.isStatusMigrationDone(app)) {
                repo.caseDao.migrateStatusJariaToManzora()
                repo.caseDao.migrateStatusMahkoomToMahkoomFiha()
                repo.caseDao.migrateStatusMaghlolaToMahjoza()
                LawyerSettings.markStatusMigrationDone(app)
            }
            // تصحيح صفات البيانات التجريبية القديمة (طالب/عامل/طاعن/صاحب عمل)
            // إلى القيم المتاحة فعليًا في نموذج القضية.
            repo.caseDao.normalizeUnsupportedCapacities()
        }
        // الفتح العادي يستخدم مزامنة تفاضلية: لا يلغي ويعيد كل المنبهات، بل يصلح
        // فقط المحذوف/المفقود/المتغير. الإعادة الكاملة تبقى للـBoot/Update/Restore
        // أو عند تغيير وقت التذكير.
        viewModelScope.launch {
            try {
                NotificationHelper.synchronizeNotificationsOnAppStart(app)
            } catch (_: Exception) {
                // ستُعاد المحاولة تفاضليًا عند التشغيل التالي.
            }
        }
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            // ينظف ملفات استعادة بقيت بعد انقطاع/فشل قديم، دون لمس أي مرفق مرجعي.
            val referenced = repo.attachmentDao.allOnce().map { it.uri }.toSet()
            com.josephlawyer.app.core.util.FileManager.cleanupOrphanedRestoredAttachments(app, referenced)
        }
    }

    // ===== كائنات حالة النماذج (Form State Holders) =====
    // كل نموذج يغلّف حقوله في كائن منفصل بدلاً من 40+ حقلًا منفصلًا في الـ ViewModel
    val clientDraft get() = drafts.clientDraft
    val caseDraft get() = drafts.caseDraft
    val sessionDraft get() = drafts.sessionDraft
    val judgmentDraft get() = drafts.judgmentDraft
    val executionDraft get() = drafts.executionDraft
    val alertDraft get() = drafts.alertDraft
    val adminTaskDraft get() = drafts.adminTaskDraft
    val officeFileDraft get() = drafts.officeFileDraft

    fun clearDraftClient() = drafts.clientDraft.clear()
    fun clearDraftCase() = drafts.caseDraft.clear()
    fun clearDraftSession() = drafts.sessionDraft.clear()
    fun clearDraftJudgment() = drafts.judgmentDraft.clear()
    fun clearDraftExecution() = drafts.executionDraft.clear()
    fun clearDraftAlert() = drafts.alertDraft.clear()
    fun clearDraftAdminTask() = drafts.adminTaskDraft.clear()
    fun clearDraftOfficeFile() = drafts.officeFileDraft.clear()

    // === الـ Flows المشتركة محوّلة إلى StateFlow ===
    // استخدام stateIn لتحويل Flow إلى StateFlow مشترك:
    // بدلاً من إنشاء اشتراك جديد في كل شاشة (6 شاشات × Flow = 6 اشتراكات)،
    // يُنشأ اشتراك واحد فقط ويُشارك مع كل الشاشات.
    // WhileSubscribed(5000): يبقى الاشتراك نشطًا 5 ثوانٍ بعد إلغاء آخر مشترك
    // لإعادة استخدامه عند التنقل السريع بين الشاشات.
    val clients: StateFlow<List<Client>> = repo.clientDao.all()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val cases: StateFlow<List<CaseEntity>> = repo.caseDao.all()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val sessions: StateFlow<List<Session>> = repo.sessionDao.all()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val judgments: StateFlow<List<Judgment>> = repo.judgmentDao.all()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val executions: StateFlow<List<Execution>> = repo.executionDao.all()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val alerts: StateFlow<List<Alert>> = repo.alertDao.all()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val adminTasks: StateFlow<List<AdminTask>> = repo.adminTaskDao.all()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // === الموكلون مع تقسيم صفحات وبحث على مستوى قاعدة البيانات ([OfficeListPaging]) ===
    fun setClientQuery(q: String) = paging.setClientQuery(q)
    fun loadMoreClients() = paging.loadMoreClients()
    val pagedClients: Flow<List<Client>> get() = paging.pagedClients

    // === فلترة القضايا على مستوى قاعدة البيانات (مع تقسيم صفحات) ===
    fun setCaseQuery(q: String) = paging.setCaseQuery(q)
    fun setCaseStatusFilter(s: String) = paging.setCaseStatusFilter(s)
    fun loadMoreCases() = paging.loadMoreCases()
    val filteredCases: Flow<List<CaseEntity>> get() = paging.filteredCases

    // === فلترة الأجندة على مستوى قاعدة البيانات (مع تقسيم صفحات) ===
    fun setAgendaFilter(f: String) = paging.setAgendaFilter(f)
    fun loadMoreAgenda() = paging.loadMoreAgenda()
    val agendaSessions: Flow<List<Session>> get() = paging.agendaSessions

    // === الجلسات القادمة للوحة التحكم («قضايا الأسبوع») — [DashboardFeeds] ===
    val todaySessions: StateFlow<List<Session>> get() = dashboard.todaySessions
    val todayNextDates: StateFlow<List<Session>> get() = dashboard.todayNextDates
    val upcomingWeekSessions: StateFlow<List<Session>> get() = dashboard.upcomingWeekSessions
    val upcomingWeekNextDates: StateFlow<List<Session>> get() = dashboard.upcomingWeekNextDates
    val upcomingMonthSessions: StateFlow<List<Session>> get() = dashboard.upcomingMonthSessions
    val upcomingMonthNextDates: StateFlow<List<Session>> get() = dashboard.upcomingMonthNextDates

    // === عدّ التنبيهات المستحقة (فقط القادمة, لا السابقة) ===
    fun dueAlertsCount(from: Long, until: Long): Flow<Int> = dashboard.dueAlertsCount(from, until)

    // === عدّ الأعمال الإدارية غير المنجزة (لشارة تبويب الأعمال الإدارية) ===
    fun pendingAdminTasksCount(): Flow<Int> = dashboard.pendingAdminTasksCount()

    // === التنبيهات مع تقسيم صفحات وفلترة على مستوى قاعدة البيانات ===
    fun setAlertFilter(f: String) = paging.setAlertFilter(f)
    fun loadMoreAlerts() = paging.loadMoreAlerts()
    val pagedAlerts: Flow<List<Alert>> get() = paging.pagedAlerts

    /** جلب كل التنبيهات المطابقة للفلتر (بدون تقسيم) — لتصدير PDF شاملًا */
    suspend fun alertsForExport(filter: String): List<Alert> = paging.alertsForExport(filter)

    // === الأعمال الإدارية مع تقسيم صفحات وفلترة على مستوى قاعدة البيانات ===
    fun setAdminFilter(f: String) = paging.setAdminFilter(f)
    fun setAdminQuery(query: String) = paging.setAdminQuery(query)
    fun loadMoreAdminTasks() = paging.loadMoreAdminTasks()
    val pagedAdminTasks: Flow<List<AdminTask>> get() = paging.pagedAdminTasks

    /** جلب كل المهام المطابقة للفلتر (بدون تقسيم) — لتصدير PDF شاملًا */
    suspend fun adminTasksForExport(filter: String): List<AdminTask> = paging.adminTasksForExport(filter)

    // === دوال جلب القوائم الكاملة لتصدير PDF من الشاشات المقسّمة للصفحات ===
    /** كل القضايا المطابقة للبحث العربي والفلتر الحاليين (لتصدير PDF شاملًا) */
    suspend fun casesForExport(query: String, status: String): List<CaseEntity> =
        paging.casesForExport(query, status)

    /** كل الموكلين (لتصدير PDF شاملًا) */
    suspend fun clientsForExport(): List<Client> = paging.clientsForExport()

    /** كل الجلسات المطابقة لفلتر الأجندة الحالي (لتصدير PDF شاملًا) */
    suspend fun agendaSessionsForExport(filter: String): List<Session> =
        paging.agendaSessionsForExport(filter)

    val snackbar: kotlinx.coroutines.flow.StateFlow<String?> = SharedState.snackbarState
    fun consumeSnackbar() = SharedState.consumeSnackbar()
    private fun toast(m: String) = SharedState.toast(m)

    // دوال البحث تقبل القائمة كمعامل بدلاً من الوصول لـ .value
    fun caseById(cases: List<CaseEntity>, id: Long) = cases.firstOrNull { it.id == id }
    fun clientById(clients: List<Client>, id: Long?) = clients.firstOrNull { it.id == id }
    fun clientName(clients: List<Client>, id: Long?) = clientById(clients, id)?.name ?: "بدون موكل"
    fun caseTitle(cases: List<CaseEntity>, id: Long) = caseById(cases, id)?.let { "${formatCaseNumber(it.caseNumber, it.caseYear)} - ${it.title}" } ?: "—"

    // دوال suspend للسياقات غير التركيبية (حفظ، تصدير PDF)
    suspend fun caseByIdOnce(id: Long) = repo.caseDao.byIdOnce(id)
    suspend fun clientNameById(id: Long?): String {
        if (id == null) return "بدون موكل"
        return repo.clientDao.byIdOnce(id)?.name ?: "بدون موكل"
    }

    // === التحقق من التكرار قبل الحفظ ===
    /** يبحث عن موكل بنفس الاسم (باستثناء الموكل الحالي عند التعديل) */
    suspend fun findDuplicateClient(name: String, excludeId: Long): Client? {
        return repo.clientDao.findByName(name.trim(), excludeId).firstOrNull()
    }

    /** يبحث عن قضية بنفس الرقم والسنة (باستثناء القضية الحالية عند التعديل) */
    suspend fun findDuplicateCase(caseNumber: String, caseYear: String, excludeId: Long): CaseEntity? {
        return repo.caseDao.findByNumber(caseNumber.trim(), caseYear.trim(), excludeId).firstOrNull()
    }

    // Flow مفلتر لكل قضية — يحمّل فقط بيانات القضية المحددة
    fun sessionsByCase(caseId: Long): Flow<List<Session>> = repo.sessionDao.byCase(caseId)
    fun adminTasksByCase(caseId: Long): Flow<List<AdminTask>> = repo.adminTaskDao.byCase(caseId)
    fun judgmentsByCase(caseId: Long): Flow<List<Judgment>> = repo.judgmentDao.byCase(caseId)
    fun executionsByCase(caseId: Long): Flow<List<Execution>> = repo.executionDao.byCase(caseId)

    suspend fun sessionsFor(caseId: Long) = repo.sessionDao.byCaseOnce(caseId)
    suspend fun judgmentsFor(caseId: Long) = repo.judgmentDao.byCaseOnce(caseId)
    suspend fun executionsFor(caseId: Long) = repo.executionDao.byCaseOnce(caseId)

    // ===== التخزين المؤقت للاقتراحات (Memory Cache) — [SuggestionsProvider] =====
    // النوع يبقى معرّفًا هنا حفاظًا على توقيع SharedState.suggestionCache كما هو.
    data class SuggestionData(
        val courts: List<String>,
        val opponents: List<String>,
        val judges: List<String>,
        val purposes: List<String>,
        val decisions: List<String>,
        val caseTitles: List<String>,
        val addresses: List<String>,
        val clientNames: List<String>,
    )

    /** إبطال ذاكرة التخزين المؤقت — يُستدعى بعد أي عملية حفظ أو حذف */
    fun invalidateSuggestionCache() = suggestionsProvider.invalidateSuggestionCache()

    // الاقتراحات المخزّنة مؤقتًا — تستخدم الذاكرة بدلاً من الاستعلام في كل مرة
    suspend fun courtSuggestions(): List<String> = suggestionsProvider.courtSuggestions()
    suspend fun opponentSuggestions(): List<String> = suggestionsProvider.opponentSuggestions()
    suspend fun judgeSuggestions(): List<String> = suggestionsProvider.judgeSuggestions()
    suspend fun purposeSuggestions(): List<String> = suggestionsProvider.purposeSuggestions()
    suspend fun decisionSuggestions(): List<String> = suggestionsProvider.decisionSuggestions()
    suspend fun caseTitleSuggestions(): List<String> = suggestionsProvider.caseTitleSuggestions()
    suspend fun addressSuggestions(): List<String> = suggestionsProvider.addressSuggestions()
    suspend fun clientNameSuggestions(): List<String> = suggestionsProvider.clientNameSuggestions()

    // الاستعلامات الذكية — بحث في قاعدة البيانات بالبادئة فقط (WHERE column LIKE 'prefix%')
    suspend fun searchCourts(prefix: String): List<String> = suggestionsProvider.searchCourts(prefix)
    suspend fun searchOpponents(prefix: String): List<String> = suggestionsProvider.searchOpponents(prefix)
    suspend fun searchJudges(prefix: String): List<String> = suggestionsProvider.searchJudges(prefix)
    suspend fun searchPurposes(prefix: String): List<String> = suggestionsProvider.searchPurposes(prefix)
    suspend fun searchDecisions(prefix: String): List<String> = suggestionsProvider.searchDecisions(prefix)
    suspend fun searchCaseTitles(prefix: String): List<String> = suggestionsProvider.searchCaseTitles(prefix)
    suspend fun searchAddresses(prefix: String): List<String> = suggestionsProvider.searchAddresses(prefix)
    suspend fun searchClientNames(prefix: String): List<String> = suggestionsProvider.searchClientNames(prefix)

    // Clients
    // ملاحظة: تُستخدم upsert (إدراج للجديد، @Update للموجود) بدل insert(REPLACE)،
    // لأن REPLACE يحذف السطر القديم ثم يُدرج جديدًا، مما يُشغّل قيود المفاتيح الأجنبية
    // (SET_NULL) ويفصل جميع قضايا الموكل عنه عند كل تعديل.
    private suspend fun noteDataChanged() {
        LawyerSettings.markDataChanged(getApplication())
    }

    fun saveClient(c: Client) = viewModelScope.launch {
        repo.clientDao.upsert(c.copy(updatedAt = System.currentTimeMillis()))
        noteDataChanged()
        invalidateSuggestionCache()
        toast("تم حفظ الموكل")
    }
    fun deleteClient(c: Client) = viewModelScope.launch { repo.clientDao.delete(c); noteDataChanged(); invalidateSuggestionCache(); toast("تم حذف الموكل") }

    // Office files (أرشيف ملفات المكتب) — [OfficeListPaging] + [OfficeFileWriteOps]
    fun setOfficeFileQuery(q: String) = paging.setOfficeFileQuery(q)
    fun loadMoreOfficeFiles() = paging.loadMoreOfficeFiles()
    val pagedOfficeFiles: Flow<List<OfficeFile>> get() = paging.pagedOfficeFiles
    val officeFiles: StateFlow<List<OfficeFile>> = repo.officeFileDao.all()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    suspend fun officeFilesForExport(): List<OfficeFile> = officeFileOps.officeFilesForExport()

    /**
     * أقل رقم مرجعي غير مستخدم (وليس المواصلة بعد أكبر رقم).
     * يُعاد بأربع خانات على الأقل (0001، 0002…) للتوافق مع الترقيم السابق.
     */
    suspend fun generateNextOfficeFileNumber(): String = officeFileOps.generateNextOfficeFileNumber()

    suspend fun findDuplicateOfficeFile(fileNumber: String, excludeId: Long = 0L): OfficeFile? =
        officeFileOps.findDuplicateOfficeFile(fileNumber, excludeId)

    suspend fun findDuplicateOfficeFileContent(
        clientName: String,
        title: String,
        excludeId: Long = 0L,
    ): OfficeFile? = officeFileOps.findDuplicateOfficeFileContent(clientName, title, excludeId)

    fun saveOfficeFile(f: OfficeFile) = viewModelScope.launch { officeFileOps.saveOfficeFile(f) }
    fun deleteOfficeFile(f: OfficeFile) = viewModelScope.launch { officeFileOps.deleteOfficeFile(f) }

    // Cases — [CaseWriteOps]
    fun saveCase(c: CaseEntity) = viewModelScope.launch { caseOps.saveCase(c) }

    /**
     * حفظ القضية مع تحديث ملفات المكتب المرتبطة بها (إن وُجدت).
     * يُستدعى عند اختيار المستخدم "نعم" في حوار تعديل ملف المكتب.
     */
    fun saveCaseAndUpdateOfficeFiles(c: CaseEntity, client: Client?) =
        viewModelScope.launch { caseOps.saveCaseAndUpdateOfficeFiles(c, client) }

    /** حفظ الموكل مع تحديث ملفات المكتب المرتبطة به (إن وُجدت). */
    fun saveClientAndUpdateOfficeFiles(c: Client) =
        viewModelScope.launch { caseOps.saveClientAndUpdateOfficeFiles(c) }

    /** التحقق مما إذا كان هناك ملفات مكتب مرتبطة بقضية معينة */
    suspend fun hasOfficeFilesForCase(caseId: Long): Boolean = caseOps.hasOfficeFilesForCase(caseId)

    /** التحقق مما إذا كان هناك ملفات مكتب مرتبطة بموكل معين */
    suspend fun hasOfficeFilesForClient(clientId: Long): Boolean = caseOps.hasOfficeFilesForClient(clientId)

    fun deleteCase(c: CaseEntity) = viewModelScope.launch { caseOps.deleteCase(c) }
    fun deleteCases(selectedCases: List<CaseEntity>) = viewModelScope.launch { caseOps.deleteCases(selectedCases) }

    // Sessions — [SessionWriteOps]
    fun saveSession(s: Session) = viewModelScope.launch { sessionOps.saveSession(s) }
    fun deleteSession(s: Session) = viewModelScope.launch { sessionOps.deleteSession(s) }

    // Judgments / Executions — [JudgmentWriteOps]
    fun saveJudgment(j: Judgment) = viewModelScope.launch { judgmentOps.saveJudgment(j) }
    fun deleteJudgment(j: Judgment) = viewModelScope.launch { judgmentOps.deleteJudgment(j) }
    fun saveExecution(e: Execution) = viewModelScope.launch { judgmentOps.saveExecution(e) }
    fun deleteExecution(e: Execution) = viewModelScope.launch { judgmentOps.deleteExecution(e) }

    // Alerts — [AlertWriteOps]
    fun saveAlert(a: Alert) = viewModelScope.launch { alertOps.saveAlert(a) }
    fun saveAlertWithLinkedData(a: Alert, original: Alert) = viewModelScope.launch { alertOps.saveAlertWithLinkedData(a, original) }
    fun toggleAlert(a: Alert) = viewModelScope.launch { alertOps.toggleAlert(a) }
    fun deleteAlert(a: Alert) = viewModelScope.launch { alertOps.deleteAlert(a) }

    /**
     * إعادة جدولة جميع الإشعارات المستقبلية.
     * تُستدعى بعد تغيير وقت التذكير في الإعدادات لتحديث جميع الإشعارات المجدولة مسبقًا.
     */
    fun rescheduleAllNotifications() = viewModelScope.launch { alertOps.rescheduleAllNotifications() }

    /**
     * إعادة جدولة صامتة (بدون رسالة) — تُستدعى عند عودة المستخدم من إعدادات النظام
     * بعد منح إذن المنبهات الدقيقة (أندرويد 14+).
     */
    fun rescheduleAllNotificationsSilently() = viewModelScope.launch { alertOps.rescheduleAllNotificationsSilently() }

    // Admin Tasks — [AdminTaskWriteOps]
    /**
     * حفظ مهمة إدارية جديدة أو تعديل مهمة موجودة.
     * عند تحديد تاريخ استحقاق، يُنشأ تنبيه مرتبط بالمهمة في قائمة التنبيهات تلقائيًا.
     */
    fun saveAdminTask(t: AdminTask) = viewModelScope.launch { adminTaskOps.saveAdminTask(t) }
    fun toggleAdminTask(t: AdminTask) = viewModelScope.launch { adminTaskOps.toggleAdminTask(t) }
    fun deleteAdminTask(t: AdminTask) = viewModelScope.launch { adminTaskOps.deleteAdminTask(t) }

    // Attachments — [AttachmentWriteOps]
    fun attachmentsFor(caseId: Long) = attachmentOps.attachmentsFor(caseId)
    fun attachmentsForSession(sessionId: Long) = attachmentOps.attachmentsForSession(sessionId)
    fun saveAttachment(a: Attachment) = viewModelScope.launch { attachmentOps.saveAttachment(a) }
    fun reorderAttachments(ordered: List<Attachment>) = viewModelScope.launch { attachmentOps.reorderAttachments(ordered) }
    fun deleteAttachment(a: Attachment) = viewModelScope.launch { attachmentOps.deleteAttachment(a) }

    // ===== Delegation to BackupViewModel (التقسيم لتفادي God Object) =====
    // الوظائف التالية كانت داخل هذا الـ ViewModel مباشرة، تم نقل المنطق الكامل
    // إلى [BackupViewModel] و [AppViewModelRestore]. نحتفظ هنا بـ wrappers للحفاظ
    // على التوافق مع كل الشاشات التي تستدعي vm.restoreFromZip(...)/etc.

    fun restoreFromZip(input: java.io.InputStream) {
        AppViewModelRestore.restoreFromZip(getApplication(), input) { success ->
            toast(if (success) "تمت استعادة النسخة الاحتياطية" else "فشل استعادة النسخة: ملف غير صالح أو يتجاوز الحدود المسموحة")
        }
    }

    fun restoreBackup(json: String) {
        AppViewModelRestore.restoreBackup(getApplication(), json) { success ->
            toast(if (success) "تمت استعادة النسخة الاحتياطية" else "فشل استعادة النسخة: ملف غير صالح")
        }
    }

    // ===== الصيانة والبيانات التجريبية — [MaintenanceOps] =====
    fun clearAll() = viewModelScope.launch { maintenanceOps.clearAll() }
    fun seedDemo() = viewModelScope.launch { maintenanceOps.seedDemo() }
    fun appendExtraDemo() = viewModelScope.launch { maintenanceOps.appendExtraDemo() }

    // ===== Delegation to BackupViewModel لمنطق بناء ملفات النسخ الاحتياطي =====
    suspend fun writeBackupZip(out: java.io.OutputStream) {
        // بناء ViewModel جديد بدون UI access للحصول على منطق الكتابة
        com.josephlawyer.app.office.viewmodel.BackupWriter.writeBackupZip(getApplication(), repo, out)
    }

    suspend fun buildExcelBackup(context: android.content.Context, fileName: String): java.io.File {
        return com.josephlawyer.app.office.viewmodel.BackupWriter.buildExcelBackup(context, getApplication(), repo, fileName)
    }
}
