package com.josephlawyer.app.office.viewmodel

import com.josephlawyer.app.core.data.AdminTask
import com.josephlawyer.app.core.data.Alert
import com.josephlawyer.app.core.data.CaseEntity
import com.josephlawyer.app.core.data.CaseStatusKey
import com.josephlawyer.app.core.data.Client
import com.josephlawyer.app.core.data.OfficeFile
import com.josephlawyer.app.core.data.Repository
import com.josephlawyer.app.core.data.Session
import com.josephlawyer.app.core.util.AppClock
import com.josephlawyer.app.core.util.matchesArabicSearch
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onEach

/**
 * ===================== تجزئة AppViewModel: الاستعلامات وتقسيم الصفحات =====================
 *
 * كل حالة البحث/الفلترة/حدود الصفحات وتدفّقاتها (الموكلون، القضايا، الأجندة،
 * التنبيهات، الأعمال الإدارية، ملفات المكتب) بالإضافة إلى دوال الجلب الكامل
 * لتصدير PDF — منقولة حرفيًا من [AppViewModel] بلا أي تغيير في المنطق.
 *
 * [AppViewModel] يعيد كشف نفس الخصائص والدوال بالتفويض، فلا تتغيّر أي شاشة.
 */
internal class OfficeListPaging(private val repo: Repository) {

    companion object {
        private const val PAGE_SIZE = 20
    }

    // === الموكلون مع تقسيم صفحات وبحث على مستوى قاعدة البيانات ===
    private val _clientQuery = MutableStateFlow("")
    private val _clientPageLimit = MutableStateFlow(PAGE_SIZE)
    @Volatile private var lastClientCount = 0

    fun setClientQuery(q: String) {
        // إعادة تقسيم الصفحات فقط عند تغير البحث فعليًا (نفس نمط القضايا)
        if (_clientQuery.value != q) {
            _clientQuery.value = q
            _clientPageLimit.value = PAGE_SIZE
        }
    }

    fun loadMoreClients() {
        if (lastClientCount >= _clientPageLimit.value) {
            _clientPageLimit.value += PAGE_SIZE
        }
    }

    val pagedClients: Flow<List<Client>> =
        combine(_clientQuery, _clientPageLimit, repo.clientDao.all()) { query, limit, allClients ->
            allClients.asSequence()
                .filter { client ->
                    matchesArabicSearch(
                        query,
                        client.name,
                        client.phone,
                        client.email,
                        client.address,
                        client.nationalId,
                        client.type,
                        client.notes,
                    )
                }
                .take(limit)
                .toList()
        }.onEach { lastClientCount = it.size }

    // === فلترة القضايا على مستوى قاعدة البيانات (مع تقسيم صفحات) ===
    private val _caseQuery = MutableStateFlow("")
    private val _caseStatusFilter = MutableStateFlow("الكل")
    private val _casePageLimit = MutableStateFlow(PAGE_SIZE)
    @Volatile private var lastCaseCount = 0

    fun setCaseQuery(q: String) {
        // عند الرجوع من تفاصيل القضية تُعاد composition للشاشة وتستدعي هذه الدالة
        // بالقيمة نفسها. إعادة حد الصفحات إلى 20 في هذه الحالة كانت تقلّص القائمة
        // وتجبر LazyListState على الوقوف عند العنصر 20. نعيد التقسيم فقط عند تغير
        // البحث فعليًا من المستخدم.
        if (_caseQuery.value != q) {
            _caseQuery.value = q
            _casePageLimit.value = PAGE_SIZE
        }
    }

    fun setCaseStatusFilter(s: String) {
        // نفس المبدأ للفلتر: لا نمس حد الصفحات المحمّلة عند مجرد الرجوع للتبويب.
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

    // === فلترة الأجندة على مستوى قاعدة البيانات (مع تقسيم صفحات) ===
    private val _agendaFilter = MutableStateFlow("القادمة")
    private val _agendaPageLimit = MutableStateFlow(PAGE_SIZE)
    @Volatile private var lastAgendaCount = 0

    fun setAgendaFilter(f: String) {
        // إعادة إنشاء الشاشة بعد الرجوع من تفاصيل القضية ترسل الفلتر نفسه؛
        // لا نختصر القائمة إلى 20 إلا إذا غيّر المستخدم الفلتر فعليًا.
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

    @OptIn(ExperimentalCoroutinesApi::class)
    val agendaSessions: Flow<List<Session>> =
        combine(_agendaFilter, _agendaPageLimit, AppClock.dayTick) { filter, limit, now ->
            Triple(filter, limit, now)
        }
            .flatMapLatest { (filter, limit, now) ->
                when (filter) {
                    "القادمة" -> repo.sessionDao.upcomingWithNextPaged(now - 86_400_000L, limit)
                    "السابقة" -> repo.sessionDao.pastSessionsPaged(now, limit)
                    else -> repo.sessionDao.allPaged(limit)
                }
            }
            .onEach { lastAgendaCount = it.size }

    // === التنبيهات مع تقسيم صفحات وفلترة على مستوى قاعدة البيانات ===
    // بدل تحميل جدول التنبيهات كاملًا في الذاكرة وتصفيته، نُحمّل دفعة محدودة فقط
    // حسب الفلتر المحدد، ونزيد الحد تدريجيًا عند التمرير لأسفل.
    private val _alertFilter = MutableStateFlow("قادمة")
    private val _alertPageLimit = MutableStateFlow(PAGE_SIZE)
    @Volatile private var lastAlertCount = 0

    fun setAlertFilter(f: String) {
        // الحفاظ على جميع الصفحات المحمّلة عند فتح قضية مرتبطة ثم الرجوع للتنبيهات.
        if (_alertFilter.value != f) {
            _alertFilter.value = f
            _alertPageLimit.value = PAGE_SIZE
        }
    }
    fun loadMoreAlerts() {
        if (lastAlertCount >= _alertPageLimit.value) {
            _alertPageLimit.value += PAGE_SIZE
        }
    }

    private fun startOfTodayMillis(): Long = AppClock.startOfDay(System.currentTimeMillis())

    @OptIn(ExperimentalCoroutinesApi::class)
    val pagedAlerts: Flow<List<Alert>> =
        combine(_alertFilter, _alertPageLimit, AppClock.dayTick) { filter, limit, from ->
            Triple(filter, limit, from)
        }
            .flatMapLatest { (filter, limit, from) ->
                when (filter) {
                    "قادمة", "القادمة" -> repo.alertDao.upcomingPaged(from, limit)
                    "فائتة", "السابقة" -> repo.alertDao.pastPaged(from, limit)
                    "منجزة", "المنجزة" -> repo.alertDao.donePaged(limit)
                    else -> repo.alertDao.allPaged(limit)
                }
            }
            .onEach { lastAlertCount = it.size }

    /** جلب كل التنبيهات المطابقة للفلتر (بدون تقسيم) — لتصدير PDF شاملًا */
    suspend fun alertsForExport(filter: String): List<Alert> {
        val from = startOfTodayMillis()
        return when (filter) {
            "قادمة", "القادمة" -> repo.alertDao.upcomingAllOnce(from)
            "فائتة", "السابقة" -> repo.alertDao.pastAllOnce(from)
            "منجزة", "المنجزة" -> repo.alertDao.doneAllOnce()
            else -> repo.alertDao.allSortedOnce()
        }
    }

    // === الأعمال الإدارية مع تقسيم صفحات وفلترة على مستوى قاعدة البيانات ===
    private val _adminFilter = MutableStateFlow("غير منجزة")
    private val _adminQuery = MutableStateFlow("")
    fun setAdminQuery(query: String) {
        if (_adminQuery.value != query) { _adminQuery.value = query; _adminPageLimit.value = PAGE_SIZE }
    }
    private val _adminPageLimit = MutableStateFlow(PAGE_SIZE)
    @Volatile private var lastAdminCount = 0

    fun setAdminFilter(f: String) {
        // لا نعيد حد المهام إلى 20 عند مجرد إعادة تركيب الشاشة أو إغلاق التفاصيل.
        if (_adminFilter.value != f) {
            _adminFilter.value = f
            _adminPageLimit.value = PAGE_SIZE
        }
    }
    fun loadMoreAdminTasks() {
        if (lastAdminCount >= _adminPageLimit.value) {
            _adminPageLimit.value += PAGE_SIZE
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val pagedAdminTasks: Flow<List<AdminTask>> = combine(_adminFilter, _adminPageLimit, _adminQuery) { filter, limit, query -> Triple(filter, limit, query) }
        .flatMapLatest { (filter, limit, query) ->
            if (query.isNotBlank()) repo.adminTaskDao.searchedPaged(filter, query, limit) else when (filter) {
                "غير منجزة" -> repo.adminTaskDao.pendingPaged(limit)
                "منجزة", "المنجزة" -> repo.adminTaskDao.donePaged(limit)
                else -> repo.adminTaskDao.allPaged(limit)
            }
        }
        .onEach { lastAdminCount = it.size }

    /** جلب كل المهام المطابقة للفلتر (بدون تقسيم) — لتصدير PDF شاملًا */
    suspend fun adminTasksForExport(filter: String): List<AdminTask> {
        return when (filter) {
            "غير منجزة" -> repo.adminTaskDao.pendingAllOnce()
            "منجزة", "المنجزة" -> repo.adminTaskDao.doneAllOnce()
            else -> repo.adminTaskDao.allSortedOnce()
        }
    }

    // === دوال جلب القوائم الكاملة لتصدير PDF من الشاشات المقسّمة للصفحات ===
    // الشاشات (القضايا، الموكلون، الأجندة) تحمّل البيانات تدريجيًا، فعند التصدير يجب
    // جلب كل السجلات المطابقة من قاعدة البيانات لا الصفحة المعروضة فقط.

    /** كل القضايا المطابقة للبحث العربي والفلتر الحاليين (لتصدير PDF شاملًا) */
    suspend fun casesForExport(query: String, status: String): List<CaseEntity> {
        val clientsById = repo.clientDao.allOnce().associateBy { it.id }
        return repo.caseDao.allOnce()
            .asSequence()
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
            .sortedByDescending { it.createdAt }
            .toList()
    }

    /** كل الموكلين (لتصدير PDF شاملًا) */
    suspend fun clientsForExport(): List<Client> = repo.clientDao.allOnce()

    /** كل الجلسات المطابقة لفلتر الأجندة الحالي (لتصدير PDF شاملًا) */
    suspend fun agendaSessionsForExport(filter: String): List<Session> {
        val now = System.currentTimeMillis()
        return when (filter) {
            "القادمة" -> repo.sessionDao.upcomingWithNextAllOnce(now - 86_400_000L)
            "السابقة" -> repo.sessionDao.pastSessionsAllOnce(now)
            else -> repo.sessionDao.allSortedOnce()
        }
    }

        private val _officeFileQuery = MutableStateFlow("")
    private val _officeFilePageLimit = MutableStateFlow(PAGE_SIZE)

    fun setOfficeFileQuery(q: String) {
        // إعادة تقسيم الصفحات فقط عند تغير البحث فعليًا
        if (_officeFileQuery.value != q) {
            _officeFileQuery.value = q
            _officeFilePageLimit.value = PAGE_SIZE
        }
    }

    fun loadMoreOfficeFiles() {
        _officeFilePageLimit.value += PAGE_SIZE
    }
    val pagedOfficeFiles: Flow<List<OfficeFile>> =
        combine(_officeFileQuery, _officeFilePageLimit, repo.officeFileDao.all()) { query, limit, allFiles ->
            allFiles.asSequence()
                .filter { file ->
                    matchesArabicSearch(
                        query,
                        file.fileNumber,
                        file.title,
                        file.caseNumber,
                        file.caseYear,
                        file.caseType,
                        file.clientName,
                        file.clientPhone,
                        file.court,
                        file.capacity,
                        file.opponent,
                        file.details,
                    )
                }
                .take(limit)
                .toList()
        }

}
