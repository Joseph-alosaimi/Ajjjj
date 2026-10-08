package com.josephlawyer.app.library.quran.data

import android.content.Context
import com.josephlawyer.app.library.quran.ui.components.SajdaAyahs
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * مصدر القرآن بالرسم الإملائي.
 *
 * لا توجد نسخة محلية مضمّنة داخل APK. يُنزَّل ملف quran_imlaa.json من Google Drive
 * **مرة واحدة عند أول فتح للقرآن** (ضمن مرحلة التجهيز) ويُحفظ داخل ملفات التطبيق،
 * ثم يُقرأ من الجهاز في كل تشغيل لاحق دون أي اتصال.
 *
 * ضمانات هذا المصدر:
 *  • لا يُطلق أي استثناء من مسارات القراءة (`surahs`/`textOf`/`versesOfPage`…):
 *    إن لم يكن الملف محمّلًا تُرجع قوائم فارغة أو `null` ويقرّر المستدعي السقوط للرسم العثماني.
 *  • لا تُنفَّذ أي عملية شبكية إلا داخل [warmUp]/[ensureLoaded] (تُستدعى من خيط الإدخال/الإخراج
 *    في مرحلة التجهيز)، فلا خطر لحجب الخيط الرئيسي من المكوّنات التي تقرأ `surahs`.
 *  • جميع البُنى المشتقة (الآيات/الفهارس/متن البحث) تُبنى مرة واحدة فقط عند التحميل.
 */
object ImlaaSource {
    private const val FILE_NAME = "quran_imlaa.json"
    const val DRIVE_FILE_ID = "1BJ-bIEZtrSGav2pseDFZN3lQZxOVA63c"
    private const val DOWNLOAD_URL =
        "https://drive.usercontent.google.com/download?id=$DRIVE_FILE_ID&export=download&confirm=t"
    private const val FALLBACK_URL =
        "https://drive.google.com/uc?export=download&id=$DRIVE_FILE_ID&confirm=t"

    /** الحجم التقريبي للملف (يُستخدم لشريط التقدم عند غياب Content-Length). */
    const val EXPECTED_BYTES = 1_336_549L
    private const val MIN_BYTES = 200_000L

    private lateinit var appContext: Context

    private data class JsonSurah(
        val number: Int,
        val nameAr: String,
        val nameEn: String,
        val type: String,
        val verses: List<String>,
    )

    /**
     * لقطة غير قابلة للتغيير لكل البُنى المشتقة — تُبنى مرة واحدة عند التحميل
     * (إصلاح إعادة بناء 6236 آية عند كل وصول).
     */
    private class Snapshot(raw: List<JsonSurah>) {
        val surahs: List<Surah> = raw.map { s ->
            Surah(
                number = s.number,
                nameAr = s.nameAr,
                nameEn = s.nameEn,
                transliteration = s.nameEn,
                revelationAr = s.type,
                revelationEn = if (s.type.contains("مد", true)) "medinan" else "meccan",
                versesCount = s.verses.size,
            )
        }

        init {
            QuranStructure.init(surahs.map(Surah::versesCount))
        }

        val allVerses: List<Verse> = raw.flatMap { s ->
            s.verses.mapIndexed { i, text ->
                val ayah = i + 1
                Verse(
                    surahNumber = s.number,
                    number = ayah,
                    textAr = text,
                    textEn = "",
                    juz = QuranStructure.juzOfQuarter(QuranStructure.quarterIndexAt(s.number, ayah)),
                    page = QuranStructure.pageIndexAt(s.number, ayah),
                    sajda = SajdaAyahs.isSajda(s.number, ayah),
                )
            }
        }
        val bySurah: Map<Int, List<Verse>> = allVerses.groupBy { it.surahNumber }
        val byPage: Map<Int, List<Verse>> = allVerses.groupBy { it.page }
        val nameByNumber: Map<Int, String> = surahs.associate { it.number to it.nameAr }

        /** متن البحث المطبَّع — يُبنى عند أول بحث فقط (لا يلزم إلا في وضع «دون قاعدة بيانات»). */
        val corpus: List<Pair<String, Verse>> by lazy {
            allVerses.map { ArabicText.normalize(it.textAr) to it }
        }
    }

    @Volatile private var snapshot: Snapshot? = null

    /** هل النص الإملائي محمّل في الذاكرة الآن؟ */
    val isLoaded: Boolean get() = snapshot != null

    fun configure(context: Context) {
        appContext = context.applicationContext
    }

    private fun cacheFile(): File = File(appContext.filesDir, "quran/$FILE_NAME")

    /** هل الملف منزّل على الجهاز (يمكن تحميله دون إنترنت)؟ */
    fun isCached(): Boolean {
        if (!::appContext.isInitialized) return false
        val f = cacheFile()
        return f.exists() && f.length() > MIN_BYTES
    }

    /** حجم الملف المنزّل بالبايت (٠ إن لم يوجد). */
    fun cachedBytes(): Long = if (isCached()) cacheFile().length() else 0L

    /** حذف النسخة المنزّلة (لإعادة التنزيل). */
    @Synchronized
    fun deleteCache() {
        snapshot = null
        if (::appContext.isInitialized) runCatching { cacheFile().delete() }
    }

    /**
     * تحميل من النسخة المنزّلة فقط — **دون أي اتصال شبكي**.
     * يُرجع `true` إن أصبح النص جاهزًا.
     */
    @Synchronized
    fun loadFromCache(): Boolean {
        if (snapshot != null) return true
        if (!isCached()) return false
        return runCatching {
            val text = cacheFile().readText(Charsets.UTF_8)
            install(parse(text))
        }.onFailure {
            // ملف تالف: يُحذف حتى يُعاد تنزيله في التجهيز التالي
            runCatching { cacheFile().delete() }
        }.getOrDefault(false)
    }

    /**
     * يضمن التحميل: من الجهاز إن وُجدت النسخة، وإلا يُنزّلها من Google Drive.
     * يرمي استثناءً عند الفشل — استخدم [ensureLoaded] للصيغة الآمنة.
     *
     * @param onProgress (bytesRead, totalBytes) أثناء التنزيل فقط.
     */
    @Synchronized
    fun warmUp(onProgress: ((Long, Long) -> Unit)? = null) {
        check(::appContext.isInitialized) { "ImlaaSource.configure(context) must be called first" }
        if (snapshot != null) return
        if (loadFromCache()) return
        val cache = cacheFile()
        val text = runCatching { downloadToCache(cache, onProgress) }
            .getOrElse { throw IllegalStateException("تعذر تنزيل ملف القرآن الإملائي quran_imlaa.json", it) }
        if (!install(parse(text))) {
            runCatching { cache.delete() }
            throw IllegalStateException("ملف quran_imlaa.json غير مكتمل")
        }
    }

    /** صيغة آمنة لا ترمي: تُرجع نتيجة النجاح/الفشل. */
    fun ensureLoaded(onProgress: ((Long, Long) -> Unit)? = null): Result<Unit> =
        runCatching { warmUp(onProgress) }

    private fun install(data: List<JsonSurah>): Boolean {
        if (data.size < 114) return false
        val totalVerses = data.sumOf { it.verses.size }
        if (totalVerses < 6000) return false
        snapshot = Snapshot(data)
        return true
    }

    private fun downloadToCache(cache: File, onProgress: ((Long, Long) -> Unit)?): String {
        cache.parentFile?.mkdirs()
        val tmp = File(cache.parentFile, "$FILE_NAME.tmp")
        var last: Throwable? = null
        for (url in listOf(DOWNLOAD_URL, FALLBACK_URL)) {
            try {
                val connection = URL(url).openConnection() as HttpURLConnection
                connection.connectTimeout = 20_000
                connection.readTimeout = 60_000
                connection.instanceFollowRedirects = true
                connection.setRequestProperty("User-Agent", "QuranHadith/1.0")
                connection.connect()
                if (connection.responseCode !in 200..299) throw IllegalStateException("HTTP ${connection.responseCode}")
                val total = connection.contentLengthLong.let { if (it > 0) it else EXPECTED_BYTES }
                onProgress?.invoke(0L, total)
                var read = 0L
                var lastEmit = 0L
                connection.inputStream.use { input ->
                    FileOutputStream(tmp).use { out ->
                        val buf = ByteArray(32 * 1024)
                        var n: Int
                        while (input.read(buf).also { n = it } != -1) {
                            out.write(buf, 0, n)
                            read += n
                            if (read - lastEmit > 32 * 1024) {
                                lastEmit = read
                                onProgress?.invoke(read, maxOf(total, read))
                            }
                        }
                        out.flush()
                    }
                }
                connection.disconnect()
                if (tmp.length() < MIN_BYTES) throw IllegalStateException("الملف المستلم صغير أو غير صالح")
                val text = tmp.readText(Charsets.UTF_8)
                // يجب أن يكون JSON صالحًا (وليس صفحة HTML من Drive عند تقييد التنزيل)
                val trimmed = text.trimStart()
                if (!(trimmed.startsWith("{") || trimmed.startsWith("["))) {
                    throw IllegalStateException("الاستجابة ليست ملف JSON")
                }
                Json.parseToJsonElement(text)
                if (cache.exists()) cache.delete()
                if (!tmp.renameTo(cache)) {
                    cache.writeText(text, Charsets.UTF_8)
                    tmp.delete()
                }
                onProgress?.invoke(read, read)
                return text
            } catch (t: Throwable) {
                last = t
                runCatching { tmp.delete() }
            }
        }
        throw last ?: IllegalStateException("فشل تنزيل الملف")
    }

    private fun parse(text: String): List<JsonSurah> {
        val root = Json.parseToJsonElement(text)
        val surahElements = when (root) {
            is JsonArray -> root.toList()
            is JsonObject -> listOfNotNull(
                root["data"], root["surahs"], root["chapters"], root["quran"]
            ).firstOrNull { it is JsonArray }?.let { it as JsonArray }?.toList() ?: emptyList()
            else -> emptyList()
        }

        // الصيغة المعتادة: كل عنصر يمثل سورة وله verses/ayahs.
        val nested = surahElements.mapNotNull { parseSurah(it) }
        if (nested.size >= 114) return nested.sortedBy { it.number }

        // دعم صيغة مسطحة: عناصر من نوع {surah, ayah, text}.
        val flat = surahElements.mapNotNull { element ->
            val o = element as? JsonObject ?: return@mapNotNull null
            val surah = intValue(o, "surah", "surahNumber", "chapter", "chapterNumber") ?: return@mapNotNull null
            val ayah = intValue(o, "ayah", "ayahNumber", "verse", "verseNumber", "id") ?: return@mapNotNull null
            val textValue = stringValue(o, "text", "textAr", "arabic", "content", "verse") ?: return@mapNotNull null
            Triple(surah, ayah, textValue)
        }
        if (flat.isEmpty()) return emptyList()
        return (1..114).mapNotNull { number ->
            val verses = flat.filter { it.first == number }.sortedBy { it.second }.map { it.third }
            if (verses.isEmpty()) null else JsonSurah(number, QuranStructure.SURAH_NAMES_AR[number - 1], "", "", verses)
        }
    }

    private fun parseSurah(element: JsonElement): JsonSurah? {
        val o = element as? JsonObject ?: return null
        val number = intValue(o, "number", "id", "surah", "chapter", "chapterNumber") ?: return null
        if (number !in 1..114) return null
        val name = stringValue(o, "name", "nameAr", "arabicName", "title") ?: QuranStructure.SURAH_NAMES_AR[number - 1]
        val nameEn = stringValue(o, "englishName", "nameEn", "english", "transliteration") ?: ""
        val type = stringValue(o, "type", "revelationType", "revelationPlace") ?: ""
        val versesElement = o["verses"] ?: o["ayahs"] ?: o["aya"] ?: o["items"]
        val verses = when (versesElement) {
            is JsonArray -> versesElement.mapNotNull { verseText(it) }
            else -> emptyList()
        }
        if (verses.isEmpty()) return null
        return JsonSurah(number, name, nameEn, type, verses)
    }

    private fun verseText(element: JsonElement): String? = when (element) {
        is JsonPrimitive -> element.contentOrNull
        is JsonObject -> stringValue(element, "text", "textAr", "arabic", "content", "verse")
        else -> null
    }?.takeIf { it.isNotBlank() }

    private fun stringValue(o: JsonObject, vararg keys: String): String? =
        keys.firstNotNullOfOrNull { key -> (o[key] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() } }

    private fun intValue(o: JsonObject, vararg keys: String): Int? =
        keys.firstNotNullOfOrNull { key -> (o[key] as? JsonPrimitive)?.contentOrNull?.toIntOrNull() }

    // ───────────────────────── واجهة القراءة (آمنة، بلا شبكة) ─────────────────────────

    /**
     * فهرس السور. إن كان النص الإملائي محمّلًا فمن الملف، وإلا فهرس ثابت مدمج
     * (الأسماء وأعداد الآيات برواية حفص) — لا يستدعي الشبكة أبدًا، فيصلح للواجهة مباشرة.
     */
    val surahs: List<Surah>
        get() = snapshot?.surahs ?: QuranStructure.fallbackSurahs

    /** كل الآيات بالرسم الإملائي (قائمة فارغة إن لم يُحمَّل الملف). */
    val allVerses: List<Verse>
        get() = snapshot?.allVerses ?: emptyList()

    fun versesOfSurah(number: Int): List<Verse> = snapshot?.bySurah?.get(number).orEmpty()
    fun versesOfPage(page: Int): List<Verse> = snapshot?.byPage?.get(page).orEmpty()
    fun verseOf(surah: Int, ayah: Int): Verse? = snapshot?.bySurah?.get(surah)?.getOrNull(ayah - 1)
    fun textOf(surah: Int, ayah: Int): String? = verseOf(surah, ayah)?.textAr
    fun surahNameOf(number: Int): String =
        snapshot?.nameByNumber?.get(number) ?: QuranStructure.SURAH_NAMES_AR.getOrNull(number - 1) ?: ""
    fun randomVerse(): Verse? = snapshot?.allVerses?.randomOrNull()

    fun juzList(): List<JuzInfo> {
        val verses = allVerses
        val counts = IntArray(31)
        verses.forEach { if (it.juz in 0..30) counts[it.juz]++ }
        return (1..30).map { j ->
            val (s, a) = QuranStructure.juzStart(j)
            JuzInfo(j, s, a, surahNameOf(s), counts[j])
        }
    }

    /** بحث نصي في الذاكرة — يُستخدم فقط عندما لا تتوفر قاعدة البيانات (وضع الإملائي وحده). */
    fun search(query: String, limit: Int = 120): List<SearchHit> {
        val snap = snapshot ?: return emptyList()
        val q = ArabicText.normalize(query)
        if (q.length < 2) return emptyList()
        val hits = mutableListOf<SearchHit>()
        for ((norm, v) in snap.corpus) {
            if (norm.contains(q)) {
                hits += SearchHit(v.surahNumber, v.number, v.textAr, "", surahNameOf(v.surahNumber), v.juz)
                if (hits.size >= limit) break
            }
        }
        return hits
    }
}
