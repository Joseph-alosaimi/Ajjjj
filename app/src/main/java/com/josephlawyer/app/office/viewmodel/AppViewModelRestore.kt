package com.josephlawyer.app.office.viewmodel

import android.app.Application
import com.josephlawyer.app.core.data.Attachment
import com.josephlawyer.app.core.di.AppContainer
import com.josephlawyer.app.core.util.FileManager
import com.josephlawyer.app.core.util.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * منطق الاستعادة الموحد (ZIP و JSON) الذي كان يعيش داخل AppViewModel.
 * يُستخدم الآن من [AppViewModel] و [BackupViewModel] لتفادي تكرار الكود.
 *
 * يُبقي الـ logic داخل هذا الـ object للحفاظ على السلوك نفسه الذي تم اختباره
 * في الإصدار السابق (تحديد حدود، مسح، استعادة، تحرير أذونات).
 */
object AppViewModelRestore {

    private const val MAX_BACKUP_JSON_BYTES = 50L * 1024L * 1024L
    private const val MAX_RESTORED_ATTACHMENT_BYTES = 512L * 1024L * 1024L
    private const val MAX_RESTORE_TOTAL_BYTES = 2L * 1024L * 1024L * 1024L
    private const val MAX_RESTORE_ENTRIES = 2_000

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** استعادة من ZIP — تتدفق النتائج عبر [onComplete] في الـ coroutine context. */
    fun restoreFromZip(app: Application, input: java.io.InputStream, onComplete: (Boolean) -> Unit) {
        scope.launch {
            val repo = AppContainer.get(app).officeRepository
            val stagingDir = runCatching {
                FileManager.createRestoreStagingDir(app)
            }.getOrElse {
                onComplete(false)
                return@launch
            }
            val stagedById = HashMap<String, java.io.File>()
            val promotedPaths = HashMap<String, String>()
            try {
                val jsonText: Triple<String?, String?, String?> = withContext(Dispatchers.IO) {
                    var officeText: String? = null
                    var libraryText: String? = null
                    var legacyText: String? = null
                    var entryCount = 0
                    var totalAttachmentBytes = 0L
                    java.util.zip.ZipInputStream(input.buffered()).use { zip ->
                        var entry = zip.nextEntry
                        while (entry != null) {
                            if (++entryCount > MAX_RESTORE_ENTRIES) {
                                throw IllegalArgumentException("Too many backup entries")
                            }
                            val name = entry.name
                            val isJsonEntry = name == BackupFormat.OFFICE_JSON_ENTRY ||
                                name == BackupFormat.LIBRARY_JSON_ENTRY ||
                                name == BackupFormat.LEGACY_JSON_ENTRY
                            if (!entry.isDirectory && isJsonEntry) {
                                if (entry.size > MAX_BACKUP_JSON_BYTES) {
                                    throw IllegalArgumentException("Backup JSON is too large")
                                }
                                val entryText = readCurrentZipEntryText(zip, MAX_BACKUP_JSON_BYTES)
                                when (name) {
                                    BackupFormat.OFFICE_JSON_ENTRY -> officeText = entryText
                                    BackupFormat.LIBRARY_JSON_ENTRY -> libraryText = entryText
                                    else -> legacyText = entryText
                                }
                            } else if (!entry.isDirectory) {
                                val match = Regex("^attachments/(\\d+)$").matchEntire(name)
                                if (match != null) {
                                    if (entry.size > MAX_RESTORED_ATTACHMENT_BYTES) {
                                        throw IllegalArgumentException("Attachment is too large")
                                    }
                                    val id = match.groupValues[1]
                                    val staged = FileManager.writeStagedAttachment(
                                        stagingDir = stagingDir,
                                        fileName = "att_$id",
                                        input = zip,
                                        maxBytes = MAX_RESTORED_ATTACHMENT_BYTES,
                                    ) ?: throw IllegalArgumentException("Invalid attachment entry")
                                    totalAttachmentBytes += staged.length()
                                    if (totalAttachmentBytes > MAX_RESTORE_TOTAL_BYTES) {
                                        throw IllegalArgumentException("Backup attachments are too large")
                                    }
                                    stagedById[id] = staged
                                }
                            }
                            zip.closeEntry()
                            entry = zip.nextEntry
                        }
                    }
                    Triple(officeText, libraryText, legacyText)
                }
                val (officeText, libraryText, legacyText) = jsonText
                val office: OfficeBackup?
                val library: LibraryBackup?
                if (officeText != null || libraryText != null) {
                    // النسخة الجديدة: ملفان منفصلان (المكتب / المكتبة وما يتبعها)
                    office = officeText?.let { BackupFormat.lenientJson.decodeFromString<OfficeBackup>(it) }
                    library = libraryText?.let { BackupFormat.lenientJson.decodeFromString<LibraryBackup>(it) }
                } else {
                    // نسخة قديمة موحدة (data.json)
                    val legacy = legacyText ?: throw IllegalArgumentException("Missing backup JSON")
                    val backup = BackupFormat.lenientJson.decodeFromString<Backup>(legacy)
                    office = BackupFormat.officeFromLegacy(backup)
                    library = BackupFormat.libraryFromLegacy(backup)
                }
                val oldPrivatePaths = if (office != null) {
                    repo.attachmentDao.allOnce()
                        .map { it.uri }
                        .filter { it.startsWith("/") || it.startsWith("file://") }
                } else {
                    emptyList()
                }

                withContext(Dispatchers.IO) {
                    office?.attachments.orEmpty().forEach { attachment ->
                        stagedById[attachment.id.toString()]?.let { staged ->
                            FileManager.promoteStagedAttachment(app, staged, attachment.name)
                                ?.let { path -> promotedPaths[attachment.id.toString()] = path }
                        }
                    }
                }

                val restored = applyRestore(app, office, library) { attachment ->
                    promotedPaths[attachment.id.toString()]
                        ?: office?.attachmentDownloadNames?.get(attachment.id.toString())?.let {
                            FileManager.resolveDownloadUriByName(app, it)
                        }
                }
                withContext(Dispatchers.IO) {
                    if (restored) {
                        oldPrivatePaths.filterNot { it in promotedPaths.values }.forEach {
                            FileManager.deletePrivateAttachmentPath(app, it)
                        }
                    } else {
                        promotedPaths.values.forEach {
                            FileManager.deletePrivateAttachmentPath(app, it)
                        }
                    }
                }
                onComplete(restored)
            } catch (_: Exception) {
                promotedPaths.values.forEach {
                    FileManager.deletePrivateAttachmentPath(app, it)
                }
                onComplete(false)
            } finally {
                withContext(Dispatchers.IO) {
                    stagingDir.deleteRecursively()
                }
            }
        }
    }

    /** استعادة من JSON. */
    fun restoreBackup(app: Application, json: String, onComplete: (Boolean) -> Unit) {
        scope.launch {
            val repo = AppContainer.get(app).officeRepository
            val createdPaths = HashMap<String, String>()
            try {
                // ملف JSON مفرد: نسخة تلقائية (بيانات المكتب فقط)، أو ملف المكتبة،
                // أو نسخة قديمة موحدة تشمل كل البيانات.
                val office: OfficeBackup?
                val library: LibraryBackup?
                when (BackupFormat.detectType(json)) {
                    BackupFormat.TYPE_OFFICE -> {
                        office = BackupFormat.lenientJson.decodeFromString<OfficeBackup>(json)
                        library = null
                    }
                    BackupFormat.TYPE_LIBRARY -> {
                        office = null
                        library = BackupFormat.lenientJson.decodeFromString<LibraryBackup>(json)
                    }
                    else -> {
                        val backup = BackupFormat.lenientJson.decodeFromString<Backup>(json)
                        office = BackupFormat.officeFromLegacy(backup)
                        library = BackupFormat.libraryFromLegacy(backup)
                    }
                }
                val oldPrivatePaths = if (office != null) {
                    repo.attachmentDao.allOnce()
                        .map { it.uri }
                        .filter { it.startsWith("/") || it.startsWith("file://") }
                } else {
                    emptyList()
                }

                val restored = applyRestore(app, office, library) { attachment ->
                    val key = attachment.id.toString()
                    office?.attachmentDownloadNames?.get(key)?.let {
                        FileManager.resolveDownloadUriByName(app, it)
                    } ?: office?.attachmentFiles?.get(key)?.let { encoded ->
                        runCatching {
                            val source = java.io.ByteArrayInputStream(encoded.toByteArray(Charsets.US_ASCII))
                            android.util.Base64InputStream(source, android.util.Base64.NO_WRAP).use { decoded ->
                                FileManager.writeRestoredAttachmentFromStream(
                                    app,
                                    attachment.name,
                                    decoded,
                                    MAX_RESTORED_ATTACHMENT_BYTES,
                                )
                            }
                        }.getOrNull()?.also { createdPaths[key] = it }
                    }
                }

                withContext(Dispatchers.IO) {
                    if (restored) {
                        oldPrivatePaths.filterNot { it in createdPaths.values }.forEach {
                            FileManager.deletePrivateAttachmentPath(app, it)
                        }
                    } else {
                        createdPaths.values.forEach {
                            FileManager.deletePrivateAttachmentPath(app, it)
                        }
                    }
                }
                onComplete(restored)
            } catch (_: Exception) {
                createdPaths.values.forEach {
                    FileManager.deletePrivateAttachmentPath(app, it)
                }
                onComplete(false)
            }
        }
    }

    private fun readCurrentZipEntryText(
        zip: java.util.zip.ZipInputStream,
        maxBytes: Long,
    ): String {
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val count = zip.read(buffer)
            if (count < 0) break
            total += count
            if (total > maxBytes) throw IllegalArgumentException("Backup JSON is too large")
            output.write(buffer, 0, count)
        }
        return output.toString(Charsets.UTF_8.name())
    }

    /**
     * منطق الاستعادة المشترك: مسح ثم إدراج كمعاملة ذرية.
     * [office] بيانات صفحات المكتب (null = لا تُمس بيانات المكتب الحالية).
     * [library] بيانات المكتبة والاختصارات والأدوات والأونلاين (null = لا تُمس).
     */
    private suspend fun applyRestore(
        app: Application,
        office: OfficeBackup?,
        library: LibraryBackup?,
        resolveAttachmentUri: (Attachment) -> String?,
    ): Boolean {
        if (office == null && library == null) return false
        val repo = AppContainer.get(app).officeRepository
        return try {
            if (office != null) NotificationHelper.cancelAllAlarms(app)
            repo.withTransaction {
                if (office != null) {
                    // ترتيب المسح: الأبناء قبل الآباء
                    repo.alertDao.clear(); repo.attachmentDao.clear()
                    repo.executionDao.clear(); repo.judgmentDao.clear(); repo.sessionDao.clear()
                    repo.adminTaskDao.clear(); repo.officeFileDao.clear(); repo.caseDao.clear(); repo.clientDao.clear()

                    // ترتيب الإدراج: الآباء قبل الأبناء
                    office.clients.forEach { repo.clientDao.insert(it) }
                    office.cases.forEach { repo.caseDao.insert(it) }
                    office.adminTasks.forEach { repo.adminTaskDao.insert(it) }
                    office.officeFiles.forEach { repo.officeFileDao.insert(it) }
                    office.sessions.forEach { repo.sessionDao.insert(it) }
                    office.judgments.forEach { repo.judgmentDao.insert(it) }
                    office.executions.forEach { repo.executionDao.insert(it) }
                    office.attachments.forEach { att ->
                        val newUri = resolveAttachmentUri(att)
                        repo.attachmentDao.insert(if (newUri != null) att.copy(uri = newUri) else att)
                    }
                    office.alerts.forEach { repo.alertDao.insert(it) }
                }
                if (library != null) {
                    repo.savedLawyerDao.clear(); repo.savedCassationDao.clear()
                    repo.savedNoticeDao.clear(); repo.savedAdenCassationDao.clear()
                    repo.savedJudicialRuleDao.clear(); repo.savedLawArticleDao.clear()
                    repo.savedAlraayaArticleDao.clear()

                    library.savedLawyers.forEach { repo.savedLawyerDao.insert(it) }
                    library.savedCassations.forEach { repo.savedCassationDao.insert(it) }
                    library.savedNotices.forEach { repo.savedNoticeDao.insert(it) }
                    library.savedAdenCassations.forEach { repo.savedAdenCassationDao.insert(it) }
                    library.savedJudicialRules.forEach { repo.savedJudicialRuleDao.insert(it) }
                    library.savedLawArticles.forEach { repo.savedLawArticleDao.insert(it) }
                    library.savedAlraayaArticles.forEach { repo.savedAlraayaArticleDao.upsert(it) }
                }
            }
            if (office != null) {
                if (office.lawyerName.isNotBlank() || office.lawyerPhone.isNotBlank()) {
                    com.josephlawyer.app.core.data.LawyerSettings.saveLawyerInfo(app, office.lawyerName, office.lawyerPhone)
                }
                com.josephlawyer.app.core.data.LawyerSettings.saveReminderTime(
                    app,
                    office.reminderHour.coerceIn(0, 23),
                    office.reminderMinute.coerceIn(0, 59),
                )
                // ملاحظات
                runCatching {
                    val notesDao = com.josephlawyer.app.office.notes.data.local.NotesDatabase.getDatabase(app).noteDao()
                    if (office.notes.isNotEmpty()) {
                        notesDao.clearAll()
                        office.notes.forEach { notesDao.insertNote(it) }
                    }
                }
                if (office.feeCurrency.isNotBlank()) {
                    com.josephlawyer.app.core.data.LawyerSettings.saveFeeCurrency(app, office.feeCurrency)
                }
            }
            if (library != null) {
                com.josephlawyer.app.core.data.LawyerSettings.replaceSavedDateTools(app, library.savedDateTools)
                com.josephlawyer.app.tools.zakat.data.ZakatPreferences.replaceHistory(app, library.zakatHistory)
                com.josephlawyer.app.tools.zakat.data.ZakatPreferences.replacePrices(app, library.zakatPrices)
                com.josephlawyer.app.core.data.LawyerSettings.saveEncyclopediaSourceUrl(app, library.encyclopediaSourceUrl)
                val quranSettingsRepo = com.josephlawyer.app.library.quran.data.SettingsRepository(app)
                val hadithRepo = com.josephlawyer.app.library.hadith.data.HadithRepository(app)
                if (library.quranBookmarks.isNotEmpty()) {
                    quranSettingsRepo.replaceBookmarks(library.quranBookmarks)
                }
                if (library.hadithFavorites.isNotEmpty()) {
                    hadithRepo.replaceFavorites(library.hadithFavorites)
                }
                if (library.hadithHistory.isNotEmpty()) {
                    hadithRepo.replaceHistory(library.hadithHistory)
                }
                library.lawShortcuts?.let { shortcuts ->
                    runCatching {
                        com.josephlawyer.app.core.ui.components.shortcut.LawShortcutRepository(app).replaceAll(shortcuts)
                    }
                }
            }
            SharedState.invalidateSuggestionCache()
            NotificationHelper.rescheduleAllNotifications(app)
            true
        } catch (e: Exception) {
            runCatching { NotificationHelper.rescheduleAllNotifications(app) }
            false
        }
    }
}
