package com.josephlawyer.app.office.notes.data.repository

import com.josephlawyer.app.office.notes.data.local.NoteDao
import com.josephlawyer.app.office.notes.data.model.Note
import kotlinx.coroutines.flow.Flow

class NotesRepository(private val noteDao: NoteDao) {

    val allNotes: Flow<List<Note>> = noteDao.getAllNotes()
    val pinnedNotes: Flow<List<Note>> = noteDao.getPinnedNotes()
    val notesCount: Flow<Int> = noteDao.getNotesCount()

    fun getNotesByCategory(category: String): Flow<List<Note>> =
        noteDao.getNotesByCategory(category)

    fun searchNotes(query: String): Flow<List<Note>> =
        noteDao.searchNotes(query)

    suspend fun getNoteById(id: Long): Note? =
        noteDao.getNoteById(id)

    suspend fun insertNote(note: Note): Long =
        noteDao.insertNote(note)

    suspend fun updateNote(note: Note) =
        noteDao.updateNote(note)

    suspend fun deleteNote(note: Note) =
        noteDao.deleteNote(note)

    suspend fun deleteNoteById(id: Long) =
        noteDao.deleteNoteById(id)

    suspend fun togglePin(id: Long, currentPin: Boolean) =
        noteDao.updatePinStatus(id, !currentPin)

    suspend fun toggleCompleted(id: Long, currentCompleted: Boolean) =
        noteDao.updateCompletedStatus(id, !currentCompleted, System.currentTimeMillis())
}
