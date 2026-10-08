package com.josephlawyer.app.core.data.local

import android.content.Context
import android.util.Log
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorCompletionService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.GZIPOutputStream
import java.util.zip.ZipInputStream
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * أنواع أخطاء تحميل البيانات عبر الإنترنت — تُمكّن الشاشات من عرض رسالة عربية
 * دقيقة بحسب سبب الفشل، دون كشف أسماء الملفات التقنية (‎.json‎).
 */
sealed class RemoteAssetException(message: String) : IOException(message) {
    /** لا يوجد اتصال بالإنترنت أثناء أول تحميل لهذه البيانات. */
    class NoInternet : RemoteAssetException("لا يوجد اتصال بالإنترنت")
    /** لا توجد بيانات لهذا القسم في مصدر التحميل (غير متوفرة بعد). */
    class NotAvailable : RemoteAssetException("لا توجد بيانات لهذا القسم في مصدر التحميل")
    /** فشل عام في التنزيل (انقطاع/مهلة/خادم) رغم وجود اتصال. */
    class DownloadFailed : RemoteAssetException("تعذّر تحميل البيانات، حاول مرة أخرى")
}

/**
 * RemoteAssets — مزوّد بيانات الموسوعة عبر الإنترنت مع تخزين محلي دائم (كاش).
 *
 * تعمل الأقسام بالنت عند أول فتح فقط: تُحمَّل بيانات الصفحة من مجلد Google Drive
 * العام المرتبط، ثم تُخزَّن في التخزين الخاص للتطبيق (filesDir/remote_assets)
 * فتُقرأ محليًا كقاعدة بيانات محلية في كل المرات التالية دون إنترنت ودون إعادة
 * تنزيل — بلا أي أذونات (تنزيل HTTPS عادي).
 *
 * المصدر: مجلد Drive
 * https://drive.google.com/drive/folders/1g0CI9p5hGuMA3KDaiH2isu74YGKgfMBb
 */
data class RemoteDownloadProgress(
    val active: Boolean = false,
    val bytesRead: Long = 0L,
    val totalBytes: Long = 0L,
    val fileIndex: Int = 1,
    val fileCount: Int = 1,
) {
    val fraction: Float
        get() = if (totalBytes > 0L) (bytesRead.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

object RemoteAssets {

    /** خريطة اسم الملف الفيزيائي (‎.jsongzip‎) → معرّف الملف في Google Drive. */
    private val FILE_IDS: Map<String, String> = mapOf(
        // ===== الموسوعة القانونية (المستوى الأعلى) =====
        "Administrative_constitutional_sovereign_laws.jsongzip" to "1CacMqExNKHCWTzDKFFoOwD9ZTXASrmy7",
        "Administrative_customs_tax_laws.jsongzip" to "1ok8r6_nSyReSkO6Z4jclFqJgsb_kBfrZ",
        "Administrative_financial_laws.jsongzip" to "1jlGNvbnkZm_3Plrwl6Cei8xvV1ISywSG",
        "Administrative_health_education_laws.jsongzip" to "1ekKkZeyHcRZuenn-kiTlXh2WtltLF8AA",
        "Administrative_judicial_laws.jsongzip" to "1VquT-gbJsPWQHY6kIgLxi3oi0RGKfGKy",
        "Administrative_security_military_laws.jsongzip" to "10ZVxtvyRV5AuU54MwcPMGTc6FHXyJmgI",
        "Administrative_service_media_laws.jsongzip" to "179BLKM5E0mXHHWEDsh8KOFYYwndmu_Gp",
        "Civil_laws.jsongzip" to "1XRPIf5eeW5iTI0IiYf3t8Oek-Gmi9FZ7",
        "Commercial_laws.jsongzip" to "1kvOBGSZ--0AMsQDAHbEUEKXS2d7FA-lB",
        "Criminal_laws.jsongzip" to "1zcSQDq4pag9APKO8KrnvslxGtF4f6fR6",
        "Judicial_rules.jsongzip" to "1kMk2p3w-Tjfnn156bcIokL0FbYDhzRuW",
        "laws_labor.jsongzip" to "1B9G-G5p519vSgirOm7tyAJoxuA4QFvyK",
        "Legal_contracts.jsongzip" to "12CUGgo2WISKe1EH97Q00IWBXrGX0lo2C",
        // ===== موسوعة الرآية (Alraaya) — مفاتيح التخزين/التنزيل تبقى alrayh/ لتوافق الكاش =====
        "alrayh/alrayh_data.jsongzip" to "1p1kLQZt5pIVceoex6OIzQaJIIH1GrD7O",
        "alrayh/ethbat_data.jsongzip" to "1oQ17Js6G-o8kB8ZHZLCy9iEVgQFxW3iU",
        "alrayh/jaza_data.jsongzip" to "1Fpo28NfHvxGNM7yQBul7RTv5mo6mCIbs",
        "alrayh/judicial_rules_data.jsongzip" to "1j0UIme7jECVYS2gdk6jTBt9JlEqlzLnR",
        "alrayh/labor_law_data.jsongzip" to "1UlAAiMhtQPeb1qNaKRpezbB2ZwvNXBWZ",
        "alrayh/madani_data.jsongzip" to "18srYeYCGGssU7L8BpXjM3lyPUqB72Jhw",
        "alrayh/madani_data_part2.jsongzip" to "1LSVi9DrrmBLJITCNl_mqHfBedEdpNdzv",
        "alrayh/madani_data_part3.jsongzip" to "1TP2oAj4r4qfWS1n-feYWeU3Z-QeoaapX",
        "alrayh/madani_data_part4.jsongzip" to "16Or1AnQCZ6WPnTUyjrZu84MXLhhC6FMS",
        "alrayh/mokhadarat_data.jsongzip" to "1YZM9_jGfu-Xoc1uKaXqsxsJLCuFosVr1",
        "alrayh/morafaat_data.jsongzip" to "1kr0IPuiCwasDUDY_wpGZMrW6lRW-oiXy",
        "alrayh/oqubat_data.jsongzip" to "1ap6TiPNSxZYkldBAHwiylgtVTi_foIkB",
        "alrayh/penal_judicial_rules_data.jsongzip" to "1aYh69r4euxRXIFcYZiUfn0UGkq2rYhMk",
        "alrayh/tanfeez_data.jsongzip" to "1RyC6ICkA7mvNzwmCoXwSt0SiL4N0-T7R",
        // ===== موسوعة السنهوري (sanhoury) =====
        "sanhoury/sanhoury_vol1.jsongzip" to "1eJvskZ3GgGUxRFsyZQELn1enXqRrrZxM",
        "sanhoury/sanhoury_vol2.jsongzip" to "1-321kpn4IFl1czl4RARDd5AKo-Qc6-4v",
        "sanhoury/sanhoury_vol3.jsongzip" to "17rojz0cEmN7U8EGQflskMD74KhthIogg",
        "sanhoury/sanhoury_vol4.jsongzip" to "1mzF_RbBmF8e-W5y_s0ab23jDCTcR2rY-",
        "sanhoury/sanhoury_vol5.jsongzip" to "16z2E7-7hL96jXi-JnqdK_GLU4aNpzbO3",
        "sanhoury/sanhoury_vol6.jsongzip" to "16eSpIPfUBzjlV0V4Nrd-MwRrvJHyW4KH",
        "sanhoury/sanhoury_vol7.jsongzip" to "1hOMvfLdix9yk7jVIook_aZO88ccY7PXK",
        "sanhoury/sanhoury_vol8.jsongzip" to "17RsNKoPLU1xkGlQvkgxm77fEKPQOFLOr",
        "sanhoury/sanhoury_vol9.jsongzip" to "1jx3vqgFVH2JtsPB7tWPFqKvlAlxrCyMo",
        "sanhoury/sanhoury_vol10.jsongzip" to "19u2vJrK8SaHWUX0HaSKYTrt6HOqpA8hM",
        // ===== التعاليق على الأحكام (taaliq) =====
        "taaliq/taaliq_vol1.jsongzip" to TAALIQ_ZIP_ID,
        "taaliq/taaliq_vol2.jsongzip" to TAALIQ_ZIP_ID,
        "taaliq/taaliq_vol3.jsongzip" to TAALIQ_ZIP_ID,
        "taaliq/taaliq_vol4.jsongzip" to TAALIQ_ZIP_ID,
        "taaliq/taaliq_vol5.jsongzip" to TAALIQ_ZIP_ID,
        "taaliq/taaliq_vol6.jsongzip" to TAALIQ_ZIP_ID,
        "taaliq/taaliq_vol7.jsongzip" to TAALIQ_ZIP_ID,
    )

    private const val UA =
        "Mozilla/5.0 (Linux; Android) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0 Mobile Safari/537.36"
    private const val CONNECT_TIMEOUT = 30_000
    private const val READ_TIMEOUT = 120_000
    const val DEFAULT_GITHUB_RELEASE =
        "https://github.com/Joseph-alosaimi/Lawyer-s-Agenda/releases/download/1.1.0/"
    @Volatile private var customReleaseBase: String = ""

    fun setCustomReleaseBase(url: String) {
        customReleaseBase = url.trim().trimEnd('/')
    }

    fun currentReleaseBase(): String = customReleaseBase.ifBlank { DEFAULT_GITHUB_RELEASE }
    private const val TAALIQ_ZIP_ID = "1f2MUcvuBWiF_jjDZVQ0zIjASlj1RS0JX"
    private const val TAALIQ_ZIP_CACHE = "taaliq/Abdulmoamen_altaleg.zip"
    private val taaliqVerifyLock = Any()
    private val taaliqArchiveLock = Any()

    /** التحقق دوريًا كل يومين، ولا يبدأ في يوم الاستحقاق قبل الخامسة مساءً. */
    private const val VERIFY_INTERVAL_DAYS = 2
    private const val VERIFY_HOUR_OF_DAY = 17
    /** الميزانية الزمنية الإجمالية لجولة التحقق (الرابطان يُفحصان بالتوازي). */
    private const val PROBE_TOTAL_BUDGET_MS = 12_000L
    /** مهلة الاتصال لفحص الرأس فقط (بايتات قليلة). */
    private const val PROBE_CONNECT_TIMEOUT = 6_000
    /** مهلة القراءة لفحص الرأس فقط (بايتات قليلة). */
    private const val PROBE_READ_TIMEOUT = 8_000
    /** ضمان عمل جولة تحقق واحدة فقط في أي لحظة. */
    private val verifyInFlight = AtomicBoolean(false)

    /** أقفال لكل ملف لمنع تنزيله مرتين في آنٍ واحد عند فتح شاشتين معًا. */
    private val locks = ConcurrentHashMap<String, Any>()
    private val batchDepth = AtomicInteger(0)
    private val _progress = MutableStateFlow(RemoteDownloadProgress())
    val progress: StateFlow<RemoteDownloadProgress> = _progress.asStateFlow()

    fun beginTransfer(fileCount: Int) {
        batchDepth.incrementAndGet()
        _progress.value = RemoteDownloadProgress(active = true, fileIndex = 1, fileCount = fileCount.coerceAtLeast(1))
    }

    fun setCurrentFile(index: Int, count: Int) {
        _progress.value = RemoteDownloadProgress(
            active = true,
            fileIndex = index.coerceAtLeast(1),
            fileCount = count.coerceAtLeast(1),
        )
    }

    fun endTransfer() {
        if (batchDepth.decrementAndGet() <= 0) {
            batchDepth.set(0)
            _progress.value = RemoteDownloadProgress()
        }
    }

    fun formatBytes(bytes: Long): String {
        val value = bytes.coerceAtLeast(0L)
        return when {
            value < 1024L -> "$value B"
            value < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", value / 1024.0)
            else -> String.format(Locale.US, "%.2f MB", value / (1024.0 * 1024.0))
        }
    }

    /** هل يعرف المزوّد هذا الأصل (له معرّف Drive)؟ */
    fun isKnown(physicalName: String): Boolean = FILE_IDS.containsKey(physicalName)

    /** أسماء كل ملفات الموسوعات المعروفة (قوانين، راية، سنهوري، تعاليق). */
    fun allPhysicalNames(): List<String> = FILE_IDS.keys.toList()

    fun uncachedNames(context: Context): List<String> =
        allPhysicalNames().filter { name ->
            if (name.startsWith("taaliq/") && taaliqRevoked) false else !isCached(context, name)
        }

    @Volatile var taaliqRevoked: Boolean = false
        private set
    @Volatile var taaliqCacheEpoch: Int = 0
        private set
    private val _taaliqVerifiedForUse = MutableStateFlow(true)
    val taaliqVerifiedForUse: StateFlow<Boolean> = _taaliqVerifiedForUse.asStateFlow()

    /**
     * إصلاح 1: حالة تحقق التعاليق الظاهرة للواجهة — بدل الفشل الصامت.
     * @param inProgress جولة فحص شبكية جارية الآن.
     * @param lastCheckedAt آخر وقت اكتمل فيه فحص (نجاحًا أو فشلًا)، 0 إن لم يحدث.
     * @param lastSuccessAt آخر نجاح للفحص.
     * @param lastFailure سبب آخر فشل (null إن نجح آخر فحص).
     */
    data class TaaliqVerificationState(
        val inProgress: Boolean = false,
        val lastCheckedAt: Long = 0L,
        val lastSuccessAt: Long = 0L,
        val lastFailure: String? = null,
    )
    private val _taaliqVerification = MutableStateFlow(TaaliqVerificationState())
    val taaliqVerification: StateFlow<TaaliqVerificationState> = _taaliqVerification.asStateFlow()

    /** إعادة محاولة صريحة من الواجهة (تُنفَّذ على خيط IO). */
    fun retryTaaliqVerification(context: Context) {
        val appContext = context.applicationContext
        if (!hasNetwork(appContext)) {
            _taaliqVerification.value = _taaliqVerification.value.copy(
                inProgress = false,
                lastCheckedAt = System.currentTimeMillis(),
                lastFailure = "no_network",
            )
            return
        }
        verifyTaaliqSourcesIfOnline(appContext)
    }

    fun taaliqPhysicalNames(): List<String> = FILE_IDS.keys.filter { it.startsWith("taaliq/") }

    private const val TAALIQ_VERIFY_PREFS = "taaliq_verify"
    /** آخر تحقق دوري إلزامي ناجح (مرساة دورة اليومين عند الساعة 17:00). */
    private const val LAST_VERIFIED_AT = "last_verified_at"
    /** نتيجة آخر فحص عند فتح التطبيق مع اتصال، حتى لا نعرض مصدرًا ثبت حذفه. */
    private const val SOURCE_AVAILABLE = "source_available"
    private const val LAST_OPEN_CHECK_AT = "last_open_check_at"

    private fun hasTaaliqCache(context: Context): Boolean =
        taaliqPhysicalNames().any { isCached(context, it) }

    /** موعد أول/تالي تحقق: الخامسة مساء اليوم لأول مرة، أو بعد يومين من آخر نجاح. */
    private fun nextTaaliqVerificationAt(lastVerifiedAt: Long, now: Long): Long {
        val calendar = Calendar.getInstance().apply {
            timeInMillis = if (lastVerifiedAt > 0L) lastVerifiedAt else now
            if (lastVerifiedAt > 0L) add(Calendar.DAY_OF_YEAR, VERIFY_INTERVAL_DAYS)
            set(Calendar.HOUR_OF_DAY, VERIFY_HOUR_OF_DAY)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return calendar.timeInMillis
    }

    private fun setTaaliqVerifiedState(verified: Boolean) {
        val changed = _taaliqVerifiedForUse.value != verified
        _taaliqVerifiedForUse.value = verified
        taaliqRevoked = !verified
        // إبطال كائنات الذاكرة فقط عند تغيّر حالة الإتاحة؛ ملفات القرص لا تُمس مطلقًا.
        if (changed) taaliqCacheEpoch++
    }

    /**
     * إعداد الحالة فور onStart قبل الشبكة:
     * - بلا كاش: لا نظهر المجلدات حتى يثبت الفحص عند الفتح أن ZIP ما زال على Drive.
     * - مع كاش: نحترم نتيجة آخر فحص للمصدر.
     * - عند حلول التحقق الإلزامي (كل يومين، 17:00+) نحجب العرض فورًا سواء توفرت
     *   الشبكة أم لا، ولا نعيده إلا بعد تحقق ناجح.
     */
    fun prepareTaaliqVerificationState(context: Context) {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(TAALIQ_VERIFY_PREFS, Context.MODE_PRIVATE)
        val hasCache = hasTaaliqCache(appContext)
        val lastVerified = prefs.getLong(LAST_VERIFIED_AT, prefs.getLong("last_ok_at", 0L))
        val now = System.currentTimeMillis()
        val due = now >= nextTaaliqVerificationAt(lastVerified, now)
        val lastKnownAvailable = prefs.getBoolean(SOURCE_AVAILABLE, hasCache)
        val onlineNow = hasNetwork(appContext)
        // مع وجود الإنترنت نخفي القائمة لحظيًا حتى تنتهي عملية فحص هذا الفتح، فلا
        // تظهر ملفات حذفها صاحبها من Drive ولو لثانية واحدة.
        setTaaliqVerifiedState(hasCache && !due && lastKnownAvailable && !onlineNow)
    }

    /** هل ثبت في آخر فحص واجب أن مصدر التعاليق موجود ويجوز عرض المجلدات؟ */
    fun isTaaliqUsable(context: Context): Boolean = _taaliqVerifiedForUse.value

    /** حالة ملف مفرد كما يجب أن تظهر للمستخدم (الكاش المحجوب يُعامل كغير محمّل). */
    fun isUsableCached(context: Context, physicalName: String): Boolean =
        isCached(context, physicalName) && (!physicalName.startsWith("taaliq/") || isTaaliqUsable(context))

    /**
     * فحص عند كل فتح للتطبيق:
     * - إذا وُجد اتصال نفحص Drive دائمًا، لا ننتظر موعد اليومين.
     * - نجاح الفحص يُظهر المجلدات؛ فشل الرابطين يخفيها مع إبقاء الكاش بلا حذف.
     * - إذا لم توجد شبكة، يبقى قرار prepareTaaliqVerificationState: الكاش متاح قبل
     *   الموعد، ومحجوب وجوبًا عند حلول فحص اليومين من الساعة 17:00 فما بعدها.
     */
    fun verifyTaaliqSourcesIfOnline(context: Context) {
        val appContext = context.applicationContext
        prepareTaaliqVerificationState(appContext)
        val prefs = appContext.getSharedPreferences(TAALIQ_VERIFY_PREFS, Context.MODE_PRIVATE)
        if (_taaliqVerification.value.lastCheckedAt == 0L) {
            // استعادة آخر نتيجة معروفة من التخزين حتى تعرض الواجهة «آخر تحقق» فورًا
            val lastOpen = prefs.getLong(LAST_OPEN_CHECK_AT, 0L)
            val lastOk = prefs.getLong(LAST_VERIFIED_AT, prefs.getLong("last_ok_at", 0L))
            if (lastOpen > 0L || lastOk > 0L) {
                _taaliqVerification.value = _taaliqVerification.value.copy(
                    lastCheckedAt = maxOf(lastOpen, lastOk),
                    lastSuccessAt = lastOk,
                    lastFailure = if (prefs.getBoolean(SOURCE_AVAILABLE, true)) null else "unavailable",
                )
            }
        }
        if (!hasNetwork(appContext)) {
            _taaliqVerification.value = _taaliqVerification.value.copy(inProgress = false, lastFailure = "no_network")
            return
        }
        if (!verifyInFlight.compareAndSet(false, true)) return
        _taaliqVerification.value = _taaliqVerification.value.copy(inProgress = true)
        try {
            synchronized(taaliqVerifyLock) {
                val now = System.currentTimeMillis()
                val lastVerified = prefs.getLong(LAST_VERIFIED_AT, prefs.getLong("last_ok_at", 0L))
                val mandatoryDue = lastVerified <= 0L || now >= nextTaaliqVerificationAt(lastVerified, now)
                // إصلاح 1: أي استثناء في الفحص يُعامل كفشل ظاهر (لا صامت)
                val available = try { probeRemoteZip(TAALIQ_ZIP_ID) } catch (e: Exception) {
                    Log.w("RemoteAssets", "Taaliq probe failed", e)
                    false
                }
                val editor = prefs.edit()
                    .putBoolean(SOURCE_AVAILABLE, available)
                    .putLong(LAST_OPEN_CHECK_AT, now)
                if (available && mandatoryDue) {
                    // نجاح التحقق الإلزامي فقط هو الذي يبدأ دورة اليومين التالية؛
                    // الفحوص اليومية الإضافية لا تؤجل موعد التحقق الإجباري بلا نهاية.
                    editor.putLong(LAST_VERIFIED_AT, now).putLong("last_ok_at", now)
                }
                editor.apply()
                setTaaliqVerifiedState(available)
                _taaliqVerification.value = TaaliqVerificationState(
                    inProgress = false,
                    lastCheckedAt = now,
                    lastSuccessAt = if (available) now else _taaliqVerification.value.lastSuccessAt,
                    lastFailure = if (available) null else "unavailable",
                )
            }
        } finally {
            verifyInFlight.set(false)
            if (_taaliqVerification.value.inProgress) {
                _taaliqVerification.value = _taaliqVerification.value.copy(inProgress = false, lastCheckedAt = System.currentTimeMillis(), lastFailure = "error")
            }
        }
    }

    /** تنزيل كل ملفات الموسوعات غير المخزّنة محليًا دفعة واحدة مع مؤشر الحجم. */
    fun prefetchAll(context: Context) {
        val names = uncachedNames(context)
        if (names.isEmpty()) return
        beginTransfer(names.size)
        try {
            names.forEachIndexed { index, name ->
                setCurrentFile(index + 1, names.size)
                fetch(context, name)
            }
        } finally {
            endTransfer()
        }
    }

    /**
     * يحوّل أي استثناء تحميل إلى رسالة عربية موجزة تُعرض للمستخدم، دون كشف أي أسماء
     * ملفات أو تفاصيل تقنية. يُستخدم في كل أقسام الموسوعة (القانونية/الراية/السنهوري).
     */
    fun userMessage(error: Throwable?): String = when (error) {
        is RemoteAssetException.NoInternet ->
            "لا يوجد اتصال بالإنترنت. تُحمَّل البيانات أول مرة عبر الإنترنت ثم تعمل بعدها دون اتصال. يُرجى الاتصال بالإنترنت وإعادة المحاولة."
        is RemoteAssetException.NotAvailable ->
            "لا تتوفّر بيانات هذا القسم في مصدر التحميل حاليًا. سيتم توفيرها لاحقًا."
        is RemoteAssetException.DownloadFailed ->
            "تعذّر تحميل البيانات. تحقّق من اتصالك بالإنترنت ثم أعد المحاولة."
        else ->
            "تعذّر تحميل البيانات. تحقّق من اتصالك بالإنترنت ثم أعد المحاولة."
    }

    private fun cacheRoot(context: Context): File =
        File(context.applicationContext.filesDir, "remote_assets").apply { mkdirs() }

    /** هل النسخة المحلية (الكاش) لهذا الأصل موجودة؟ (تُقرأ عندها دون إنترنت) */
    fun isCached(context: Context, physicalName: String): Boolean {
        val f = File(cacheRoot(context), physicalName)
        return f.exists() && f.length() > 0L
    }

    /** فحص توفّر اتصال شبكة فعّال (لا يتطلب أي إذن إضافي). */
    private fun hasNetwork(context: Context): Boolean {
        return try {
            val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return true // عند تعذّر الفحص نفترض وجود شبكة ونترك التنزيل يقرّر
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
            true
        }
    }

    /**
     * يُعيد ملف الأصل مخزّنًا محليًا: إن وُجد في الكاش أعاده مباشرةً (يعمل دون إنترنت)،
     * وإلا حمّله من Drive وخزّنه ثم أعاده.
     *
     * يرمي:
     * - [RemoteAssetException.NotAvailable] إذا لم يكن للأصل مصدر تحميل.
     * - [RemoteAssetException.NoInternet] إذا لم يكن مخزّنًا محليًا ولا يوجد إنترنت.
     * - [RemoteAssetException.DownloadFailed] عند فشل التنزيل رغم وجود اتصال.
     */
    fun fetch(context: Context, physicalName: String): File {
        if (physicalName.startsWith("taaliq/")) {
            if (taaliqRevoked) throw RemoteAssetException.NotAvailable()
            val cached = File(cacheRoot(context), physicalName)
            if (cached.exists() && cached.length() > 0L) return cached
            ensureTaaliqArchive(context)
            val extracted = File(cacheRoot(context), physicalName)
            if (extracted.exists() && extracted.length() > 0L) return extracted
            throw RemoteAssetException.NotAvailable()
        }
        val target = File(cacheRoot(context), physicalName)
        // 1) الكاش المحلي أولًا — يعمل كقاعدة بيانات محلية دون إنترنت.
        if (target.exists() && target.length() > 0L) return target

        // 2) لا يوجد مصدر تحميل معروف لهذا الأصل.
        val id = FILE_IDS[physicalName] ?: throw RemoteAssetException.NotAvailable()

        val lock = locks.getOrPut(physicalName) { Any() }
        synchronized(lock) {
            if (target.exists() && target.length() > 0L) return target
            // 3) نحتاج إنترنت لأول تحميل.
            if (!hasNetwork(context)) throw RemoteAssetException.NoInternet()

            val nested = batchDepth.get() > 0
            if (!nested) beginTransfer(1)
            try {
                target.parentFile?.mkdirs()
                val tmp = File(target.parentFile, "${target.name}.part")
                val ok = downloadGzip(id, tmp, physicalName)
                if (!ok) {
                    runCatching { tmp.delete() }
                    if (!hasNetwork(context)) throw RemoteAssetException.NoInternet()
                    throw RemoteAssetException.DownloadFailed()
                }
                if (target.exists()) target.delete()
                val moved = tmp.renameTo(target)
                if (!moved) {
                    runCatching {
                        tmp.inputStream().use { input -> FileOutputStream(target).use { input.copyTo(it) } }
                        tmp.delete()
                    }.getOrElse { runCatching { tmp.delete() }; throw RemoteAssetException.DownloadFailed() }
                }
                if (target.exists() && target.length() > 0L) return target
                throw RemoteAssetException.DownloadFailed()
            } finally {
                if (!nested) endTransfer()
            }
        }
    }

    private fun ensureTaaliqArchive(context: Context) {
        synchronized(taaliqArchiveLock) {
            if (taaliqPhysicalNames().all { isCached(context, it) }) return
            if (!hasNetwork(context)) throw RemoteAssetException.NoInternet()
            val zipFile = File(cacheRoot(context), TAALIQ_ZIP_CACHE)
            if (!zipFile.exists() || zipFile.length() <= 4L) {
                zipFile.parentFile?.mkdirs()
                val tmp = File(zipFile.parentFile, "${zipFile.name}.part")
                val nested = batchDepth.get() > 0
                if (!nested) beginTransfer(1)
                try {
                    val ok = downloadBinary(TAALIQ_ZIP_ID, tmp)
                    if (!ok) {
                        runCatching { tmp.delete() }
                        if (!hasNetwork(context)) throw RemoteAssetException.NoInternet()
                        throw RemoteAssetException.DownloadFailed()
                    }
                    if (zipFile.exists()) zipFile.delete()
                    if (!tmp.renameTo(zipFile)) {
                        tmp.inputStream().use { input -> FileOutputStream(zipFile).use { input.copyTo(it) } }
                        tmp.delete()
                    }
                } finally {
                    if (!nested) endTransfer()
                }
            }
            extractTaaliqZip(context, zipFile)
            runCatching { zipFile.delete() }
            if (taaliqPhysicalNames().none { isCached(context, it) }) {
                throw RemoteAssetException.NotAvailable()
            }
            // نجاح أول تنزيل يثبت أن المصدر متاح؛ افتح الملفات المستخرجة فورًا
            // وسجّل بداية دورة اليومين دون طلب تنزيلها مرة أخرى.
            val verifiedAt = System.currentTimeMillis()
            context.getSharedPreferences(TAALIQ_VERIFY_PREFS, Context.MODE_PRIVATE).edit()
                .putLong(LAST_VERIFIED_AT, verifiedAt)
                .putLong("last_ok_at", verifiedAt)
                .putLong(LAST_OPEN_CHECK_AT, verifiedAt)
                .putBoolean(SOURCE_AVAILABLE, true)
                .apply()
            setTaaliqVerifiedState(true)
        }
    }

    private fun extractTaaliqZip(context: Context, zipFile: File) {
        val root = cacheRoot(context)
        val outDir = File(root, "taaliq").apply { mkdirs() }
        ZipInputStream(zipFile.inputStream().buffered()).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val base = entry.name.substringAfterLast('/').substringAfterLast('\\')
                    val volume = Regex("""taaliq[_-]?vol[_-]?(\d+)""", RegexOption.IGNORE_CASE).find(base)?.groupValues?.get(1)
                        ?: Regex("""(?:^|[^\d])vol[_-]?(\d+)""", RegexOption.IGNORE_CASE).find(base)?.groupValues?.get(1)
                    if (volume != null) {
                        val target = File(outDir, "taaliq_vol$volume.jsongzip")
                        val first = ByteArray(2)
                        val n = zip.read(first)
                        if (n == 2 && first[0] == 0x1f.toByte() && first[1] == 0x8b.toByte()) {
                            FileOutputStream(target).use { out ->
                                out.write(first)
                                zip.copyTo(out, 64 * 1024)
                            }
                        } else {
                            GZIPOutputStream(FileOutputStream(target)).use { out ->
                                if (n > 0) out.write(first, 0, n)
                                zip.copyTo(out, 64 * 1024)
                            }
                        }
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
    }

    private fun downloadBinary(id: String, dest: File): Boolean {
        val urls = listOf(
            "https://drive.usercontent.google.com/download?id=$id&export=download&confirm=t",
            "https://drive.google.com/uc?export=download&id=$id",
        )
        for (url in urls) {
            if (tryDownloadBinary(url, dest)) return true
            runCatching { dest.delete() }
        }
        return false
    }

    private fun tryDownloadBinary(urlStr: String, dest: File): Boolean {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT
                readTimeout = READ_TIMEOUT
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", UA)
                setRequestProperty("Accept", "*/*")
            }
            if (conn.responseCode !in 200..299) return false
            val declared = conn.contentLengthLong.takeIf { it > 0L } ?: 0L
            conn.inputStream.use { input ->
                val head = ByteArray(2)
                var read = 0
                while (read < 2) {
                    val r = input.read(head, read, 2 - read)
                    if (r < 0) break
                    read += r
                }
                if (read < 2 || head[0] != 0x50.toByte() || head[1] != 0x4b.toByte()) return false
                FileOutputStream(dest).use { out ->
                    out.write(head, 0, 2)
                    var copied = 2L
                    reportBytes(copied, declared)
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        out.write(buffer, 0, n)
                        copied += n
                        reportBytes(copied, declared)
                    }
                    reportBytes(copied, if (declared > 0L) declared else copied)
                }
            }
            dest.exists() && dest.length() > 4L
        } catch (_: Exception) {
            false
        } finally {
            runCatching { conn?.disconnect() }
        }
    }

    private fun probeRemoteZip(id: String): Boolean {
        val urls = listOf(
            "https://drive.usercontent.google.com/download?id=$id&export=download&confirm=t",
            "https://drive.google.com/uc?export=download&id=$id",
        )
        // CompletionService يعيد أول نتيجة منتهية فعليًا؛ نجاح الرابط الثاني لا يضيع
        // بسبب انتظار الرابط الأول البطيء حتى نهاية الميزانية.
        val executor = Executors.newFixedThreadPool(urls.size)
        val completion = ExecutorCompletionService<Boolean>(executor)
        return try {
            urls.forEach { url -> completion.submit { probeZipHead(url) } }
            val deadline = System.currentTimeMillis() + PROBE_TOTAL_BUDGET_MS
            repeat(urls.size) {
                val remaining = deadline - System.currentTimeMillis()
                if (remaining <= 0L) return@repeat
                val completed = completion.poll(remaining, TimeUnit.MILLISECONDS) ?: return@repeat
                if (runCatching { completed.get() }.getOrDefault(false)) return true
            }
            false
        } finally {
            executor.shutdownNow()
        }
    }

    private fun probeZipHead(urlStr: String): Boolean {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = PROBE_CONNECT_TIMEOUT
                readTimeout = PROBE_READ_TIMEOUT
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", UA)
                setRequestProperty("Accept", "*/*")
                setRequestProperty("Range", "bytes=0-3")
            }
            if (conn.responseCode !in 200..299) return false
            val head = ByteArray(4)
            var read = 0
            conn.inputStream.use { input ->
                while (read < 4) {
                    val r = input.read(head, read, 4 - read)
                    if (r < 0) break
                    read += r
                }
            }
            read >= 2 && head[0] == 0x50.toByte() && head[1] == 0x4b.toByte()
        } catch (_: Exception) {
            false
        } finally {
            runCatching { conn?.disconnect() }
        }
    }

    private fun probeRemoteGzip(id: String): Boolean {
        val urls = listOf(
            "https://drive.usercontent.google.com/download?id=$id&export=download&confirm=t",
            "https://drive.google.com/uc?export=download&id=$id",
        )
        return urls.any { probeGzipHead(it) }
    }

    private fun probeGzipHead(urlStr: String): Boolean {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 20_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", UA)
                setRequestProperty("Accept", "*/*")
                setRequestProperty("Range", "bytes=0-1")
            }
            if (conn.responseCode !in 200..299) return false
            val head = ByteArray(2)
            var read = 0
            conn.inputStream.use { input ->
                while (read < 2) {
                    val r = input.read(head, read, 2 - read)
                    if (r < 0) break
                    read += r
                }
            }
            read == 2 && head[0] == 0x1f.toByte() && head[1] == 0x8b.toByte()
        } catch (_: Exception) {
            false
        } finally {
            runCatching { conn?.disconnect() }
        }
    }

    private fun githubFileName(physicalName: String): String = physicalName.substringAfterLast('/')

    private fun downloadUrls(id: String, physicalName: String): List<String> {
        val urls = mutableListOf(
            "https://drive.usercontent.google.com/download?id=$id&export=download&confirm=t",
            "https://drive.google.com/uc?export=download&id=$id",
        )
        // التعاليق تبقى على درايف فقط. بقية الموسوعات تُحمَّل من GitHub إن تعذّر درايف.
        if (!physicalName.startsWith("taaliq/")) {
            val base = githubFileName(physicalName)
            val release = currentReleaseBase()
            urls += "$release/$base"
            urls += "$release/$base.gz"
        }
        return urls
    }

    private fun downloadGzip(id: String, dest: File, physicalName: String): Boolean {
        for (url in downloadUrls(id, physicalName)) {
            if (tryDownload(url, dest)) return true
            runCatching { dest.delete() }
        }
        return false
    }

    private fun tryDownload(urlStr: String, dest: File): Boolean {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT
                readTimeout = READ_TIMEOUT
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", UA)
                setRequestProperty("Accept", "*/*")
            }
            val code = conn.responseCode
            if (code !in 200..299) return false
            val declared = conn.contentLengthLong.takeIf { it > 0L } ?: 0L
            conn.inputStream.use { input ->
                val head = ByteArray(2)
                var read = 0
                while (read < 2) {
                    val r = input.read(head, read, 2 - read)
                    if (r < 0) break
                    read += r
                }
                if (read < 2 || head[0] != 0x1f.toByte() || head[1] != 0x8b.toByte()) {
                    return false
                }
                FileOutputStream(dest).use { out ->
                    out.write(head, 0, 2)
                    var copied = 2L
                    reportBytes(copied, declared)
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        out.write(buffer, 0, n)
                        copied += n
                        reportBytes(copied, declared)
                    }
                    reportBytes(copied, if (declared > 0L) declared else copied)
                }
            }
            dest.exists() && dest.length() > 2L
        } catch (_: Exception) {
            false
        } finally {
            runCatching { conn?.disconnect() }
        }
    }

    private fun reportBytes(bytesRead: Long, totalBytes: Long) {
        val current = _progress.value
        if (!current.active && batchDepth.get() <= 0) return
        if (bytesRead - current.bytesRead < 32_768L && bytesRead != totalBytes && current.totalBytes == totalBytes) return
        _progress.value = current.copy(active = true, bytesRead = bytesRead, totalBytes = totalBytes)
    }
}
