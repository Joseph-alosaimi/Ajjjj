package com.josephlawyer.app.library.alraaya

import androidx.compose.foundation.background
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.layout.size
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight

// ═══════════════════════════════════════════════════════════════
// أدوات البحث والتمييز داخل نصوص الأقسام
// ═══════════════════════════════════════════════════════════════

/** نص مطبّع مع خريطة تُعيد كل حرف مطبّع إلى موضعه في النص الأصلي (لتمييز دقيق). */
internal class IndexedNormalized(val text: String, val map: IntArray)

/**
 * تطبيع عربي حرفًا بحرف مع الحفاظ على محاذاة المواضع بين النص المطبّع والأصلي.
 * يوحّد صور الهمزات والألف المقصورة والتاء المربوطة، ويزيل التشكيل والتطويل،
 * ويحوّل الأرقام العربية/الفارسية إلى لاتينية — بنفس منطق normalizedForLawSearch
 * لكن دون NFKD وطيّ المسافات حتى تبقى الفهارس متطابقة مع الأصل.
 */
internal fun normalizeIndexed(input: String): IndexedNormalized {
    val sb = StringBuilder(input.length)
    val map = IntArray(input.length)
    var count = 0
    input.forEachIndexed { i, ch ->
        val mapped: Char? = when {
            ch == '\u0640' || ch in '\u064B'..'\u065F' || ch == '\u0670' || ch in '\u06D6'..'\u06ED' -> null
            ch == 'أ' || ch == 'إ' || ch == 'آ' || ch == 'ٱ' -> 'ا'
            ch == 'ى' || ch == 'ئ' -> 'ي'
            ch == 'ة' || ch == 'ۀ' -> 'ه'
            ch == 'ؤ' -> 'و'
            ch in '\u0660'..'\u0669' -> '0' + (ch - '\u0660')
            ch in '\u06F0'..'\u06F9' -> '0' + (ch - '\u06F0')
            ch.isLetterOrDigit() -> ch.lowercaseChar()
            else -> ' '
        }
        if (mapped != null) {
            sb.append(mapped)
            map[count] = i
            count++
        }
    }
    return IndexedNormalized(sb.toString(), map.copyOf(count))
}

/**
 * تبحث عن كل مواضع مصطلحات البحث داخل [body] وتُعيد نطاقاتها بإحداثيات النص الأصلي.
 * كل مصطلح يجب أن يوجد (مطابقة احتوائية ولو في وسط الكلمة). النتائج مرتبة ومدموجة.
 */
internal fun findMatchRanges(body: String, terms: List<String>): List<IntRange> {
    if (terms.isEmpty() || body.isEmpty()) return emptyList()
    val norm = normalizeIndexed(body)
    val hay = norm.text
    if (hay.isEmpty()) return emptyList()
    val ranges = ArrayList<IntRange>()
    terms.forEach { term ->
        if (term.isBlank()) return@forEach
        var from = 0
        while (from <= hay.length - term.length) {
            val idx = hay.indexOf(term, from)
            if (idx < 0) break
            val startOrig = norm.map[idx]
            val endOrig = norm.map[idx + term.length - 1]
            ranges.add(startOrig..endOrig)
            from = idx + term.length
        }
    }
    if (ranges.isEmpty()) return emptyList()
    // دمج النطاقات المتداخلة/المتلاصقة لتفادي تمييز مزدوج
    val sorted = ranges.sortedBy { it.first }
    val merged = ArrayList<IntRange>()
    var cur = sorted[0]
    for (k in 1 until sorted.size) {
        val r = sorted[k]
        cur = if (r.first <= cur.last + 1) cur.first..maxOf(cur.last, r.last) else { merged.add(cur); r }
    }
    merged.add(cur)
    return merged
}

/** يبني نصًا مميّزًا: كل النطاقات بخلفية عادية، والنطاق النشط بخلفية أبرز وخط عريض. */
internal fun buildHighlightedText(
    text: String,
    ranges: List<IntRange>,
    activeRange: IntRange?,
    normalColor: Color,
    activeColor: Color,
): AnnotatedString = buildAnnotatedString {
    append(text)
    ranges.forEach { r ->
        val start = r.first.coerceIn(0, text.length)
        val end = (r.last + 1).coerceIn(0, text.length)
        if (start < end) {
            val isActive = activeRange != null && r.first == activeRange.first && r.last == activeRange.last
            addStyle(
                SpanStyle(
                    background = if (isActive) activeColor else normalColor,
                    fontWeight = if (isActive) FontWeight.Bold else null,
                ),
                start, end,
            )
        }
    }
}

/**
 * يحسب مستطيل الإحاطة (Bounding Rect) لنطاق أحرف داخل نص مرسوم فعليًا [TextLayoutResult]،
 * لاستخدامه مع [BringIntoViewRequester.bringIntoView] فتُمرَّر القائمة إلى موضع الكلمة
 * المطابقة نفسها بدقة (وليس فقط إلى بداية الفقرة/الشريط). يعتمد أولًا على المسار الدقيق
 * عبر النطاق (يدعم النطاقات الممتدة عبر أكثر من سطر بصورة صحيحة)، ويتراجع عند أي خطأ
 * إلى حساب تقريبي بدمج مستطيلي أول وآخر حرف في النطاق.
 */
internal fun TextLayoutResult.boundingRectForRange(range: IntRange): Rect {
    val length = layoutInput.text.length
    if (length <= 0) return Rect.Zero
    val start = range.first.coerceIn(0, length - 1)
    val end = (range.last + 1).coerceIn(start + 1, length)
    return runCatching { getPathForRange(start, end).getBounds() }
        .getOrElse {
            val startBox = getBoundingBox(start)
            val endBox = getBoundingBox((end - 1).coerceAtLeast(start))
            Rect(
                left = minOf(startBox.left, endBox.left),
                top = minOf(startBox.top, endBox.top),
                right = maxOf(startBox.right, endBox.right),
                bottom = maxOf(startBox.bottom, endBox.bottom),
            )
        }
}
