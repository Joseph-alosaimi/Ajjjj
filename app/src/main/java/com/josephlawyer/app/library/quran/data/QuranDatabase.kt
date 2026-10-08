package com.josephlawyer.app.library.quran.data

import android.database.sqlite.SQLiteDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * قاعدة بيانات القرآن — تُنزَّل مرة واحدة فقط عند أول تشغيل من رابط التنزيل،
 * ولا توجد نسخة مضمّنة داخل التطبيق (حجم أقل وتثبيت أسرع).
 *
 * فهرس البحث `search_index` يُبنى من **النص الإملائي** (quran_imlaa.json) بعد تنزيله،
 * ويحفظ نسخة الإملاء لكل آية حتى يعمل البحث من القاعدة مباشرةً وتُعرض النتائج بالرسم المختار.
 */
class QuranDatabase(private val filesDir: File) {

    @Volatile
    private var database: SQLiteDatabase? = null

    /** قفل فتح/إغلاق الاتصال — يمنع فتح اتصالين متزامنين من خيوط الإدخال/الإخراج. */
    private val openLock = Any()

    fun file(): File = File(filesDir, "databases/$DB_NAME")

    fun isReady(): Boolean {
        val f = file()
        if (!f.exists() || f.length() < MIN_BYTES) return false
        return hasSqliteHeader(f)
    }

    /**
     * إصلاح 12: فحص سلامة أعمق للملف المنزّل قبل الاعتماد عليه — `PRAGMA quick_check`
     * ووجود جدول الآيات بعدد آيات كامل. فساد الملف → حذفه وإعادة التنزيل بدل أخطاء runtime.
     */
    fun passesIntegrityCheck(f: File = file()): Boolean {
        if (!f.exists() || f.length() < MIN_BYTES || !hasSqliteHeader(f)) return false
        return try {
            SQLiteDatabase.openDatabase(
                f.absolutePath, null,
                SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS,
            ).use { db ->
                val ok = db.rawQuery("PRAGMA quick_check", null).use { c ->
                    c.moveToFirst() && c.getString(0).equals("ok", ignoreCase = true)
                }
                if (!ok) return false
                val verses = db.rawQuery("SELECT COUNT(*) FROM verses", null).use { c ->
                    if (c.moveToFirst()) c.getInt(0) else 0
                }
                verses >= QuranStructure.VERSE_COUNT
            }
        } catch (_: Exception) {
            false
        }
    }

    fun sizeBytes(): Long = file().takeIf { it.exists() }?.length() ?: 0L

    /**
     * فتح اتصال واحد مشترك (ذرّي). إن كان الاتصال الحالي للقراءة فقط وطُلبت الكتابة
     * يُعاد فتحه بصلاحية الكتابة.
     */
    fun open(readonly: Boolean = false): SQLiteDatabase = synchronized(openLock) {
        database?.let {
            if (it.isOpen && (readonly || !it.isReadOnly)) return it
            runCatching { it.close() }
            database = null
        }
        val f = file()
        val flags = if (readonly) {
            SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS
        } else {
            SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.NO_LOCALIZED_COLLATORS
        }
        val db = SQLiteDatabase.openDatabase(f.absolutePath, null, flags)
        try {
            db.execSQL("PRAGMA temp_store = MEMORY")
        } catch (_: Exception) {
        }
        database = db
        db
    }

    fun closeQuietly() = synchronized(openLock) {
        try {
            database?.close()
        } catch (_: Exception) {
        }
        database = null
    }

    /** حذف قاعدة البيانات المحلية (لإعادة التنزيل من الإعدادات) */
    fun deleteLocal() {
        closeQuietly()
        val f = file()
        if (f.exists()) f.delete()
        val tmp = File(f.parentFile, "$DB_NAME.tmp")
        if (tmp.exists()) tmp.delete()
        val shm = File(f.parentFile, "$DB_NAME-shm")
        if (shm.exists()) shm.delete()
        val wal = File(f.parentFile, "$DB_NAME-wal")
        if (wal.exists()) wal.delete()
    }

    /**
     * المرحلة ١: ضمان وجود قاعدة البيانات محليًا (تنزيل عند أول تشغيل + تحقق).
     * يُرجع `true` عند الجاهزية، و`false` بعد إبلاغ حالة الخطأ عبر [onProgress].
     */
    suspend fun ensureDownloaded(onProgress: (DownloadProgress) -> Unit): Boolean = withContext(Dispatchers.IO) {
        val dest = file()
        dest.parentFile?.mkdirs()

        if (isReady()) {
            // إصلاح 12: التحقق من سلامة الملف الموجود؛ إن كان معطوبًا يُحذف ويُعاد تنزيله
            if (passesIntegrityCheck(dest)) {
                onProgress(
                    DownloadProgress(
                        stage = DownloadProgress.Stage.Checking,
                        message = "قاعدة البيانات موجودة على الجهاز",
                        bytesRead = dest.length(),
                        totalBytes = dest.length(),
                    ),
                )
                return@withContext true
            }
            onProgress(
                DownloadProgress(
                    stage = DownloadProgress.Stage.Checking,
                    message = "ملف المصحف معطوب — سيتم إعادة تنزيله",
                ),
            )
            deleteLocal()
        }

        onProgress(
            DownloadProgress(
                stage = DownloadProgress.Stage.Checking,
                message = "جاري الاتصال بمصدر المصحف…",
            ),
        )
        val downloaded = tryDownload(dest, onProgress)
        if (!downloaded) {
            onProgress(
                DownloadProgress(
                    stage = DownloadProgress.Stage.Error,
                    error = "تعذر تنزيل قاعدة البيانات. تحقق من اتصال الإنترنت وأعد المحاولة.",
                    message = "فشل التنزيل — الملف غير متاح",
                ),
            )
            return@withContext false
        }
        onProgress(
            DownloadProgress(
                stage = DownloadProgress.Stage.Verifying,
                message = "التحقق من سلامة الملف…",
                bytesRead = dest.length(),
                totalBytes = dest.length(),
            ),
        )
        if (!hasSqliteHeader(dest) || dest.length() < MIN_BYTES || !passesIntegrityCheck(dest)) {
            dest.delete()
            onProgress(
                DownloadProgress(
                    stage = DownloadProgress.Stage.Error,
                    error = " الملف المنزّل غير صالح",
                    message = "فشل التحقق",
                ),
            )
            return@withContext false
        }
        true
    }

    /**
     * المرحلة ٢: ضمان وجود فهرس البحث المبني من النص الإملائي.
     *
     * @param imlaaTextOf يُرجع نص الآية بالرسم الإملائي (أو `null` إن لم يتوفر الإملاء بعد،
     *        فيُبنى الفهرس مؤقتًا من النص العثماني ويُعاد بناؤه تلقائيًا لاحقًا عندما يتوفر الإملاء).
     */
    suspend fun ensureSearchIndex(
        onProgress: (DownloadProgress) -> Unit,
        imlaaTextOf: ((surah: Int, ayah: Int) -> String?)?,
    ) = withContext(Dispatchers.IO) {
        if (!isReady()) return@withContext
        val wantImlaa = imlaaTextOf != null
        if (hasSearchIndex(requireImlaa = wantImlaa)) return@withContext
        // البناء على اتصال كتابة مستقل حتى لا يُغلق اتصال القراءة المشترك تحت مستدعين متزامنين
        runCatching { buildSearchIndex(onProgress, imlaaTextOf) }
        // إعادة فتح الاتصال المشترك لاحقًا حتى يرى الجدول الجديد
        closeQuietly()
    }

    /**
     * التجهيز الكامل (تنزيل + فهرسة) — للتوافق مع المستدعين القدامى.
     * يبني الفهرس من الإملاء إن كان محمّلًا في [ImlaaSource].
     */
    suspend fun ensureReady(onProgress: (DownloadProgress) -> Unit) {
        if (!ensureDownloaded(onProgress)) return
        val imlaa: ((Int, Int) -> String?)? =
            if (ImlaaSource.isLoaded) { s, a -> ImlaaSource.textOf(s, a) } else null
        ensureSearchIndex(onProgress, imlaa)
        onProgress(
            DownloadProgress(
                stage = DownloadProgress.Stage.Ready,
                message = "تم تجهيز المصحف بنجاح",
                bytesRead = sizeBytes(),
                totalBytes = sizeBytes(),
            ),
        )
    }

    /** مصدر الفهرس الحالي: "imlaa" أو "uthmani" أو `null` إن لم يوجد فهرس. */
    fun searchIndexSource(): String? = try {
        val db = open(readonly = true)
        db.rawQuery("SELECT value FROM app_meta WHERE key='search_index_source'", null).use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    } catch (_: Exception) {
        null
    }

    private fun hasSearchIndex(requireImlaa: Boolean): Boolean {
        return try {
            val db = open(readonly = true)
            val exists = db.rawQuery(
                "SELECT COUNT(*) FROM sqlite_master WHERE type='table' AND name='search_index'",
                null,
            ).use { it.moveToFirst() && it.getInt(0) > 0 }
            if (!exists) return false
            // يجب أن يحوي الفهرس عمود النص الإملائي (الإصدار الجديد من الفهرس)
            val hasImlaaColumn = db.rawQuery("PRAGMA table_info(search_index)", null).use { c ->
                var found = false
                val nameIdx = c.getColumnIndex("name")
                while (c.moveToNext()) {
                    if (nameIdx >= 0 && c.getString(nameIdx) == "text_imlaa") { found = true; break }
                }
                found
            }
            if (!hasImlaaColumn) return false
            val count = db.rawQuery("SELECT COUNT(*) FROM search_index", null).use {
                if (it.moveToFirst()) it.getInt(0) else 0
            }
            if (count < 6000) return false
            if (!requireImlaa) return true
            searchIndexSource() == "imlaa"
        } catch (_: Exception) {
            false
        }
    }

    private fun tryDownload(dest: File, onProgress: (DownloadProgress) -> Unit): Boolean {
        val tmp = File(dest.parentFile, "$DB_NAME.tmp")
        if (tmp.exists()) tmp.delete()
        for (url in DOWNLOAD_URLS) {
            if (downloadFrom(url, tmp, onProgress)) {
                if (dest.exists()) dest.delete()
                if (tmp.renameTo(dest)) return true
            }
            tmp.delete()
        }
        return false
    }

    private fun downloadFrom(url: String, tmp: File, onProgress: (DownloadProgress) -> Unit): Boolean {
        return try {
            val conn = openConnection(url)
            val code = conn.responseCode
            if (code !in 200..299) {
                conn.disconnect()
                return false
            }
            val total = conn.contentLengthLong.coerceAtLeast(0L)
            val input = conn.inputStream
            val out = FileOutputStream(tmp)
            val buf = ByteArray(32 * 1024)
            var read = 0L
            var n: Int
            var lastEmit = 0L
            onProgress(
                DownloadProgress(
                    stage = DownloadProgress.Stage.Downloading,
                    message = "تنزيل المصحف…",
                    totalBytes = if (total > 0) total else EXPECTED_BYTES,
                ),
            )
            while (input.read(buf).also { n = it } != -1) {
                out.write(buf, 0, n)
                read += n
                if (read - lastEmit > 40 * 1024) {
                    lastEmit = read
                    onProgress(
                        DownloadProgress(
                            stage = DownloadProgress.Stage.Downloading,
                            bytesRead = read,
                            totalBytes = if (total > 0) total else EXPECTED_BYTES,
                            message = "تنزيل المصحف… ${formatSize(read)}",
                        ),
                    )
                }
            }
            out.flush()
            out.close()
            input.close()
            conn.disconnect()
            hasSqliteHeader(tmp) && tmp.length() >= MIN_BYTES
        } catch (_: Exception) {
            false
        }
    }

    private fun openConnection(url: String): HttpURLConnection {
        var current = url
        var redirects = 0
        while (redirects < 8) {
            val conn = URL(current).openConnection() as HttpURLConnection
            conn.instanceFollowRedirects = false
            conn.connectTimeout = 15000
            conn.readTimeout = 30000
            conn.setRequestProperty("User-Agent", "QuranKareem/1.0")
            conn.connect()
            val code = conn.responseCode
            if (code in 300..399) {
                val loc = conn.getHeaderField("Location") ?: break
                conn.disconnect()
                current = if (loc.startsWith("http")) loc else URL(URL(current), loc).toString()
                redirects++
                continue
            }
            return conn
        }
        val fallback = URL(current).openConnection() as HttpURLConnection
        fallback.connectTimeout = 15000
        fallback.readTimeout = 30000
        return fallback
    }

    /**
     * بناء فهرس البحث من النص الإملائي (أو العثماني كحلّ مؤقت).
     * الأعمدة: (surah, ayah, text_norm = النص المطبَّع للبحث، text_imlaa = نص الآية بالإملاء للعرض).
     */
    private fun buildSearchIndex(
        onProgress: (DownloadProgress) -> Unit,
        imlaaTextOf: ((Int, Int) -> String?)?,
    ) {
        val db = SQLiteDatabase.openDatabase(
            file().absolutePath,
            null,
            SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.NO_LOCALIZED_COLLATORS,
        )
        try {
            buildSearchIndexOn(db, onProgress, imlaaTextOf)
        } finally {
            runCatching { db.close() }
        }
    }

    private fun buildSearchIndexOn(
        db: SQLiteDatabase,
        onProgress: (DownloadProgress) -> Unit,
        imlaaTextOf: ((Int, Int) -> String?)?,
    ) {
        db.beginTransaction()
        try {
            db.execSQL("DROP TABLE IF EXISTS search_index")
            db.execSQL(
                """
                CREATE TABLE search_index (
                    surah INTEGER NOT NULL,
                    ayah INTEGER NOT NULL,
                    text_norm TEXT NOT NULL,
                    text_imlaa TEXT NOT NULL,
                    PRIMARY KEY (surah, ayah)
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE TABLE IF NOT EXISTS app_meta (key TEXT PRIMARY KEY, value TEXT)")
            val cursor = db.rawQuery("SELECT surah_number, number, text_ar FROM verses", null)
            val insert = db.compileStatement(
                "INSERT INTO search_index(surah, ayah, text_norm, text_imlaa) VALUES(?,?,?,?)",
            )
            var n = 0
            var imlaaHits = 0
            val total = QuranStructure.VERSE_COUNT
            val label = if (imlaaTextOf != null) "فهرسة النص الإملائي للبحث…" else "فهرسة البحث…"
            while (cursor.moveToNext()) {
                val surah = cursor.getInt(0)
                val ayah = cursor.getInt(1)
                val uthmani = cursor.getString(2) ?: ""
                val imlaa = imlaaTextOf?.invoke(surah, ayah)
                if (imlaa != null) imlaaHits++
                val display = imlaa ?: uthmani
                insert.bindLong(1, surah.toLong())
                insert.bindLong(2, ayah.toLong())
                insert.bindString(3, ArabicText.normalize(display))
                insert.bindString(4, display)
                insert.executeInsert()
                insert.clearBindings()
                n++
                if (n % 800 == 0) {
                    onProgress(
                        DownloadProgress(
                            stage = DownloadProgress.Stage.Indexing,
                            processed = n,
                            totalItems = total,
                            message = "$label $n / $total",
                        ),
                    )
                }
            }
            cursor.close()
            val source = if (imlaaTextOf != null && imlaaHits >= 6000) "imlaa" else "uthmani"
            db.execSQL(
                "INSERT OR REPLACE INTO app_meta(key, value) VALUES('search_index_source', ?)",
                arrayOf(source),
            )
            db.setTransactionSuccessful()
            onProgress(
                DownloadProgress(
                    stage = DownloadProgress.Stage.Indexing,
                    processed = n,
                    totalItems = total,
                    message = "اكتملت فهرسة البحث",
                ),
            )
        } finally {
            db.endTransaction()
        }
    }

    private fun hasSqliteHeader(f: File): Boolean {
        if (!f.exists() || f.length() < 16) return false
        return try {
            f.inputStream().use { ins ->
                val buf = ByteArray(16)
                val n = ins.read(buf)
                n >= 16 && buf.decodeToString(0, 15) == "SQLite format 3"
            }
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        const val DB_NAME = "quran.db"
        const val MIN_BYTES = 1_000_000L
        const val EXPECTED_BYTES = 2_633_728L
        const val DRIVE_FILE_ID = "1oyCyIjcMe8wTd2fAdzwjdBNCCVhqk70G"
        const val DRIVE_FOLDER_URL = "https://drive.google.com/drive/folders/1GtM2Qq6IgU8bzNYzry-Sz25TnAZB66jf"
        const val IMLAA_FILE_NAME = "quran_imlaa.json"

        /** روابط التنزيل بالترتيب — تُستخدم مرة واحدة عند أول تشغيل فقط */
        val DOWNLOAD_URLS = listOf(
            "https://drive.usercontent.google.com/download?id=$DRIVE_FILE_ID&export=download&confirm=t",
            "https://drive.google.com/uc?export=download&id=$DRIVE_FILE_ID&confirm=t",
        )

        fun formatSize(bytes: Long): String {
            if (bytes < 1024) return "$bytes ب"
            val kb = bytes / 1024.0
            return if (kb < 1024) String.format("%.1f ك.ب", kb)
            else String.format("%.2f م.ب", kb / 1024.0)
        }
    }
}
