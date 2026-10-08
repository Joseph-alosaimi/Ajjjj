package com.josephlawyer.app.office.viewmodel

import com.josephlawyer.app.core.data.Repository

/**
 * ===================== تجزئة AppViewModel: مزوّد الاقتراحات =====================
 *
 * التخزين المؤقت للاقتراحات في الذاكرة + استعلامات البحث بالبادئة، منقولة حرفيًا
 * من [AppViewModel]. نوع البيانات يبقى [AppViewModel.SuggestionData] كما هو حتى
 * لا يتغيّر توقيع [SharedState.suggestionCache] المستخدم من الـ ViewModels الأخرى.
 */
internal class SuggestionsProvider(private val repo: Repository) {
    private fun uniq(values: List<String>): List<String> =
        values.map { it.trim() }.filter { it.isNotEmpty() }.distinct().sorted()

    // ===== التخزين المؤقت للاقتراحات (Memory Cache) =====
    // تُحمّل مرة واحدة عند أول استخدام وتُخزّن في الذاكرة،
    // وتُحدّث فقط عند إضافة أو حذف بيانات (إبطال ذاكرة التخزين المؤقت).
    // تستخدم استعلامات عمود واحد فقط (SELECT DISTINCT column) بدلاً من تحميل الكيانات كاملة.

    @Volatile
    private var suggestionCache: AppViewModel.SuggestionData? = null

    /** تحميل جميع الاقتراحات من قاعدة البيانات (استعلامات عمود واحد فقط) */
    private suspend fun loadSuggestions(): AppViewModel.SuggestionData {
        return AppViewModel.SuggestionData(
            courts = uniq(repo.caseDao.distinctCourts() + repo.sessionDao.distinctCourts() + repo.judgmentDao.distinctCourts()),
            opponents = uniq(repo.caseDao.distinctOpponents()),
            judges = uniq(repo.caseDao.distinctJudgeNames() + repo.sessionDao.distinctJudgeNames()),
            purposes = uniq(repo.sessionDao.distinctPurposes()),
            decisions = uniq(repo.sessionDao.distinctDecisions()),
            caseTitles = uniq(repo.caseDao.distinctTitles()),
            addresses = uniq(repo.clientDao.distinctAddresses()),
            clientNames = uniq(repo.clientDao.distinctNames()),
        )
    }

    /** الحصول على الاقتراحات المخزّنة مؤقتًا، أو تحميلها إذا لم تكن محمّلة بعد */
    private suspend fun suggestions(): AppViewModel.SuggestionData {
        // أولوية للـ SharedState (يستخدمه الـ ViewModels المتخصصة)
        return SharedState.suggestionCache ?: loadSuggestions().also {
            SharedState.suggestionCache = it
            suggestionCache = it
        }
    }

    /** إبطال ذاكرة التخزين المؤقت — يُستدعى بعد أي عملية حفظ أو حذف */
    fun invalidateSuggestionCache() {
        suggestionCache = null
        SharedState.invalidateSuggestionCache()
    }

    // الاقتراحات المخزّنة مؤقتًا — تستخدم الذاكرة بدلاً من الاستعلام في كل مرة
    suspend fun courtSuggestions(): List<String> = suggestions().courts
    suspend fun opponentSuggestions(): List<String> = suggestions().opponents
    suspend fun judgeSuggestions(): List<String> = suggestions().judges
    suspend fun purposeSuggestions(): List<String> = suggestions().purposes
    suspend fun decisionSuggestions(): List<String> = suggestions().decisions
    suspend fun caseTitleSuggestions(): List<String> = suggestions().caseTitles
    suspend fun addressSuggestions(): List<String> = suggestions().addresses
    suspend fun clientNameSuggestions(): List<String> = suggestions().clientNames

    // الاستعلامات الذكية — بحث في قاعدة البيانات بالبادئة فقط (WHERE column LIKE 'prefix%')
    // تُستخدم عند الحاجة للاستعلام المباشر دون الاعتماد على الذاكرة المؤقتة
    suspend fun searchCourts(prefix: String): List<String> =
        uniq(repo.caseDao.searchCourts(prefix) + repo.sessionDao.searchCourts(prefix) + repo.judgmentDao.searchCourts(prefix))
    suspend fun searchOpponents(prefix: String): List<String> = uniq(repo.caseDao.searchOpponents(prefix))
    suspend fun searchJudges(prefix: String): List<String> =
        uniq(repo.caseDao.searchJudgeNames(prefix) + repo.sessionDao.searchJudgeNames(prefix))
    suspend fun searchPurposes(prefix: String): List<String> = uniq(repo.sessionDao.searchPurposes(prefix))
    suspend fun searchDecisions(prefix: String): List<String> = uniq(repo.sessionDao.searchDecisions(prefix))
    suspend fun searchCaseTitles(prefix: String): List<String> = uniq(repo.caseDao.searchTitles(prefix))
    suspend fun searchAddresses(prefix: String): List<String> = uniq(repo.clientDao.searchAddresses(prefix))
    suspend fun searchClientNames(prefix: String): List<String> = uniq(repo.clientDao.searchNames(prefix))

}
