package com.josephlawyer.app.office.notes.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.josephlawyer.app.R
import kotlinx.serialization.Serializable

/** مفاتيح التصنيف المخزّنة كما هي في قاعدة البيانات (عربية ثابتة) — العرض يمر عبر strings.xml. */
object NotesCategoryKeys {
    const val ALL = "الكل"
    const val PINNED = "المثبتة"
    const val GENERAL = "عام"
    const val IDEAS = "أفكار"
    const val WORK = "عمل"
    const val PERSONAL = "شخصي"
    const val IMPORTANT = "مهم"
    const val QUICK = "ملاحظة سريعة"

    val filterKeys = listOf(ALL, PINNED, GENERAL, IDEAS, WORK, PERSONAL, IMPORTANT, QUICK)
    val editorKeys = listOf(GENERAL, IDEAS, WORK, PERSONAL, IMPORTANT)

    fun labelRes(key: String): Int = when (key) {
        ALL -> R.string.notes_category_all
        PINNED -> R.string.notes_category_pinned
        GENERAL -> R.string.notes_category_general
        IDEAS -> R.string.notes_category_ideas
        WORK -> R.string.notes_category_work
        PERSONAL -> R.string.notes_category_personal
        IMPORTANT -> R.string.notes_category_important
        QUICK -> R.string.notes_category_quick
        else -> R.string.notes_category_general
    }
}

@Entity(tableName = "notes")
@Serializable
data class Note(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String = "",
    val content: String = "",
    val category: String = "عام",
    val colorTag: Int = 0,
    val isPinned: Boolean = false,
    val isCompleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val hijriDate: String = "",
    val gregorianDate: String = ""
)
