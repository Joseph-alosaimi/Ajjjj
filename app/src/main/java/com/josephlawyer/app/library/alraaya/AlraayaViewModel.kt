package com.josephlawyer.app.library.alraaya

import android.app.Application
import androidx.compose.runtime.mutableStateMapOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.josephlawyer.app.library.alraaya.data.AlraayaArticle
import com.josephlawyer.app.library.alraaya.data.AlraayaArticleLite
import com.josephlawyer.app.library.alraaya.data.AlraayaCategory
import com.josephlawyer.app.library.alraaya.data.AlraayaLawSummary
import com.josephlawyer.app.library.alraaya.data.AlraayaRepository
import com.josephlawyer.app.library.alraaya.data.SavedAlraayaArticle
import com.josephlawyer.app.core.data.local.RemoteAssets
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

data class AlraayaUiState(
    val loading: Boolean = false,
    // هل هذا أول تحميل لبيانات القسم (لعرض تلميح «يتم التجهيز مرة واحدة»)؟
    val firstTimeImport: Boolean = false,
    val error: String? = null,
    val allLaws: List<AlraayaLawSummary> = emptyList(),
    // قائمة خفيفة بدون الأقسام الضخمة (سريعة العرض والتصفح)
    val filteredArticles: List<AlraayaArticleLite> = emptyList(),
    val searchQuery: String = "",
    val currentLawName: String = "",
    val currentArticleCount: Int = 0,
    val savedArticles: List<SavedAlraayaArticle> = emptyList(),
)

class AlraayaViewModel(app: Application) : AndroidViewModel(app) {
    private val repository = AlraayaRepository(app)
    private val _state = MutableStateFlow(AlraayaUiState())
    val state: StateFlow<AlraayaUiState> = _state.asStateFlow()
    private var loadJob: Job? = null

    val noteDrafts = mutableStateMapOf<String, String>()
    val snackbar = MutableStateFlow<String?>(null)
    fun consumeSnackbar() { snackbar.value = null }

    init {
        // مصدر الحقيقة الوحيد للمحفوظات هو Room؛ لذلك تتزامن جميع شاشات القوانين
        // فورًا وتبقى المواد والملاحظات بعد الرجوع وإغلاق التطبيق وإعادة تشغيله.
        viewModelScope.launch {
            repository.savedArticles.collect { saved ->
                _state.value = _state.value.copy(savedArticles = saved)
            }
        }
    }

    // الأقسام التي اكتمل تحميلها في هذه الجلسة (لتجنّب إعادة الاستيراد/التحميل)
    private val loadedCategories = HashSet<AlraayaCategory>()

    /** استيراد ملفات قسم معين إلى Room (مرة واحدة فقط) */
    fun ensureCategoryLoaded(category: AlraayaCategory) {
        // إن سبق تحميل القسم في هذه الجلسة فلا نُعيد العمل (تصفّح سريع فورًا)
        if (loadedCategories.contains(category) && _state.value.allLaws.any { it.category == category.name }) {
            return
        }
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            // كشف أول استيراد لعرض تلميح «التجهيز مرة واحدة»
            val needsImport = runCatching { repository.categoryNeedsImport(category) }.getOrDefault(false)
            _state.value = _state.value.copy(loading = true, firstTimeImport = needsImport, error = null)
            runCatching {
                // تنزيل كل ملفات القسم دفعة واحدة ثم استيرادها، كما في موسوعة القوانين.
                repository.ensureCategoryImported(category)
            }
                .onSuccess {
                    val laws = repository.lawsByCategory(category)
                    loadedCategories.add(category)
                    _state.value = _state.value.copy(loading = false, firstTimeImport = false, allLaws = laws)
                }
                .onFailure { e ->
                    _state.value = _state.value.copy(loading = false, firstTimeImport = false, error = RemoteAssets.userMessage(e))
                }
        }
    }

    /** استيراد كل الملفات (للصفحة الرئيسية) */
    fun ensureAllLoaded() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            runCatching { repository.ensureAllImported() }
                .onSuccess {
                    val laws = repository.allLaws()
                    _state.value = _state.value.copy(loading = false, allLaws = laws)
                }
                .onFailure { e ->
                    _state.value = _state.value.copy(loading = false, error = RemoteAssets.userMessage(e))
                }
        }
    }

    fun retry(category: AlraayaCategory?) {
        if (category != null) ensureCategoryLoaded(category)
        else ensureAllLoaded()
    }

    /** فتح قانون — تحميل مواده من Room */
    fun openLaw(lawName: String) {
        // إن كان القانون نفسه محمّلًا بالفعل بلا بحث، لا نُعيد التحميل (تصفّح فوري)
        if (_state.value.currentLawName == lawName &&
            _state.value.searchQuery.isBlank() &&
            cachedLawName == lawName &&
            cachedLite.isNotEmpty()
        ) {
            _state.value = _state.value.copy(loading = false, filteredArticles = cachedLite, currentArticleCount = cachedLite.size)
            return
        }
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, currentLawName = lawName, searchQuery = "", filteredArticles = emptyList())
            runCatching {
                repository.articlesLite(lawName, "")
            }.onSuccess { lite ->
                cachedLawName = lawName
                cachedLite = lite
                _state.value = _state.value.copy(loading = false, filteredArticles = lite, currentArticleCount = lite.size)
            }.onFailure { e ->
                _state.value = _state.value.copy(loading = false, error = RemoteAssets.userMessage(e))
            }
        }
    }

    // كاش القائمة الخفيفة لآخر قانون فُتح — يجعل التصفّح والرجوع فوريًا دون إعادة استعلام
    private var cachedLawName: String? = null
    private var cachedLite: List<AlraayaArticleLite> = emptyList()

    /** البحث في نصوص المواد فقط (قائمة خفيفة سريعة) */
    fun search(query: String) {
        val lawName = _state.value.currentLawName
        if (lawName.isBlank()) return
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.value = _state.value.copy(searchQuery = query)
            runCatching {
                // بحث فوري داخل الكاش إن توفّر، وإلا من Room
                if (query.isBlank() && cachedLawName == lawName) cachedLite
                else if (cachedLawName == lawName && cachedLite.isNotEmpty()) {
                    val terms = query.split(' ').filter { it.isNotBlank() }
                    if (terms.isEmpty()) cachedLite
                    else repository.articlesLite(lawName, query)
                } else repository.articlesLite(lawName, query)
            }.onSuccess { lite ->
                _state.value = _state.value.copy(filteredArticles = lite)
            }
        }
    }

    /** جلب مادة كاملة (مع أقسامها) عند فتح تفاصيلها فقط — لتفادي تحميل كل الأقسام مسبقًا. */
    suspend fun fullArticle(id: Long): AlraayaArticle? = repository.articleFull(id)

    fun lawsByCategory(category: String): List<AlraayaLawSummary> {
        return _state.value.allLaws.filter { it.category == category }
    }

    // ═══ المحفوظات الدائمة (Room) ═══
    fun toggleSave(article: AlraayaArticle, lawName: String, isJudicialRule: Boolean = false) = viewModelScope.launch {
        val key = "$lawName#${article.articleNumber}"
        val itemName = if (isJudicialRule) "القاعدة القضائية" else "المادة"
        if (repository.savedByKey(key) != null) {
            repository.deleteSaved(key)
            snackbar.value = "تم إلغاء حفظ $itemName"
        } else {
            repository.saveArticle(
                SavedAlraayaArticle(
                    key = key,
                    lawName = lawName,
                    article = article,
                    savedAt = System.currentTimeMillis(),
                ),
            )
            snackbar.value = "تم حفظ $itemName في المحفوظات"
        }
    }

    fun isSaved(article: AlraayaArticle, lawName: String): Boolean =
        _state.value.savedArticles.any { it.key == "$lawName#${article.articleNumber}" }

    /** حفظ/إلغاء من عنصر القائمة الخفيف — يجلب المادة الكاملة عند الحفظ لأول مرة. */
    fun toggleSaveLite(lite: AlraayaArticleLite, lawName: String, isJudicialRule: Boolean = false) = viewModelScope.launch {
        val key = "$lawName#${lite.articleNumber}"
        val itemName = if (isJudicialRule) "القاعدة القضائية" else "المادة"
        if (repository.savedByKey(key) != null) {
            repository.deleteSaved(key)
            snackbar.value = "تم إلغاء حفظ $itemName"
        } else {
            val full = repository.articleFull(lite.id)
                ?: AlraayaArticle(lite.articleNumber, lite.articleText, emptyMap())
            repository.saveArticle(
                SavedAlraayaArticle(
                    key = key,
                    lawName = lawName,
                    article = full,
                    savedAt = System.currentTimeMillis(),
                ),
            )
            snackbar.value = "تم حفظ $itemName في المحفوظات"
        }
    }

    fun isSavedNumber(articleNumber: String, lawName: String): Boolean =
        _state.value.savedArticles.any { it.key == "$lawName#$articleNumber" }

    fun deleteSaved(saved: SavedAlraayaArticle, isJudicialRule: Boolean = false) = viewModelScope.launch {
        repository.deleteSaved(saved.key)
        snackbar.value = if (isJudicialRule) "تم حذف القاعدة القضائية من المحفوظات" else "تم حذف المادة من المحفوظات"
    }

    fun updateNote(saved: SavedAlraayaArticle, note: String) = viewModelScope.launch {
        repository.updateSavedNote(saved.key, note)
        snackbar.value = "تم حفظ الملاحظة"
    }

    fun savedForLaw(lawName: String): List<SavedAlraayaArticle> =
        _state.value.savedArticles.filter { it.lawName == lawName }
}
