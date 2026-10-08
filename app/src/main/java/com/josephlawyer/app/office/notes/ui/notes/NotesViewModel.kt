package com.josephlawyer.app.office.notes.ui.notes

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.josephlawyer.app.core.di.AppContainer
import com.josephlawyer.app.office.notes.data.model.Note
import com.josephlawyer.app.office.notes.data.repository.NotesRepository
import com.josephlawyer.app.office.notes.notification.OngoingNotificationHelper
import com.josephlawyer.app.office.notes.util.DateUtils
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class NotesUiState(
    val notes: List<Note> = emptyList(),
    val totalCount: Int = 0,
    val searchQuery: String = "",
    val selectedCategory: String = com.josephlawyer.app.office.notes.data.model.NotesCategoryKeys.ALL,
    val gregorianDate: String = "",
    val hijriDate: String = "",
    val isNotificationActive: Boolean = true
)

class NotesViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: NotesRepository = AppContainer.get(application).notesRepository

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow(com.josephlawyer.app.office.notes.data.model.NotesCategoryKeys.ALL)
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _currentGregorian = MutableStateFlow(DateUtils.getGregorianDateFormatted(context = application))
    val currentGregorian: StateFlow<String> = _currentGregorian.asStateFlow()

    private val _currentHijri = MutableStateFlow(DateUtils.getHijriDateFormatted(context = application))
    val currentHijri: StateFlow<String> = _currentHijri.asStateFlow()

    init {
        refreshDatesAndNotification()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val notesState: StateFlow<List<Note>> = combine(
        _searchQuery,
        _selectedCategory
    ) { query, category ->
        Pair(query, category)
    }.flatMapLatest { (query, category) ->
        when {
            query.isNotBlank() -> repository.searchNotes(query)
            category == com.josephlawyer.app.office.notes.data.model.NotesCategoryKeys.PINNED -> repository.pinnedNotes
            category != com.josephlawyer.app.office.notes.data.model.NotesCategoryKeys.ALL -> repository.getNotesByCategory(category)
            else -> repository.allNotes
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun refreshDatesAndNotification() {
        _currentGregorian.value = DateUtils.getGregorianDateFormatted(context = getApplication())
        _currentHijri.value = DateUtils.getHijriDateFormatted(context = getApplication())
        OngoingNotificationHelper.showOrUpdateNotification(getApplication())
    }

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
    }

    fun onCategorySelected(category: String) {
        _selectedCategory.value = category
    }

    fun saveNote(
        id: Long = 0,
        title: String,
        content: String,
        category: String,
        colorTag: Int,
        isPinned: Boolean
    ) {
        if (title.isBlank() && content.isBlank()) return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val gregorian = DateUtils.getGregorianDateFormatted(now, getApplication())
            val hijri = DateUtils.getHijriDateFormatted(now, getApplication())

            if (id == 0L) {
                val newNote = Note(
                    title = title.trim(),
                    content = content.trim(),
                    category = category,
                    colorTag = colorTag,
                    isPinned = isPinned,
                    createdAt = now,
                    updatedAt = now,
                    gregorianDate = gregorian,
                    hijriDate = hijri
                )
                repository.insertNote(newNote)
            } else {
                val existing = repository.getNoteById(id)
                val updatedNote = (existing ?: Note()).copy(
                    id = id,
                    title = title.trim(),
                    content = content.trim(),
                    category = category,
                    colorTag = colorTag,
                    isPinned = isPinned,
                    updatedAt = now
                )
                repository.updateNote(updatedNote)
            }

            // Keep notification refreshed
            refreshDatesAndNotification()
        }
    }

    fun togglePin(note: Note) {
        viewModelScope.launch {
            repository.togglePin(note.id, note.isPinned)
        }
    }

    fun deleteNote(note: Note) {
        viewModelScope.launch {
            repository.deleteNote(note)
        }
    }

    fun toggleCompleted(note: Note) {
        viewModelScope.launch {
            repository.toggleCompleted(note.id, note.isCompleted)
        }
    }
}
