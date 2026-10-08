package com.josephlawyer.app.library.quran.data

import android.content.Context
import android.net.Uri
import android.util.Log
import android.util.LruCache
import com.josephlawyer.app.library.data.NetworkMonitor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

enum class SurahDownloadStatus {
    NOT_DOWNLOADED, QUEUED, DOWNLOADING, PAUSED, COMPLETED, FAILED
}

data class SurahDownloadItem(
    val reciterId: Int = 0,
    val surahNumber: Int = 0,
    val status: SurahDownloadStatus = SurahDownloadStatus.NOT_DOWNLOADED,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = 0L,
    val progressPercent: Int = 0,
    val speedBytesPerSec: Long = 0L,
    val errorMessage: String? = null,
)

data class DownloadState(
    val reciterId: Int = -1,
    val isAnyActive: Boolean = false,
    val activeCount: Int = 0,
    val queuedCount: Int = 0,
    val completedCount: Int = 0,
    val failedCount: Int = 0,
    val totalSurahs: Int = 114,
    val currentDownloadingSurah: Int = 0,
    val currentProgressPercent: Int = 0,
    val currentSpeedBps: Long = 0L,
    val currentBytesDownloaded: Long = 0L,
    val currentTotalBytes: Long = 0L,
    val lastError: String? = null,
) {
    val active: Boolean get() = isAnyActive
    val completed: Int get() = completedCount
    val total: Int get() = totalSurahs
    val percent: Int get() = currentProgressPercent
    val surahNumber: Int get() = currentDownloadingSurah
    val fraction: Float
        get() = if (totalSurahs > 0)
            (completedCount + currentProgressPercent / 100f) / totalSurahs.toFloat()
        else 0f
}

/** إحصاءات فورية مشتقّة من الفهرس المحلي (بدون أي قراءة قرص). */
data class DownloadStats(
    val countsByReciter: Map<Int, Int> = emptyMap(),
    val totalFiles: Int = 0,
    val totalBytes: Long = 0L,
)

/**
 * محرّك تنزيل التلاوات.
 *
 * أهم مبادئ التصميم:
 *  • فهرس كامل في الذاكرة (قارئ ← سورة ← الحجم) يُبنى بمسح واحد لوحدة التخزين،
 *    فتصبح كل استعلامات الواجهة (هل السورة منزّلة؟ كم الحجم؟) بزمن O(1) دون I/O.
 *  • التنزيل يتم على ملف مؤقت `.part` مع دعم الاستئناف عبر ترويسة Range،
 *    ثم يُنقل إلى مكان الحفظ الذي اختاره المستخدم.
 *  • مكان الحفظ قابل للتغيير فعلياً (ذاكرة داخلية / بطاقة SD / مجلد مخصّص SAF)
 *    مع إمكانية نقل الملفات الموجودة.
 *  • تحديثات التقدّم مُقيَّدة زمنياً حتى لا تُغرق الواجهة بإعادة التركيب.
 */
class AudioDownloader private constructor(private val appContext: Context) {

    private val downloadScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val prefs = appContext.getSharedPreferences(STORAGE_PREFS, Context.MODE_PRIVATE)
    private val network = NetworkMonitor.get(appContext)

    val dbHelper = QuranDownloadDatabaseHelper(appContext)
    val storage = AudioStorage(appContext)

    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    // ── حالة العناصر والطوابير ────────────────────────────────────────────────
    /**
     * سجل حالات (قارئ، سورة) بحدّ أعلى للذاكرة — بدل خريطة تنمو بلا حدود مع كل صف يظهر
     * في شاشة التنزيلات (١١٤ سورة × ٢٥٨ قارئًا ≈ ٢٩ ألف عنصر سابقًا).
     */
    private val itemStates = ItemStateRegistry(idleCapacity = IDLE_ITEM_STATES_CAPACITY)
    private val summaryStates = ConcurrentHashMap<Int, MutableStateFlow<DownloadState>>()
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val activeItems = ConcurrentHashMap<String, SurahDownloadItem>()
    private val pausedKeys = ConcurrentHashMap.newKeySet<String>()
    private val cancelledKeys = ConcurrentHashMap.newKeySet<String>()
    private val queueMap = ConcurrentHashMap<Int, MutableList<Int>>()
    private val queueMutex = Mutex()
    private val indexMutex = Mutex()

    @Volatile private var lastActiveEmit = 0L

    // ── الفهرس السريع ─────────────────────────────────────────────────────────
    /** معرّف القارئ ← (رقم السورة ← حجم الملف). */
    private val index = ConcurrentHashMap<Int, ConcurrentHashMap<Int, Long>>()

    private val _indexReady = MutableStateFlow(false)
    val indexReady: StateFlow<Boolean> = _indexReady.asStateFlow()

    private val _stats = MutableStateFlow(DownloadStats())
    val stats: StateFlow<DownloadStats> = _stats.asStateFlow()

    private val _activeDownloadsMap = MutableStateFlow<Map<String, SurahDownloadItem>>(emptyMap())
    val activeDownloadsMap: StateFlow<Map<String, SurahDownloadItem>> = _activeDownloadsMap.asStateFlow()

    private val _catalogVersion = MutableStateFlow(1L)
    val catalogVersion: StateFlow<Long> = _catalogVersion.asStateFlow()

    private val _dualVerificationState = MutableStateFlow<DualVerificationResult?>(null)
    val dualVerificationState: StateFlow<DualVerificationResult?> = _dualVerificationState.asStateFlow()

    private val _incompleteDownloadsCount = MutableStateFlow(0)
    val incompleteDownloadsCount: StateFlow<Int> = _incompleteDownloadsCount.asStateFlow()

    /** عدد التنزيلات المتوقفة/الفاشلة القابلة للاستئناف. */
    private val _pausedCount = MutableStateFlow(0)
    val pausedCount: StateFlow<Int> = _pausedCount.asStateFlow()

    private val _isVerifying = MutableStateFlow(false)
    val isVerifying: StateFlow<Boolean> = _isVerifying.asStateFlow()

    private val _isMigrating = MutableStateFlow(false)
    val isMigrating: StateFlow<Boolean> = _isMigrating.asStateFlow()

    private val _migrationProgress = MutableStateFlow(0 to 0)
    val migrationProgress: StateFlow<Pair<Int, Int>> = _migrationProgress.asStateFlow()

    val storageInfo: StateFlow<StorageInfo> = storage.info

    init {
        downloadScope.launch {
            rebuildIndex()
            countIncomplete()
            restorePendingQueues()
        }
    }

    private fun itemKey(reciterId: Int, surahNumber: Int) = "${reciterId}_$surahNumber"

    /**
     * اسم مجلد القارئ الثابت: رقم ترتيب القارئ من ثلاث خانات ثم اسمه، بلا شرطة — مثال: "001 فارس عباد".
     * الرقم يأتي دومًا في البداية ولا يتغيّر أبدًا، فلا يُنسب مجلد قارئ إلى قارئ آخر أبدًا.
     * إذا وُجد مجلد قديم لم يُمكن إعادة تسميته نستمر باستخدامه حتى لا تضيع التلاوات.
     */
    fun reciterFolderName(reciter: Reciter): String =
        folderOverrides[reciter.id] ?: folderNameFor(reciter.nameAr, reciter.id)

    /** مجلدات قديمة لم تُرحّل (معرّف القارئ ← اسم المجلد الفعلي على القرص). */
    private val folderOverrides = ConcurrentHashMap<Int, String>()

    /** كل المجلدات التي قد تحوي تلاوات هذا القارئ (المجلد الحالي ثم المجلد القانوني). */
    private fun readFolders(reciter: Reciter): List<String> =
        listOf(reciterFolderName(reciter), folderNameFor(reciter.nameAr, reciter.id)).distinct()

    private fun folderNameFor(nameAr: String, id: Int): String {
        val clean = AudioStorage.sanitizeName(nameAr).ifBlank { "reciter" }
        return "${id.toString().padStart(3, '0')} $clean"
    }

    /** التسمية القديمة "<الاسم>_<المعرّف>" للتوافق مع التنزيلات السابقة. */
    private fun legacyFolderNameFor(nameAr: String, id: Int): String =
        nameAr
            .replace(Regex("[\\\\/:*?\"<>|]+"), "_")
            .replace(Regex("\\s+"), " ")
            .trim(' ', '_', '.')
            .ifBlank { "reciter_$id" }
            .let { "${it}_$id" }

    /** استخراج معرّف القارئ من اسم مجلد بأي من الصيغتين. */
    private fun reciterIdOfFolder(folder: String, reciters: List<Reciter>): Int? {
        val trimmed = folder.trim()
        // الصيغة الجديدة: رقم في البداية (ثلاث خانات أو أكثر للمعرّفات الملحقة)
        Regex("^(\\d{1,6})\\s").find(trimmed)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?.takeIf { id -> reciters.any { it.id == id } }
            ?.let { return it }
        // الصيغة القديمة: رقم بعد شرطة في النهاية
        return trimmed.substringAfterLast('_', "").toIntOrNull()
            ?.takeIf { id -> reciters.any { it.id == id } }
    }

    private fun normFolderName(s: String): String = s.trim().replace(Regex("\\s+"), " ")

    /**
     * حارس الهوية: يتحقّق أن الاسم المكتوب في المجلد يطابق اسم القارئ
     * صاحب الرقم نفسه — منعًا جذريًا لأن تُعاد تسمية مجلد قارئ
     * باسم قارئ آخر أو أن تُنسب تلاواته لغيره في الفهرس.
     */
    private fun folderNameMatchesReciter(folder: String, reciter: Reciter): Boolean {
        val trimmed = folder.trim()
        val digitsPrefix = Regex("^\\d{1,6}\\s*")
        val namePart = if (digitsPrefix.containsMatchIn(trimmed)) {
            digitsPrefix.replace(trimmed, "")
        } else {
            trimmed.substringBeforeLast('_', trimmed)
        }
        return normFolderName(namePart).equals(normFolderName(reciter.nameAr), ignoreCase = true)
    }

    // =========================================================================
    // أماكن حفظ التلاوات
    // =========================================================================

    fun storageOptions(): List<StorageOption> = storage.options()

    fun currentStorageId(): String = storage.currentId

    fun storageDisplayPath(): String = storage.displayPath()

    fun hasStorageFolder(): Boolean = storage.isAvailable()

    fun getStorageTreeUri(): Uri? =
        prefs.getString("storage_tree_uri", null)?.let { runCatching { Uri.parse(it) }.getOrNull() }

    /** اعتماد مجلد اختاره المستخدم عبر نافذة النظام، مع خيار نقل الملفات الحالية إليه. */
    suspend fun setCustomStorageFolder(uri: Uri, moveExisting: Boolean = false): Boolean =
        withContext(Dispatchers.IO) {
            val previous = storage.currentId
            val ok = storage.registerTree(uri)
            if (!ok) return@withContext false
            val target = storage.currentId
            if (moveExisting && previous != target) {
                _isMigrating.value = true
                _migrationProgress.value = 0 to 0
                try {
                    storage.migrate(previous, target) { done, total -> _migrationProgress.value = done to total }
                } catch (e: Exception) {
                    Log.e(TAG, "migrate to tree failed", e)
                } finally {
                    _isMigrating.value = false
                }
            }
            rebuildIndex()
            true
        }

    @Deprecated("استخدم setCustomStorageFolder")
    fun setStorageTreeUri(uri: Uri) {
        downloadScope.launch { setCustomStorageFolder(uri) }
    }

    /** اختيار مكان حفظ من القائمة المتاحة. */
    suspend fun selectStorage(id: String): Boolean = withContext(Dispatchers.IO) {
        val ok = storage.select(id)
        if (ok) rebuildIndex()
        ok
    }

    fun clearStorageTreeUri() {
        downloadScope.launch {
            storage.clearTree()
            rebuildIndex()
        }
    }

    /** نقل كل التلاوات المنزّلة من المكان الحالي إلى مكان جديد ثم اعتماده. */
    suspend fun migrateStorage(targetId: String): MigrationResult = withContext(Dispatchers.IO) {
        if (_isMigrating.value) return@withContext MigrationResult(isSuccess = false, message = "جارٍ نقل سابق")
        _isMigrating.value = true
        _migrationProgress.value = 0 to 0
        try {
            val from = storage.currentId
            val result = storage.migrate(from, targetId) { done, total ->
                _migrationProgress.value = done to total
            }
            if (result.moved > 0 || result.isSuccess) storage.select(targetId)
            rebuildIndex()
            result
        } catch (e: Exception) {
            Log.e(TAG, "migration failed", e)
            MigrationResult(isSuccess = false, message = NetworkMonitor.describeError(e))
        } finally {
            _isMigrating.value = false
        }
    }

    // =========================================================================
    // بناء الفهرس السريع
    // =========================================================================

    private fun tempDir(): File = storage.tempDir()

    private fun tempPartFile(key: String): File = File(tempDir(), "$key.part")

    /** مسح واحد لوحدة التخزين وبناء الفهرس بالكامل. */
    suspend fun rebuildIndex(reciters: List<Reciter> = ReciterCatalog.allReciters) =
        indexMutex.withLock {
            withContext(Dispatchers.IO) {
                var scanned = runCatching { storage.scanAll() }.getOrDefault(emptyMap())
                val byId = reciters.associateBy { it.id }

                // ترحيل المجلدات القديمة («<الاسم>_<المعرّف>» أو «NN الاسم» بخانتين)
                // إلى التسمية الثابتة «NNN الاسم» — لكن بشرط أن يطابق
                // اسم المجلد اسم القارئ صاحب الرقم، فلا يُنسب مجلد قارئ لقارئ آخر أبدًا.
                var renamedAny = false
                folderOverrides.clear()
                scanned.keys.toList().forEach { folder ->
                    val rid = reciterIdOfFolder(folder, reciters) ?: return@forEach
                    val reciter = byId[rid] ?: return@forEach
                    val canonical = folderNameFor(reciter.nameAr, rid)
                    if (folder == canonical) return@forEach
                    if (!folderNameMatchesReciter(folder, reciter)) return@forEach
                    val ok = runCatching { storage.renameFolder(folder, canonical) }.getOrDefault(false)
                    if (ok) renamedAny = true else folderOverrides[rid] = folder
                }
                if (renamedAny) scanned = runCatching { storage.scanAll() }.getOrDefault(scanned)

                val fresh = ConcurrentHashMap<Int, ConcurrentHashMap<Int, Long>>()
                scanned.forEach { (folder, files) ->
                    val rid = reciterIdOfFolder(folder, reciters) ?: return@forEach
                    val reciter = byId[rid] ?: return@forEach
                    // لا نُدرج مجلدًا اسمه للغير ضمن مقام هذا القارئ (حماية من التلاصق الخاطئ)
                    if (reciterFolderName(reciter) != folder && !folderNameMatchesReciter(folder, reciter)) return@forEach
                    val bucket = fresh.getOrPut(rid) { ConcurrentHashMap() }
                    files.forEach { (surah, entry) ->
                        if (surah in 1..114 && entry.size > AudioStorage.MIN_VALID) bucket[surah] = entry.size
                    }
                }

                index.clear()
                index.putAll(fresh)
                _indexReady.value = true
                publishStats()
                syncItemStatesWithIndex()
                _catalogVersion.value += 1L
                storage.refreshInfo()
            }
        }

    private fun publishStats() {
        val counts = HashMap<Int, Int>(index.size)
        var files = 0
        var bytes = 0L
        index.forEach { (rid, map) ->
            counts[rid] = map.size
            files += map.size
            map.values.forEach { bytes += it }
        }
        _stats.value = DownloadStats(counts, files, bytes)
    }

    /** مزامنة حالات العناصر الظاهرة مع الفهرس (لا يلمس التنزيلات الجارية). */
    private fun syncItemStatesWithIndex() {
        itemStates.forEach { key, flow ->
            val item = flow.value
            if (item.status == SurahDownloadStatus.DOWNLOADING ||
                item.status == SurahDownloadStatus.QUEUED ||
                item.status == SurahDownloadStatus.PAUSED
            ) return@forEach
            val size = index[item.reciterId]?.get(item.surahNumber)
            val shouldBeCompleted = size != null
            if (shouldBeCompleted && item.status != SurahDownloadStatus.COMPLETED) {
                flow.value = item.copy(
                    status = SurahDownloadStatus.COMPLETED,
                    bytesDownloaded = size ?: 0L, totalBytes = size ?: 0L, progressPercent = 100, errorMessage = null,
                )
                activeItems.remove(key)
            } else if (!shouldBeCompleted && item.status == SurahDownloadStatus.COMPLETED) {
                flow.value = item.copy(
                    status = SurahDownloadStatus.NOT_DOWNLOADED,
                    bytesDownloaded = 0, totalBytes = 0, progressPercent = 0,
                )
                activeItems.remove(key)
            }
        }
        refreshAllSummariesFromIndex()
    }

    private fun countIncomplete() {
        val n = tempDir().listFiles()?.count { it.isFile && it.name.endsWith(PART_SUFFIX) } ?: 0
        _incompleteDownloadsCount.value = n
    }

    suspend fun awaitIndex() {
        if (_indexReady.value) return
        _indexReady.first { it }
    }

    // =========================================================================
    // التحقق العميق من سلامة الملفات
    // =========================================================================

    private fun isValidMp3Header(input: InputStream): Boolean {
        val header = ByteArray(12)
        val read = runCatching { input.read(header) }.getOrDefault(0)
        if (read < 4) return false
        if (header[0] == 0x49.toByte() && header[1] == 0x44.toByte() && header[2] == 0x33.toByte()) return true
        val b0 = header[0].toInt() and 0xFF
        val b1 = header[1].toInt() and 0xFF
        if (b0 == 0xFF && (b1 and 0xE0) == 0xE0) return true
        if (header[0] == 0x52.toByte() && header[1] == 0x49.toByte() &&
            header[2] == 0x46.toByte() && header[3] == 0x46.toByte()
        ) return true
        val startStr = String(header, 0, read).lowercase()
        if (startStr.startsWith("<!do") || startStr.startsWith("<htm") || startStr.startsWith("{\"")) return false
        return true
    }

    /** فحص شامل: يعيد بناء الفهرس ثم يتحقّق من ترويسة كل ملف ويحذف التالف. */
    suspend fun runDualVerification(reciters: List<Reciter> = ReciterCatalog.allReciters): DualVerificationResult =
        withContext(Dispatchers.IO) {
            if (_isVerifying.value) return@withContext _dualVerificationState.value
                ?: DualVerificationResult(isSuccess = false, message = "جارٍ الفحص")
            _isVerifying.value = true
            try {
                rebuildIndex(reciters)
                val byId = ReciterCatalog.byId
                var verified = 0
                var corrupted = 0
                var totalSize = 0L

                index.keys.toList().forEach { rid ->
                    val reciter = byId[rid] ?: return@forEach
                    val folders = readFolders(reciter)
                    val bucket = index[rid] ?: return@forEach
                    bucket.keys.toList().forEach { surah ->
                        val valid = runCatching {
                            folders.firstNotNullOfOrNull { f -> storage.openInput(f, surah) }
                                ?.use { isValidMp3Header(it) } ?: false
                        }.getOrDefault(false)
                        if (valid) {
                            verified++
                            totalSize += bucket[surah] ?: 0L
                        } else {
                            corrupted++
                            folders.forEach { f -> runCatching { storage.delete(f, surah) } }
                            bucket.remove(surah)
                            runCatching { dbHelper.delete(rid, surah) }
                        }
                    }
                    if (bucket.isEmpty()) index.remove(rid)
                }

                countIncomplete()
                publishStats()
                syncItemStatesWithIndex()
                _catalogVersion.value += 1L

                val result = DualVerificationResult(
                    verifiedCount = verified,
                    autoDiscoveredCount = 0,
                    correctedMissingCount = corrupted,
                    incompleteCount = _incompleteDownloadsCount.value,
                    totalSize = totalSize,
                    isSuccess = true,
                    message = if (corrupted == 0) "تم التحقق: $verified سورة جاهزة للتشغيل"
                    else "تم التحقق: $verified سليمة • حُذف $corrupted ملفاً تالفاً",
                )
                _dualVerificationState.value = result
                result
            } catch (e: Exception) {
                Log.e(TAG, "verification failed", e)
                val fail = DualVerificationResult(isSuccess = false, message = "تعذّر التحقق: ${e.localizedMessage}")
                _dualVerificationState.value = fail
                fail
            } finally {
                _isVerifying.value = false
            }
        }

    fun syncWithStorage(reciters: List<Reciter>) {
        downloadScope.launch { rebuildIndex(reciters.ifEmpty { ReciterCatalog.allReciters }) }
    }

    // =========================================================================
    // استعلامات فورية (بدون I/O)
    // =========================================================================

    fun hasLocal(reciter: Reciter, surahNumber: Int): Boolean =
        index[reciter.id]?.containsKey(surahNumber) == true

    fun hasLocal(reciterId: Int, surahNumber: Int): Boolean =
        index[reciterId]?.containsKey(surahNumber) == true

    fun localUri(reciter: Reciter, surahNumber: Int): Uri? {
        if (!hasLocal(reciter, surahNumber)) return null
        return readFolders(reciter).firstNotNullOfOrNull { storage.uriFor(it, surahNumber) }
    }

    fun localFile(reciter: Reciter, surahNumber: Int): File {
        val uri = localUri(reciter, surahNumber)
        val path = uri?.takeIf { it.scheme == "file" }?.path
        return if (path != null) File(path) else File(tempDir(), AudioStorage.surahFileName(surahNumber))
    }

    fun surahFileSize(reciter: Reciter, surahNumber: Int): Long =
        index[reciter.id]?.get(surahNumber) ?: 0L

    fun downloadedSurahs(reciter: Reciter): List<Int> =
        index[reciter.id]?.keys?.sorted() ?: emptyList()

    fun downloadedSurahSet(reciterId: Int): Set<Int> =
        index[reciterId]?.keys?.toSet() ?: emptySet()

    fun downloadedCount(reciterId: Int): Int = index[reciterId]?.size ?: 0

    fun sizeOf(reciter: Reciter): Long = index[reciter.id]?.values?.sum() ?: 0L

    fun totalSize(): Long = _stats.value.totalBytes

    fun invalidateCache(reciterId: Int? = null) {
        publishStats()
        _catalogVersion.value += 1L
    }

    // =========================================================================
    // حذف التلاوات
    // =========================================================================

    suspend fun deleteLocal(reciter: Reciter, surahNumber: Int): Boolean = withContext(Dispatchers.IO) {
        var deleted = false
        readFolders(reciter).forEach { if (storage.delete(it, surahNumber)) deleted = true }
        index[reciter.id]?.remove(surahNumber)
        if (index[reciter.id]?.isEmpty() == true) index.remove(reciter.id)
        runCatching { dbHelper.delete(reciter.id, surahNumber) }
        updateItemState(reciter.id, surahNumber) {
            it.copy(
                status = SurahDownloadStatus.NOT_DOWNLOADED,
                bytesDownloaded = 0, totalBytes = 0, progressPercent = 0, errorMessage = null,
            )
        }
        publishStats()
        refreshSummary(reciter)
        _catalogVersion.value += 1L
        deleted
    }

    suspend fun deleteAll(reciter: Reciter): Int = withContext(Dispatchers.IO) {
        val surahs = downloadedSurahs(reciter)
        val count = readFolders(reciter).sumOf { storage.deleteFolder(it) }
        index.remove(reciter.id)
        runCatching { dbHelper.deleteAllForReciter(reciter.id) }
        surahs.forEach { s ->
            updateItemState(reciter.id, s, immediate = false) {
                it.copy(
                    status = SurahDownloadStatus.NOT_DOWNLOADED,
                    bytesDownloaded = 0, totalBytes = 0, progressPercent = 0, errorMessage = null,
                )
            }
        }
        flushActiveMap()
        publishStats()
        refreshSummary(reciter)
        _catalogVersion.value += 1L
        if (count > 0) count else surahs.size
    }

    // =========================================================================
    // إدارة الحالات
    // =========================================================================

    fun getItemState(reciterId: Int, surahNumber: Int): StateFlow<SurahDownloadItem> =
        itemStates.getOrPut(itemKey(reciterId, surahNumber)) {
            val size = index[reciterId]?.get(surahNumber)
            MutableStateFlow(
                SurahDownloadItem(
                    reciterId = reciterId,
                    surahNumber = surahNumber,
                    status = if (size != null) SurahDownloadStatus.COMPLETED else SurahDownloadStatus.NOT_DOWNLOADED,
                    bytesDownloaded = size ?: 0L,
                    totalBytes = size ?: 0L,
                    progressPercent = if (size != null) 100 else 0,
                ),
            )
        }.asStateFlow()

    private fun updateItemState(
        reciterId: Int,
        surahNumber: Int,
        immediate: Boolean = true,
        update: (SurahDownloadItem) -> SurahDownloadItem,
    ) {
        val key = itemKey(reciterId, surahNumber)
        val flow = itemStates.getOrPut(key) {
            MutableStateFlow(SurahDownloadItem(reciterId = reciterId, surahNumber = surahNumber))
        }
        val updated = update(flow.value)
        flow.value = updated
        itemStates.reclassify(key, flow)

        when (updated.status) {
            SurahDownloadStatus.NOT_DOWNLOADED, SurahDownloadStatus.COMPLETED -> activeItems.remove(key)
            else -> activeItems[key] = updated
        }

        val now = System.currentTimeMillis()
        if (immediate || now - lastActiveEmit >= ACTIVE_EMIT_INTERVAL_MS) {
            lastActiveEmit = now
            _activeDownloadsMap.value = HashMap(activeItems)
            recountPaused()
        }
    }

    private fun flushActiveMap() {
        lastActiveEmit = System.currentTimeMillis()
        _activeDownloadsMap.value = HashMap(activeItems)
        recountPaused()
    }

    private fun recountPaused() {
        val n = activeItems.values.count {
            it.status == SurahDownloadStatus.PAUSED || it.status == SurahDownloadStatus.FAILED
        }
        if (_pausedCount.value != n) _pausedCount.value = n
    }

    fun observeState(reciter: Reciter): StateFlow<DownloadState> =
        summaryStates.getOrPut(reciter.id) { MutableStateFlow(createInitialSummary(reciter.id)) }.asStateFlow()

    fun state(reciter: Reciter): DownloadState =
        summaryStates.getOrPut(reciter.id) { MutableStateFlow(createInitialSummary(reciter.id)) }.value

    private fun createInitialSummary(reciterId: Int): DownloadState =
        DownloadState(reciterId = reciterId, completedCount = downloadedCount(reciterId), totalSurahs = 114)

    private fun refreshSummary(reciter: Reciter) = refreshSummary(reciter.id)

    private fun refreshSummary(reciterId: Int) {
        val completed = downloadedCount(reciterId)
        val queue = queueMap[reciterId] ?: emptyList<Int>()
        val prefix = "${reciterId}_"
        val activeKeys = activeJobs.keys.filter { it.startsWith(prefix) }
        val activeItem = activeKeys.firstNotNullOfOrNull { itemStates[it]?.value }
        val failed = activeItems.values.count {
            it.reciterId == reciterId && it.status == SurahDownloadStatus.FAILED
        }
        val flow = summaryStates.getOrPut(reciterId) { MutableStateFlow(createInitialSummary(reciterId)) }

        flow.value = flow.value.copy(
            reciterId = reciterId,
            isAnyActive = activeKeys.isNotEmpty() || queue.isNotEmpty(),
            activeCount = activeKeys.size,
            queuedCount = queue.size,
            completedCount = completed,
            failedCount = failed,
            currentDownloadingSurah = activeItem?.surahNumber ?: 0,
            currentProgressPercent = activeItem?.progressPercent ?: 0,
            currentSpeedBps = activeItem?.speedBytesPerSec ?: 0L,
            currentBytesDownloaded = activeItem?.bytesDownloaded ?: 0L,
            currentTotalBytes = activeItem?.totalBytes ?: 0L,
            lastError = activeItem?.errorMessage,
        )
    }

    private fun refreshAllSummariesFromIndex() {
        summaryStates.keys.forEach { refreshSummary(it) }
    }

    // =========================================================================
    // قائمة الانتظار المستمرة
    // =========================================================================

    private fun persistQueue() {
        try {
            val obj = JSONObject()
            queueMap.forEach { (reciterId, surahs) ->
                if (surahs.isNotEmpty()) obj.put(reciterId.toString(), JSONArray(surahs.toList()))
            }
            activeJobs.keys.forEach { key ->
                val parts = key.split('_')
                if (parts.size == 2) {
                    val rid = parts[0].toIntOrNull() ?: return@forEach
                    val sid = parts[1].toIntOrNull() ?: return@forEach
                    val arr = obj.optJSONArray(rid.toString()) ?: JSONArray().also { obj.put(rid.toString(), it) }
                    var exists = false
                    for (i in 0 until arr.length()) if (arr.optInt(i) == sid) exists = true
                    if (!exists) arr.put(sid)
                }
            }
            prefs.edit().putString(PENDING_QUEUE_KEY, obj.toString()).apply()
        } catch (e: Exception) {
            Log.w(TAG, "persistQueue failed", e)
        }
    }

    /**
     * عند إعادة فتح التطبيق: نُعيد التنزيلات المعلّقة كعناصر «متوقفة مؤقتاً»
     * بدلاً من بدئها تلقائياً حتى لا تستهلك بيانات المستخدم دون علمه.
     */
    private fun restorePendingQueues() {
        val raw = prefs.getString(PENDING_QUEUE_KEY, null) ?: return
        try {
            val obj = JSONObject(raw)
            val keys = obj.keys()
            var restored = 0
            while (keys.hasNext()) {
                val ridKey = keys.next()
                val rid = ridKey.toIntOrNull() ?: continue
                val arr = obj.optJSONArray(ridKey) ?: continue
                val reciter = ReciterCatalog.byId[rid] ?: continue
                for (i in 0 until arr.length()) {
                    val s = arr.optInt(i)
                    if (s in 1..114 && !hasLocal(reciter, s)) {
                        pausedKeys.add(itemKey(rid, s))
                        updateItemState(rid, s, immediate = false) {
                            it.copy(status = SurahDownloadStatus.PAUSED, errorMessage = "متوقف مؤقتاً")
                        }
                        restored++
                    }
                }
                refreshSummary(rid)
            }
            if (restored > 0) flushActiveMap()
        } catch (e: Exception) {
            Log.w(TAG, "restorePendingQueues failed", e)
        }
    }

    // =========================================================================
    // محرّك التنزيل
    // =========================================================================

    fun downloadSurah(reciter: Reciter, surahNumber: Int, scope: CoroutineScope = downloadScope): Job {
        val key = itemKey(reciter.id, surahNumber)
        cancelledKeys.remove(key)
        pausedKeys.remove(key)

        if (hasLocal(reciter, surahNumber)) {
            val size = surahFileSize(reciter, surahNumber)
            updateItemState(reciter.id, surahNumber) {
                it.copy(
                    status = SurahDownloadStatus.COMPLETED,
                    progressPercent = 100, bytesDownloaded = size, totalBytes = size, errorMessage = null,
                )
            }
            refreshSummary(reciter)
            return Job().apply { complete() }
        }

        // نستخدم نطاق المُنزِّل دائماً حتى لا تتوقف التنزيلات عند مغادرة الشاشة.
        return downloadScope.launch {
            enqueue(reciter, listOf(surahNumber))
            pumpQueue(reciter)
        }
    }

    private suspend fun enqueue(reciter: Reciter, surahs: List<Int>) {
        val added = ArrayList<Int>(surahs.size)
        queueMutex.withLock {
            val q = queueMap.getOrPut(reciter.id) { mutableListOf() }
            surahs.forEach { s ->
                if (s !in 1..114) return@forEach
                if (hasLocal(reciter, s)) return@forEach
                val key = itemKey(reciter.id, s)
                if (q.contains(s) || activeJobs[key]?.isActive == true) return@forEach
                cancelledKeys.remove(key)
                pausedKeys.remove(key)
                q.add(s)
                added += s
            }
        }
        added.forEach { s ->
            updateItemState(reciter.id, s, immediate = false) {
                it.copy(status = SurahDownloadStatus.QUEUED, errorMessage = null, speedBytesPerSec = 0)
            }
        }
        if (added.isNotEmpty()) {
            flushActiveMap()
            refreshSummary(reciter)
            persistQueue()
        }
    }

    /** يملأ الفتحات المتاحة بالتنزيلات المتوازية بدل واحد فقط في كل مرة. */
    private suspend fun pumpQueue(reciter: Reciter) {
        while (true) {
            val next = queueMutex.withLock {
                val q = queueMap[reciter.id] ?: return@withLock null
                val prefix = "${reciter.id}_"
                val running = activeJobs.keys.count { it.startsWith(prefix) }
                val globalRunning = activeJobs.size
                if (running >= MAX_PARALLEL_PER_RECITER || globalRunning >= MAX_PARALLEL_TOTAL) null
                else if (q.isNotEmpty()) q.removeAt(0) else null
            } ?: return

            val key = itemKey(reciter.id, next)
            val job = downloadScope.launch(start = CoroutineStart.LAZY) {
                executeSurahDownload(reciter, next)
            }
            activeJobs[key] = job
            job.invokeOnCompletion {
                activeJobs.remove(key)
                refreshSummary(reciter)
                downloadScope.launch { pumpQueue(reciter) }
            }
            refreshSummary(reciter)
            job.start()
        }
    }

    fun pauseSurah(reciter: Reciter, surahNumber: Int) {
        val key = itemKey(reciter.id, surahNumber)
        pausedKeys.add(key)
        activeJobs[key]?.cancel()
        updateItemState(reciter.id, surahNumber) {
            it.copy(status = SurahDownloadStatus.PAUSED, speedBytesPerSec = 0, errorMessage = "متوقف مؤقتاً")
        }
        downloadScope.launch {
            queueMutex.withLock { queueMap[reciter.id]?.remove(surahNumber) }
            refreshSummary(reciter)
            persistQueue()
            pumpQueue(reciter)
        }
    }

    fun resumeSurah(reciter: Reciter, surahNumber: Int, scope: CoroutineScope = downloadScope) {
        val key = itemKey(reciter.id, surahNumber)
        pausedKeys.remove(key)
        cancelledKeys.remove(key)
        downloadSurah(reciter, surahNumber)
    }

    fun retrySurah(reciter: Reciter, surahNumber: Int, scope: CoroutineScope = downloadScope) =
        resumeSurah(reciter, surahNumber)

    fun cancelSurah(reciter: Reciter, surahNumber: Int) {
        val key = itemKey(reciter.id, surahNumber)
        cancelledKeys.add(key)
        pausedKeys.remove(key)
        activeJobs[key]?.cancel()
        activeJobs.remove(key)
        downloadScope.launch {
            queueMutex.withLock { queueMap[reciter.id]?.remove(surahNumber) }
            runCatching { tempPartFile(key).delete() }
            val done = hasLocal(reciter, surahNumber)
            val size = if (done) surahFileSize(reciter, surahNumber) else 0L
            updateItemState(reciter.id, surahNumber) {
                it.copy(
                    status = if (done) SurahDownloadStatus.COMPLETED else SurahDownloadStatus.NOT_DOWNLOADED,
                    bytesDownloaded = size, totalBytes = size,
                    progressPercent = if (done) 100 else 0,
                    speedBytesPerSec = 0, errorMessage = null,
                )
            }
            cancelledKeys.remove(key)
            countIncomplete()
            refreshSummary(reciter)
            persistQueue()
            pumpQueue(reciter)
        }
    }

    fun downloadMany(
        reciter: Reciter,
        surahs: List<Int>,
        scope: CoroutineScope = downloadScope,
        onItemComplete: ((Int, Boolean) -> Unit)? = null,
    ): Job = downloadScope.launch {
        val (already, pending) = surahs.partition { hasLocal(reciter, it) }
        already.forEach { onItemComplete?.invoke(it, true) }
        enqueue(reciter, pending)
        pumpQueue(reciter)
    }

    fun downloadAll(
        reciter: Reciter,
        scope: CoroutineScope = downloadScope,
        onItemComplete: ((Int, Boolean) -> Unit)? = null,
    ): Job = downloadMany(reciter, (1..114).toList(), downloadScope, onItemComplete)

    fun pauseAll(reciter: Reciter) {
        downloadScope.launch {
            val queued = queueMutex.withLock {
                val q = queueMap[reciter.id] ?: mutableListOf()
                val copy = q.toList()
                q.clear()
                copy
            }
            val prefix = "${reciter.id}_"
            val running = activeJobs.keys.filter { it.startsWith(prefix) }
                .mapNotNull { it.substringAfter('_').toIntOrNull() }

            (queued + running).distinct().forEach { s ->
                val key = itemKey(reciter.id, s)
                pausedKeys.add(key)
                activeJobs[key]?.cancel()
                updateItemState(reciter.id, s, immediate = false) {
                    it.copy(status = SurahDownloadStatus.PAUSED, speedBytesPerSec = 0, errorMessage = "متوقف مؤقتاً")
                }
            }
            flushActiveMap()
            refreshSummary(reciter)
            persistQueue()
        }
    }

    fun resumeAll(reciter: Reciter, scope: CoroutineScope = downloadScope) {
        downloadScope.launch {
            val targets = itemStates.activeValues
                .map { it.value }
                .filter {
                    it.reciterId == reciter.id &&
                        (it.status == SurahDownloadStatus.PAUSED || it.status == SurahDownloadStatus.FAILED)
                }
                .map { it.surahNumber }
                .distinct()
                .sorted()
            targets.forEach { pausedKeys.remove(itemKey(reciter.id, it)) }
            enqueue(reciter, targets)
            pumpQueue(reciter)
        }
    }

    fun cancelAll(reciter: Reciter) {
        downloadScope.launch {
            val queued = queueMutex.withLock {
                val q = queueMap[reciter.id] ?: mutableListOf()
                val copy = q.toList()
                q.clear()
                copy
            }
            val prefix = "${reciter.id}_"
            val running = activeJobs.keys.filter { it.startsWith(prefix) }
                .mapNotNull { it.substringAfter('_').toIntOrNull() }
            val paused = itemStates.activeValues.map { it.value }
                .filter {
                    it.reciterId == reciter.id &&
                        (it.status == SurahDownloadStatus.PAUSED || it.status == SurahDownloadStatus.FAILED)
                }
                .map { it.surahNumber }

            (queued + running + paused).distinct().forEach { s ->
                val key = itemKey(reciter.id, s)
                cancelledKeys.add(key)
                pausedKeys.remove(key)
                activeJobs[key]?.cancel()
                activeJobs.remove(key)
                runCatching { tempPartFile(key).delete() }
                val done = hasLocal(reciter, s)
                val size = if (done) surahFileSize(reciter, s) else 0L
                updateItemState(reciter.id, s, immediate = false) {
                    it.copy(
                        status = if (done) SurahDownloadStatus.COMPLETED else SurahDownloadStatus.NOT_DOWNLOADED,
                        bytesDownloaded = size, totalBytes = size,
                        progressPercent = if (done) 100 else 0,
                        speedBytesPerSec = 0, errorMessage = null,
                    )
                }
                cancelledKeys.remove(key)
            }
            flushActiveMap()
            countIncomplete()
            refreshSummary(reciter)
            persistQueue()
        }
    }

    /** استكمال كل التنزيلات غير المكتملة (ملفات .part + العناصر المتوقفة). */
    fun resumeAllIncomplete(scope: CoroutineScope = downloadScope) {
        downloadScope.launch {
            val byReciter = HashMap<Int, MutableList<Int>>()

            tempDir().listFiles()?.filter { it.isFile && it.name.endsWith(PART_SUFFIX) }?.forEach { file ->
                val key = file.name.removeSuffix(PART_SUFFIX)
                val parts = key.split('_')
                if (parts.size == 2) {
                    val rid = parts[0].toIntOrNull() ?: return@forEach
                    val surah = parts[1].toIntOrNull() ?: return@forEach
                    byReciter.getOrPut(rid) { mutableListOf() }.add(surah)
                }
            }
            itemStates.activeValues.map { it.value }
                .filter { it.status == SurahDownloadStatus.PAUSED || it.status == SurahDownloadStatus.FAILED }
                .forEach { byReciter.getOrPut(it.reciterId) { mutableListOf() }.add(it.surahNumber) }

            byReciter.forEach { (rid, surahs) ->
                val reciter = ReciterCatalog.byId[rid] ?: return@forEach
                val list = surahs.distinct().sorted()
                list.forEach { pausedKeys.remove(itemKey(rid, it)) }
                enqueue(reciter, list)
                pumpQueue(reciter)
            }
        }
    }

    private suspend fun executeSurahDownload(reciter: Reciter, surahNumber: Int) {
        val key = itemKey(reciter.id, surahNumber)
        val part = tempPartFile(key)

        try {
            if (!network.isOnline) throw UnknownHostException("لا يوجد اتصال بالإنترنت")
            if (!storage.isAvailable()) throw IOException("مكان الحفظ غير متاح — اختر مكاناً آخر")

            part.parentFile?.mkdirs()
            val existingBytes = if (part.exists()) part.length() else 0L
            val requestBuilder = Request.Builder()
                .url(reciter.audioUrl(surahNumber))
                .header("User-Agent", USER_AGENT)
                .header("Accept", "*/*")
            if (existingBytes > 0) requestBuilder.header("Range", "bytes=$existingBytes-")

            updateItemState(reciter.id, surahNumber) {
                it.copy(
                    status = SurahDownloadStatus.DOWNLOADING,
                    bytesDownloaded = existingBytes,
                    totalBytes = maxOf(existingBytes, it.totalBytes),
                    errorMessage = null,
                )
            }
            refreshSummary(reciter)

            http.newCall(requestBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) {
                    if (response.code == 416) {
                        // النطاق غير صالح: نبدأ من الصفر في المحاولة التالية
                        runCatching { part.delete() }
                    }
                    throw IOException("HTTP ${response.code} ${response.message}")
                }

                val body = response.body ?: throw IOException("استجابة الخادم فارغة")
                val isPartial = response.code == 206
                val serverLength = body.contentLength().takeIf { it > 0 } ?: -1L
                val totalBytes = when {
                    isPartial && serverLength > 0 -> existingBytes + serverLength
                    serverLength > 0 -> serverLength
                    else -> -1L
                }

                val append = isPartial && existingBytes > 0
                if (!append && part.exists()) part.delete()

                var downloaded = if (append) existingBytes else 0L
                var lastTime = System.currentTimeMillis()
                var sinceLast = 0L

                body.byteStream().use { input ->
                    FileOutputStream(part, append).use { output ->
                        val buffer = ByteArray(BUFFER_SIZE)
                        while (true) {
                            if (pausedKeys.contains(key)) {
                                output.flush()
                                updateItemState(reciter.id, surahNumber) {
                                    it.copy(
                                        status = SurahDownloadStatus.PAUSED,
                                        bytesDownloaded = downloaded,
                                        totalBytes = totalBytes.coerceAtLeast(downloaded),
                                        progressPercent = if (totalBytes > 0) ((downloaded * 100) / totalBytes).toInt() else 0,
                                        speedBytesPerSec = 0, errorMessage = "متوقف مؤقتاً",
                                    )
                                }
                                countIncomplete()
                                return
                            }
                            if (cancelledKeys.contains(key)) {
                                output.flush()
                                runCatching { part.delete() }
                                return
                            }

                            val n = input.read(buffer)
                            if (n <= 0) break
                            output.write(buffer, 0, n)
                            downloaded += n
                            sinceLast += n

                            val now = System.currentTimeMillis()
                            val dt = now - lastTime
                            if (dt >= PROGRESS_INTERVAL_MS) {
                                val speed = (sinceLast * 1000L / dt).coerceAtLeast(0)
                                sinceLast = 0
                                lastTime = now
                                val pct = if (totalBytes > 0)
                                    ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 99) else 0
                                val snapshot = downloaded
                                updateItemState(reciter.id, surahNumber, immediate = false) {
                                    it.copy(
                                        status = SurahDownloadStatus.DOWNLOADING,
                                        bytesDownloaded = snapshot,
                                        totalBytes = totalBytes.coerceAtLeast(snapshot),
                                        progressPercent = pct, speedBytesPerSec = speed,
                                    )
                                }
                                refreshSummary(reciter)
                            }
                        }
                        output.flush()
                    }
                }
            }

            if (!part.exists() || part.length() <= AudioStorage.MIN_VALID) {
                runCatching { part.delete() }
                throw IOException("ملف التنزيل فارغ أو غير صالح")
            }
            val validHeader = runCatching { part.inputStream().use { isValidMp3Header(it) } }.getOrDefault(false)
            if (!validHeader) {
                runCatching { part.delete() }
                throw IOException("ملف الصوت غير صالح أو تالف")
            }

            val entry = storage.commit(reciterFolderName(reciter), surahNumber, part)
                ?: throw IOException("تعذّر الحفظ في المكان المحدد — تحقّق من المساحة أو اختر مجلداً آخر")

            index.getOrPut(reciter.id) { ConcurrentHashMap() }[surahNumber] = entry.size

            runCatching {
                dbHelper.insertOrUpdate(
                    DownloadedSurahEntity(
                        reciterId = reciter.id,
                        reciterName = reciter.nameAr,
                        surahNumber = surahNumber,
                        fileName = AudioStorage.surahFileName(surahNumber),
                        relativePath = "${reciterFolderName(reciter)}/${AudioStorage.surahFileName(surahNumber)}",
                        fileSize = entry.size,
                        downloadedAt = System.currentTimeMillis(),
                        isValid = true,
                    ),
                )
            }

            updateItemState(reciter.id, surahNumber) {
                it.copy(
                    status = SurahDownloadStatus.COMPLETED,
                    bytesDownloaded = entry.size, totalBytes = entry.size,
                    progressPercent = 100, speedBytesPerSec = 0, errorMessage = null,
                )
            }
            publishStats()
            countIncomplete()
            refreshSummary(reciter)
            persistQueue()
            _catalogVersion.value += 1L
        } catch (e: kotlinx.coroutines.CancellationException) {
            countIncomplete()
            persistQueue()
            throw e
        } catch (e: Exception) {
            if (pausedKeys.contains(key) || cancelledKeys.contains(key)) return
            Log.e(TAG, "Download error: ${reciter.id} / $surahNumber", e)
            val httpCode = Regex("HTTP (\\d+)").find(e.message.orEmpty())?.groupValues?.getOrNull(1)?.toIntOrNull()
            val msg = when {
                !network.isOnline -> "لا يوجد اتصال بالإنترنت"
                else -> NetworkMonitor.describeError(e, httpCode)
            }
            updateItemState(reciter.id, surahNumber) {
                it.copy(status = SurahDownloadStatus.FAILED, speedBytesPerSec = 0, errorMessage = msg)
            }
            countIncomplete()
            refreshSummary(reciter)
            persistQueue()
        }
    }

    /**
     * تحرير حالات العناصر الساكنة (مكتملة/غير منزّلة) من الذاكرة — تُستدعى عند مغادرة
     * شاشة التنزيلات. التنزيلات الجارية/المتوقفة لا تُمسّ.
     */
    fun trimIdleItemStates() = itemStates.trimIdle()

    /**
     * سجل حالات العناصر بحدّ أعلى للذاكرة:
     *  • العناصر النشطة (قيد التنزيل/في الطابور/متوقفة/فاشلة) تبقى دائمًا حتى تنتهي.
     *  • العناصر الساكنة (مكتملة/غير منزّلة) تُحفظ في LruCache محدود يطرد الأقدم استخدامًا.
     * الصفوف الظاهرة على الشاشة هي الأحدث استخدامًا فلا تُطرد أثناء عرضها.
     */
    private class ItemStateRegistry(idleCapacity: Int) {
        private val active = ConcurrentHashMap<String, MutableStateFlow<SurahDownloadItem>>()
        private val idle = LruCache<String, MutableStateFlow<SurahDownloadItem>>(idleCapacity)

        operator fun get(key: String): MutableStateFlow<SurahDownloadItem>? = active[key] ?: idle.get(key)

        fun getOrPut(key: String, create: () -> MutableStateFlow<SurahDownloadItem>): MutableStateFlow<SurahDownloadItem> {
            active[key]?.let { return it }
            synchronized(idle) {
                idle.get(key)?.let { return it }
                val flow = create()
                idle.put(key, flow)
                return flow
            }
        }

        /** بعد كل تحديث: يُنقل العنصر إلى الخريطة المناسبة بحسب حالته الجديدة. */
        fun reclassify(key: String, flow: MutableStateFlow<SurahDownloadItem>) {
            val isActive = when (flow.value.status) {
                SurahDownloadStatus.NOT_DOWNLOADED, SurahDownloadStatus.COMPLETED -> false
                else -> true
            }
            if (isActive) {
                active[key] = flow
                idle.remove(key)
            } else {
                active.remove(key)
                idle.put(key, flow)
            }
        }

        /** العناصر النشطة فقط (قيد التنزيل/طابور/متوقفة/فاشلة). */
        val activeValues: Collection<MutableStateFlow<SurahDownloadItem>> get() = active.values

        fun forEach(action: (String, MutableStateFlow<SurahDownloadItem>) -> Unit) {
            active.forEach { (k, v) -> action(k, v) }
            idle.snapshot().forEach { (k, v) -> action(k, v) }
        }

        fun trimIdle() = idle.evictAll()
    }

    companion object {
        private const val TAG = "AudioDownloader"
        private const val STORAGE_PREFS = "quran_audio_storage"
        private const val PENDING_QUEUE_KEY = "pending_download_queue"
        private const val PART_SUFFIX = ".part"
        private const val BUFFER_SIZE = 128 * 1024
        private const val MAX_PARALLEL_PER_RECITER = 3
        private const val MAX_PARALLEL_TOTAL = 4
        private const val PROGRESS_INTERVAL_MS = 350L
        private const val ACTIVE_EMIT_INTERVAL_MS = 450L
        /** سعة حالات العناصر الساكنة في الذاكرة (≈ ٤ قراء × ١١٤ سورة). */
        private const val IDLE_ITEM_STATES_CAPACITY = 480
        private const val USER_AGENT = "QuranHadith/1.0 (Android)"

        @Volatile private var INSTANCE: AudioDownloader? = null

        fun get(context: Context): AudioDownloader =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: AudioDownloader(context.applicationContext).also { INSTANCE = it }
            }
    }
}
