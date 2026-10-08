package com.josephlawyer.app.library.quran.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.josephlawyer.app.R
import com.josephlawyer.app.library.quran.data.ArabicText
import com.josephlawyer.app.library.quran.data.JuzInfo
import com.josephlawyer.app.library.quran.data.QuranStructure
import com.josephlawyer.app.library.quran.ui.theme.Gold

private data class IndexEntry(
    val number: Int,
    val surah: Int,
    val ayah: Int,
    val surahName: String,
    val extra: String,
)

/**
 * فهرس المصحف: الأجزاء والأحزاب والأرباع والصفحات — للتنقل المباشر.
 */
@Composable
fun IndexScreen(
    juzList: List<JuzInfo>,
    surahNameOf: (Int) -> String,
    onOpen: (surah: Int, ayah: Int) -> Unit,
) {
    var tab by remember { mutableIntStateOf(0) }
    val tabs = listOf("الأجزاء", "الأحزاب", "الأرباع", "الصفحات")

    Column(Modifier.fillMaxSize()) {
        Text(
            "فهرس المصحف",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
        )
        Text(
            "انتقل مباشرة إلى أي جزء أو حزب أو ربع أو صفحة",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        Spacer(Modifier.height(8.dp))
        TabRow(selectedTabIndex = tab) {
            tabs.forEachIndexed { i, label ->
                Tab(
                    selected = tab == i,
                    onClick = { tab = i },
                    text = { Text(label, fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Normal) },
                )
            }
        }
        when (tab) {
            0 -> JuzTab(juzList, onOpen)
            1 -> HizbTab(surahNameOf, onOpen)
            2 -> QuarterTab(surahNameOf, onOpen)
            else -> PagesTab(surahNameOf, onOpen)
        }
    }
}

@Composable
private fun JuzTab(juzList: List<JuzInfo>, onOpen: (Int, Int) -> Unit) {
    if (juzList.isEmpty()) {
        LoadingBox()
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(juzList, key = { it.number }) { juz ->
            IndexRow(
                badge = ArabicText.toEastern(juz.number),
                title = stringResource(R.string.quran_juz_n, ArabicText.toEastern(juz.number)),
                subtitle = stringResource(
                    R.string.quran_juz_start,
                    juz.startSurahName,
                    ArabicText.toEastern(juz.startAyah),
                ),
                extra = stringResource(R.string.quran_ayah_count_only, ArabicText.toEastern(juz.verseCount)),
                onClick = { onOpen(juz.startSurah, juz.startAyah) },
            )
        }
    }
}

@Composable
private fun HizbTab(surahNameOf: (Int) -> String, onOpen: (Int, Int) -> Unit) {
    val context = LocalContext.current
    val entries = remember(surahNameOf, context) {
        (1..QuranStructure.HIZB_COUNT).map { hizb ->
            val quarter = (hizb - 1) * 4 + 1
            val (s, a) = QuranStructure.quarterStarts[quarter - 1]
            IndexEntry(
                number = hizb,
                surah = s,
                ayah = a,
                surahName = surahNameOf(s),
                extra = context.getString(
                    R.string.quran_juz_n,
                    ArabicText.toEastern(QuranStructure.juzOfQuarter(quarter)),
                ),
            )
        }
    }
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(entries, key = { it.number }) { e ->
            IndexRow(
                badge = ArabicText.toEastern(e.number),
                title = stringResource(R.string.quran_hizb_n, ArabicText.toEastern(e.number)),
                subtitle = stringResource(
                    R.string.quran_juz_start,
                    e.surahName,
                    ArabicText.toEastern(e.ayah),
                ),
                extra = e.extra,
                onClick = { onOpen(e.surah, e.ayah) },
            )
        }
    }
}

@Composable
private fun QuarterTab(surahNameOf: (Int) -> String, onOpen: (Int, Int) -> Unit) {
    val context = LocalContext.current
    val entries = remember(surahNameOf, context) {
        QuranStructure.quarterStarts.mapIndexed { i, (s, a) ->
            IndexEntry(
                number = i + 1,
                surah = s,
                ayah = a,
                surahName = surahNameOf(s),
                extra = context.getString(
                    R.string.quran_quarter_meta,
                    ArabicText.toEastern(QuranStructure.juzOfQuarter(i + 1)),
                    ArabicText.toEastern(QuranStructure.hizbOfQuarter(i + 1)),
                ),
            )
        }
    }
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items(entries, key = { it.number }) { e ->
            IndexRow(
                badge = ArabicText.toEastern(e.number),
                title = stringResource(R.string.quran_quarter_n, ArabicText.toEastern(e.number)),
                subtitle = stringResource(
                    R.string.quran_hizb_start,
                    e.surahName,
                    ArabicText.toEastern(e.ayah),
                ),
                extra = e.extra,
                compact = true,
                onClick = { onOpen(e.surah, e.ayah) },
            )
        }
    }
}

@Composable
private fun PagesTab(surahNameOf: (Int) -> String, onOpen: (Int, Int) -> Unit) {
    val entries = remember(surahNameOf) {
        QuranStructure.pageStarts.mapIndexed { i, (s, a) ->
            Triple(i + 1, s, a)
        }
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 104.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(entries, key = { it.first }) { (page, s, a) ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.clickable { onOpen(s, a) },
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        ArabicText.toEastern(page),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        surahNameOf(s),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        stringResource(R.string.quran_ayah_n, ArabicText.toEastern(a)),
                        style = MaterialTheme.typography.labelSmall,
                        color = Gold,
                    )
                }
            }
        }
    }
}

@Composable
private fun IndexRow(
    badge: String,
    title: String,
    subtitle: String,
    extra: String,
    compact: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 12.dp else 14.dp,
                vertical = if (compact) 8.dp else 12.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(if (compact) 40.dp else 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    badge,
                    style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(extra, style = MaterialTheme.typography.labelSmall, color = Gold)
            }
            Icon(Icons.Outlined.ChevronLeft, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun LoadingBox() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text("جاري التحميل…", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
