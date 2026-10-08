package com.josephlawyer.app.library.encyclopedia

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.josephlawyer.app.library.encyclopedia.data.EncyclopediaRepository
import com.josephlawyer.app.library.encyclopedia.data.LawArticle
import com.josephlawyer.app.library.encyclopedia.data.LawDocumentInfo
import com.josephlawyer.app.library.encyclopedia.data.LawDocumentSummary
import com.josephlawyer.app.library.encyclopedia.data.LawIndexOption
import com.josephlawyer.app.library.encyclopedia.data.buildLawDocumentInfo
import com.josephlawyer.app.library.encyclopedia.data.isLaterAmendmentText
import com.josephlawyer.app.core.data.local.RemoteAssets
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** حالة الشاشة مستقلة عن Compose وتبقى مستقرة أثناء إعادة التركيب والتنقل. */
data class LawsUiState(
    val sourceAsset: String = "",
    val loading: Boolean = true,
    val error: String? = null,
    val documents: List<LawDocumentSummary> = emptyList(),
    val totalArticles: Int = 0,
    val documentQuery: String = "",
    val openedDocument: LawDocumentSummary? = null,
    val documentInfo: LawDocumentInfo? = null,
    val indexOptions: List<LawIndexOption> = emptyList(),
    val selectedIndexKey: String = "الكل",
    val articleQuery: String = "",
    val articles: List<LawArticle> = emptyList(),
    val amendmentArticleSerials: Set<String> = emptySet(),
    val articleCount: Int = 0,
)

class LawsViewModel(app: Application) : AndroidViewModel(app) {
    private val repository = EncyclopediaRepository(app)
    private val _state = MutableStateFlow(LawsUiState())
    val state: StateFlow<LawsUiState> = _state.asStateFlow()
    private var loadJob: Job? = null
    private var articleJob: Job? = null

    fun loadSource(sourceAsset: String) {
        if (_state.value.sourceAsset == sourceAsset && !_state.value.loading && _state.value.error == null) return
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.value = LawsUiState(sourceAsset = sourceAsset, loading = true)
            runCatching {
                repository.ensureImported(sourceAsset)
                repository.documents(sourceAsset, "")
            }.onSuccess { documents ->
                _state.value = _state.value.copy(
                    loading = false,
                    documents = documents,
                    totalArticles = documents.sumOf { it.count },
                )
            }.onFailure { error ->
                _state.value = _state.value.copy(
                    loading = false,
                    error = RemoteAssets.userMessage(error),
                )
            }
        }
    }

    fun retry() {
        val source = _state.value.sourceAsset
        if (source.isNotBlank()) {
            _state.value = LawsUiState()
            loadSource(source)
        }
    }

    fun searchDocuments(query: String) {
        val snapshot = _state.value
        if (snapshot.sourceAsset.isBlank()) return
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.value = snapshot.copy(loading = true, documentQuery = query, error = null)
            runCatching { repository.documents(snapshot.sourceAsset, query) }
                .onSuccess { documents ->
                    _state.value = _state.value.copy(loading = false, documents = documents)
                }
                .onFailure { error ->
                    _state.value = _state.value.copy(loading = false, error = RemoteAssets.userMessage(error))
                }
        }
    }

    fun openDocument(document: LawDocumentSummary) {
        val snapshot = _state.value
        articleJob?.cancel()
        articleJob = viewModelScope.launch {
            _state.value = snapshot.copy(
                loading = true,
                error = null,
                openedDocument = document,
                documentInfo = null,
                selectedIndexKey = "الكل",
                articleQuery = "",
                articles = emptyList(),
                articleCount = document.count,
            )
            runCatching {
                val index = repository.documentIndex(snapshot.sourceAsset, document.documentKey)
                val articles = repository.articles(snapshot.sourceAsset, document.documentKey, "الكل", "")
                index to articles
            }.onSuccess { (index, articles) ->
                // نعزل مواد التعديلات في شريط طيّ مستقل فقط إذا كانت الوثيقة تضم
                // مواد أصلية أيضًا (وإلا فالوثيقة كلها تعديل مستقل ولا يصح إخفاؤها).
                val amendmentSerials = articles.filter { it.isLaterAmendmentText() }.map { it.serial }.toSet()
                val hasOriginals = articles.any { it.serial !in amendmentSerials }
                _state.value = _state.value.copy(
                    loading = false,
                    indexOptions = index,
                    documentInfo = buildLawDocumentInfo(document, articles),
                    articles = articles,
                    amendmentArticleSerials = if (hasOriginals) amendmentSerials else emptySet(),
                    articleCount = articles.size,
                )
            }.onFailure { error ->
                _state.value = _state.value.copy(loading = false, error = RemoteAssets.userMessage(error))
            }
        }
    }

    fun closeDocument() {
        articleJob?.cancel()
        _state.value = _state.value.copy(
            openedDocument = null,
            documentInfo = null,
            indexOptions = emptyList(),
            selectedIndexKey = "الكل",
            articleQuery = "",
            articles = emptyList(),
            amendmentArticleSerials = emptySet(),
            articleCount = 0,
            error = null,
        )
    }

    fun filterArticles(query: String = _state.value.articleQuery, indexKey: String = _state.value.selectedIndexKey) {
        val snapshot = _state.value
        val document = snapshot.openedDocument ?: return
        articleJob?.cancel()
        articleJob = viewModelScope.launch {
            _state.value = snapshot.copy(
                loading = true,
                error = null,
                articleQuery = query,
                selectedIndexKey = indexKey,
            )
            runCatching {
                repository.articles(snapshot.sourceAsset, document.documentKey, indexKey, query)
            }.onSuccess { articles ->
                _state.value = _state.value.copy(
                    loading = false,
                    articles = articles,
                    articleCount = articles.size,
                )
            }.onFailure { error ->
                _state.value = _state.value.copy(loading = false, error = RemoteAssets.userMessage(error))
            }
        }
    }
}
