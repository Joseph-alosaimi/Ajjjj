package com.josephlawyer.app.library.quran.data

import kotlinx.serialization.Serializable

data class Surah(
    val number: Int,
    val nameAr: String,
    val nameEn: String,
    val transliteration: String,
    val revelationAr: String,
    val revelationEn: String,
    val versesCount: Int,
) {
    /**
     * مكّية أم مدنية — بالاعتماد على قيم معيارية:
     * ١) الحقل الإنجليزي القياسي من قاعدة البيانات (Meccan/Medinan) إن وُجد.
     * ٢) الحقل العربي بعد تجريد التشكيل (مكية/مدنية) إن وُجد.
     * ٣) المرجع المعياري المدمج [QuranStructure.isMadani] عند غياب البيانات.
     */
    val isMakki: Boolean
        get() {
            val en = revelationEn.trim().lowercase()
            if (en.isNotEmpty()) {
                if (en.startsWith("mec") || en.startsWith("mak")) return true
                if (en.startsWith("med") || en.startsWith("mad")) return false
            }
            if (revelationAr.isNotBlank()) {
                val plain = ArabicText.stripTashkeel(revelationAr)
                if (plain.contains("مك")) return true
                if (plain.contains("مد")) return false
            }
            return !QuranStructure.isMadani(number)
        }
}

data class Verse(
    val surahNumber: Int,
    val number: Int,
    val textAr: String,
    val textEn: String,
    val juz: Int,
    val page: Int,
    val sajda: Boolean,
)

data class Reciter(
    val id: Int,
    val nameAr: String,
    val nameEn: String,
    val rewayaAr: String,
    val rewayaEn: String,
    val server: String,
) {
    fun audioUrl(surahNumber: Int): String {
        // توحيد الرابط (طيّ أي شرطات مكررة مثل `net//nathier`) قبل تركيب اسم الملف
        val base = QuranRepository.normalizeServerUrl(server)
        val padded = surahNumber.toString().padStart(3, '0')
        return "$base/$padded.mp3"
    }

    /**
     * رابط ملف الآية المفردة من خادم الآيات `verse.mp3quran.net` إن كانت
     * ملفات الآيات متوفرة لهذا القارئ (بنفس الرواية)، وإلا `null`
     * فيسقط المشغّل آمناً لتشغيل السورة كاملة.
     */
    fun verseAudioUrl(surahNumber: Int, ayah: Int): String? {
        val source = ReciterCatalog.verseSourceOf(id) ?: return null
        val s = surahNumber.toString().padStart(3, '0')
        val a = ayah.toString().padStart(3, '0')
        return "https://verse.mp3quran.net/arabic/${source.folder}/${source.bitrate}/$s$a.mp3"
    }
}

data class SearchHit(
    val surahNumber: Int,
    val ayah: Int,
    val textAr: String,
    val textEn: String,
    val surahNameAr: String,
    val juz: Int,
)

data class JuzInfo(
    val number: Int,
    val startSurah: Int,
    val startAyah: Int,
    val startSurahName: String,
    val verseCount: Int,
)

@Serializable
data class Bookmark(
    val surahNumber: Int,
    val ayah: Int,
    val textAr: String,
    val surahNameAr: String,
    /** ملاحظة شخصية اختيارية تُحفظ مع الآية. */
    val note: String = "",
    val addedAt: Long = System.currentTimeMillis(),
)

/** موضع قراءة محفوظ (علامة صفحة/قراءة) للعودة إليها لاحقاً */
@Serializable
data class SavedReadingPosition(
    val id: String = "",
    val page: Int,
    val surahNumber: Int,
    val surahNameAr: String,
    val ayah: Int = 1,
    val juz: Int = 1,
    val note: String = "",
    val savedAt: Long = System.currentTimeMillis(),
)

/** تلاوة مفضّلة: سورة محدّدة بصوت قارئ محدّد */
@Serializable
data class FavoriteRecitation(
    val reciterId: Int,
    val surahNumber: Int,
    val addedAt: Long = System.currentTimeMillis(),
)

data class ReadingPosition(
    val surah: Int = 1,
    val ayah: Int = 1,
)

data class DownloadProgress(
    val stage: Stage = Stage.Idle,
    val bytesRead: Long = 0L,
    val totalBytes: Long = 0L,
    val processed: Int = 0,
    val totalItems: Int = 0,
    val message: String = "",
    val error: String? = null,
) {
    enum class Stage { Idle, Checking, Downloading, Copying, Verifying, Indexing, Ready, Error }

    val fraction: Float
        get() = when {
            totalBytes > 0L -> (bytesRead.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
            totalItems > 0 -> (processed.toFloat() / totalItems.toFloat()).coerceIn(0f, 1f)
            else -> 0f
        }
}
