package com.josephlawyer.app.library.quran

import android.content.Context
import com.josephlawyer.app.library.quran.data.AudioDownloader
import com.josephlawyer.app.library.quran.data.QuranDatabase
import com.josephlawyer.app.library.quran.data.QuranRepository
import com.josephlawyer.app.library.quran.data.SettingsRepository
import com.josephlawyer.app.library.quran.data.ImlaaSource

/**
 * خدمات القرآن — تُنشأ مرة واحدة من سياق التطبيق دون الحاجة إلى Application مخصص.
 */
class QuranServices private constructor(context: Context) {
    init { ImlaaSource.configure(context) }

    val database = QuranDatabase(context.filesDir)
    val quranRepository = QuranRepository(database)
    val settingsRepository = SettingsRepository(context)
    val audioDownloader: AudioDownloader = AudioDownloader.get(context)

    companion object {
        @Volatile
        private var instance: QuranServices? = null

        fun get(context: Context): QuranServices {
            val appContext = context.applicationContext
            return instance ?: synchronized(this) {
                instance ?: QuranServices(appContext).also { instance = it }
            }
        }
    }
}
