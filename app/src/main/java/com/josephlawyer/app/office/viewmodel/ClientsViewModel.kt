package com.josephlawyer.app.office.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.josephlawyer.app.core.data.CaseEntity
import com.josephlawyer.app.core.data.Client
import com.josephlawyer.app.core.data.LawyerSettings
import com.josephlawyer.app.core.di.AppContainer
import com.josephlawyer.app.core.util.matchesArabicSearch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * ViewModel متخصص بعمليات الموكلين (Clients).
 * يفصل منطق الموكلين عن [AppViewModel] لتسهيل الصيانة وتقليل حجم إعادة التجميع،
 * مع مشاركة [SharedState] (snackbar + ذاكرة الاقتراحات) مع باقي الـ ViewModels.
 */
class ClientsViewModel(app: Application) : AndroidViewModel(app) {

    private val app: Application get() = getApplication()
    private val repo = AppContainer.get(app).officeRepository

    companion object {
        private const val PAGE_SIZE = 20
    }

    val clientDraft = ClientFormState()

    fun clearDraftClient() = clientDraft.clear()

    val clients: StateFlow<List<Client>> = repo.clientDao.all()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val cases: StateFlow<List<CaseEntity>> = repo.caseDao.all()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _clientQuery = MutableStateFlow("")
    private val _clientPageLimit = MutableStateFlow(PAGE_SIZE)
    @Volatile private var lastClientCount = 0

    fun setClientQuery(q: String) {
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

    private suspend fun noteDataChanged() {
        LawyerSettings.markDataChanged(app)
    }

    fun saveClient(c: Client) = viewModelScope.launch {
        repo.clientDao.upsert(c)
        noteDataChanged()
        SharedState.invalidateSuggestionCache()
        SharedState.toast("تم حفظ الموكل")
    }

    fun deleteClient(c: Client) = viewModelScope.launch {
        repo.clientDao.delete(c)
        noteDataChanged()
        SharedState.invalidateSuggestionCache()
        SharedState.toast("تم حذف الموكل")
    }

    suspend fun clientsForExport(): List<Client> = repo.clientDao.allOnce()

    suspend fun findDuplicateClient(name: String, excludeId: Long): Client? {
        return repo.clientDao.findByName(name.trim(), excludeId).firstOrNull()
    }

    suspend fun clientNameById(id: Long?): String {
        if (id == null) return "بدون موكل"
        return repo.clientDao.byIdOnce(id)?.name ?: "بدون موكل"
    }

    suspend fun hasOfficeFilesForClient(clientId: Long): Boolean =
        repo.officeFileDao.byClientId(clientId).isNotEmpty()

    fun saveClientAndUpdateOfficeFiles(c: Client) = viewModelScope.launch {
        val clientId = repo.clientDao.upsert(c)
        noteDataChanged()
        SharedState.invalidateSuggestionCache()
        SharedState.toast("تم حفظ الموكل")
    }

    /** بحث مباشر على العناوين بالبادئة */
    suspend fun searchAddresses(prefix: String): List<String> =
        repo.clientDao.searchAddresses(prefix).map { it.trim() }
            .filter { it.isNotEmpty() }.distinct().sorted()

    suspend fun addressSuggestions(): List<String> = searchAddresses("")

    /** بحث مباشر على أسماء الموكلين بالبادئة */
    suspend fun searchClientNames(prefix: String): List<String> =
        repo.clientDao.searchNames(prefix).map { it.trim() }
            .filter { it.isNotEmpty() }.distinct().sorted()
}