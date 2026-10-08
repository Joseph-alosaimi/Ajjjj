package com.josephlawyer.app.office.viewmodel

import android.content.Context
import com.josephlawyer.app.core.data.AdminTask
import com.josephlawyer.app.core.data.Alert
import com.josephlawyer.app.core.data.Attachment
import com.josephlawyer.app.core.data.CaseEntity
import com.josephlawyer.app.core.data.Client
import com.josephlawyer.app.core.data.Execution
import com.josephlawyer.app.core.data.Judgment
import com.josephlawyer.app.core.data.LawyerSettings
import com.josephlawyer.app.core.data.OfficeFile
import com.josephlawyer.app.core.data.Repository
import com.josephlawyer.app.core.data.Session
import com.josephlawyer.app.core.ui.components.shortcut.LawShortcutRepository
import com.josephlawyer.app.core.ui.components.shortcut.ShortcutsState
import com.josephlawyer.app.library.alraaya.data.SavedAlraayaArticleEntity
import com.josephlawyer.app.online.data.SavedAdenCassation
import com.josephlawyer.app.online.data.SavedCassation
import com.josephlawyer.app.online.data.SavedJudicialRule
import com.josephlawyer.app.online.data.SavedLawArticle
import com.josephlawyer.app.online.data.SavedLawyer
import com.josephlawyer.app.online.data.SavedNotice
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * أجزاء النسخة الاحتياطية المفصولة:
 * - [OfficeBackup]: بيانات صفحات المكتب فقط (الموكلين، القضايا، الجلسات، الأحكام، التنفيذ،
 *   المرفقات، التنبيهات، الأعمال الإدارية، أرشيف الملفات، الملاحظات، وإعدادات المكتب).
 * - [LibraryBackup]: بيانات صفحات المكتبة + اختصارات القوانين + الأدوات الهامة + الأونلاين.
 *
 * النسخة اليدوية (ZIP) تضم الملفين معًا ([OFFICE_JSON_ENTRY] و [LIBRARY_JSON_ENTRY]) مع
 * ملفات المرفقات، بينما النسخة التلقائية (JSON) تضم [OfficeBackup] فقط.
 */
object BackupFormat {
    const val TYPE_OFFICE = "office"
    const val TYPE_LIBRARY = "library"

    /** اسم ملف بيانات المكتب داخل ZIP */
    const val OFFICE_JSON_ENTRY = "office.json"

    /** اسم ملف بيانات المكتبة والاختصارات والأدوات والأونلاين داخل ZIP */
    const val LIBRARY_JSON_ENTRY = "library.json"

    /** اسم ملف البيانات الموحد في النسخ القديمة (قبل الفصل) — للتوافق عند الاستعادة */
    const val LEGACY_JSON_ENTRY = "data.json"

    /** اللاحقة الثابتة لاسم النسخة التلقائية (بعد التاريخ) */
    const val AUTO_BACKUP_SUFFIX = "م نسخة احتياطية تلقائية.json"

    /** اللاحقة الثابتة لاسم النسخة اليدوية (بعد التاريخ) */
    const val MANUAL_BACKUP_SUFFIX = "م نسخة احتياطية.zip"

    val prettyJson = Json { prettyPrint = true; encodeDefaults = true }
    val lenientJson = Json { ignoreUnknownKeys = true }

    private fun dateStamp(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    /** مثال: "2026-09-17م نسخة احتياطية تلقائية.json" */
    fun automaticBackupFileName(): String = dateStamp() + AUTO_BACKUP_SUFFIX

    /** مثال: "2026-09-17م نسخة احتياطية.zip" */
    fun manualBackupFileName(): String = dateStamp() + MANUAL_BACKUP_SUFFIX

    /** يحدد نوع ملف JSON المفرد: office / library / null (نسخة قديمة موحدة). */
    fun detectType(json: String): String? = runCatching {
        val obj: JsonObject = lenientJson.parseToJsonElement(json).jsonObject
        obj["backupType"]?.jsonPrimitive?.content
    }.getOrNull()

    /** تجميع بيانات صفحات المكتب من قاعدة البيانات والإعدادات. */
    suspend fun collectOffice(context: Context, repo: Repository): OfficeBackup {
        val attachments = repo.attachmentDao.allOnce()
        val downloadNames = HashMap<String, String>()
        for (att in attachments) {
            try {
                com.josephlawyer.app.core.util.FileManager.getDownloadStoredName(context, att.uri)
                    ?.let { downloadNames[att.id.toString()] = it }
            } catch (_: Exception) {}
        }
        val notes = runCatching {
            com.josephlawyer.app.office.notes.data.local.NotesDatabase.getDatabase(context).noteDao().getAllNotesOnce()
        }.getOrDefault(emptyList())
        return OfficeBackup(
            clients = repo.clientDao.allOnce(),
            cases = repo.caseDao.allOnce(),
            sessions = repo.sessionDao.allOnce(),
            judgments = repo.judgmentDao.allOnce(),
            executions = repo.executionDao.allOnce(),
            attachments = attachments,
            alerts = repo.alertDao.allOnce(),
            adminTasks = repo.adminTaskDao.allOnce(),
            officeFiles = repo.officeFileDao.allOnce(),
            attachmentDownloadNames = downloadNames,
            lawyerName = LawyerSettings.getLawyerNameOnce(context),
            lawyerPhone = LawyerSettings.getLawyerPhoneOnce(context),
            reminderHour = LawyerSettings.getReminderHourOnce(context),
            reminderMinute = LawyerSettings.getReminderMinuteOnce(context),
            notes = notes,
            feeCurrency = LawyerSettings.getFeeCurrencyOnce(context),
        )
    }

    /** تجميع بيانات المكتبة واختصارات القوانين والأدوات الهامة والأونلاين. */
    suspend fun collectLibrary(context: Context, repo: Repository): LibraryBackup {
        val quranSettingsRepo = com.josephlawyer.app.library.quran.data.SettingsRepository(context)
        val hadithRepo = com.josephlawyer.app.library.hadith.data.HadithRepository(context)
        return LibraryBackup(
            savedLawyers = repo.savedLawyerDao.allOnce(),
            savedCassations = repo.savedCassationDao.allOnce(),
            savedNotices = repo.savedNoticeDao.allOnce(),
            savedAdenCassations = repo.savedAdenCassationDao.allOnce(),
            savedJudicialRules = repo.savedJudicialRuleDao.allOnce(),
            savedLawArticles = repo.savedLawArticleDao.allOnce(),
            savedAlraayaArticles = repo.savedAlraayaArticleDao.allOnce(),
            savedDateTools = LawyerSettings.getSavedDateToolsOnce(context),
            zakatHistory = com.josephlawyer.app.tools.zakat.data.ZakatPreferences.getHistoryOnce(context),
            zakatPrices = com.josephlawyer.app.tools.zakat.data.ZakatPreferences.getPricesOnce(context),
            encyclopediaSourceUrl = LawyerSettings.getEncyclopediaSourceUrlOnce(context),
            quranBookmarks = quranSettingsRepo.getBookmarksOnce(),
            hadithFavorites = hadithRepo.getFavoritesOnce(),
            hadithHistory = hadithRepo.getHistoryOnce(),
            lawShortcuts = runCatching { LawShortcutRepository(context).getOnce() }.getOrDefault(ShortcutsState()),
        )
    }

    /** تحويل نسخة قديمة موحدة إلى جزء المكتب. */
    fun officeFromLegacy(b: Backup): OfficeBackup = OfficeBackup(
        clients = b.clients, cases = b.cases, sessions = b.sessions, judgments = b.judgments,
        executions = b.executions, attachments = b.attachments, alerts = b.alerts,
        adminTasks = b.adminTasks, officeFiles = b.officeFiles,
        attachmentFiles = b.attachmentFiles, attachmentDownloadNames = b.attachmentDownloadNames,
        lawyerName = b.lawyerName, lawyerPhone = b.lawyerPhone,
        reminderHour = b.reminderHour, reminderMinute = b.reminderMinute,
        notes = b.notes, feeCurrency = b.feeCurrency,
    )

    /** تحويل نسخة قديمة موحدة إلى جزء المكتبة (دون اختصارات لأنها لم تكن محفوظة سابقًا). */
    fun libraryFromLegacy(b: Backup): LibraryBackup = LibraryBackup(
        savedLawyers = b.savedLawyers, savedCassations = b.savedCassations,
        savedNotices = b.savedNotices, savedAdenCassations = b.savedAdenCassations,
        savedJudicialRules = b.savedJudicialRules, savedLawArticles = b.savedLawArticles,
        savedAlraayaArticles = b.savedAlraayaArticles, savedDateTools = b.savedDateTools,
        zakatHistory = b.zakatHistory, zakatPrices = b.zakatPrices,
        encyclopediaSourceUrl = b.encyclopediaSourceUrl, quranBookmarks = b.quranBookmarks,
        hadithFavorites = b.hadithFavorites, hadithHistory = b.hadithHistory,
        lawShortcuts = null,
    )
}

/** بيانات صفحات المكتب. */
@Serializable
data class OfficeBackup(
    val backupType: String = BackupFormat.TYPE_OFFICE,
    val clients: List<Client> = emptyList(),
    val cases: List<CaseEntity> = emptyList(),
    val sessions: List<Session> = emptyList(),
    val judgments: List<Judgment> = emptyList(),
    val executions: List<Execution> = emptyList(),
    val attachments: List<Attachment> = emptyList(),
    val alerts: List<Alert> = emptyList(),
    val adminTasks: List<AdminTask> = emptyList(),
    val officeFiles: List<OfficeFile> = emptyList(),
    /** محتوى المرفقات مضمَّنًا (Base64) — للنسخ القديمة فقط */
    val attachmentFiles: Map<String, String> = emptyMap(),
    val attachmentDownloadNames: Map<String, String> = emptyMap(),
    val lawyerName: String = "",
    val lawyerPhone: String = "",
    val reminderHour: Int = 8,
    val reminderMinute: Int = 0,
    val notes: List<com.josephlawyer.app.office.notes.data.model.Note> = emptyList(),
    val feeCurrency: String = "ر.ي",
)

/** بيانات صفحات المكتبة واختصارات القوانين والأدوات الهامة والأونلاين. */
@Serializable
data class LibraryBackup(
    val backupType: String = BackupFormat.TYPE_LIBRARY,
    /** الأونلاين: دليل المحامين */
    val savedLawyers: List<SavedLawyer> = emptyList(),
    /** الأونلاين: دليل النقض - صنعاء */
    val savedCassations: List<SavedCassation> = emptyList(),
    /** الأونلاين: دليل البلاغات */
    val savedNotices: List<SavedNotice> = emptyList(),
    /** الأونلاين: دليل النقض - عدن */
    val savedAdenCassations: List<SavedAdenCassation> = emptyList(),
    /** المكتبة: القواعد القضائية */
    val savedJudicialRules: List<SavedJudicialRule> = emptyList(),
    /** المكتبة: مواد القوانين */
    val savedLawArticles: List<SavedLawArticle> = emptyList(),
    /** المكتبة: موسوعة الراية */
    val savedAlraayaArticles: List<SavedAlraayaArticleEntity> = emptyList(),
    /** الأدوات الهامة: أدوات التاريخ */
    val savedDateTools: List<com.josephlawyer.app.core.data.SavedDateToolItem> = emptyList(),
    /** الأدوات الهامة: حاسبة الزكاة */
    val zakatHistory: List<com.josephlawyer.app.tools.zakat.data.ZakatHistoryEntry> = emptyList(),
    val zakatPrices: com.josephlawyer.app.tools.zakat.data.ZakatPrices = com.josephlawyer.app.tools.zakat.data.ZakatPrices(),
    val encyclopediaSourceUrl: String = "",
    /** المكتبة: القرآن الكريم */
    val quranBookmarks: List<com.josephlawyer.app.library.quran.data.Bookmark> = emptyList(),
    /** المكتبة: الحديث */
    val hadithFavorites: List<com.josephlawyer.app.library.hadith.data.FavoriteRef> = emptyList(),
    val hadithHistory: List<com.josephlawyer.app.library.hadith.data.HistoryRef> = emptyList(),
    /** اختصارات القوانين (null = غير موجودة في النسخة فلا تُمس) */
    val lawShortcuts: ShortcutsState? = null,
)
