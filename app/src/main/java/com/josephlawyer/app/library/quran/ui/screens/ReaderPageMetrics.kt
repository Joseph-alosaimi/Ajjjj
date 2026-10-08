package com.josephlawyer.app.library.quran.ui.screens

import com.josephlawyer.app.library.quran.data.Verse

// ─────────────── تقدير موضع الآية داخل صفحة المصحف بحسب نسبة التمرير ───────────────

/** وزن رأس الصفحة (الفاصل الزخرفي) نسبةً إلى طول النص — يُبقي التقديرين متّسقين. */
private const val PAGE_HEADER_WEIGHT = 40f

private fun verseWeight(v: Verse): Float = (v.textAr.length + 6).toFloat()

/**
 * الآية التي تقع عند أعلى الشاشة تقديرًا عندما تكون الصفحة ممرَّرة بنسبة [fraction] (٠..١)،
 * موزونةً بطول نص كل آية (الآيات الطويلة تشغل مساحة أكبر من الصفحة).
 */
internal fun estimateVerseAtFraction(pageVerses: List<Verse>, fraction: Float): Verse {
    if (pageVerses.size == 1) return pageVerses.first()
    val total = PAGE_HEADER_WEIGHT + pageVerses.sumOf { verseWeight(it).toDouble() }.toFloat()
    val target = fraction * total
    var acc = PAGE_HEADER_WEIGHT
    if (target <= acc) return pageVerses.first()
    for (v in pageVerses) {
        acc += verseWeight(v)
        if (acc > target) return v
    }
    return pageVerses.last()
}

/** نسبة (٠..١) موضع بداية الآية داخل الصفحة — عكس [estimateVerseAtFraction]. */
internal fun fractionOfVerseInPage(pageVerses: List<Verse>, surah: Int, ayah: Int): Float {
    val total = PAGE_HEADER_WEIGHT + pageVerses.sumOf { verseWeight(it).toDouble() }.toFloat()
    if (total <= 0f) return 0f
    var acc = PAGE_HEADER_WEIGHT
    for (v in pageVerses) {
        if (v.surahNumber == surah && v.number == ayah) break
        acc += verseWeight(v)
    }
    return (acc / total).coerceIn(0f, 1f)
}
