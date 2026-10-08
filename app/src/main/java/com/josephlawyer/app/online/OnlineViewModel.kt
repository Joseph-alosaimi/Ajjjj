/**
 * OnlineViewModel - إدارة حالة الخدمات الأونلاين
 *
 * يفصل منطق البحث الشبكي عن AppViewModel (الخاص بقاعدة البيانات المحلية)،
 * ويحتفظ بحالة كل شاشة (البحث، النتائج، التفاصيل) بحيث لا تضيع عند التنقل.
 *
 * كما يدير:
 * - سجل البحث (آخر 50 مصطلح لكل دليل) المحفوظ في DataStore.
 * - حفظ/حذف ملفات المحامين وقضايا النقض في قاعدة البيانات المحلية (Room).
 */
package com.josephlawyer.app.online

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.josephlawyer.app.core.data.LawyerSettings
import com.josephlawyer.app.core.di.AppContainer
import com.josephlawyer.app.online.data.SavedAdenCassation
import com.josephlawyer.app.online.data.SavedCassation
import com.josephlawyer.app.online.data.SavedJudicialRule
import com.josephlawyer.app.online.data.SavedLawArticle
import com.josephlawyer.app.online.data.SavedLawyer
import com.josephlawyer.app.online.data.AdenCassationIssue
import com.josephlawyer.app.online.data.AdenCassationPage
import com.josephlawyer.app.online.data.CassationDetail
import com.josephlawyer.app.online.data.CassationPage
import com.josephlawyer.app.online.data.LawyerPage
import com.josephlawyer.app.online.data.LawyerRecord
import com.josephlawyer.app.online.data.NetState
import com.josephlawyer.app.online.data.OnlineRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.josephlawyer.app.office.viewmodel.AppViewModel
import com.josephlawyer.app.online.data.SavedNotice

class OnlineViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = AppContainer.get(app).officeRepository
    private val ctx = app

    /** رسالة Snackbar موحّدة لكل عمليات القسم */
    val snackbar = MutableStateFlow<String?>(null)
    fun consumeSnackbar() { snackbar.value = null }
    private fun toast(msg: String) { snackbar.value = msg }

    // ===================== مسودات الملاحظات غير المحفوظة =====================
    // تحتفظ مؤقتًا بنص الملاحظة أثناء الكتابة (مفتاح = معرّف السجل المحفوظ) بحيث
    // لا تضيع البيانات المدخلة إذا أُغلقت نافذة الملاحظة بالخطأ (رجوع/نقر خارجها)
    // قبل الضغط على حفظ. تُمسح المسودة فقط بعد الحفظ الفعلي.
    val lawyerNoteDrafts = mutableMapOf<Long, String>()
    val cassationNoteDrafts = mutableMapOf<Long, String>()
    val noticeNoteDrafts = mutableMapOf<Long, String>()
    val adenCassationNoteDrafts = mutableMapOf<Long, String>()
    val judicialRuleNoteDrafts = mutableMapOf<Long, String>()
    val lawArticleNoteDrafts = mutableMapOf<Long, String>()

    // ===================== سجل البحث =====================

    val lawyerHistory: StateFlow<List<String>> =
        LawyerSettings.getLawyerSearchHistory(app)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val cassationHistory: StateFlow<List<String>> =
        LawyerSettings.getCassationSearchHistory(app)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val noticeHistory: StateFlow<List<String>> =
        LawyerSettings.getNoticeSearchHistory(app)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val adenCassationHistory: StateFlow<List<String>> =
        LawyerSettings.getAdenCassationSearchHistory(app)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun removeLawyerHistory(term: String) = viewModelScope.launch {
        LawyerSettings.removeLawyerSearch(ctx, term)
    }

    fun clearLawyerHistory() = viewModelScope.launch {
        LawyerSettings.clearLawyerSearchHistory(ctx)
        toast("تم مسح سجل البحث")
    }

    fun removeCassationHistory(term: String) = viewModelScope.launch {
        LawyerSettings.removeCassationSearch(ctx, term)
    }

    fun clearCassationHistory() = viewModelScope.launch {
        LawyerSettings.clearCassationSearchHistory(ctx)
        toast("تم مسح سجل البحث")
    }

    fun removeNoticeHistory(term: String) = viewModelScope.launch {
        LawyerSettings.removeNoticeSearch(ctx, term)
    }

    fun clearNoticeHistory() = viewModelScope.launch {
        LawyerSettings.clearNoticeSearchHistory(ctx)
        toast("تم مسح سجل البحث")
    }

    fun removeAdenCassationHistory(term: String) = viewModelScope.launch {
        LawyerSettings.removeAdenCassationSearch(ctx, term)
    }

    fun clearAdenCassationHistory() = viewModelScope.launch {
        LawyerSettings.clearAdenCassationSearchHistory(ctx)
        toast("تم مسح سجل البحث")
    }

    // ===================== السجلات المحفوظة =====================

    val savedLawyers: StateFlow<List<SavedLawyer>> =
        repo.savedLawyerDao.all()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val savedCassations: StateFlow<List<SavedCassation>> =
        repo.savedCassationDao.all()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val savedNotices: StateFlow<List<com.josephlawyer.app.online.data.SavedNotice>> =
        repo.savedNoticeDao.all()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val savedAdenCassations: StateFlow<List<SavedAdenCassation>> =
        repo.savedAdenCassationDao.all()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val savedJudicialRules: StateFlow<List<SavedJudicialRule>> =
        repo.savedJudicialRuleDao.all()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val savedLawArticles: StateFlow<List<SavedLawArticle>> =
        repo.savedLawArticleDao.all()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** هل هذا المحامي محفوظ بالفعل؟ (يُحسب من القائمة المحفوظة مباشرةً) */
    fun isLawyerSaved(l: LawyerRecord): Boolean =
        savedLawyers.value.any { it.registryNo == l.registryNo && it.name == l.name }

    fun isCassationSaved(smsCode: String): Boolean =
        savedCassations.value.any { it.smsCode == smsCode }

    fun isJudicialRuleSaved(serial: String): Boolean =
        savedJudicialRules.value.any { it.serial == serial }

    fun isLawArticleSaved(serial: String): Boolean =
        savedLawArticles.value.any { it.serial == serial }

    fun toggleSaveLawArticle(
        article: SavedLawArticle,
        savedMessage: String = "تم حفظ المادة في المحفوظات",
        removedMessage: String = "تم إلغاء حفظ المادة",
    ) = viewModelScope.launch {
        val existing = repo.savedLawArticleDao.find(article.serial)
        if (existing != null) {
            repo.savedLawArticleDao.delete(existing)
            toast(removedMessage)
        } else {
            repo.savedLawArticleDao.insert(article.copy(id = 0, savedAt = System.currentTimeMillis()))
            toast(savedMessage)
        }
    }

    fun deleteSavedLawArticle(
        article: SavedLawArticle,
        removedMessage: String = "تم حذف المادة من المحفوظات",
    ) = viewModelScope.launch {
        repo.savedLawArticleDao.delete(article)
        toast(removedMessage)
    }

    fun updateSavedLawArticleNote(
        article: SavedLawArticle,
        note: String,
        savedMessage: String = "تم حفظ الملاحظة",
    ) = viewModelScope.launch {
        repo.savedLawArticleDao.insert(article.copy(note = note))
        toast(savedMessage)
    }

    fun toggleSaveJudicialRule(rule: SavedJudicialRule) = viewModelScope.launch {
        val existing = repo.savedJudicialRuleDao.find(rule.serial)
        if (existing != null) {
            repo.savedJudicialRuleDao.delete(existing)
            toast("تم إلغاء حفظ القاعدة")
        } else {
            repo.savedJudicialRuleDao.insert(rule.copy(id = 0, savedAt = System.currentTimeMillis()))
            toast("تم حفظ القاعدة في المحفوظات")
        }
    }

    fun deleteSavedJudicialRule(rule: SavedJudicialRule) = viewModelScope.launch {
        repo.savedJudicialRuleDao.delete(rule)
        toast("تم حذف القاعدة من المحفوظات")
    }

    fun updateSavedJudicialRuleNote(rule: SavedJudicialRule, note: String) = viewModelScope.launch {
        repo.savedJudicialRuleDao.insert(rule.copy(note = note))
        toast("تم حفظ الملاحظة")
    }

    /** حفظ أو إلغاء حفظ ملف محامٍ (تبديل) */
    fun toggleSaveLawyer(l: LawyerRecord) = viewModelScope.launch {
        val existing = repo.savedLawyerDao.find(l.registryNo, l.name)
        if (existing != null) {
            repo.savedLawyerDao.delete(existing)
            toast("تم إلغاء حفظ المحامي")
        } else {
            repo.savedLawyerDao.insert(
                SavedLawyer(
                    registryNo = l.registryNo, name = l.name, degree = l.degree, branch = l.branch,
                    mobile = l.mobile, mobile2 = l.mobile2, yo = l.yo, sabafon = l.sabafon,
                    why = l.why, office = l.office, home = l.home, fax = l.fax,
                    address = l.address, email = l.email,
                ),
            )
            toast("تم حفظ المحامي في الدليل")
        }
    }

    fun deleteSavedLawyer(l: SavedLawyer) = viewModelScope.launch {
        repo.savedLawyerDao.delete(l)
        toast("تم حذف المحامي من المحفوظات")
    }

    fun updateSavedLawyerNote(l: SavedLawyer, note: String) = viewModelScope.launch {
        repo.savedLawyerDao.insert(l.copy(note = note))
        toast("تم حفظ الملاحظة")
    }

    /** حفظ أو إلغاء حفظ قضية نقض (تبديل) */
    fun toggleSaveCassation(d: CassationDetail) = viewModelScope.launch {
        val existing = repo.savedCassationDao.find(d.smsCode)
        if (existing != null) {
            repo.savedCassationDao.delete(existing)
            toast("تم إلغاء حفظ القضية")
        } else {
            repo.savedCassationDao.insert(
                SavedCassation(
                    smsCode = d.smsCode, appellant = d.appellant, respondent = d.respondent,
                    caseType = d.caseType, receivedDate = d.receivedDate, status = d.status,
                ),
            )
            toast("تم حفظ القضية في الدليل")
        }
    }

    fun deleteSavedCassation(c: SavedCassation) = viewModelScope.launch {
        repo.savedCassationDao.delete(c)
        toast("تم حذف القضية من المحفوظات")
    }

    fun updateSavedCassationNote(c: SavedCassation, note: String) = viewModelScope.launch {
        repo.savedCassationDao.insert(c.copy(note = note))
        toast("تم حفظ الملاحظة")
    }

    /**
     * تحديث حالة قضية محفوظة من موقع المحكمة العليا.
     * مفيد لمتابعة ما إذا كانت القضية قد فُصل فيها بعد الحفظ.
     */
    fun refreshSavedCassation(c: SavedCassation) = viewModelScope.launch {
        _refreshingCode.value = c.smsCode
        try {
            val fresh = OnlineRepository.cassationDetail(c.smsCode)
            if (fresh.smsCode.isBlank() && fresh.appellant.isBlank()) {
                toast("تعذر تحديث القضية — لم تُرجع المحكمة بيانات")
            } else {
                val changed = fresh.status != c.status
                repo.savedCassationDao.insert(
                    c.copy(
                        appellant = fresh.appellant.ifBlank { c.appellant },
                        respondent = fresh.respondent.ifBlank { c.respondent },
                        caseType = fresh.caseType.ifBlank { c.caseType },
                        receivedDate = fresh.receivedDate.ifBlank { c.receivedDate },
                        status = fresh.status.ifBlank { c.status },
                    ),
                )
                toast(if (changed) "تغيّرت حالة القضية: ${fresh.statusLabel}" else "الحالة لم تتغير")
            }
        } catch (e: Exception) {
            toast(OnlineRepository.errorMessage(e))
        } finally {
            _refreshingCode.value = null
        }
    }

    /** رقم القضية الجاري تحديثها (لعرض مؤشر دوران على البطاقة) */
    private val _refreshingCode = MutableStateFlow<String?>(null)
    val refreshingCode: StateFlow<String?> = _refreshingCode.asStateFlow()

    // ===================== دليل المحامين =====================

    private val _lawyerQuery = MutableStateFlow("")
    val lawyerQuery: StateFlow<String> = _lawyerQuery.asStateFlow()

    private val _lawyers = MutableStateFlow<NetState<LawyerPage>>(NetState.Idle)
    val lawyers: StateFlow<NetState<LawyerPage>> = _lawyers.asStateFlow()

    /** جارٍ جلب المزيد من السجلات (لا يستبدل النتائج المعروضة) */
    private val _loadingMoreLawyers = MutableStateFlow(false)
    val loadingMoreLawyers: StateFlow<Boolean> = _loadingMoreLawyers.asStateFlow()

    /** فلتر الفرع المطبّق محليًا على النتائج */
    private val _lawyerBranchFilter = MutableStateFlow("الكل")
    val lawyerBranchFilter: StateFlow<String> = _lawyerBranchFilter.asStateFlow()

    /** المحامي المعروض في الورقة السفلية */
    private val _selectedLawyer = MutableStateFlow<LawyerRecord?>(null)
    val selectedLawyer: StateFlow<LawyerRecord?> = _selectedLawyer.asStateFlow()

    private var lawyerJob: Job? = null

    fun setLawyerQuery(q: String) { _lawyerQuery.value = q }

    fun setLawyerBranchFilter(b: String) { _lawyerBranchFilter.value = b }

    fun selectLawyer(l: LawyerRecord?) { _selectedLawyer.value = l }

    /**
     * فتح ورقة تفاصيل محامٍ محفوظ بنفس طريقة عرض نتائج البحث تمامًا.
     * تُحوَّل بيانات المحامي المحفوظ إلى نفس نموذج نتيجة البحث ثم تُعرض في الورقة السفلية.
     */
    fun selectSavedLawyer(l: SavedLawyer) {
        _selectedLawyer.value = LawyerRecord(
            registryNo = l.registryNo, name = l.name, degree = l.degree, branch = l.branch,
            mobile = l.mobile, mobile2 = l.mobile2, yo = l.yo, sabafon = l.sabafon,
            why = l.why, office = l.office, home = l.home, fax = l.fax,
            address = l.address, email = l.email,
        )
    }

    /** تنفيذ بحث بمصطلح من سجل البحث */
    fun searchLawyersWith(term: String) {
        _lawyerQuery.value = term
        searchLawyers()
    }

    fun searchLawyers() {
        val q = _lawyerQuery.value.trim()
        if (q.isEmpty()) {
            _lawyers.value = NetState.Error("الرجاء إدخال لقب المحامي للبحث")
            return
        }
        lawyerJob?.cancel()
        _lawyerBranchFilter.value = "الكل"
        _loadingMoreLawyers.value = false
        _lawyers.value = NetState.Loading
        lawyerJob = viewModelScope.launch {
            _lawyers.value = try {
                val page = OnlineRepository.searchLawyers(q, 1)
                // يُحفظ المصطلح في السجل فقط عند نجاح الطلب
                LawyerSettings.addLawyerSearch(ctx, q)
                NetState.Success(page)
            } catch (e: Exception) {
                NetState.Error(OnlineRepository.errorMessage(e))
            }
        }
    }

    /**
     * جلب الصفحة التالية من سجل النقابة وإلحاقها بالنتائج الحالية.
     * يُستدعى عند الوصول لنهاية القائمة أو بالضغط على زر "عرض المزيد".
     */
    fun loadMoreLawyers() {
        val cur = _lawyers.value
        if (cur !is NetState.Success) return
        val page = cur.data
        if (!page.hasMore || _loadingMoreLawyers.value) return
        _loadingMoreLawyers.value = true
        viewModelScope.launch {
            try {
                val next = OnlineRepository.searchLawyers(page.query, page.loadedPages + 1)
                val merged = page.copy(
                    records = page.records + next.records,
                    loadedPages = next.loadedPages,
                    totalPages = next.totalPages,
                    totalCount = if (next.totalCount > 0) next.totalCount else page.totalCount,
                )
                _lawyers.value = NetState.Success(merged)
            } catch (_: Exception) {
                // نتجاهل فشل تحميل المزيد حتى لا تضيع النتائج المعروضة بالفعل
            } finally {
                _loadingMoreLawyers.value = false
            }
        }
    }

    fun clearLawyers() {
        lawyerJob?.cancel()
        _lawyerQuery.value = ""
        _lawyers.value = NetState.Idle
        _lawyerBranchFilter.value = "الكل"
        _loadingMoreLawyers.value = false
    }

    /** الفروع المتاحة ضمن النتائج الحالية (لبناء شرائح الفلترة) */
    fun availableBranches(): List<String> {
        val s = _lawyers.value
        if (s !is NetState.Success) return emptyList()
        return listOf("الكل") + s.data.records.map { it.branch }
            .filter { it.isNotBlank() }.distinct().sorted()
    }

    /**
     * النتائج بعد تطبيق فلتر الفرع، مرتّبة بحسب رقم القيد تنازليًا (الأحدث أولاً).
     * يُقارَن رقم القيد كقيمة رقمية لا نصية حتى يأتي القيد الأكبر (الأحدث) في المقدمة،
     * والسجلات التي لا تحمل رقم قيد صالحًا تُوضع في نهاية القائمة. وعند تساوي رقم القيد
     * يُرتّب بحسب الاسم لضمان ترتيب ثابت.
     */
    fun filteredLawyers(): List<LawyerRecord> {
        val s = _lawyers.value
        if (s !is NetState.Success) return emptyList()
        val f = _lawyerBranchFilter.value
        val list = if (f == "الكل") s.data.records else s.data.records.filter { it.branch == f }
        return list.sortedWith(
            compareByDescending<LawyerRecord> { it.registryNo.filter { c -> c.isDigit() }.toLongOrNull() ?: Long.MIN_VALUE }
                .thenBy { it.name },
        )
    }

    // ===================== دليل النقض =====================

    private val _cassQuery = MutableStateFlow("")
    val cassQuery: StateFlow<String> = _cassQuery.asStateFlow()

    private val _cassType = MutableStateFlow("0")
    val cassType: StateFlow<String> = _cassType.asStateFlow()

    private val _cassBranch = MutableStateFlow("0")
    val cassBranch: StateFlow<String> = _cassBranch.asStateFlow()

    private val _cassAppealNo = MutableStateFlow("")
    val cassAppealNo: StateFlow<String> = _cassAppealNo.asStateFlow()

    private val _cassation = MutableStateFlow<NetState<CassationPage>>(NetState.Idle)
    val cassation: StateFlow<NetState<CassationPage>> = _cassation.asStateFlow()

    /** جارٍ جلب دفعة إضافية من النتائج (لا يستبدل النتائج المعروضة) */
    private val _loadingMoreCassation = MutableStateFlow(false)
    val loadingMoreCassation: StateFlow<Boolean> = _loadingMoreCassation.asStateFlow()

    /** حالة تحميل التفاصيل داخل الورقة السفلية */
    private val _cassDetail = MutableStateFlow<NetState<CassationDetail>>(NetState.Idle)
    val cassDetail: StateFlow<NetState<CassationDetail>> = _cassDetail.asStateFlow()

    /** هل ورقة التفاصيل مفتوحة */
    private val _detailOpen = MutableStateFlow(false)
    val detailOpen: StateFlow<Boolean> = _detailOpen.asStateFlow()

    private var cassJob: Job? = null
    private var detailJob: Job? = null

    fun setCassQuery(q: String) { _cassQuery.value = q }
    fun setCassType(t: String) { _cassType.value = t }
    fun setCassBranch(b: String) { _cassBranch.value = b }
    fun setCassAppealNo(n: String) { _cassAppealNo.value = n.filter { it.isDigit() } }

    /** تنفيذ بحث بمصطلح من سجل البحث */
    fun searchCassationWith(term: String) {
        _cassQuery.value = term
        searchCassation()
    }

    fun searchCassation() {
        val q = _cassQuery.value.trim()
        if (q.isEmpty() && _cassAppealNo.value.isBlank()) {
            _cassation.value = NetState.Error("الرجاء إدخال اسم أحد الأطراف أو رقم الحكم الاستئنافي")
            return
        }
        cassJob?.cancel()
        _loadingMoreCassation.value = false
        _cassation.value = NetState.Loading
        cassJob = viewModelScope.launch {
            _cassation.value = try {
                val page = OnlineRepository.searchCassation(
                    query = q,
                    typeCode = _cassType.value,
                    branchCode = _cassBranch.value,
                    appealNo = _cassAppealNo.value,
                )
                if (q.isNotEmpty()) LawyerSettings.addCassationSearch(ctx, q)
                NetState.Success(page)
            } catch (e: Exception) {
                NetState.Error(OnlineRepository.errorMessage(e))
            }
        }
    }

    /**
     * جلب الدفعة التالية من نتائج النقض وإلحاقها بالنتائج الحالية تراكميًا،
     * بنفس أسلوب دليل المحامين (عرض المزيد) بدل التنقل بين صفحات منفصلة.
     */
    fun loadMoreCassation() {
        val cur = _cassation.value
        if (cur !is NetState.Success) return
        val prev = cur.data
        if (!prev.hasMore || _loadingMoreCassation.value) return
        _loadingMoreCassation.value = true
        viewModelScope.launch {
            try {
                val next = OnlineRepository.cassationPage(prev, prev.currentPage + 1)
                // إلحاق النتائج الجديدة بالسابقة مع استبعاد المكرر (حسب رقم SMS)
                if (next.results.isNotEmpty()) {
                    val seen = prev.results.mapTo(HashSet()) { it.smsCode }
                    val merged = prev.results + next.results.filter { seen.add(it.smsCode) }
                    _cassation.value = NetState.Success(
                        next.copy(
                            results = merged,
                            currentPage = next.currentPage,
                            totalPages = maxOf(next.totalPages, prev.totalPages),
                        ),
                    )
                }
                // فشل الجلب أو نتائج فارغة: نُبقي النتائج المعروضة كما هي دون خطأ
            } catch (_: Exception) {
                // نتجاهل فشل تحميل المزيد حتى لا تضيع النتائج المعروضة بالفعل
            } finally {
                _loadingMoreCassation.value = false
            }
        }
    }

    fun clearCassation() {
        cassJob?.cancel()
        _cassQuery.value = ""
        _cassAppealNo.value = ""
        _cassType.value = "0"
        _cassBranch.value = "0"
        _loadingMoreCassation.value = false
        _cassation.value = NetState.Idle
    }

    fun openDetail(smsCode: String) {
        detailJob?.cancel()
        _detailOpen.value = true
        _cassDetail.value = NetState.Loading
        detailJob = viewModelScope.launch {
            _cassDetail.value = try {
                NetState.Success(OnlineRepository.cassationDetail(smsCode))
            } catch (e: Exception) {
                NetState.Error(OnlineRepository.errorMessage(e))
            }
        }
    }

    /**
     * فتح ورقة تفاصيل قضية محفوظة بنفس طريقة عرض نتائج البحث تمامًا.
     * تُعرض البيانات المحفوظة فورًا دون إنترنت (بدل بطاقة جامدة مختصرة)،
     * مع محاولة تحديثها تلقائيًا من موقع المحكمة في الخلفية إن توفّر الاتصال.
     */
    fun openSavedDetail(c: SavedCassation) {
        detailJob?.cancel()
        _detailOpen.value = true
        // عرض البيانات المحفوظة مباشرةً كتفاصيل كاملة
        _cassDetail.value = NetState.Success(
            CassationDetail(
                appellant = c.appellant,
                respondent = c.respondent,
                caseType = c.caseType,
                receivedDate = c.receivedDate,
                smsCode = c.smsCode,
                status = c.status,
            ),
        )
        // تحديث صامت من الموقع إن أمكن (لا يُظهر خطأً إذا تعذّر الاتصال)
        if (c.smsCode.isNotBlank()) {
            detailJob = viewModelScope.launch {
                try {
                    val fresh = OnlineRepository.cassationDetail(c.smsCode)
                    if (fresh.smsCode.isNotBlank() || fresh.appellant.isNotBlank()) {
                        _cassDetail.value = NetState.Success(fresh)
                    }
                } catch (_: Exception) {
                    // نُبقي البيانات المحفوظة المعروضة دون تغيير عند تعذّر التحديث
                }
            }
        }
    }

    fun closeDetail() {
        detailJob?.cancel()
        _detailOpen.value = false
        _cassDetail.value = NetState.Idle
    }

    // ===================== 3. دليل البلاغات الواردة =====================

    private var noticeJob: Job? = null
    private val _noticeQuery = MutableStateFlow("")
    val noticeQuery: StateFlow<String> = _noticeQuery.asStateFlow()

    private val _notices = MutableStateFlow<NetState<com.josephlawyer.app.online.data.NoticePage>>(NetState.Idle)
    val notices: StateFlow<NetState<com.josephlawyer.app.online.data.NoticePage>> = _notices.asStateFlow()

    /** جارٍ جلب صفحة إضافية من دليل البلاغات دون استبدال النتائج المعروضة */
    private val _loadingMoreNotices = MutableStateFlow(false)
    val loadingMoreNotices: StateFlow<Boolean> = _loadingMoreNotices.asStateFlow()

    private val _selectedNotice = MutableStateFlow<com.josephlawyer.app.online.data.NoticeRecord?>(null)
    val selectedNotice: StateFlow<com.josephlawyer.app.online.data.NoticeRecord?> = _selectedNotice.asStateFlow()

    fun setNoticeQuery(q: String) { _noticeQuery.value = q }

    fun selectNotice(n: com.josephlawyer.app.online.data.NoticeRecord?) { _selectedNotice.value = n }

    /**
     * فتح ورقة تفاصيل بلاغ محفوظ بنفس طريقة عرض نتائج البحث تمامًا.
     * تُحوَّل بيانات البلاغ المحفوظ إلى نفس نموذج نتيجة البحث ثم تُعرض في الورقة السفلية.
     */
    fun selectSavedNotice(sn: com.josephlawyer.app.online.data.SavedNotice) {
        _selectedNotice.value = com.josephlawyer.app.online.data.NoticeRecord(
            reportNo = sn.reportNo,
            decisionNo = sn.decisionNo,
            name = sn.name,
            date = sn.date,
            decision = sn.decision,
        )
    }

    fun isNoticeSaved(n: com.josephlawyer.app.online.data.NoticeRecord): Boolean =
        savedNotices.value.any { it.reportNo == n.reportNo && it.decisionNo == n.decisionNo && it.name == n.name }

    fun toggleSaveNotice(n: com.josephlawyer.app.online.data.NoticeRecord) = viewModelScope.launch {
        val existing = repo.savedNoticeDao.find(n.reportNo, n.decisionNo, n.name)
        if (existing != null) {
            repo.savedNoticeDao.delete(existing)
            toast("تم إلغاء حفظ البلاغ")
        } else {
            repo.savedNoticeDao.insert(
                com.josephlawyer.app.online.data.SavedNotice(
                    reportNo = n.reportNo,
                    decisionNo = n.decisionNo,
                    name = n.name,
                    date = n.date,
                    decision = n.decision,
                ),
            )
            toast("تم حفظ البلاغ الوارد في المحفوظات")
        }
    }

    fun deleteSavedNotice(sn: com.josephlawyer.app.online.data.SavedNotice) = viewModelScope.launch {
        repo.savedNoticeDao.delete(sn)
        toast("تم حذف البلاغ من المحفوظات")
    }

    fun updateSavedNoticeNote(sn: com.josephlawyer.app.online.data.SavedNotice, note: String) = viewModelScope.launch {
        repo.savedNoticeDao.insert(sn.copy(note = note.trim()))
        toast("تم حفظ الملاحظة")
    }

    fun searchNoticesWith(term: String) {
        _noticeQuery.value = term
        searchNotices()
    }

    fun searchNotices() {
        val q = _noticeQuery.value.trim()
        if (q.isEmpty()) {
            _notices.value = NetState.Error("الرجاء إدخال لقب المحامي للبحث")
            return
        }
        noticeJob?.cancel()
        _loadingMoreNotices.value = false
        _notices.value = NetState.Loading
        noticeJob = viewModelScope.launch {
            _notices.value = try {
                val page = OnlineRepository.searchNotices(q, 1)
                if (q.isNotEmpty()) LawyerSettings.addNoticeSearch(ctx, q)
                NetState.Success(page)
            } catch (e: Exception) {
                NetState.Error(OnlineRepository.errorMessage(e))
            }
        }
    }

    /** تحميل الصفحة التالية من دليل البلاغات وإلحاقها بالنتائج الحالية. */
    fun loadMoreNotices() {
        val cur = _notices.value
        if (cur !is NetState.Success) return
        val page = cur.data
        if (!page.hasMore || _loadingMoreNotices.value) return
        _loadingMoreNotices.value = true
        viewModelScope.launch {
            try {
                val next = OnlineRepository.searchNotices(page.query, page.loadedPages + 1)
                _notices.value = NetState.Success(
                    page.copy(
                        records = page.records + next.records,
                        totalCount = if (next.totalCount > 0) next.totalCount else page.totalCount,
                        loadedPages = next.loadedPages,
                        totalPages = next.totalPages,
                    ),
                )
            } catch (e: Exception) {
                toast(OnlineRepository.errorMessage(e))
            } finally {
                _loadingMoreNotices.value = false
            }
        }
    }

    fun clearNotices() {
        noticeJob?.cancel()
        _noticeQuery.value = ""
        _notices.value = NetState.Idle
        _selectedNotice.value = null
        _loadingMoreNotices.value = false
    }

    // ===================== 4. دليل النقض - عدن =====================

    private var adenJob: Job? = null
    private var adenDetailJob: Job? = null

    private val _adenAppellant = MutableStateFlow("")
    val adenAppellant: StateFlow<String> = _adenAppellant.asStateFlow()

    private val _adenAgainst = MutableStateFlow("")
    val adenAgainst: StateFlow<String> = _adenAgainst.asStateFlow()

    private val _adenCassation = MutableStateFlow<NetState<AdenCassationPage>>(NetState.Idle)
    val adenCassation: StateFlow<NetState<AdenCassationPage>> = _adenCassation.asStateFlow()

    private val _adenDetailOpen = MutableStateFlow(false)
    val adenDetailOpen: StateFlow<Boolean> = _adenDetailOpen.asStateFlow()

    private val _adenDetail = MutableStateFlow<AdenCassationIssue?>(null)
    val adenDetail: StateFlow<AdenCassationIssue?> = _adenDetail.asStateFlow()

    private val _adenRefreshingId = MutableStateFlow<Long?>(null)
    val adenRefreshingId: StateFlow<Long?> = _adenRefreshingId.asStateFlow()

    fun setAdenAppellant(q: String) { _adenAppellant.value = q }
    fun setAdenAgainst(q: String) { _adenAgainst.value = q }

    fun isAdenCassationSaved(remoteId: Long): Boolean =
        savedAdenCassations.value.any { it.remoteId == remoteId }

    fun searchAdenCassationWith(term: String) {
        // سجل البحث يحفظ مصطلحًا واحدًا — نضعه في حقل الطاعن (البحث يعمل بأي طرف)
        _adenAppellant.value = term
        _adenAgainst.value = ""
        searchAdenCassation()
    }

    fun searchAdenCassation() {
        val a = _adenAppellant.value.trim()
        val b = _adenAgainst.value.trim()
        if (a.isEmpty() && b.isEmpty()) {
            _adenCassation.value = NetState.Error("الرجاء إدخال اسم الطاعن أو المطعون ضده")
            return
        }
        adenJob?.cancel()
        _adenCassation.value = NetState.Loading
        adenJob = viewModelScope.launch {
            _adenCassation.value = try {
                val page = OnlineRepository.searchAdenCassation(
                    appellantName = a,
                    againstAppellantName = b,
                )
                val historyTerm = a.ifBlank { b }
                if (historyTerm.isNotEmpty()) {
                    LawyerSettings.addAdenCassationSearch(ctx, historyTerm)
                }
                NetState.Success(page)
            } catch (e: Exception) {
                NetState.Error(OnlineRepository.errorMessage(e))
            }
        }
    }

    fun clearAdenCassation() {
        adenJob?.cancel()
        _adenAppellant.value = ""
        _adenAgainst.value = ""
        _adenCassation.value = NetState.Idle
        closeAdenDetail()
    }

    fun openAdenDetail(issue: AdenCassationIssue) {
        adenDetailJob?.cancel()
        _adenDetail.value = issue
        _adenDetailOpen.value = true
    }

    fun openSavedAdenDetail(c: SavedAdenCassation) {
        adenDetailJob?.cancel()
        _adenDetailOpen.value = true
        _adenDetail.value = AdenCassationIssue(
            id = c.remoteId,
            issueNumber = c.issueNumber,
            issueType = c.issueType,
            arrivalDateM = c.arrivalDateM,
            arrivalDateH = c.arrivalDateH,
            arrivalSide = c.arrivalSide,
            appellantName = c.appellantName,
            againstAppellantName = c.againstAppellantName,
            releaseDateM = c.releaseDateM,
            releaseDateH = c.releaseDateH,
            sentTo = c.sentTo,
        )
        // تحديث صامت من الخادم إن أمكن
        if (c.remoteId != 0L || c.appellantName.isNotBlank() || c.againstAppellantName.isNotBlank()) {
            adenDetailJob = viewModelScope.launch {
                try {
                    val fresh = OnlineRepository.refreshAdenCassation(
                        remoteId = c.remoteId,
                        issueNumber = c.issueNumber,
                        appellantName = c.appellantName,
                        againstAppellantName = c.againstAppellantName,
                    )
                    if (fresh != null) {
                        _adenDetail.value = fresh
                        // مزامنة النسخة المحفوظة دون إزعاج المستخدم
                        repo.savedAdenCassationDao.insert(
                            c.copy(
                                issueNumber = fresh.issueNumber.ifBlank { c.issueNumber },
                                issueType = fresh.issueType.ifBlank { c.issueType },
                                arrivalDateM = fresh.arrivalDateM.ifBlank { c.arrivalDateM },
                                arrivalDateH = fresh.arrivalDateH.ifBlank { c.arrivalDateH },
                                arrivalSide = fresh.arrivalSide.ifBlank { c.arrivalSide },
                                appellantName = fresh.appellantName.ifBlank { c.appellantName },
                                againstAppellantName = fresh.againstAppellantName.ifBlank { c.againstAppellantName },
                                releaseDateM = fresh.releaseDateM,
                                releaseDateH = fresh.releaseDateH,
                                sentTo = fresh.sentTo.ifBlank { c.sentTo },
                            ),
                        )
                    }
                } catch (_: Exception) {
                    // نُبقي البيانات المحفوظة
                }
            }
        }
    }

    fun closeAdenDetail() {
        adenDetailJob?.cancel()
        _adenDetailOpen.value = false
        _adenDetail.value = null
    }

    fun toggleSaveAdenCassation(issue: AdenCassationIssue) = viewModelScope.launch {
        val existing = repo.savedAdenCassationDao.find(issue.id)
        if (existing != null) {
            repo.savedAdenCassationDao.delete(existing)
            toast("تم إلغاء حفظ القضية")
        } else {
            repo.savedAdenCassationDao.insert(
                SavedAdenCassation(
                    remoteId = issue.id,
                    issueNumber = issue.issueNumber,
                    issueType = issue.issueType,
                    arrivalDateM = issue.arrivalDateM,
                    arrivalDateH = issue.arrivalDateH,
                    arrivalSide = issue.arrivalSide,
                    appellantName = issue.appellantName,
                    againstAppellantName = issue.againstAppellantName,
                    releaseDateM = issue.releaseDateM,
                    releaseDateH = issue.releaseDateH,
                    sentTo = issue.sentTo,
                ),
            )
            toast("تم حفظ القضية في الدليل")
        }
    }

    fun deleteSavedAdenCassation(c: SavedAdenCassation) = viewModelScope.launch {
        repo.savedAdenCassationDao.delete(c)
        toast("تم حذف القضية من المحفوظات")
    }

    fun updateSavedAdenCassationNote(c: SavedAdenCassation, note: String) = viewModelScope.launch {
        repo.savedAdenCassationDao.insert(c.copy(note = note))
        toast("تم حفظ الملاحظة")
    }

    fun refreshSavedAdenCassation(c: SavedAdenCassation) = viewModelScope.launch {
        _adenRefreshingId.value = c.remoteId
        try {
            val fresh = OnlineRepository.refreshAdenCassation(
                remoteId = c.remoteId,
                issueNumber = c.issueNumber,
                appellantName = c.appellantName,
                againstAppellantName = c.againstAppellantName,
            )
            if (fresh == null) {
                toast("تعذر تحديث القضية — لم تُرجع المحكمة بيانات")
            } else {
                val changed = fresh.releaseDateM != c.releaseDateM || fresh.sentTo != c.sentTo
                repo.savedAdenCassationDao.insert(
                    c.copy(
                        issueNumber = fresh.issueNumber.ifBlank { c.issueNumber },
                        issueType = fresh.issueType.ifBlank { c.issueType },
                        arrivalDateM = fresh.arrivalDateM.ifBlank { c.arrivalDateM },
                        arrivalDateH = fresh.arrivalDateH.ifBlank { c.arrivalDateH },
                        arrivalSide = fresh.arrivalSide.ifBlank { c.arrivalSide },
                        appellantName = fresh.appellantName.ifBlank { c.appellantName },
                        againstAppellantName = fresh.againstAppellantName.ifBlank { c.againstAppellantName },
                        releaseDateM = fresh.releaseDateM,
                        releaseDateH = fresh.releaseDateH,
                        sentTo = fresh.sentTo.ifBlank { c.sentTo },
                    ),
                )
                toast(if (changed) "تغيّرت حالة القضية: ${fresh.statusLabel}" else "الحالة لم تتغير")
            }
        } catch (e: Exception) {
            toast(OnlineRepository.errorMessage(e))
        } finally {
            _adenRefreshingId.value = null
        }
    }
}
