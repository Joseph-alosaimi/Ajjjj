package com.josephlawyer.app.core.di

import android.content.Context
import com.josephlawyer.app.core.data.Repository
import com.josephlawyer.app.office.notes.data.local.NotesDatabase
import com.josephlawyer.app.office.notes.data.repository.NotesRepository

/**
 * حاوية اعتماديات يدوية خفيفة (إصلاح 1.3).
 * نقطة إنشاء واحدة للمستودعات بدل `Repository(app)` داخل كل ViewModel.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val officeRepository: Repository by lazy { Repository(appContext) }

    val notesRepository: NotesRepository by lazy {
        NotesRepository(NotesDatabase.getDatabase(appContext).noteDao())
    }

    companion object {
        @Volatile
        private var instance: AppContainer? = null

        fun get(context: Context): AppContainer =
            instance ?: synchronized(this) {
                instance ?: AppContainer(context.applicationContext).also { instance = it }
            }
    }
}
