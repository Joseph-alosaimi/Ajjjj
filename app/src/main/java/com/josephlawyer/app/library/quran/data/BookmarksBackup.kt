package com.josephlawyer.app.library.quran.data

import kotlinx.serialization.Serializable

/**
 * نموذج ملف النسخة الاحتياطية للمحفوظات (JSON).
 *
 * الملف مُصمَّم ليكون قابلاً للقراءة يدويًا، وليحتوي جميع قوائم المحفوظات:
 * الصفحات المحفوظة، والآيات المحفوظة بملاحظاتها، والتلاوات المفضّلة، والقراء المفضّلون.
 * جميع الحقول لها قيم افتراضية حتى تبقى الملفات القديمة/الناقصة صالحة للاستيراد.
 */
@Serializable
data class QuranBookmarksPayload(
    val savedPages: List<SavedReadingPosition> = emptyList(),
    val verses: List<Bookmark> = emptyList(),
    val recitations: List<FavoriteRecitation> = emptyList(),
    val reciters: List<Int> = emptyList(),
) {
    val totalCount: Int get() = savedPages.size + verses.size + recitations.size + reciters.size
    val isEmpty: Boolean get() = totalCount == 0
}

@Serializable
data class BookmarksBackupFile(
    val app: String = BackupFormat.APP_ID,
    val type: String = BackupFormat.QURAN_TYPE,
    val version: Int = BackupFormat.VERSION,
    val exportedAt: Long = 0L,
    val quran: QuranBookmarksPayload = QuranBookmarksPayload(),
)

object BackupFormat {
    const val APP_ID = "QuranHadith"
    const val QURAN_TYPE = "quran-bookmarks-backup"
    const val HADITH_TYPE = "hadith-bookmarks-backup"
    const val VERSION = 1
}

/** حصيلة عملية الاستيراد — تُستخدم لصياغة رسالة واضحة للمستخدم. */
data class ImportOutcome(
    val added: Int,
    val skippedDuplicates: Int,
) {
    val total: Int get() = added + skippedDuplicates
}

/**
 * دمج المحفوظات المستوردة مع الموجودة دون فقدان بيانات ولا تكرار:
 * • العناصر الجديدة تُضاف.
 * • العناصر المكرّرة تبقى كما هي، إلا إذا كان المستورد يحمل ملاحظة والأصل بلا ملاحظة فتُستكمل.
 */
object BookmarksMerge {

    fun mergeVerses(existing: List<Bookmark>, incoming: List<Bookmark>): Pair<List<Bookmark>, ImportOutcome> {
        val map = LinkedHashMap<Long, Bookmark>()
        existing.forEach { map[verseKey(it)] = it }
        var added = 0
        var dup = 0
        incoming.forEach { item ->
            val key = verseKey(item)
            val current = map[key]
            if (current == null) {
                map[key] = item
                added++
            } else {
                dup++
                if (current.note.isBlank() && item.note.isNotBlank()) {
                    map[key] = current.copy(note = item.note)
                }
            }
        }
        return map.values.sortedByDescending { it.addedAt } to ImportOutcome(added, dup)
    }

    fun mergePages(
        existing: List<SavedReadingPosition>,
        incoming: List<SavedReadingPosition>,
    ): Pair<List<SavedReadingPosition>, ImportOutcome> {
        val map = LinkedHashMap<Int, SavedReadingPosition>()
        existing.forEach { map[it.page] = it }
        var added = 0
        var dup = 0
        incoming.forEach { item ->
            val current = map[item.page]
            if (current == null) {
                map[item.page] = item.copy(
                    id = item.id.ifBlank { java.util.UUID.randomUUID().toString() },
                )
                added++
            } else {
                dup++
                if (current.note.isBlank() && item.note.isNotBlank()) {
                    map[item.page] = current.copy(note = item.note)
                }
            }
        }
        return map.values.sortedByDescending { it.savedAt } to ImportOutcome(added, dup)
    }

    fun mergeRecitations(
        existing: List<FavoriteRecitation>,
        incoming: List<FavoriteRecitation>,
    ): Pair<List<FavoriteRecitation>, ImportOutcome> {
        val map = LinkedHashMap<Long, FavoriteRecitation>()
        existing.forEach { map[recitationKey(it)] = it }
        var added = 0
        var dup = 0
        incoming.forEach { item ->
            val key = recitationKey(item)
            if (map.containsKey(key)) {
                dup++
            } else {
                map[key] = item
                added++
            }
        }
        return map.values.sortedByDescending { it.addedAt } to ImportOutcome(added, dup)
    }

    fun mergeReciters(existing: List<Int>, incoming: List<Int>): Pair<List<Int>, ImportOutcome> {
        val result = LinkedHashSet(existing)
        var added = 0
        var dup = 0
        incoming.forEach { id ->
            if (result.add(id)) added++ else dup++
        }
        return result.toList() to ImportOutcome(added, dup)
    }

    private fun verseKey(item: Bookmark): Long = item.surahNumber * 1000L + item.ayah

    private fun recitationKey(item: FavoriteRecitation): Long = item.reciterId * 1000L + item.surahNumber
}
