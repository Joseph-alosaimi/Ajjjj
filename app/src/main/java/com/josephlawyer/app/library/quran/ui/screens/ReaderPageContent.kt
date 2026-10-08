@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
package com.josephlawyer.app.library.quran.ui.screens

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josephlawyer.app.library.quran.data.ArabicText
import com.josephlawyer.app.library.quran.data.QuranStructure
import com.josephlawyer.app.library.quran.data.Surah
import com.josephlawyer.app.library.quran.data.Verse
import com.josephlawyer.app.library.quran.ui.components.CircleAyahBadge
import com.josephlawyer.app.library.quran.ui.components.MushafStyle
import com.josephlawyer.app.library.quran.ui.components.MushafPageSeparator
import com.josephlawyer.app.library.quran.ui.components.MushafText
import com.josephlawyer.app.library.quran.ui.components.PageOrnament
import com.josephlawyer.app.library.quran.ui.components.SajdaAyahs
import com.josephlawyer.app.library.quran.ui.components.SajdaChip
import com.josephlawyer.app.library.quran.ui.components.SurahOpening
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

// ─────────────────────────── أوضاع عرض المصحف والسور ───────────────────────────

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MushafPager(
    listState: androidx.compose.foundation.lazy.LazyListState,
    style: MushafStyle,
    script: String,
    bookmarked: Set<Int>,
    highlightedAyahs: Set<Int>,
    selectedKey: Int?,
    pageCache: SnapshotStateMap<Int, List<Verse>>,
    pageVerses: suspend (Int) -> List<Verse>,
    surahNameOf: (Int) -> String,
    onTapVerse: (Verse) -> Unit,
) {
    // ذاكرة الصفحات المحمّلة (مرفوعة إلى الشاشة): الصفحات التي مرّت سابقًا تُعرض فورًا دون مؤشر تحميل
    // ودون تغيّر في الارتفاع، ما يمنع التقطّع والقفز أثناء التمرير السريع.
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(style.header.copy(alpha = 0.08f)),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
    ) {
        items(count = PAGE_COUNT, key = { it + 1 }) { idx ->
            val page = idx + 1
            PageBlock(
                page = page,
                style = style,
                script = script,
                bookmarked = bookmarked,
                highlightedAyahs = highlightedAyahs,
                selectedKey = selectedKey,
                cached = pageCache[page],
                pageVerses = pageVerses,
                onLoaded = { pageCache[page] = it },
                surahNameOf = surahNameOf,
                onTapVerse = onTapVerse,
            )
        }
    }
}

@Composable
private fun PageBlock(
    page: Int,
    style: MushafStyle,
    script: String,
    bookmarked: Set<Int>,
    highlightedAyahs: Set<Int>,
    selectedKey: Int?,
    cached: List<Verse>?,
    pageVerses: suspend (Int) -> List<Verse>,
    onLoaded: (List<Verse>) -> Unit,
    surahNameOf: (Int) -> String,
    onTapVerse: (Verse) -> Unit,
) {
    // ملاحظة: produceState يحتفظ بقيمته القديمة عند تغيّر المفاتيح ولا يُعيدها إلى initialValue.
    // عند تبديل رسم النص تُصفَّر ذاكرة الصفحات (تُبنى لكل رسم) فيصبح cached=null بينما تبقى
    // القيمة القديمة — لذلك نعيد التحميل أيضًا عندما تكون الذاكرة مقرؤة فارغة (تبديل الرسم)
    // فيتحدّث النص المعروض فورًا دون الحاجة إلى التمرير أو إعادة فتح الصفحة.
    val verses by produceState<List<Verse>?>(initialValue = cached, page, script) {
        if (value == null || cached == null) {
            val loaded = pageVerses(page)
            value = loaded
            onLoaded(loaded)
        }
    }
    val loaded = verses
    if (loaded == null) {
        // عنصر نائب بارتفاع تقريبي لصفحة مصحف (≈١٥ سطرًا) حتى لا يقفز التمرير عند اكتمال التحميل
        val estimated = (style.lineHeight.value * 15f + 150f).dp
        Box(
            Modifier
                .fillMaxWidth()
                .height(estimated),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(28.dp),
                strokeWidth = 2.5.dp,
                color = style.marker,
            )
        }
        return
    }
    if (loaded.isEmpty()) return

    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .padding(horizontal = 6.dp),
    ) {
        // الفاصل الزخرفي الفاخر بين الصفحات: السورة | الجزء | الحزب | الربع | رقم الصفحة
        val head = loaded.first()
        val headQuarter = QuranStructure.quarterIndexAt(head.surahNumber, head.number)
        MushafPageSeparator(
            surahName = surahNameOf(head.surahNumber),
            juz = QuranStructure.juzOfQuarter(headQuarter),
            hizb = QuranStructure.hizbOfQuarter(headQuarter),
            quarter = headQuarter,
            page = page,
        )
        val groups = remember(loaded) { loaded.groupBy { it.surahNumber }.toList() }
        groups.forEach { (surahNumber, group) ->
            if (group.firstOrNull()?.number == 1) {
                SurahOpening(
                    surahNumber = surahNumber,
                    surahName = surahNameOf(surahNumber),
                    style = style,
                )
            }
            MushafText(
                verses = group,
                style = style,
                bookmarked = bookmarked,
                highlightedAyahs = highlightedAyahs,
                showInlineMarkers = false,
                onTapVerse = onTapVerse,
                modifier = Modifier.fillMaxWidth(),
                selectedKey = selectedKey,
            )
        }
        PageOrnament(page, style)
    }
}

@Composable
internal fun SurahFlow(
    listState: androidx.compose.foundation.lazy.LazyListState,
    surah: Surah?,
    verses: List<Verse>,
    loading: Boolean,
    style: MushafStyle,
    bookmarked: Set<Int>,
    highlightedAyahs: Set<Int>,
    selectedKey: Int?,
    showTranslation: Boolean,
    onTapVerse: (Verse) -> Unit,
) {
    if (loading && verses.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = style.marker)
        }
        return
    }
    val chunks = remember(verses) { verses.groupBy { it.page }.toList() }
    val chunkVerticalPad = (8 * style.paragraphSpacing).dp
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 120.dp),
    ) {
        item(key = "header") { SurahHeaderCard(surah, style) }
        items(chunks, key = { it.first }) { (_, group) ->
            MushafText(
                verses = group,
                style = style,
                bookmarked = bookmarked,
                highlightedAyahs = highlightedAyahs,
                showInlineMarkers = true,
                onTapVerse = onTapVerse,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = chunkVerticalPad),
                selectedKey = selectedKey,
            )
        }
        if (showTranslation) {
            items(verses, key = { "t${it.number}" }) { v ->
                Text(
                    text = "${ArabicText.toEastern(v.number)}. ${v.textEn}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = (4 * style.paragraphSpacing).dp),
                )
            }
        }
    }
}

@Composable
internal fun VerseList(
    listState: androidx.compose.foundation.lazy.LazyListState,
    surah: Surah?,
    verses: List<Verse>,
    loading: Boolean,
    style: MushafStyle,
    bookmarked: Set<Int>,
    highlightedAyahs: Set<Int>,
    selectedKey: Int?,
    showTranslation: Boolean,
    onTapVerse: (Verse) -> Unit,
) {
    if (loading && verses.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = style.marker)
        }
        return
    }
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 120.dp),
    ) {
        item(key = "header") { SurahHeaderCard(surah, style) }
        items(verses, key = { it.number }) { verse ->
            VerseRow(
                verse = verse,
                style = style,
                bookmarked = bookmarked.contains(verse.surahNumber * 1000 + verse.number),
                highlighted = highlightedAyahs.contains(verse.surahNumber * 1000 + verse.number),
                selected = selectedKey == verse.surahNumber * 1000 + verse.number,
                showTranslation = showTranslation,
                onClick = { onTapVerse(verse) },
            )
        }
    }
}

@Composable
fun SurahHeaderCard(surah: Surah?, style: MushafStyle? = null) {
    val verticalPad = (12 * (style?.paragraphSpacing ?: 1.0f)).dp
    val innerPad = (16 * (style?.paragraphSpacing ?: 1.0f)).dp
    val font = style?.fontFamily
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = verticalPad)
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(20.dp))
            .padding(innerPad),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("۞", color = com.josephlawyer.app.library.quran.ui.theme.Gold, fontSize = 22.sp)
        Text(
            surah?.nameAr ?: "",
            fontFamily = font,
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            "${surah?.transliteration ?: ""}  •  ${surah?.revelationAr ?: ""}  •  ${ArabicText.toEastern(surah?.versesCount ?: 0)} آية",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (surah != null && surah.number != 1 && surah.number != 9) {
            Spacer(Modifier.height((10 * (style?.paragraphSpacing ?: 1.0f)).dp))
            Text(
                "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ",
                fontFamily = font,
                fontSize = 24.sp,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VerseRow(
    verse: Verse,
    style: MushafStyle,
    bookmarked: Boolean,
    highlighted: Boolean,
    selected: Boolean,
    showTranslation: Boolean,
    onClick: () -> Unit,
) {
    val sajda = verse.sajda || SajdaAyahs.isSajda(verse.surahNumber, verse.number)
    val rowVerticalPad = (10 * style.paragraphSpacing).dp
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onClick)
            .background(
                when {
                    highlighted -> style.marker.copy(alpha = 0.18f)
                    bookmarked -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                    else -> MaterialTheme.colorScheme.background
                },
            )
            .padding(horizontal = 16.dp, vertical = rowVerticalPad),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircleAyahBadge(verse.number)
            Spacer(Modifier.width(8.dp))
            if (sajda) SajdaChip()
            Spacer(Modifier.weight(1f))
            Text(
                "ص ${ArabicText.toEastern(verse.page)}  •  جزء ${ArabicText.toEastern(verse.juz)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height((6 * style.paragraphSpacing).dp))
        MushafText(
            verses = listOf(verse),
            style = style,
            bookmarked = emptySet(),
            highlightedAyahs = emptySet(),
            showInlineMarkers = false,
            onTapVerse = { onClick() },
            modifier = Modifier.fillMaxWidth(),
            // تمييز نص الآية المحدّدة بنفس لون التحديد في «صفحات المصحف»
            selectedKey = if (selected) verse.surahNumber * 1000 + verse.number else null,
        )
        if (showTranslation) {
            Spacer(Modifier.height((6 * style.paragraphSpacing).dp))
            Text(
                verse.textEn,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
