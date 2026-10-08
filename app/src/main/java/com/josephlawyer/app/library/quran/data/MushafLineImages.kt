package com.josephlawyer.app.library.quran.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

/**
 * صور أسطر المصحف لوضع «رسم وتنسيق القرآن الكريم».
 *
 * كل صفحة ١٥ سطرًا، وكل سطر صورة PNG (١٤٤٠×٢٣٢) بحبر شفاف الخلفية تُلوَّن بلون حبر
 * القراءة. تُنزَّل الصور عند أول عرض لكل صفحة من المستودع العام لمكتبة «مصحف عماد»
 * ثم تُحفظ على الجهاز نهائيًا فتعمل بعدها دون إنترنت.
 *
 * - التنزيل ذرّي: يُكتب إلى ملف .part ثم يُنقل، فلا يبقى ملف مقطوع عند انقطاع الاتصال.
 * - ذاكرة LruCache للصور المفكوكة بصيغة ALPHA_8 (ربع حجم ARGB) للتقليب السلس بين الصفحات.
 */
object MushafLineImages {

    /** احتياطي: GitHub عند تعذّر التحميل من Google Drive. */
    const val BASE_URL =
        "https://raw.githubusercontent.com/YahiaRagae/mushaf-imad-android/main/mushaf-core/src/main/assets/quran-images/"

    private const val DRIVE_FOLDER_URL =
        "https://drive.google.com/drive/folders/1_EFbRSRjhrnxNIaR-j40TZ41t3k3JCHz"

    @Volatile private var driveIndex: Map<String, String>? = null
    private val driveIndexLock = Any()

    private fun driveFileId(context: Context, page: Int, line: Int): String? {
        val map = driveIndex ?: synchronized(driveIndexLock) {
            driveIndex ?: loadDriveIndex(context).also { driveIndex = it }
        }
        return map["$page/$line"]
    }

    private fun loadDriveIndex(context: Context): Map<String, String> {
        return runCatching {
            context.assets.open("mushaf_drive_index.json").bufferedReader().use { it.readText() }
                .let { raw ->
                    val lines = org.json.JSONObject(raw).optJSONObject("lines") ?: return emptyMap()
                    buildMap {
                        val keys = lines.keys()
                        while (keys.hasNext()) {
                            val k = keys.next()
                            put(k, lines.getString(k))
                        }
                    }
                }
        }.getOrDefault(emptyMap())
    }

    private fun driveDownloadUrl(fileId: String): String =
        "https://drive.usercontent.google.com/download?id=$fileId&export=download&confirm=t"

    private const val DIR_NAME = "mushaf_lines"
    private const val CONNECT_TIMEOUT_MS = 20_000
    private const val READ_TIMEOUT_MS = 60_000
    private const val MAX_ATTEMPTS = 2
    const val LINES = MushafLayout.LINES_PER_PAGE
    const val PAGES = MushafLayout.PAGE_COUNT

    private val locks = ConcurrentHashMap<String, Mutex>()
    private val downloadSlots = Semaphore(4)

    /** ذاكرة الصور المفكوكة — بالبايت (٢٤ م.ب ≈ ٥ صفحات كاملة بصيغة ALPHA_8). */
    private val memory = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun dir(context: Context): File = File(context.filesDir, DIR_NAME)

    fun localFile(context: Context, page: Int, line: Int): File =
        File(dir(context), "$page/$line.png")

    private fun File.isComplete(): Boolean = exists() && length() > 0L

    fun isLineCached(context: Context, page: Int, line: Int): Boolean =
        localFile(context, page, line).isComplete()

    /** هل جميع أسطر الصفحة محفوظة على الجهاز؟ */
    fun isPageCached(context: Context, page: Int): Boolean =
        (1..LINES).all { localFile(context, page, it).isComplete() }

    /** عدد الصفحات المكتملة على الجهاز. */
    fun cachedPageCount(context: Context): Int {
        val root = dir(context)
        if (!root.exists()) return 0
        var count = 0
        for (p in 1..PAGES) {
            val pd = File(root, p.toString())
            if (!pd.isDirectory) continue
            var ok = true
            for (l in 1..LINES) {
                if (!File(pd, "$l.png").isComplete()) { ok = false; break }
            }
            if (ok) count++
        }
        return count
    }

    /** حجم الصور المحفوظة بالبايت. */
    fun cacheSizeBytes(context: Context): Long {
        val root = dir(context)
        if (!root.exists()) return 0L
        return root.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    /** حذف جميع الصور المحفوظة (يمكن إعادة تنزيلها لاحقًا). */
    fun clear(context: Context) {
        memory.evictAll()
        dir(context).deleteRecursively()
    }

    /**
     * صورة السطر بصيغة ALPHA_8 (قناعُ الحبر): تُرسم بلون Paint فتتلوّن بحبر القراءة.
     * تعود null إن لم تكن محفوظة ولم يمكن تنزيلها الآن.
     */
    suspend fun loadLine(context: Context, page: Int, line: Int): Bitmap? {
        val key = "$page/$line"
        memory.get(key)?.let { if (!it.isRecycled) return it }
        val file = ensureFile(context, page, line) ?: return null
        return withContext(Dispatchers.IO) {
            val decoded = decodeAlphaMask(file)
            if (decoded == null) {
                // ملف معطوب (انقطاع سابق مثلًا): نحذفه ليُنزَّل من جديد عند المحاولة التالية
                file.delete()
                null
            } else {
                memory.put(key, decoded)
                decoded
            }
        }
    }

    private fun decodeAlphaMask(file: File): Bitmap? {
        val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
        val src = runCatching { BitmapFactory.decodeFile(file.absolutePath, opts) }.getOrNull() ?: return null
        return try {
            if (src.hasAlpha()) {
                val alpha = src.extractAlpha()
                src.recycle()
                alpha
            } else {
                // احتياط: صورة معتمة (غير متوقعة) — نُبقيها كما هي
                src
            }
        } catch (_: Throwable) {
            src
        }
    }

    /** يضمن وجود ملف السطر على الجهاز (يُنزّله عند الحاجة). */
    suspend fun ensureFile(context: Context, page: Int, line: Int): File? = withContext(Dispatchers.IO) {
        val target = localFile(context, page, line)
        if (target.isComplete()) return@withContext target
        val key = "$page/$line"
        val mutex = locks.computeIfAbsent(key) { Mutex() }
        mutex.withLock {
            if (target.isComplete()) return@withLock target
            downloadSlots.withPermit {
                var attempt = 0
                while (attempt < MAX_ATTEMPTS) {
                    attempt++
                    try {
                        download(context, page, line, target)
                        return@withLock target
                    } catch (e: Exception) {
                        target.delete()
                        if (attempt >= MAX_ATTEMPTS) return@withLock null
                    }
                }
                null
            }
        }
    }

    /** تنزيل أسطر صفحة كاملة (للتحضير المسبق للصفحات المجاورة). يعود true إن اكتملت. */
    suspend fun prefetchPage(context: Context, page: Int): Boolean = coroutineScope {
        if (page < 1 || page > PAGES) return@coroutineScope false
        (1..LINES).map { line -> async { ensureFile(context, page, line) != null } }.awaitAll().all { it }
    }

    /**
     * تنزيل جميع صفحات المصحف (٦٠٤ صفحة × ١٥ سطرًا) للعمل دون إنترنت.
     * يُبلّغ [onProgress] بعدد الصفحات المكتملة. يعود عدد الصفحات التي فشل تنزيلها.
     */
    suspend fun downloadAll(
        context: Context,
        onProgress: suspend (done: Int, total: Int) -> Unit,
    ): Int = coroutineScope {
        var failed = 0
        var done = 0
        for (page in 1..PAGES) {
            ensureActive()
            if (!isPageCached(context, page)) {
                val ok = prefetchPage(context, page)
                if (!ok) failed++
            }
            done++
            if (done % 2 == 0 || done == PAGES) onProgress(done, PAGES)
        }
        failed
    }

    private fun download(context: Context, page: Int, line: Int, target: File) {
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, "${target.name}.part")
        val relativePath = "$page/$line.png"
        val urls = mutableListOf<String>()
        driveFileId(context, page, line)?.let { urls += driveDownloadUrl(it) }
        urls += BASE_URL + relativePath
        var lastError: Exception? = null
        for (url in urls) {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    instanceFollowRedirects = true
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", "Mozilla/5.0")
                }
                val code = connection.responseCode
                if (code != HttpURLConnection.HTTP_OK) throw IOException("HTTP $code fetching $url")
                connection.inputStream.use { input ->
                    FileOutputStream(tmp).use { output ->
                        input.copyTo(output)
                        output.fd.sync()
                    }
                }
                if (tmp.length() == 0L) throw IOException("Empty response for $url")
                // تحقق سريع من PNG
                val hdr = ByteArray(8)
                val n = tmp.inputStream().use { it.read(hdr) }
                if (n < 4 || hdr[0] != 0x89.toByte()) throw IOException("Not a PNG: $url")
                if (!tmp.renameTo(target)) tmp.copyTo(target, overwrite = true)
                return
            } catch (e: Exception) {
                lastError = e
                tmp.delete()
            } finally {
                connection?.disconnect()
            }
        }
        throw lastError ?: IOException("Failed to download $relativePath")
    }

    fun formatSize(bytes: Long): String {
        if (bytes <= 0L) return "٠ ك.ب"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        return if (mb >= 1.0) "${easternDigits("%.1f".format(mb))} م.ب"
        else "${easternDigits("%.0f".format(kb))} ك.ب"
    }

    private fun easternDigits(text: String): String {
        val sb = StringBuilder(text.length)
        for (ch in text) {
            sb.append(
                when {
                    ch in '0'..'9' -> '٠' + (ch - '0')
                    ch == '.' -> '٫'
                    else -> ch
                },
            )
        }
        return sb.toString()
    }
}
