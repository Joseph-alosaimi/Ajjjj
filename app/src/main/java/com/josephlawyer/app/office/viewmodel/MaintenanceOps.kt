package com.josephlawyer.app.office.viewmodel

import android.app.Application
import com.josephlawyer.app.core.data.Repository
import com.josephlawyer.app.core.util.NotificationHelper

/**
 * ===================== تجزئة AppViewModel: عمليات الصيانة =====================
 *
 * مسح كل البيانات وتحميل البيانات التجريبية، منقولة حرفيًا من [AppViewModel]
 * بلا أي تغيير في السلوك أو الرسائل.
 */
internal class MaintenanceOps(
    private val repo: Repository,
    private val app: Application,
    private val toast: (String) -> Unit,
) {
    suspend fun clearAll() {
        try {
            NotificationHelper.cancelAllAlarms(app)
            repo.attachmentDao.allOnce()
                .map { it.uri }
                .distinct()
                .filter { it.startsWith("content://") }
                .forEach { com.josephlawyer.app.core.util.FileManager.releasePersistableAccess(app, it) }
            repo.withTransaction {
                repo.alertDao.clear(); repo.attachmentDao.clear()
                repo.executionDao.clear(); repo.judgmentDao.clear(); repo.sessionDao.clear()
                repo.adminTaskDao.clear(); repo.officeFileDao.clear(); repo.caseDao.clear(); repo.clientDao.clear()
                repo.savedLawyerDao.clear(); repo.savedCassationDao.clear()
                repo.savedNoticeDao.clear(); repo.savedAdenCassationDao.clear()
                repo.savedJudicialRuleDao.clear(); repo.savedLawArticleDao.clear()
                repo.savedAlraayaArticleDao.clear()
            }
            com.josephlawyer.app.core.data.LawyerSettings.setDemoLoaded(app, false)
            com.josephlawyer.app.core.data.LawyerSettings.replaceSavedDateTools(app, emptyList())
            com.josephlawyer.app.tools.zakat.data.ZakatPreferences.clearHistory(app)
            com.josephlawyer.app.tools.zakat.data.ZakatPreferences.resetPrices(app)
            com.josephlawyer.app.library.quran.data.SettingsRepository(app).clearBookmarks()
            com.josephlawyer.app.library.hadith.data.HadithRepository(app).clearAllFavoritesAndHistory()
            runCatching {
                com.josephlawyer.app.office.notes.data.local.NotesDatabase.getDatabase(app).noteDao().clearAll()
            }
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                com.josephlawyer.app.core.util.FileManager.cleanupOrphanedRestoredAttachments(app, emptySet())
            }
            SharedState.invalidateSuggestionCache()
            toast("تم حذف جميع البيانات")
        } catch (e: Exception) {
            runCatching { NotificationHelper.rescheduleAllNotifications(app) }
            toast("تعذر حذف جميع البيانات")
        }
    }

    suspend fun seedDemo() {
        if (!com.josephlawyer.app.BuildConfig.DEBUG) {
            toast("البيانات التجريبية متاحة في نسخة التطوير فقط")
            return
        }
        val message = DemoSeeder(repo, app).seed()
        SharedState.invalidateSuggestionCache()
        toast(message)
    }

    suspend fun appendExtraDemo() {
        if (!com.josephlawyer.app.BuildConfig.DEBUG) {
            toast("البيانات التجريبية متاحة في نسخة التطوير فقط")
            return
        }
        val message = ExtraDemoSeeder(repo, app).append()
        SharedState.invalidateSuggestionCache()
        toast(message)
    }
}
