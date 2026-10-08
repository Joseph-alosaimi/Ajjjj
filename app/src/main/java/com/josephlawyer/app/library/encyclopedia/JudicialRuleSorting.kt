package com.josephlawyer.app.library.encyclopedia

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

internal fun String.extractFirstNumber(): Int = Regex("\\d+").find(this)?.value?.toIntOrNull() ?: Int.MAX_VALUE

internal fun String.normalizedForSearch(): String = this
    .lowercase()
    .replace('أ', 'ا')
    .replace('إ', 'ا')
    .replace('آ', 'ا')
    .replace('ى', 'ي')
    .replace('ة', 'ه')
    .replace('ؤ', 'و')
    .replace('ئ', 'ي')
    .replace("ـ", "")
    .replace(Regex("[\\u064B-\\u065F\\u0670]"), "")
    .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
    .trim()

internal fun ruleCategory(typeNumber: String): String = when {
    typeNumber.contains("دستوري") || typeNumber.contains("دستورية") -> "دستورية"
    typeNumber.contains("إداري") || typeNumber.contains("اداري") || typeNumber.contains("إدارية") || typeNumber.contains("ادارية") -> "إدارية"
    typeNumber.contains("مدني") || typeNumber.contains("مدنية") -> "مدنية"
    typeNumber.contains("تجاري") || typeNumber.contains("تجارية") -> "تجارية"
    typeNumber.contains("شخصي") || typeNumber.contains("شخصية") -> "شخصية"
    typeNumber.contains("جزائي") || typeNumber.contains("جزائية") || typeNumber.contains("جنائي") -> "جزائية"
    else -> "أخرى"
}

internal fun categoryRank(category: String): Int = when (category) {
    "دستورية" -> 0
    "إدارية" -> 1
    "مدنية" -> 2
    "تجارية" -> 3
    "شخصية" -> 4
    "جزائية" -> 5
    else -> 6
}

@Composable
internal fun categoryColor(category: String): Color = when (category) {
    "دستورية" -> MaterialTheme.colorScheme.primary
    "إدارية" -> MaterialTheme.colorScheme.tertiary
    "مدنية" -> Color(0xFF2E7D32)
    "تجارية" -> MaterialTheme.colorScheme.secondary
    "شخصية" -> Color(0xFF8E44AD)
    "جزائية" -> MaterialTheme.colorScheme.error
    else -> MaterialTheme.colorScheme.outline
}

internal fun issueRank(issue: String): Int {
    val normalized = issue.normalizedForSearch()
    val direct = normalized.extractFirstNumber()
    if (direct != Int.MAX_VALUE) return direct
    val words = listOf(
        "الاول والثاني" to 1,
        "الحادي والعشرون" to 21,
        "الواحد والعشرون" to 21,
        "الواحد والعشرين" to 21,
        "الحادي عشر" to 11,
        "الثاني عشر" to 12,
        "الثالث عشر" to 13,
        "الرابع عشر" to 14,
        "الخامس عشر" to 15,
        "السادس عشر" to 16,
        "السابع عشر" to 17,
        "الثامن عشر" to 18,
        "التاسع عشر" to 19,
        "العشرون" to 20,
        "العشرين" to 20,
        "العاشر" to 10,
        "الاول" to 1,
        "الثاني" to 2,
        "الثالث" to 3,
        "الرابع" to 4,
        "الخامس" to 5,
        "السادس" to 6,
        "السابع" to 7,
        "الثامن" to 8,
        "التاسع" to 9,
    ).sortedByDescending { it.first.length }
    return words.firstOrNull { normalized.contains(it.first) }?.second ?: Int.MAX_VALUE
}
