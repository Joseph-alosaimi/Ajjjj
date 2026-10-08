package com.josephlawyer.app.library.sanhoury

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.josephlawyer.app.core.data.local.RemoteAssets
import com.josephlawyer.app.library.encyclopedia.data.normalizedForLawSearch
import com.josephlawyer.app.library.sanhoury.data.SanhouryDocument
import com.josephlawyer.app.library.sanhoury.data.SanhouryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** حالة شاشة قراءة مجلد من موسوعة السنهوري. */
data class SanhouryUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val document: SanhouryDocument? = null,
    /** فهارس نتائج البحث الحالية داخل قائمة blocks (فارغة إن لا يوجد بحث نشط) */
    val searchQuery: String = "",
    val searchMatches: List<Int> = emptyList(),
    val activeMatchPosition: Int = 0,
)

class SanhouryViewModel(app: Application) : AndroidViewModel(app) {
    private val repository = SanhouryRepository(app)
    private val _state = MutableStateFlow(SanhouryUiState())
    val state: StateFlow<SanhouryUiState> = _state.asStateFlow()
    private var loadJob: Job? = null

    /** طلب تمرير لمرة واحدة إلى فهرس معيّن (يُستهلك فورًا في الشاشة). */
    private val _scrollRequest = MutableStateFlow<Int?>(null)
    val scrollRequest: StateFlow<Int?> = _scrollRequest.asStateFlow()
    fun consumeScrollRequest() { _scrollRequest.value = null }

    // مصدر البيانات (مجلد الأصول واسم ملفاته). الافتراضي السنهوري؛ يُضبط لتبويب
    // «التعاليق» عبر configureSource قبل التحميل ليعيد استخدام نفس القارئ والنماذج.
    private var assetDir: String = "sanhoury"
    private var filePrefix: String = "sanhoury_vol"

    fun configureSource(dir: String, prefix: String) {
        assetDir = dir
        filePrefix = prefix
    }

    fun loadVolume(volume: Int) {
        if (_state.value.document?.volume == volume && !_state.value.loading) return
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.value = SanhouryUiState(loading = true)
            repository.loadVolume(volume, assetDir, filePrefix)
                .onSuccess { doc ->
                    _state.value = _state.value.copy(loading = false, document = doc, error = null)
                }
                .onFailure { e ->
                    _state.value = _state.value.copy(
                        loading = false,
                        error = RemoteAssets.userMessage(e),
                    )
                }
        }
    }

    fun retry(volume: Int) {
        _state.value = SanhouryUiState()
        loadVolume(volume)
    }

    /** طلب الانتقال إلى فهرس عنصر معيّن (من الفهرس أو من نتيجة بحث). */
    fun jumpTo(blockIndex: Int) {
        _scrollRequest.value = blockIndex
    }

    private var searchJob: Job? = null

    // فهرس بحث مطبّع لكل كتلة (يُبنى مرة واحدة لكل مجلد ويُخزّن مؤقتًا) — يوحّد صور
    // الهمزات والألف المقصورة والتاء المربوطة ويزيل التشكيل والتطويل، فيصبح البحث
    // العربي غير حسّاس لهذه الفروق.
    private var normalizedIndexVolume: Int? = null
    private var normalizedBlocks: List<String> = emptyList()

    private suspend fun ensureNormalizedIndex(doc: SanhouryDocument): List<String> {
        if (normalizedIndexVolume == doc.volume && normalizedBlocks.size == doc.blocks.size) {
            return normalizedBlocks
        }
        val built = withContext(Dispatchers.Default) {
            doc.blocks.map { it.text.normalizedForLawSearch() }
        }
        normalizedIndexVolume = doc.volume
        normalizedBlocks = built
        return built
    }

    fun search(query: String) {
        val doc = _state.value.document ?: return
        if (query.isBlank()) {
            searchJob?.cancel()
            _state.value = _state.value.copy(searchQuery = "", searchMatches = emptyList(), activeMatchPosition = 0)
            return
        }
        val raw = query.trim()
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            val matches = runCatching {
                val index = ensureNormalizedIndex(doc)
                withContext(Dispatchers.Default) {
                    // تطبيع الاستعلام بنفس قواعد النص، ثم مطابقة كل الكلمات (احتوائية)
                    // فلا يميّز بين (أ/إ/آ/ا) و(ى/ئ/ي) و(ه/ة) ويتجاهل التشكيل والتطويل.
                    val terms = raw.normalizedForLawSearch().split(' ').filter { it.isNotBlank() }
                    if (terms.isEmpty()) emptyList()
                    else index.indices.filter { idx ->
                        val hay = index[idx]
                        terms.all(hay::contains)
                    }
                }
            }.getOrDefault(emptyList())
            _state.value = _state.value.copy(searchQuery = raw, searchMatches = matches, activeMatchPosition = 0)
            matches.firstOrNull()?.let { jumpTo(it) }
        }
    }

    fun nextMatch() {
        val snapshot = _state.value
        if (snapshot.searchMatches.isEmpty()) return
        val nextPos = (snapshot.activeMatchPosition + 1) % snapshot.searchMatches.size
        _state.value = snapshot.copy(activeMatchPosition = nextPos)
        jumpTo(snapshot.searchMatches[nextPos])
    }

    fun previousMatch() {
        val snapshot = _state.value
        if (snapshot.searchMatches.isEmpty()) return
        val prevPos = (snapshot.activeMatchPosition - 1 + snapshot.searchMatches.size) % snapshot.searchMatches.size
        _state.value = snapshot.copy(activeMatchPosition = prevPos)
        jumpTo(snapshot.searchMatches[prevPos])
    }

    fun clearSearch() {
        _state.value = _state.value.copy(searchQuery = "", searchMatches = emptyList(), activeMatchPosition = 0)
    }
}
