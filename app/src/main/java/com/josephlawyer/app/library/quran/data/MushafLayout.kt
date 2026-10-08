package com.josephlawyer.app.library.quran.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * بيانات «رسم وتنسيق القرآن الكريم» — تخطيط صفحات مصحف المدينة (طبعة ١٤٤١هـ، ١٥ سطرًا):
 * لكل صفحة: الجزء والحزب والسور، ومواضع شارات أسماء السور، ولكل آية موضع علامة نهايتها
 * (رقم الآية) ومستطيلات الأسطر التي تشغلها — كلها بإحداثيات نسبية (٠..١) بالنسبة إلى
 * عرض السطر وارتفاع صورة السطر الأصلية (١٤٤٠×٢٣٢).
 *
 * مستخرجة من قاعدة بيانات مكتبة «مصحف عماد» (mushaf-imad) ومحفوظة في assets كملف JSON.
 */
@Serializable
data class MushafLayoutFile(val pages: List<MushafPageLayout> = emptyList())

@Serializable
data class MushafPageLayout(
    /** رقم الصفحة ١..٦٠٤ */
    val n: Int,
    /** ١ = صفحة يمنى (فردية)، ٠ = يسرى */
    val r: Int = 1,
    /** رقم الجزء */
    val juz: Int = 0,
    /** رقم الحزب إن كان يبدأ ربعٌ في هذه الصفحة */
    val hizb: Int = 0,
    /** جزء الحزب: ٠ بداية، ١ ربع، ٢ نصف، ٣ ثلاثة أرباع — أو -١ إن لم يبدأ ربع هنا */
    val hf: Int = -1,
    /** أرقام السور التي تظهر في الصفحة */
    val ch: List<Int> = emptyList(),
    /** شارات أسماء السور (بداية سورة داخل الصفحة) */
    val sh: List<MushafSurahHeader> = emptyList(),
    /** الآيات ومواضعها */
    val v: List<MushafVerseLayout> = emptyList(),
) {
    val isRight: Boolean get() = r == 1

    /** "الحزب ٣" أو "½ الحزب ٣"… إن بدأ ربعٌ في هذه الصفحة */
    val hizbLabel: String?
        get() {
            if (hizb <= 0 || hf < 0) return null
            val prefix = when (hf) {
                1 -> "¼ "
                2 -> "½ "
                3 -> "¾ "
                else -> ""
            }
            return "${prefix}الحزب ${ArabicText.toEastern(hizb)}"
        }

    val juzLabel: String get() = "الجزء ${ArabicText.toEastern(juz)}"

    /** الآية التي يقع فيها الموضع (السطر ٠..١٤ والنسبة الأفقية من اليسار ٠..١) */
    fun verseAt(line: Int, xFraction: Float): MushafVerseLayout? =
        v.firstOrNull { verse -> verse.h.any { rect -> rect.size >= 3 && rect[0].toInt() == line && xFraction >= rect[1] && xFraction <= rect[2] } }
}

@Serializable
data class MushafSurahHeader(
    /** رقم السورة */
    val c: Int,
    /** السطر (٠..١٤) */
    val l: Int,
    /** مركز الشارة أفقيًا (نسبة من اليسار) */
    val x: Float,
    /** مركز الشارة عموديًا (نسبة من ارتفاع صورة السطر الأصلية) */
    val y: Float,
)

@Serializable
data class MushafVerseLayout(
    val s: Int,
    val a: Int,
    /** موضع علامة نهاية الآية (رقمها) */
    val m: MushafMarker? = null,
    /** مستطيلات الآية: [سطر، يسار، يمين] لكل سطر تشغله */
    val h: List<List<Float>> = emptyList(),
) {
    val key: Int get() = s * 1000 + a
}

@Serializable
data class MushafMarker(val l: Int, val x: Float, val y: Float)

object MushafLayout {
    const val LINES_PER_PAGE = 15
    const val IMAGE_WIDTH = 1440f
    const val IMAGE_HEIGHT = 232f
    const val IMAGE_ASPECT = IMAGE_WIDTH / IMAGE_HEIGHT
    const val PAGE_COUNT = 604

    private const val ASSET_NAME = "mushaf_layout_1441.json"

    @Volatile
    private var pages: Map<Int, MushafPageLayout>? = null
    private val mutex = Mutex()
    private val json = Json { ignoreUnknownKeys = true }

    /** تحميل التخطيط كاملًا مرة واحدة (~٦٠٠ ك.ب) من assets ثم إبقاؤه في الذاكرة. */
    suspend fun load(context: Context): Map<Int, MushafPageLayout> {
        pages?.let { return it }
        return mutex.withLock {
            pages?.let { return@withLock it }
            val parsed = withContext(Dispatchers.IO) {
                val text = context.assets.open(ASSET_NAME).bufferedReader().use { it.readText() }
                json.decodeFromString<MushafLayoutFile>(text)
            }
            val map = parsed.pages.associateBy { it.n }
            pages = map
            map
        }
    }

    /** تخطيط صفحة معيّنة — يُحمِّل الملف إن لم يكن محمّلًا. */
    suspend fun page(context: Context, page: Int): MushafPageLayout? = load(context)[page]

    /** القيمة المحمّلة سابقًا دون انتظار (قد تكون null قبل أول تحميل). */
    fun cachedPage(page: Int): MushafPageLayout? = pages?.get(page)

    fun isLoaded(): Boolean = pages != null
}
