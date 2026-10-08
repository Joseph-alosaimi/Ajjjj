@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
package com.josephlawyer.app.library.quran.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josephlawyer.app.library.quran.data.ArabicText
import com.josephlawyer.app.library.quran.data.ImlaaSource
import com.josephlawyer.app.library.quran.data.JuzInfo
import com.josephlawyer.app.library.quran.data.QuranStructure
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

// ─────────────────────────── حوار الانتقال وورقة الفهرس ───────────────────────────

/**
 * نافذة انتقال ذكية بحسب وضع العرض:
 * - «مصحف بالصفحات»: انتقال إلى رقم صفحة (١–٦٠٤) أو بداية جزء.
 * - «السورة متصلة» و«قائمة آيات»: انتقال إلى رقم آية داخل السورة الحالية.
 */
@Composable
internal fun JumpDialog(
    mode: String,
    currentPage: Int,
    currentAyah: Int,
    maxAyah: Int,
    onDismiss: () -> Unit,
    onJumpPage: (Int) -> Unit,
    onJumpAyah: (Int) -> Unit,
) {
    val isMushaf = mode == "mushaf" || mode == READING_MODE_IMAD
    var text by rememberSaveable(isMushaf) {
        mutableStateOf(if (isMushaf) currentPage.toString() else currentAyah.toString())
    }
    val bound = if (isMushaf) PAGE_COUNT else maxAyah
    val parsed = normalizeDigits(text).toIntOrNull()?.coerceIn(1, bound)
        ?: (if (isMushaf) currentPage else currentAyah)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isMushaf) "الانتقال إلى صفحة" else "الانتقال إلى آية") },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { input ->
                        text = normalizeDigits(input).filter { c -> c.isDigit() }.take(4)
                    },
                    label = {
                        Text(
                            if (isMushaf) "رقم الصفحة ١ – ٦٠٤"
                            else "رقم الآية ١ – ${ArabicText.toEastern(maxAyah)}",
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (isMushaf) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "أو اختر الجزء:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        (1..30).forEach { juz ->
                            val (s, a) = QuranStructure.juzStart(juz)
                            Surface(
                                onClick = { onJumpPage(QuranStructure.pageIndexAt(s, a)) },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    ArabicText.toEastern(juz),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { if (isMushaf) onJumpPage(parsed) else onJumpAyah(parsed) }) { Text("اذهب") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        },
    )
}

/** تحويل الأرقام العربية-الهندية إلى أرقام غربية للتحليل */
private fun normalizeDigits(input: String): String {
    val sb = StringBuilder(input.length)
    for (c in input) {
        val v = when (c) {
            in '٠'..'٩' -> c - '٠'
            in '۰'..'۹' -> c - '۰'
            else -> null
        }
        sb.append(if (v != null) ('0' + v) else c)
    }
    return sb.toString()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReaderIndexSheet(
    juzList: List<JuzInfo>,
    surahNameOf: (Int) -> String,
    onOpen: (Int, Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var tab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    val tabs = listOf("السور", "الأجزاء", "الأحزاب", "الأرباع", "الصفحات")

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxHeight(0.88f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "فهرس القرآن الكريم",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                TextButton(onClick = onDismiss) {
                    Text("إغلاق")
                }
            }

            Spacer(Modifier.height(8.dp))

            TabRow(selectedTabIndex = tab) {
                tabs.forEachIndexed { i, label ->
                    Tab(
                        selected = tab == i,
                        onClick = { tab = i },
                    ) {
                        // بلا حواف أفقية افتراضية حتى لا تنكسر كلمة «الصفحات» على سطرين
                        Text(
                            label,
                            fontSize = 12.sp,
                            fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Visible,
                            modifier = Modifier.padding(horizontal = 2.dp, vertical = 14.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            when (tab) {
                0 -> {
                    // فهرس السور من المصدر المحمّل أو الفهرس الثابت المدمج — لا اتصال شبكي على الخيط الرئيسي
                    val surahs = remember { ImlaaSource.surahs }
                    val filtered = remember(searchQuery) {
                        if (searchQuery.isBlank()) surahs
                        else surahs.filter { it.nameAr.contains(searchQuery) || it.number.toString().contains(searchQuery) }
                    }
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("ابحث عن سورة…", fontSize = 12.sp) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(bottom = 24.dp),
                    ) {
                        items(filtered, key = { it.number }) { s ->
                            Surface(
                                onClick = { onOpen(s.number, 1) },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            ArabicText.toEastern(s.number),
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(s.nameAr, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            "${s.revelationAr} • ${ArabicText.toEastern(s.versesCount)} آية",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    val list = if (juzList.isNotEmpty()) juzList else remember {
                        (1..30).map { j ->
                            val q = (j - 1) * 8 + 1
                            val (s, a) = QuranStructure.quarterStarts[q - 1]
                            JuzInfo(j, s, a, surahNameOf(s), 0)
                        }
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(bottom = 24.dp),
                    ) {
                        items(list, key = { it.number }) { juz ->
                            Surface(
                                onClick = { onOpen(juz.startSurah, juz.startAyah) },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            ArabicText.toEastern(juz.number),
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text("الجزء ${ArabicText.toEastern(juz.number)}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            "يبدأ من سورة ${juz.startSurahName} — آية ${ArabicText.toEastern(juz.startAyah)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                2 -> {
                    val entries = remember(surahNameOf) {
                        (1..QuranStructure.HIZB_COUNT).map { hizb ->
                            val quarter = (hizb - 1) * 4 + 1
                            val (s, a) = QuranStructure.quarterStarts[quarter - 1]
                            Pair(hizb, Pair(s, a))
                        }
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(bottom = 24.dp),
                    ) {
                        items(entries, key = { it.first }) { (hizb, sa) ->
                            val (s, a) = sa
                            Surface(
                                onClick = { onOpen(s, a) },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            ArabicText.toEastern(hizb),
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text("الحزب ${ArabicText.toEastern(hizb)}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            "سورة ${surahNameOf(s)} — آية ${ArabicText.toEastern(a)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                3 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        contentPadding = PaddingValues(bottom = 24.dp),
                    ) {
                        items(QuranStructure.quarterStarts.size, key = { it }) { i ->
                            val q = i + 1
                            val (s, a) = QuranStructure.quarterStarts[i]
                            Surface(
                                onClick = { onOpen(s, a) },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        "الربع ${ArabicText.toEastern(q)}",
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.width(68.dp),
                                    )
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            "سورة ${surahNameOf(s)} — آية ${ArabicText.toEastern(a)}",
                                            style = MaterialTheme.typography.bodySmall,
                                        )
                                        Text(
                                            "الجزء ${ArabicText.toEastern(QuranStructure.juzOfQuarter(q))} • الحزب ${ArabicText.toEastern(QuranStructure.hizbOfQuarter(q))}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                        columns = androidx.compose.foundation.lazy.grid.GridCells.Adaptive(minSize = 80.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(bottom = 24.dp),
                    ) {
                        items(QuranStructure.pageStarts.size, key = { it }) { i ->
                            val page = i + 1
                            val (s, a) = QuranStructure.pageStarts[i]
                            Surface(
                                onClick = { onOpen(s, a) },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            ) {
                                Column(
                                    modifier = Modifier.padding(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(
                                        ArabicText.toEastern(page),
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Text(
                                        surahNameOf(s),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
