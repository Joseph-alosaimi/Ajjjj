package com.josephlawyer.app.library.hadith.data

import kotlinx.serialization.Serializable

@Serializable
data class LocalizedMetadata(
    val title: String = "",
    val author: String = "",
    val introduction: String = "",
)

@Serializable
data class BookMetadata(
    val id: Int = 0,
    val length: Int = 0,
    val arabic: LocalizedMetadata = LocalizedMetadata(),
    val english: LocalizedMetadata = LocalizedMetadata(),
)

@Serializable
data class HadithChapter(
    val id: Int = 0,
    val bookId: Int = 0,
    val arabic: String = "",
    val english: String = "",
)

@Serializable
data class EnglishTranslation(
    val narrator: String = "",
    val text: String = "",
)

@Serializable
data class HadithRecord(
    val id: Int = 0,
    val idInBook: Int = 0,
    val chapterId: Int = 0,
    val bookId: Int = 0,
    val arabic: String = "",
    val english: EnglishTranslation = EnglishTranslation(),
)

data class BookInfo(
    val key: String,
    val databaseId: Int,
    val title: String,
    val titleEn: String,
    val shortTitle: String,
    val author: String,
    val authorEn: String,
    val fileId: String,
    val expectedHadiths: Int,
    val expectedChapters: Int,
)

data class LocalBookInfo(
    val bookKey: String,
    val bytes: Long,
    val downloadedAt: Long,
)

enum class DisplayMode(val labelAr: String, val labelEn: String) {
    ArabicOnly("العربية فقط", "Arabic Only"),
    EnglishOnly("الإنجليزية فقط", "English Only"),
    Both("اللغتان معًا", "Both Languages"),
}

enum class AppLanguage(val labelAr: String, val labelEn: String, val code: String) {
    Arabic("العربية", "Arabic", "ar"),
    English("الإنجليزية", "English", "en"),
}

@Serializable
data class FavoriteRef(
    val bookKey: String,
    val hadithId: Int,
    val idInBook: Int,
    val chapterId: Int,
    val bookTitle: String,
    val bookTitleEn: String,
    val chapterTitle: String,
    val chapterTitleEn: String,
    val excerpt: String,
    val excerptEn: String,
    val narrator: String,
    val narratorEn: String,
    val savedAt: Long,
)

@Serializable
data class HistoryRef(
    val bookKey: String,
    val hadithId: Int,
    val idInBook: Int,
    val chapterId: Int,
    val bookTitle: String,
    val bookTitleEn: String,
    val chapterTitle: String,
    val chapterTitleEn: String,
    val excerpt: String,
    val excerptEn: String,
    val narrator: String,
    val narratorEn: String,
    val viewedAt: Long,
)

data class RemoteFileInfo(
    val etag: String,
    val lastModified: Long,
    val length: Long,
)

object BookCatalog {
    val books = listOf(
        BookInfo("bukhari", 1, "صحيح البخاري", "Sahih al-Bukhari", "البخاري", "الإمام محمد بن إسماعيل البخاري", "Imam Muhammad ibn Ismail al-Bukhari", "1Y4mEJd0njBuAwVFzSASAYYxFgeLX2lc-", 7277, 97),
        BookInfo("muslim", 2, "صحيح مسلم", "Sahih Muslim", "مسلم", "الإمام مسلم بن الحجاج النيسابوري", "Imam Muslim ibn al-Hajjaj al-Naysaburi", "1won_9PDVMQsmLXptSvsg0CGe6CXWIsia", 7459, 56),
        BookInfo("nasai", 3, "سنن النسائي", "Sunan al-Nasa'i", "النسائي", "الإمام أحمد بن شعيب النسائي", "Imam Ahmad ibn Shu'ayb al-Nasa'i", "1OArJUgTws4xeUKVT0vPQV8XsgRBDKQc0", 5761, 52),
        BookInfo("abudawud", 4, "سنن أبي داود", "Sunan Abi Dawud", "أبو داود", "الإمام سليمان بن الأشعث السجستاني", "Imam Sulayman ibn al-Ash'ath al-Sijistani", "1is3lVyQEzOhPZr5D44pFWC7ZzHyNHOtD", 5276, 43),
        BookInfo("tirmidhi", 5, "جامع الترمذي", "Jami' al-Tirmidhi", "الترمذي", "الإمام محمد بن عيسى الترمذي", "Imam Muhammad ibn Isa al-Tirmidhi", "1mCM1RPLxsIVcrAQDQ3UxIPI0SioAsx4R", 3956, 49),
        BookInfo("ibnmajah", 6, "سنن ابن ماجه", "Sunan Ibn Majah", "ابن ماجه", "الإمام محمد بن يزيد ابن ماجه", "Imam Muhammad ibn Yazid Ibn Majah", "1nMsyn2K-KcqUdre88E-YQJCPmtUcAJpr", 4341, 37),
        BookInfo("malik", 7, "موطأ الإمام مالك", "Muwatta Imam Malik", "الموطأ", "الإمام مالك بن أنس", "Imam Malik ibn Anas", "1AoktqEVEU4Sw0aaYi_Hr-_hK9Bb84PkW", 1832, 61),
        BookInfo("ahmed", 8, "مسند الإمام أحمد", "Musnad Imam Ahmad", "مسند أحمد", "الإمام أحمد بن حنبل", "Imam Ahmad ibn Hanbal", "1rrQ34XVrq1on_2fW8DrMuMGuWyNbhKdI", 1374, 8),
        BookInfo("darimi", 9, "سنن الدارمي", "Sunan al-Darimi", "الدارمي", "الإمام عبد الله بن عبد الرحمن الدارمي", "Imam Abdullah ibn Abd al-Rahman al-Darimi", "1MhAj-ZxQKbRtJ7-cTlwEqCQK4_Hab8A3", 3406, 24),
    )

    fun find(key: String): BookInfo? = books.firstOrNull { it.key == key }
}

private val diacritics = Regex("[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06EDـ]")

fun normalizeArabic(value: String): String = value
    .lowercase()
    .replace(diacritics, "")
    .replace('أ', 'ا')
    .replace('إ', 'ا')
    .replace('آ', 'ا')
    .replace('ى', 'ي')
    .replace('ة', 'ه')
    .replace(Regex("\\s+"), " ")
    .trim()

fun HadithRecord.matchesQuery(query: String, searchEnglish: Boolean = false): Boolean {
    val normalized = normalizeArabic(query)
    if (normalized.isBlank()) return true
    if (id.toString().contains(normalized) || idInBook.toString().contains(normalized)) return true
    if (normalizeArabic(arabic).contains(normalized)) return true
    if (normalizeArabic(narratorName()).contains(normalized)) return true
    if (searchEnglish) {
        val qLower = query.lowercase()
        if (english.text.lowercase().contains(qLower)) return true
        if (english.narrator.lowercase().contains(qLower)) return true
    }
    return false
}

fun HadithRecord.narratorName(): String {
    val beginning = arabic.take(900)
    val pattern = Regex("(?:عَنْ|عَنِ)\\s+([^،؛.]{2,90})،\\s*(?:قَالَ|قَالَتْ|أَنَّ|أَنَّهُ|أَنَّهَا|سَمِعَ)")
    val matches = pattern.findAll(beginning).toList()
    val candidate = matches.lastOrNull()?.groupValues?.getOrNull(1)
        ?.replace(Regex("\\s+"), " ")
        ?.trim()
    if (!candidate.isNullOrBlank()) return candidate

    val fallback = Regex("(?:عَنْ|عَنِ)\\s+([^،؛.]{2,70})،").findAll(beginning).toList().lastOrNull()
        ?.groupValues?.getOrNull(1)?.trim()
    return fallback?.takeIf { it.isNotBlank() } ?: "مذكور في سند الحديث"
}

fun String.toArabicDigits(): String = map { char ->
    if (char in '0'..'9') "٠١٢٣٤٥٦٧٨٩"[char - '0'] else char
}.joinToString("")

fun HadithRecord.getNarrator(displayMode: DisplayMode): String = when (displayMode) {
    DisplayMode.EnglishOnly -> english.narrator.ifBlank { narratorName() }
    DisplayMode.ArabicOnly -> narratorName()
    DisplayMode.Both -> narratorName()
}

fun HadithChapter.title(displayMode: DisplayMode): String = when (displayMode) {
    DisplayMode.EnglishOnly -> english.ifBlank { arabic }
    else -> arabic
}

fun BookInfo.title(displayMode: DisplayMode): String = when (displayMode) {
    DisplayMode.EnglishOnly -> titleEn.ifBlank { title }
    else -> title
}

fun BookInfo.authorName(displayMode: DisplayMode): String = when (displayMode) {
    DisplayMode.EnglishOnly -> authorEn.ifBlank { author }
    else -> author
}

@Serializable
data class HadithBook(
    val id: Int = 0,
    val metadata: BookMetadata = BookMetadata(),
    val chapters: List<HadithChapter> = emptyList(),
    val hadiths: List<HadithRecord> = emptyList(),
)