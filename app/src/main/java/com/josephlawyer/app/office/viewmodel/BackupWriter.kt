package com.josephlawyer.app.office.viewmodel

import android.app.Application
import com.josephlawyer.app.core.data.LawyerSettings
import com.josephlawyer.app.core.data.Repository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * منطق كتابة ملفات النسخ الاحتياطي (ZIP و Excel).
 * نُقل من [AppViewModel] لتفادي تكرار الكود بين [AppViewModel] و [BackupViewModel].
 * لا يحمل أي حالة ViewModel — يُستدعى كدوال معلّقة.
 */
object BackupWriter {

    /**
     * كتابة نسخة احتياطية يدوية بصيغة ZIP إلى تيار الإخراج.
     * تحوي ملفي JSON منفصلين:
     * - [BackupFormat.OFFICE_JSON_ENTRY]: بيانات صفحات المكتب.
     * - [BackupFormat.LIBRARY_JSON_ENTRY]: بيانات المكتبة واختصارات القوانين والأدوات الهامة والأونلاين.
     * إضافة إلى ملفات المرفقات داخل مجلد attachments/.
     */
    suspend fun writeBackupZip(app: Application, repo: Repository, out: java.io.OutputStream) = withContext(Dispatchers.IO) {
        val office = BackupFormat.collectOffice(app, repo)
        val library = BackupFormat.collectLibrary(app, repo)
        val officeJson = BackupFormat.prettyJson.encodeToString(OfficeBackup.serializer(), office)
        val libraryJson = BackupFormat.prettyJson.encodeToString(LibraryBackup.serializer(), library)
        java.util.zip.ZipOutputStream(out.buffered()).use { zip ->
            zip.putNextEntry(java.util.zip.ZipEntry(BackupFormat.OFFICE_JSON_ENTRY))
            zip.write(officeJson.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            zip.putNextEntry(java.util.zip.ZipEntry(BackupFormat.LIBRARY_JSON_ENTRY))
            zip.write(libraryJson.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            for (att in office.attachments) {
                val input = runCatching {
                    com.josephlawyer.app.core.util.FileManager.openAttachmentStream(app, att.uri)
                }.getOrNull() ?: continue
                var entryOpened = false
                try {
                    zip.putNextEntry(java.util.zip.ZipEntry("attachments/${att.id}"))
                    entryOpened = true
                    input.use { it.copyTo(zip, 64 * 1024) }
                } finally {
                    if (entryOpened) runCatching { zip.closeEntry() }
                }
            }
        }
    }

    /**
     * بناء ملف Excel واحد (.xlsx) يحتوي على عدة صفحات مسماة بالعربية.
     */
    suspend fun buildExcelBackup(
        context: android.content.Context,
        app: Application,
        repo: Repository,
        fileName: String,
    ): java.io.File {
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
            savedDateTools = LawyerSettings.getSavedDateToolsOnce(app),
            zakatHistory = com.josephlawyer.app.tools.zakat.data.ZakatPreferences.getHistoryOnce(app),
            savedAlraayaArticles = repo.savedAlraayaArticleDao.allOnce(),
            notes = com.josephlawyer.app.office.notes.data.local.NotesDatabase.getDatabase(app).noteDao().getAllNotesOnce(),
        )
    }
}