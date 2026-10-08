package com.josephlawyer.app.library.hadith.data

import kotlinx.serialization.Serializable

/**
 * نموذج ملف النسخة الاحتياطية لمحفوظات الحديث (JSON) — بنفس أسلوب نسخة القرآن.
 * جميع الحقول لها قيم افتراضية حتى تبقى الملفات الناقصة صالحة للاستيراد.
 */
@Serializable
data class HadithBookmarksPayload(
    val favorites: List<FavoriteRef> = emptyList(),
    val history: List<HistoryRef> = emptyList(),
) {
    val totalCount: Int get() = favorites.size + history.size
    val isEmpty: Boolean get() = totalCount == 0
}

@Serializable
data class HadithBackupFile(
    val app: String = "QuranHadith",
    val type: String = "hadith-bookmarks-backup",
    val version: Int = 1,
    val exportedAt: Long = 0L,
    val hadith: HadithBookmarksPayload = HadithBookmarksPayload(),
)

data class HadithImportOutcome(val added: Int, val duplicates: Int)

object HadithBookmarksMerge {

    fun mergeFavorites(
        existing: List<FavoriteRef>,
        incoming: List<FavoriteRef>,
    ): Pair<List<FavoriteRef>, HadithImportOutcome> {
        val map = LinkedHashMap<String, FavoriteRef>()
        existing.forEach { map[key(it.bookKey, it.hadithId)] = it }
        var added = 0
        var dup = 0
        incoming.forEach { item ->
            val k = key(item.bookKey, item.hadithId)
            if (map.containsKey(k)) dup++ else {
                map[k] = item
                added++
            }
        }
        return map.values.sortedByDescending { it.savedAt } to HadithImportOutcome(added, dup)
    }

    fun mergeHistory(
        existing: List<HistoryRef>,
        incoming: List<HistoryRef>,
        limit: Int,
    ): Pair<List<HistoryRef>, HadithImportOutcome> {
        val map = LinkedHashMap<String, HistoryRef>()
        existing.forEach { map[key(it.bookKey, it.hadithId)] = it }
        var added = 0
        var dup = 0
        incoming.forEach { item ->
            val k = key(item.bookKey, item.hadithId)
            if (map.containsKey(k)) dup++ else {
                map[k] = item
                added++
            }
        }
        return map.values.sortedByDescending { it.viewedAt }.take(limit) to HadithImportOutcome(added, dup)
    }

    private fun key(bookKey: String, hadithId: Int): String = "$bookKey#$hadithId"
}
