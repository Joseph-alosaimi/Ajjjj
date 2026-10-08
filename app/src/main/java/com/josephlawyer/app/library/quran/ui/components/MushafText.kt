package com.josephlawyer.app.library.quran.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josephlawyer.app.R
import com.josephlawyer.app.library.quran.data.ArabicText
import com.josephlawyer.app.library.quran.data.QuranStructure
import com.josephlawyer.app.library.quran.data.Verse
import com.josephlawyer.app.library.quran.ui.theme.AmiriFont

/** نمط عرض نص المصحف */
data class MushafStyle(
    val fontSize: TextUnit,
    val lineHeight: TextUnit,
    val paragraphSpacing: Float = 1.0f,
    val fontFamily: FontFamily?,
    val ink: Color,
    val marker: Color,
    val header: Color,
    val justify: Boolean = true,
    val showMarkers: Boolean = true,
    val tashkeel: Boolean = true,
    /** لون تمييز الآية المحدّدة بالنقر (نفس أسلوب «صفحات المصحف»). */
    val selection: Color = marker.copy(alpha = 0.34f),
)

/** موضع آية داخل النص المتصل */
class VerseSpan(val verse: Verse, val range: IntRange)

class MushafContent(val text: AnnotatedString, val spans: List<VerseSpan>) {
    fun verseAt(offset: Int): Verse? =
        spans.firstOrNull { offset >= it.range.first - 2 && offset <= it.range.last + 8 }?.verse
}

/**
 * صيغ علامات المواضع داخل نص المصحف (الربع/الحزب/الجزء/الصفحة).
 * تُقرأ من ملف السترينق حسب لغة الواجهة ثم تُمرَّر إلى باني النص (وهو دالة غير قابلة للتركيب).
 */
data class MushafMarkerLabels(
    val quarterHizb: String,
    val juz: String,
    val page: String,
)

/**
 * يبني نصًا متصلًا للآيات: تتدفق الآيات كنص واحد متصل كما في المصحف،
 * مع زخرفة رقم الآية وعلامات الجزء/الحزب/الربع/الصفحة داخل النص.
 */
fun buildMushafContent(
    verses: List<Verse>,
    style: MushafStyle,
    bookmarked: Set<Int>,
    markerLabels: MushafMarkerLabels,
    highlightedAyahs: Set<Int> = emptySet(),
    showInlineMarkers: Boolean = true,
    selectedKey: Int? = null,
): MushafContent {
    val spans = mutableListOf<VerseSpan>()
    val builder = AnnotatedString.Builder()
    val ornamentSize = (style.fontSize.value * 0.78f).sp
    val markerSize = (style.fontSize.value * 0.62f).sp
    // محارف الزخرفة ﴿﴾ وعلامة السجدة ۩ لا تدعمها بعض خطوط الأجهزة —
    // عند اختيار «خط الجهاز» (fontFamily = null) تُعرض الزخارف بخط أميري المدمج
    // حتى لا تظهر مربعات أو رموز مفقودة، مع بقاء نص الآيات بخط الجهاز كما اختار المستخدم.
    val ornamentFamily = style.fontFamily ?: AmiriFont

    verses.forEachIndexed { idx, verse ->
        val prev = verses.getOrNull(idx - 1)

        if (style.showMarkers && showInlineMarkers && prev != null) {
            val markers = mutableListOf<String>()
            if (QuranStructure.isQuarterStart(verse.surahNumber, verse.number)) {
                val quarter = QuranStructure.quarterIndexAt(verse.surahNumber, verse.number)
                markers.add(
                    String.format(
                        markerLabels.quarterHizb,
                        ArabicText.toEastern(quarter),
                        ArabicText.toEastern(QuranStructure.hizbOfQuarter(quarter)),
                    ),
                )
            }
            if (verse.juz != prev.juz) {
                markers.add(String.format(markerLabels.juz, ArabicText.toEastern(verse.juz)))
            }
            if (QuranStructure.isPageStart(verse.surahNumber, verse.number)) {
                markers.add(String.format(markerLabels.page, ArabicText.toEastern(verse.page)))
            }
            if (markers.isNotEmpty()) {
                builder.append("\n\n")
                builder.pushStyle(
                    SpanStyle(
                        color = style.header,
                        fontFamily = ornamentFamily,
                        fontSize = markerSize,
                        fontWeight = FontWeight.Bold,
                        textDecoration = TextDecoration.None,
                    ),
                )
                builder.append("﴿ ${markers.joinToString("  ❖  ")} ﴾")
                builder.pop()
                builder.append("\n\n")
            }
        }

        val text = if (style.tashkeel) verse.textAr else ArabicText.stripTashkeel(verse.textAr)
        val start = builder.length
        val packed = verse.surahNumber * 1000 + verse.number
        val background = when {
            // الآية المحدّدة بالنقر — نفس لون التحديد في وضع «صفحات المصحف»
            packed == selectedKey -> style.selection
            packed in highlightedAyahs -> style.marker.copy(alpha = 0.25f)
            packed in bookmarked -> style.marker.copy(alpha = 0.12f)
            else -> Color.Transparent
        }

        builder.pushStyle(
            SpanStyle(
                color = style.ink,
                fontFamily = style.fontFamily,
                fontSize = style.fontSize,
                background = background,
            ),
        )
        builder.append(text)
        builder.append(" ")
        builder.pop()

        builder.pushStyle(
            SpanStyle(
                color = style.marker,
                fontFamily = ornamentFamily,
                fontSize = ornamentSize,
                fontWeight = FontWeight.Bold,
            ),
        )
        builder.append(ArabicText.ayahOrnament(verse.number))
        if (verse.sajda || SajdaAyahs.isSajda(verse.surahNumber, verse.number)) {
            builder.append(" ۩")
        }
        builder.pop()
        builder.append(" ")

        spans += VerseSpan(verse, start until builder.length)
    }

    return MushafContent(builder.toAnnotatedString(), spans)
}

/**
 * نص المصحف المتصل — تتصل الآيات ببعضها كسرد واحد، والضغط على أي آية يحددها.
 */
@Composable
fun MushafText(
    verses: List<Verse>,
    style: MushafStyle,
    bookmarked: Set<Int>,
    highlightedAyahs: Set<Int>,
    showInlineMarkers: Boolean,
    onTapVerse: (Verse) -> Unit,
    modifier: Modifier = Modifier,
    selectedKey: Int? = null,
) {
    val context = LocalContext.current
    val markerLabels = remember(context) {
        MushafMarkerLabels(
            quarterHizb = context.getString(R.string.quran_quarter_hizb_marker),
            juz = context.getString(R.string.quran_juz_n),
            page = context.getString(R.string.quran_page_n),
        )
    }
    val content = remember(
        verses, style.fontSize, style.lineHeight, style.fontFamily, style.ink,
        style.marker, style.header, style.justify, style.showMarkers, style.tashkeel,
        style.selection, bookmarked, highlightedAyahs, showInlineMarkers, selectedKey,
        markerLabels,
    ) {
        buildMushafContent(
            verses, style, bookmarked, markerLabels, highlightedAyahs, showInlineMarkers, selectedKey,
        )
    }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }

    BasicText(
        text = content.text,
        modifier = modifier.pointerInput(content) {
            detectTapGestures { pos ->
                layout?.let { lr ->
                    val off = lr.getOffsetForPosition(pos)
                    content.verseAt(off)?.let(onTapVerse)
                }
            }
        },
        style = TextStyle(
            color = style.ink,
            fontFamily = style.fontFamily,
            fontSize = style.fontSize,
            lineHeight = style.lineHeight,
            lineHeightStyle = LineHeightStyle(
                alignment = LineHeightStyle.Alignment.Center,
                trim = LineHeightStyle.Trim.None,
            ),
            textAlign = if (style.justify) TextAlign.Justify else TextAlign.Start,
        ),
        onTextLayout = { layout = it },
    )
}

/**
 * ترويسة سورة داخل النص المتصل — تظهر عند بدء سورة في منتصف صفحة.
 */
@Composable
fun SurahOpening(
    surahNumber: Int,
    surahName: String,
    style: MushafStyle,
    modifier: Modifier = Modifier,
) {
    val verticalPad = (10 * style.paragraphSpacing).dp
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = verticalPad),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxWidth().height(1.5.dp)) {
            val w = size.width
            val y = size.height / 2f
            drawLine(style.header.copy(alpha = 0.6f), androidx.compose.ui.geometry.Offset(0f, y), androidx.compose.ui.geometry.Offset(w, y), strokeWidth = 1.5.dp.toPx())
        }
        Spacer(Modifier.height((6 * style.paragraphSpacing).dp))
        BasicText(
            text = stringResource(R.string.quran_surah_name, surahName),
            style = TextStyle(
                color = style.marker,
                fontFamily = style.fontFamily,
                fontSize = (style.fontSize.value * 1.05f).sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                lineHeightStyle = LineHeightStyle(
                    alignment = LineHeightStyle.Alignment.Center,
                    trim = LineHeightStyle.Trim.None,
                ),
            ),
        )
        if (surahNumber != 1 && surahNumber != 9) {
            Spacer(Modifier.height((6 * style.paragraphSpacing).dp))
            BasicText(
                text = "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ",
                style = TextStyle(
                    color = style.ink,
                    fontFamily = style.fontFamily,
                    fontSize = (style.fontSize.value * 0.95f).sp,
                    textAlign = TextAlign.Center,
                    lineHeightStyle = LineHeightStyle(
                        alignment = LineHeightStyle.Alignment.Center,
                        trim = LineHeightStyle.Trim.None,
                    ),
                ),
            )
        }
        Spacer(Modifier.height((6 * style.paragraphSpacing).dp))
        androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxWidth().height(1.5.dp)) {
            val w = size.width
            val y = size.height / 2f
            drawLine(style.header.copy(alpha = 0.6f), androidx.compose.ui.geometry.Offset(0f, y), androidx.compose.ui.geometry.Offset(w, y), strokeWidth = 1.5.dp.toPx())
        }
    }
}

/** شارة رقم الصفحة أسفل كل صفحة داخل إطار مثمّن */
@Composable
fun PageOrnament(
    page: Int,
    style: MushafStyle,
    modifier: Modifier = Modifier,
) {
    val verticalPad = (8 * style.paragraphSpacing).dp
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = verticalPad),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxWidth().height(1.dp)) {
            val w = size.width
            val y = size.height / 2f
            drawLine(style.header.copy(alpha = 0.45f), androidx.compose.ui.geometry.Offset(w * 0.25f, y), androidx.compose.ui.geometry.Offset(w * 0.75f, y), strokeWidth = 1.dp.toPx())
        }
        Spacer(Modifier.height((8 * style.paragraphSpacing).dp))
        Box(contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(86.dp, 34.dp)) {
                val w = size.width
                val h = size.height
                val inset = h * 0.32f
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(inset, 0f)
                    lineTo(w - inset, 0f)
                    lineTo(w, h / 2f)
                    lineTo(w - inset, h)
                    lineTo(inset, h)
                    lineTo(0f, h / 2f)
                    close()
                }
                drawPath(path, style.marker.copy(alpha = 0.10f))
                drawPath(
                    path,
                    style.marker.copy(alpha = 0.85f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.4.dp.toPx()),
                )
            }
            BasicText(
                text = ArabicText.toEastern(page),
                style = TextStyle(
                    color = style.marker,
                    fontFamily = style.fontFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    lineHeightStyle = LineHeightStyle(
                        alignment = LineHeightStyle.Alignment.Center,
                        trim = LineHeightStyle.Trim.None,
                    ),
                ),
            )
        }
    }
}
