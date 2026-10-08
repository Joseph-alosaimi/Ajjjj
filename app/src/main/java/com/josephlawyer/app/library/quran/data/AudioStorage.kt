package com.josephlawyer.app.library.quran.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.concurrent.ConcurrentHashMap

/** نوع وحدة التخزين المستخدمة لحفظ التلاوات. */
enum class StorageKind { APP_PRIMARY, APP_SECONDARY, CUSTOM_TREE }

/** ملف تلاوة مفهرس داخل وحدة التخزين. */
data class AudioEntry(val surah: Int, val size: Long, val uri: Uri)

/** خيار متاح لحفظ التلاوات يظهر للمستخدم في نافذة الاختيار. */
data class StorageOption(
    val id: String,
    val kind: StorageKind,
    val title: String,
    val path: String,
    val freeBytes: Long,
    val totalBytes: Long,
    val available: Boolean,
    val isSelected: Boolean = false,
)

/** ملخّص وحدة التخزين المختارة حالياً (يُعرض في الواجهة). */
data class StorageInfo(
    val id: String = "app:0",
    val kind: StorageKind = StorageKind.APP_PRIMARY,
    val title: String = "ذاكرة الجهاز",
    val path: String = "",
    val freeBytes: Long = 0L,
    val available: Boolean = true,
) {
    val isCustom: Boolean get() = kind == StorageKind.CUSTOM_TREE
}

/** نتيجة نقل التلاوات بين وحدتَي تخزين. */
data class MigrationResult(
    val moved: Int = 0,
    val failed: Int = 0,
    val isSuccess: Boolean = true,
    val message: String = "",
)

/**
 * مدير أماكن حفظ التلاوات.
 *
 * يدعم ثلاثة أنواع:
 *  1. ذاكرة الجهاز (مجلد التطبيق الخاص)      → لا يحتاج أي أذونات.
 *  2. بطاقة الذاكرة SD (مجلد التطبيق الخاص)  → لا يحتاج أي أذونات.
 *  3. مجلد مخصّص يختاره المستخدم عبر SAF     → إذن دائم عبر OpenDocumentTree.
 *
 * البنية داخل أي وحدة تخزين:  <الجذر>/qoraan/Mp3/<NNN اسم القارئ>/<NNN اسم السورة>.mp3
 * مثال: qoraan/Mp3/001 فارس عباد/001 الفاتحة.mp3
 * (مع دعم قراءة الملفات القديمة بصيغة NNN.mp3 والمجلدات القديمة <الاسم>_<المعرّف>)
 */
class AudioStorage(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val cr = appContext.contentResolver

    private val _info = MutableStateFlow(StorageInfo())
    val info: StateFlow<StorageInfo> = _info.asStateFlow()

    @Volatile
    private var backend: Backend = resolveBackend(prefs.getString(KEY_SELECTED, null))

    /** فهرس آخر مسح: اسم مجلد القارئ ← (رقم السورة ← الملف). */
    @Volatile
    private var scanCache: Map<String, Map<Int, AudioEntry>> = emptyMap()

    init {
        publishInfo()
    }

    // =========================================================================
    // الجذور المتاحة
    // =========================================================================

    private fun appRoots(): List<File> {
        val dirs = runCatching { appContext.getExternalFilesDirs(null) }.getOrNull()
            ?.filterNotNull()
            ?.filter { runCatching { Environment.getExternalStorageState(it) == Environment.MEDIA_MOUNTED }.getOrDefault(true) }
            .orEmpty()
        if (dirs.isEmpty()) return listOf(File(appContext.filesDir, ROOT_DIR))
        return dirs.map { File(it, ROOT_DIR) }
    }

    private fun savedTreeUri(): Uri? =
        prefs.getString(KEY_TREE_URI, null)?.let { runCatching { Uri.parse(it) }.getOrNull() }

    private fun isTreeUsable(uri: Uri): Boolean = runCatching {
        val held = cr.persistedUriPermissions.any { it.uri == uri && it.isWritePermission }
        if (!held) return false
        val docId = DocumentsContract.getTreeDocumentId(uri)
        val docUri = DocumentsContract.buildDocumentUriUsingTree(uri, docId)
        cr.query(docUri, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID), null, null, null)
            ?.use { it.count >= 0 } ?: false
    }.getOrDefault(false)

    private fun resolveBackend(id: String?): Backend {
        val roots = appRoots()
        if (id != null && id.startsWith(TREE_PREFIX)) {
            val uri = runCatching { Uri.parse(id.removePrefix(TREE_PREFIX)) }.getOrNull()
            if (uri != null && isTreeUsable(uri)) return TreeBackend(appContext, id, uri)
        }
        if (id != null && id.startsWith(APP_PREFIX)) {
            val idx = id.removePrefix(APP_PREFIX).toIntOrNull() ?: 0
            roots.getOrNull(idx)?.let { return FileBackend("$APP_PREFIX$idx", it) }
        }
        return FileBackend("${APP_PREFIX}0", roots.first())
    }

    // =========================================================================
    // واجهة عامة
    // =========================================================================

    val currentId: String get() = backend.id

    fun currentKind(): StorageKind = when {
        backend is TreeBackend -> StorageKind.CUSTOM_TREE
        backend.id == "${APP_PREFIX}0" -> StorageKind.APP_PRIMARY
        else -> StorageKind.APP_SECONDARY
    }

    fun displayPath(): String = backend.displayPath()

    fun isAvailable(): Boolean = backend.isWritable()

    /** المجلد المؤقت للتنزيلات الجزئية (دائماً على ذاكرة التطبيق لسرعة الكتابة). */
    fun tempDir(): File {
        val base = appContext.getExternalFilesDir(null) ?: appContext.filesDir
        return File(File(base, ROOT_DIR), TEMP_DIR).apply { if (!exists()) mkdirs() }
    }

    /** كل أماكن الحفظ المتاحة — يجب استدعاؤها خارج الخيط الرئيسي. */
    fun options(): List<StorageOption> {
        val out = ArrayList<StorageOption>(4)
        appRoots().forEachIndexed { index, root ->
            val id = "$APP_PREFIX$index"
            val free = runCatching { root.parentFile?.freeSpace ?: root.freeSpace }.getOrDefault(0L)
            val total = runCatching { root.parentFile?.totalSpace ?: root.totalSpace }.getOrDefault(0L)
            val writable = runCatching { root.mkdirs(); root.exists() || root.parentFile?.canWrite() == true }
                .getOrDefault(false)
            out += StorageOption(
                id = id,
                kind = if (index == 0) StorageKind.APP_PRIMARY else StorageKind.APP_SECONDARY,
                title = if (index == 0) "ذاكرة الجهاز الداخلية" else "بطاقة الذاكرة SD (${index})",
                path = shortenPath(root.absolutePath),
                freeBytes = free,
                totalBytes = total,
                available = writable,
                isSelected = backend.id == id,
            )
        }
        savedTreeUri()?.let { uri ->
            val id = "$TREE_PREFIX$uri"
            out += StorageOption(
                id = id,
                kind = StorageKind.CUSTOM_TREE,
                title = "مجلد مخصّص",
                path = treeLabel(uri),
                freeBytes = 0L,
                totalBytes = 0L,
                available = isTreeUsable(uri),
                isSelected = backend.id == id,
            )
        }
        return out
    }

    /** اختيار مكان حفظ موجود مسبقاً. */
    fun select(id: String): Boolean {
        val resolved = resolveBackend(id)
        if (!resolved.isWritable()) return false
        backend = resolved
        prefs.edit().putString(KEY_SELECTED, resolved.id).apply()
        scanCache = emptyMap()
        publishInfo()
        return true
    }

    /** تسجيل مجلد اختاره المستخدم عبر نافذة النظام واعتماده مكاناً للحفظ. */
    fun registerTree(uri: Uri): Boolean {
        runCatching {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            cr.takePersistableUriPermission(uri, flags)
        }.onFailure { Log.w(TAG, "takePersistableUriPermission failed", it) }

        if (!isTreeUsable(uri)) return false
        val treeBackend = TreeBackend(appContext, "$TREE_PREFIX$uri", uri)
        if (!treeBackend.isWritable()) return false

        prefs.edit()
            .putString(KEY_TREE_URI, uri.toString())
            .putString(KEY_SELECTED, treeBackend.id)
            .apply()
        backend = treeBackend
        scanCache = emptyMap()
        publishInfo()
        return true
    }

    /** إزالة المجلد المخصّص والعودة لذاكرة الجهاز. */
    fun clearTree() {
        savedTreeUri()?.let { uri ->
            runCatching {
                cr.releasePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
        }
        prefs.edit().remove(KEY_TREE_URI).remove(KEY_SELECTED).apply()
        backend = resolveBackend(null)
        scanCache = emptyMap()
        publishInfo()
    }

    private fun publishInfo() {
        _info.value = StorageInfo(
            id = backend.id,
            kind = currentKind(),
            title = when (currentKind()) {
                StorageKind.APP_PRIMARY -> "ذاكرة الجهاز الداخلية"
                StorageKind.APP_SECONDARY -> "بطاقة الذاكرة SD"
                StorageKind.CUSTOM_TREE -> "مجلد مخصّص"
            },
            path = backend.displayPath(),
            freeBytes = backend.freeBytes(),
            available = backend.isWritable(),
        )
    }

    fun refreshInfo() = publishInfo()

    // =========================================================================
    // عمليات الملفات
    // =========================================================================

    /** مسح كامل لوحدة التخزين — يعيد: مجلد القارئ ← (رقم السورة ← الملف). */
    fun scanAll(): Map<String, Map<Int, AudioEntry>> {
        val result = runCatching { backend.scan() }.getOrDefault(emptyMap())
        scanCache = result
        return result
    }

    fun uriFor(folder: String, surah: Int): Uri? =
        scanCache[folder]?.get(surah)?.uri ?: runCatching { backend.uriFor(folder, surah) }.getOrNull()

    fun sizeOf(folder: String, surah: Int): Long = scanCache[folder]?.get(surah)?.size ?: 0L

    /** نقل ملف مؤقت مكتمل إلى مكانه النهائي. يُعيد الحجم النهائي أو 0 عند الفشل. */
    fun commit(folder: String, surah: Int, source: File): AudioEntry? =
        runCatching { backend.write(folder, surah, source) }
            .onFailure { Log.e(TAG, "commit failed $folder/$surah", it) }
            .getOrNull()
            ?.also { entry -> cacheEntry(folder, entry) }

    fun delete(folder: String, surah: Int): Boolean {
        val ok = runCatching { backend.delete(folder, surah) }.getOrDefault(false)
        if (ok) removeFromCache(folder, surah)
        return ok
    }

    fun deleteFolder(folder: String): Int {
        val n = runCatching { backend.deleteFolder(folder) }.getOrDefault(0)
        if (n > 0) {
            scanCache = scanCache.toMutableMap().apply { remove(folder) }
        }
        return n
    }

    /** إعادة تسمية مجلد قارئ (لترحيل المجلدات القديمة إلى التسمية الثابتة). */
    fun renameFolder(from: String, to: String): Boolean {
        if (from == to) return true
        val ok = runCatching { backend.renameFolder(from, to) }.getOrDefault(false)
        if (ok) {
            val copy = scanCache.toMutableMap()
            val files = copy.remove(from)
            if (files != null) copy[to] = files
            scanCache = copy
        }
        return ok
    }

    fun openInput(folder: String, surah: Int): InputStream? =
        runCatching { backend.openInput(folder, surah) }.getOrNull()

    private fun cacheEntry(folder: String, entry: AudioEntry) {
        val copy = scanCache.toMutableMap()
        val files = copy[folder]?.toMutableMap() ?: HashMap()
        files[entry.surah] = entry
        copy[folder] = files
        scanCache = copy
    }

    private fun removeFromCache(folder: String, surah: Int) {
        val files = scanCache[folder] ?: return
        val copy = scanCache.toMutableMap()
        copy[folder] = files.toMutableMap().apply { remove(surah) }
        scanCache = copy
    }

    /** نقل كل التلاوات من وحدة تخزين إلى أخرى (مع حذف الأصل بعد النجاح). */
    fun migrate(fromId: String, toId: String, onProgress: (Int, Int) -> Unit = { _, _ -> }): MigrationResult {
        if (fromId == toId) return MigrationResult(isSuccess = true, message = "المكان نفسه، لا حاجة للنقل")
        val from = resolveBackend(fromId)
        val to = resolveBackend(toId)
        if (!to.isWritable()) return MigrationResult(isSuccess = false, message = "تعذّر الكتابة في المكان الجديد")

        val source = runCatching { from.scan() }.getOrDefault(emptyMap())
        val total = source.values.sumOf { it.size }
        if (total == 0) return MigrationResult(isSuccess = true, message = "لا توجد تلاوات للنقل")

        var moved = 0
        var failed = 0
        var done = 0
        val temp = tempDir()

        source.forEach { (folder, files) ->
            files.keys.forEach { surah ->
                val staged = File(temp, "migrate_${System.nanoTime()}.mp3")
                val ok = runCatching {
                    val input = from.openInput(folder, surah) ?: return@runCatching false
                    input.use { i -> FileOutputStream(staged).use { o -> i.copyTo(o, COPY_BUFFER) } }
                    val written = to.write(folder, surah, staged)
                    written != null && written.size > MIN_VALID
                }.getOrDefault(false)
                runCatching { if (staged.exists()) staged.delete() }
                if (ok) {
                    moved++
                    runCatching { from.delete(folder, surah) }
                } else {
                    failed++
                }
                done++
                onProgress(done, total)
            }
        }

        scanCache = emptyMap()
        return MigrationResult(
            moved = moved,
            failed = failed,
            isSuccess = failed == 0,
            message = if (failed == 0) "تم نقل $moved ملفاً بنجاح" else "نُقل $moved ملفاً وتعذّر نقل $failed",
        )
    }

    // =========================================================================
    // الواجهة الداخلية لوحدات التخزين
    // =========================================================================

    private interface Backend {
        val id: String
        fun scan(): Map<String, Map<Int, AudioEntry>>
        fun uriFor(folder: String, surah: Int): Uri?
        fun openInput(folder: String, surah: Int): InputStream?
        fun write(folder: String, surah: Int, source: File): AudioEntry?
        fun delete(folder: String, surah: Int): Boolean
        fun deleteFolder(folder: String): Int
        fun renameFolder(from: String, to: String): Boolean
        fun isWritable(): Boolean
        fun freeBytes(): Long
        fun displayPath(): String
    }

    // ------------------------- تخزين قائم على الملفات -------------------------

    private class FileBackend(override val id: String, private val root: File) : Backend {

        private fun mp3Dir(): File = File(root, MP3_DIR).apply { if (!exists()) mkdirs() }
        private fun dirOf(folder: String): File = File(mp3Dir(), folder)
        private fun fileOf(folder: String, surah: Int): File =
            File(dirOf(folder), surahFileName(surah))

        /** كل الملفات المرشّحة لسورة داخل مجلد (الصيغة الجديدة ثم القديمة). */
        private fun candidates(folder: String, surah: Int): List<File> {
            val dir = dirOf(folder)
            val fixed = listOf(
                fileOf(folder, surah),
                File(dir, "${surah.toString().padStart(3, '0')}.mp3"),
                File(dir, "$surah.mp3"),
            )
            val existing = fixed.filter { it.isFile }
            if (existing.isNotEmpty()) return existing
            // أي ملف آخر يبدأ برقم السورة
            val others = dir.listFiles()?.filter {
                it.isFile && it.name.endsWith(".mp3", true) && surahNumberOf(it.name) == surah
            }.orEmpty()
            return others
        }

        override fun scan(): Map<String, Map<Int, AudioEntry>> {
            val out = HashMap<String, MutableMap<Int, AudioEntry>>()
            mp3Dir().listFiles()?.forEach { dir ->
                if (!dir.isDirectory) return@forEach
                val files = HashMap<Int, AudioEntry>(120)
                dir.listFiles()?.forEach { f ->
                    if (!f.isFile) return@forEach
                    if (!f.name.endsWith(".mp3", ignoreCase = true)) return@forEach
                    val s = surahNumberOf(f.name) ?: return@forEach
                    if (s !in 1..114) return@forEach
                    val len = f.length()
                    if (len <= MIN_VALID) return@forEach
                    val prev = files[s]
                    if (prev == null || len > prev.size) files[s] = AudioEntry(s, len, Uri.fromFile(f))
                }
                if (files.isNotEmpty()) out[dir.name] = files
            }
            return out
        }

        override fun uriFor(folder: String, surah: Int): Uri? {
            val f = candidates(folder, surah).firstOrNull { it.length() > MIN_VALID } ?: return null
            return Uri.fromFile(f)
        }

        override fun openInput(folder: String, surah: Int): InputStream? {
            val f = candidates(folder, surah).firstOrNull() ?: return null
            return f.inputStream()
        }

        override fun write(folder: String, surah: Int, source: File): AudioEntry? {
            if (!source.isFile || source.length() <= MIN_VALID) return null
            val dir = dirOf(folder)
            if (!dir.exists() && !dir.mkdirs()) return null
            val target = fileOf(folder, surah)
            // إزالة أي نسخة سابقة (بأي صيغة تسمية) لتفادي التكرار
            candidates(folder, surah).forEach { runCatching { it.delete() } }
            runCatching { if (target.exists()) target.delete() }
            if (!source.renameTo(target)) {
                source.inputStream().use { i -> FileOutputStream(target).use { o -> i.copyTo(o, COPY_BUFFER) } }
                runCatching { source.delete() }
            }
            val len = target.length()
            if (len <= MIN_VALID) {
                runCatching { target.delete() }
                return null
            }
            return AudioEntry(surah, len, Uri.fromFile(target))
        }

        override fun delete(folder: String, surah: Int): Boolean {
            var ok = false
            candidates(folder, surah).forEach {
                if (it.isFile && runCatching { it.delete() }.getOrDefault(false)) ok = true
            }
            return ok
        }

        override fun renameFolder(from: String, to: String): Boolean {
            val src = dirOf(from)
            if (!src.isDirectory) return false
            val dst = dirOf(to)
            if (dst.exists()) {
                // المجلد الجديد موجود مسبقًا: ننقل الملفات إليه ثم نحذف القديم
                var allMoved = true
                src.listFiles()?.forEach { f ->
                    if (!f.isFile) return@forEach
                    val target = File(dst, f.name)
                    if (target.exists()) {
                        if (target.length() >= f.length()) runCatching { f.delete() } else {
                            runCatching { target.delete() }
                            if (!f.renameTo(target)) allMoved = false
                        }
                    } else if (!f.renameTo(target)) allMoved = false
                }
                if (allMoved) runCatching { src.delete() }
                return allMoved
            }
            return runCatching { src.renameTo(dst) }.getOrDefault(false)
        }

        override fun deleteFolder(folder: String): Int {
            val dir = dirOf(folder)
            var n = 0
            dir.listFiles()?.forEach {
                if (it.isFile && it.name.endsWith(".mp3", true) &&
                    runCatching { it.delete() }.getOrDefault(false)
                ) n++
            }
            runCatching { dir.delete() }
            return n
        }

        override fun isWritable(): Boolean = runCatching {
            root.mkdirs()
            root.isDirectory && root.canWrite()
        }.getOrDefault(false)

        override fun freeBytes(): Long = runCatching { root.freeSpace }.getOrDefault(0L)

        override fun displayPath(): String = shortenPath(File(root, MP3_DIR).absolutePath)
    }

    // ------------------------- تخزين قائم على SAF -------------------------

    private class TreeBackend(
        private val context: Context,
        override val id: String,
        private val treeUri: Uri,
    ) : Backend {

        private val cr = context.contentResolver
        private val dirIds = ConcurrentHashMap<String, String>()

        private data class Node(val docId: String, val name: String, val isDir: Boolean, val size: Long)

        private fun rootId(): String = DocumentsContract.getTreeDocumentId(treeUri)

        private fun docUri(docId: String): Uri =
            DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)

        private fun children(parentId: String): List<Node> {
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId)
            val out = ArrayList<Node>()
            runCatching {
                cr.query(
                    childrenUri,
                    arrayOf(
                        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        DocumentsContract.Document.COLUMN_MIME_TYPE,
                        DocumentsContract.Document.COLUMN_SIZE,
                    ),
                    null, null, null,
                )?.use { c ->
                    while (c.moveToNext()) {
                        val docId = c.getString(0) ?: continue
                        val name = c.getString(1) ?: ""
                        val mime = c.getString(2) ?: ""
                        val size = if (c.isNull(3)) 0L else c.getLong(3)
                        out += Node(docId, name, mime == DocumentsContract.Document.MIME_TYPE_DIR, size)
                    }
                }
            }.onFailure { Log.w(TAG, "children($parentId) failed", it) }
            return out
        }

        private fun findDir(parentId: String, name: String): String? =
            children(parentId).firstOrNull { it.isDir && it.name.equals(name, ignoreCase = true) }?.docId

        private fun ensureDir(parentId: String, name: String, cacheKey: String): String? {
            dirIds[cacheKey]?.let { return it }
            val existing = findDir(parentId, name)
            if (existing != null) {
                dirIds[cacheKey] = existing
                return existing
            }
            val created = runCatching {
                DocumentsContract.createDocument(
                    cr,
                    docUri(parentId),
                    DocumentsContract.Document.MIME_TYPE_DIR,
                    name,
                )
            }.getOrNull() ?: return null
            val newId = runCatching { DocumentsContract.getDocumentId(created) }.getOrNull() ?: return null
            dirIds[cacheKey] = newId
            return newId
        }

        private fun mp3DirId(create: Boolean): String? {
            val root = rootId()
            val q = if (create) ensureDir(root, ROOT_DIR, "qoraan") else {
                dirIds["qoraan"] ?: findDir(root, ROOT_DIR)?.also { dirIds["qoraan"] = it }
            } ?: return null
            return if (create) ensureDir(q, MP3_DIR, "qoraan/Mp3") else {
                dirIds["qoraan/Mp3"] ?: findDir(q, MP3_DIR)?.also { dirIds["qoraan/Mp3"] = it }
            }
        }

        private fun reciterDirId(folder: String, create: Boolean): String? {
            val key = "qoraan/Mp3/$folder"
            dirIds[key]?.let { return it }
            val mp3 = mp3DirId(create) ?: return null
            return if (create) ensureDir(mp3, folder, key)
            else findDir(mp3, folder)?.also { dirIds[key] = it }
        }

        private fun fileNode(folder: String, surah: Int): Node? {
            val dir = reciterDirId(folder, create = false) ?: return null
            return children(dir).firstOrNull { !it.isDir && surahNumberOf(it.name) == surah }
        }

        override fun scan(): Map<String, Map<Int, AudioEntry>> {
            val mp3 = mp3DirId(create = false) ?: return emptyMap()
            val out = HashMap<String, MutableMap<Int, AudioEntry>>()
            children(mp3).filter { it.isDir }.forEach { dir ->
                dirIds["qoraan/Mp3/${dir.name}"] = dir.docId
                val files = HashMap<Int, AudioEntry>(120)
                children(dir.docId).forEach { node ->
                    if (node.isDir) return@forEach
                    if (!node.name.contains(".mp3", ignoreCase = true)) return@forEach
                    val s = surahNumberOf(node.name) ?: return@forEach
                    if (s !in 1..114 || node.size <= MIN_VALID) return@forEach
                    val prev = files[s]
                    if (prev == null || node.size > prev.size) {
                        files[s] = AudioEntry(s, node.size, docUri(node.docId))
                    }
                }
                if (files.isNotEmpty()) out[dir.name] = files
            }
            return out
        }

        override fun uriFor(folder: String, surah: Int): Uri? = fileNode(folder, surah)?.let { docUri(it.docId) }

        override fun openInput(folder: String, surah: Int): InputStream? {
            val uri = uriFor(folder, surah) ?: return null
            return runCatching { cr.openInputStream(uri) }.getOrNull()
        }

        override fun write(folder: String, surah: Int, source: File): AudioEntry? {
            if (!source.isFile || source.length() <= MIN_VALID) return null
            val dirId = reciterDirId(folder, create = true) ?: return null
            // إزالة أي نسخة سابقة لنفس السورة لتفادي التكرار
            children(dirId).filter { !it.isDir && surahNumberOf(it.name) == surah }.forEach {
                runCatching { DocumentsContract.deleteDocument(cr, docUri(it.docId)) }
            }
            val name = surahFileName(surah)
            val created = runCatching {
                DocumentsContract.createDocument(cr, docUri(dirId), "audio/mpeg", name)
            }.getOrNull() ?: return null

            val written = runCatching {
                cr.openOutputStream(created, "w")?.use { out ->
                    source.inputStream().use { it.copyTo(out, COPY_BUFFER) }
                } != null
            }.getOrDefault(false)

            if (!written) {
                runCatching { DocumentsContract.deleteDocument(cr, created) }
                return null
            }
            runCatching { source.delete() }

            val size = runCatching {
                cr.query(created, arrayOf(DocumentsContract.Document.COLUMN_SIZE), null, null, null)?.use {
                    if (it.moveToFirst() && !it.isNull(0)) it.getLong(0) else 0L
                } ?: 0L
            }.getOrDefault(0L)

            return AudioEntry(surah, if (size > 0) size else source.length(), created)
        }

        override fun delete(folder: String, surah: Int): Boolean {
            val dirId = reciterDirId(folder, create = false) ?: return false
            var ok = false
            children(dirId).filter { !it.isDir && surahNumberOf(it.name) == surah }.forEach {
                if (runCatching { DocumentsContract.deleteDocument(cr, docUri(it.docId)) }.getOrDefault(false)) ok = true
            }
            return ok
        }

        override fun deleteFolder(folder: String): Int {
            val dirId = reciterDirId(folder, create = false) ?: return 0
            var n = 0
            children(dirId).filter { !it.isDir }.forEach {
                if (runCatching { DocumentsContract.deleteDocument(cr, docUri(it.docId)) }.getOrDefault(false)) n++
            }
            runCatching { DocumentsContract.deleteDocument(cr, docUri(dirId)) }
            dirIds.remove("qoraan/Mp3/$folder")
            return n
        }

        override fun renameFolder(from: String, to: String): Boolean {
            val dirId = reciterDirId(from, create = false) ?: return false
            val mp3 = mp3DirId(create = false) ?: return false
            if (findDir(mp3, to) != null) return false
            val renamed = runCatching {
                DocumentsContract.renameDocument(cr, docUri(dirId), to)
            }.getOrNull() ?: return false
            dirIds.remove("qoraan/Mp3/$from")
            runCatching { DocumentsContract.getDocumentId(renamed) }.getOrNull()?.let {
                dirIds["qoraan/Mp3/$to"] = it
            }
            return true
        }

        override fun isWritable(): Boolean = runCatching {
            val held = cr.persistedUriPermissions.any { it.uri == treeUri && it.isWritePermission }
            held && mp3DirId(create = true) != null
        }.getOrDefault(false)

        override fun freeBytes(): Long = 0L

        override fun displayPath(): String = treeLabel(treeUri) + "/$ROOT_DIR/$MP3_DIR"
    }

    companion object {
        private const val TAG = "AudioStorage"
        private const val PREFS = "quran_audio_storage"
        private const val KEY_SELECTED = "selected_storage_id"
        private const val KEY_TREE_URI = "storage_tree_uri"
        private const val APP_PREFIX = "app:"
        private const val TREE_PREFIX = "tree:"
        const val ROOT_DIR = "qoraan"
        const val MP3_DIR = "Mp3"
        const val TEMP_DIR = "temp"
        private const val COPY_BUFFER = 128 * 1024
        const val MIN_VALID = 2048L

        /** استخراج رقم السورة من اسم الملف مهما كانت صيغته ("01 الفاتحة.mp3" أو "001.mp3"). */
        fun surahNumberOf(fileName: String): Int? {
            val base = fileName.substringBeforeLast('.')
            base.trim().toIntOrNull()?.let { return it }
            return Regex("\\d{1,3}").find(base)?.value?.toIntOrNull()
        }

        /** تنقية الاسم من المحارف غير المسموحة في أسماء الملفات. */
        fun sanitizeName(name: String): String = name
            .replace(Regex("[\\\\/:*?\"<>|]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim(' ', '_', '.')

        /** اسم ملف السورة الثابت: "001 الفاتحة.mp3" (رقم من ثلاث خانات ثم اسم السورة). */
        fun surahFileName(surah: Int): String {
            val name = surahNames.getOrNull(surah - 1).orEmpty()
            val num = surah.toString().padStart(3, '0')
            return if (name.isBlank()) "$num.mp3" else "$num $name.mp3"
        }

        /**
         * أسماء السور (مرتّبة بالرقم) — من فهرس الإملاء المحمّل إن وُجد (لتطابق أسماء الملفات السابقة)،
         * وإلا من الفهرس الثابت المدمج. لا اتصال شبكي إطلاقًا؛ وتُخزَّن لكل مصدر مرة واحدة.
         */
        @Volatile private var surahNamesCache: Pair<List<Surah>, List<String>>? = null
        private val surahNames: List<String>
            get() {
                val source = runCatching { ImlaaSource.surahs }.getOrDefault(emptyList())
                surahNamesCache?.let { if (it.first === source) return it.second }
                val names = source.sortedBy { it.number }.map { sanitizeName(it.nameAr) }
                surahNamesCache = source to names
                return names
            }

        fun shortenPath(path: String): String = path
            .replace("/storage/emulated/0", "الذاكرة الداخلية")
            .replace("/storage/self/primary", "الذاكرة الداخلية")

        fun treeLabel(uri: Uri): String {
            val docId = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull()
                ?: return uri.lastPathSegment.orEmpty()
            val parts = docId.split(':', limit = 2)
            val volume = parts.getOrNull(0).orEmpty()
            val rel = parts.getOrNull(1).orEmpty()
            val volLabel = when {
                volume.equals("primary", true) -> "الذاكرة الداخلية"
                volume.isBlank() -> "التخزين"
                else -> "بطاقة $volume"
            }
            return if (rel.isBlank()) volLabel else "$volLabel/$rel"
        }
    }
}
