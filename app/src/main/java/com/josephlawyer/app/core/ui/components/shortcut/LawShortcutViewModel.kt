package com.josephlawyer.app.core.ui.components.shortcut

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class LawShortcutViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = LawShortcutRepository(application)

    val shortcuts: StateFlow<ShortcutsState> = repo.shortcutsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ShortcutsState())

    fun saveShortcut(index: Int, shortcut: LawShortcut) {
        viewModelScope.launch { repo.saveShortcut(index, shortcut) }
    }

    fun removeShortcut(index: Int) {
        viewModelScope.launch { repo.removeShortcut(index) }
    }
}
