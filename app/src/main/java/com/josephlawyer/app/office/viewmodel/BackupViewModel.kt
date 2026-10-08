package com.josephlawyer.app.office.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.josephlawyer.app.core.di.AppContainer
import com.josephlawyer.app.core.util.NotificationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * ViewModel متخصص بالنسخ الاحتياطية والاستعادة.
 * يفصل منطق النسخ الاحتياطي والاستعادة ومسح البيانات عن [AppViewModel].
 *
 * يحتفظ بمرجع لنفس قاعدة البيانات عبر [AppContainer] ويشارك [SharedState] مع
 * باقي الـ ViewModels.
 */
class BackupViewModel(app: Application) : AndroidViewModel(app) {

    private val app: Application get() = getApplication()
    private val repo = AppContainer.get(app).officeRepository

    /**
     * حذف جميع البيانات (المستخدم يطلب ذلك صراحةً في شاشة الإعدادات).
     * يشمل مسح قاعدة البيانات، المرفقات، التنبيهات، ومحفوظات الأدوات.
     */
    fun clearAll() = viewModelScope.launch {
        try {
            // الإلغاء يسبق حذف alert rows حتى تبقى جميع معرّفات PendingIntent معروفة
            NotificationHelper.cancelAllAlarms(app)

            // تحرير صلاحيات الوصول الدائمة لجميع روابط المرفقات قبل مسحها
            repo.attachmentDao.allOnce()
                .map { it.uri }
                .distinct()
                .filter { it.startsWith("content://") }
                .forEach { com.josephlawyer.app.core.util.FileManager.releasePersistableAccess(app, it) }

            // معاملة واحدة تمنع بقاء بيانات جزئية إذا فشل المسح في منتصف العملية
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
            withContext(Dispatchers.IO) {
                com.josephlawyer.app.core.util.FileManager.cleanupOrphanedRestoredAttachments(app, emptySet())
            }
            SharedState.invalidateSuggestionCache()
            SharedState.toast("تم حذف جميع البيانات")
        } catch (e: Exception) {
            runCatching { NotificationHelper.rescheduleAllNotifications(app) }
            SharedState.toast("تعذر حذف جميع البيانات")
        }
    }

    /**
     * بناء ملف نسخة احتياطية بصيغة Excel واحد (.xlsx) يحتوي على عدة صفحات (أوراق)
     * مسماة بالعربية — صفحة لكل نوع بيانات.
     */
    suspend fun buildExcelBackup(context: android.content.Context, fileName: String): java.io.File {
        return com.josephlawyer.app.core.util.Exporter.buildExcelBackup(
            context,
            fileName,
            repo.clientDao.allOnce(),
            repo.caseDao.allOnce(),
            repo.sessionDao.allOnce(),
            repo.judgmentDao.allOnce(),
            repo.executionDao.allOnce(),
            repo.alertDao.allOnce(),
            repo.adminTaskDao.allOnce(),
            repo.savedLawyerDao.allOnce(),
            repo.savedCassationDao.allOnce(),
            repo.savedNoticeDao.allOnce(),
            repo.savedAdenCassationDao.allOnce(),
            repo.savedJudicialRuleDao.allOnce(),
            repo.savedLawArticleDao.allOnce(),
            officeFiles = repo.officeFileDao.allOnce(),
            savedDateTools = com.josephlawyer.app.core.data.LawyerSettings.getSavedDateToolsOnce(app),
            zakatHistory = com.josephlawyer.app.tools.zakat.data.ZakatPreferences.getHistoryOnce(app),
            savedAlraayaArticles = repo.savedAlraayaArticleDao.allOnce(),
        )
    }

    /**
     * كتابة نسخة احتياطية بصيغة ZIP إلى تيار الإخراج (ملفا JSON منفصلان للمكتب وللمكتبة).
     */
    suspend fun writeBackupZip(out: java.io.OutputStream) = BackupWriter.writeBackupZip(app, repo, out)

    /**
     * استعادة من نسخة ZIP — يعيد توجيه إلى [AppViewModel] الذي يحتفظ بمنطق الاستعادة الموحد.
     */
    fun restoreFromZip(input: java.io.InputStream) {
        // الاحتفاظ بـ AppViewModel لأنه يحتوي على منطق الاستعادة المتكامل
        // (شارك SharedState عبر singleton لتجنب فقدان الـ snackbar)
        AppViewModelRestore.restoreFromZip(app, input) { success ->
            SharedState.toast(if (success) "تمت استعادة النسخة الاحتياطية" else "فشل استعادة النسخة: ملف غير صالح أو يتجاوز الحدود المسموحة")
        }
    }

    /**
     * استعادة من JSON — يفوّض إلى [AppViewModel] لمنطق الاستعادة الموحد.
     */
    fun restoreBackup(json: String) {
        AppViewModelRestore.restoreBackup(app, json) { success ->
            SharedState.toast(if (success) "تمت استعادة النسخة الاحتياطية" else "فشل استعادة النسخة: ملف غير صالح")
        }
    }

    /**
     * تحميل بيانات تجريبية متناسقة.
     */
    fun seedDemo() = viewModelScope.launch {
        if (!com.josephlawyer.app.BuildConfig.DEBUG) {
            SharedState.toast("البيانات التجريبية متاحة في نسخة التطوير فقط")
            return@launch
        }
        val message = DemoSeeder(repo, app).seed()
        SharedState.invalidateSuggestionCache()
        SharedState.toast(message)
    }

    /**
     * إضافة بيانات تجريبية إضافية فوق البيانات الحالية.
     */
    fun appendExtraDemo() = viewModelScope.launch {
        if (!com.josephlawyer.app.BuildConfig.DEBUG) {
            SharedState.toast("البيانات التجريبية متاحة في نسخة التطوير فقط")
            return@launch
        }
        val message = ExtraDemoSeeder(repo, app).append()
        SharedState.invalidateSuggestionCache()
        SharedState.toast(message)
    }
}