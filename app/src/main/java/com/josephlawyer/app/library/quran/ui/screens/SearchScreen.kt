package com.josephlawyer.app.library.quran.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.josephlawyer.app.R
import com.josephlawyer.app.library.quran.data.ArabicText
import com.josephlawyer.app.library.quran.data.SearchHit
import com.josephlawyer.app.library.quran.ui.theme.AmiriFont
import com.josephlawyer.app.library.quran.ui.theme.Gold

@Composable
fun SearchScreen(
    query: String,
    results: List<SearchHit>,
    searching: Boolean,
    history: List<String> = emptyList(),
    onQuery: (String) -> Unit,
    onOpen: (Int, Int) -> Unit,
    onRemoveHistory: (String) -> Unit = {},
    onClearHistory: () -> Unit = {},
) {
    var showClearHistoryDialog by remember { mutableStateOf(false) }
    var pendingDeleteTerm by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize()) {
        Text(
            stringResource(R.string.quran_search_quran),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
        )
        OutlinedTextField(
            value = query,
            onValueChange = onQuery,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            placeholder = { Text(stringResource(R.string.quran_search_ayah_hint)) },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            // زر مسح النص بالكامل بضغطة واحدة — يظهر يسار المربع (نهاية الحقل في RTL) عند وجود نص
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQuery("") }) {
                        Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.quran_clear_search))
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onQuery(query) }),
        )
        Text(
            stringResource(R.string.quran_search_ignores),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
        )
        when {
            searching -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            ArabicText.normalize(query).length < 2 -> {
                // سجل البحث: وظيفة مستقلة عن البحث الفوري — تظهر حين لا يوجد استعلام فعّال
                if (history.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.quran_min_chars), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 20.dp, end = 8.dp),
                    ) {
                        Icon(
                            Icons.Outlined.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            stringResource(R.string.quran_search_history),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { showClearHistoryDialog = true }) {
                            Icon(
                                Icons.Outlined.DeleteSweep,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.quran_clear_all))
                        }
                    }
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(history, key = { it }) { term ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onQuery(term) },
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(start = 12.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                                ) {
                                    Icon(
                                        Icons.Outlined.History,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        term,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(onClick = { pendingDeleteTerm = term }) {
                                        Icon(
                                            Icons.Outlined.Close,
                                            contentDescription = stringResource(R.string.quran_delete_from_history),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            results.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.quran_no_matching_ayahs), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            else -> {
                Text(
                    stringResource(R.string.quran_results_count, ArabicText.toEastern(results.size)),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                )
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(results, key = { "${it.surahNumber}:${it.ayah}" }) { hit ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier.clickable { onOpen(hit.surahNumber, hit.ayah) },
                        ) {
                            Column(Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        stringResource(
                                            R.string.quran_search_result_meta,
                                            hit.surahNameAr,
                                            ArabicText.toEastern(hit.ayah),
                                            ArabicText.toEastern(hit.juz),
                                        ),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Icon(Icons.Outlined.ArrowForward, contentDescription = null, tint = Gold)
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = highlighted(hit.textAr, query),
                                    fontFamily = AmiriFont,
                                    fontSize = 20.sp,
                                    lineHeight = 34.sp,
                                    textAlign = TextAlign.Start,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // تأكيد حذف عنصر واحد من السجل
    pendingDeleteTerm?.let { term ->
        AlertDialog(
            onDismissRequest = { pendingDeleteTerm = null },
            title = { Text(stringResource(R.string.quran_delete_from_history_title)) },
            text = { Text(stringResource(R.string.quran_delete_term_confirm, term)) },
            confirmButton = {
                TextButton(onClick = {
                    pendingDeleteTerm = null
                    onRemoveHistory(term)
                }) { Text(stringResource(R.string.quran_delete), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteTerm = null }) { Text(stringResource(R.string.quran_cancel)) }
            },
        )
    }

    // تأكيد مسح السجل بالكامل
    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            title = { Text(stringResource(R.string.quran_clear_history_title)) },
            text = { Text(stringResource(R.string.quran_clear_history_confirm, ArabicText.toEastern(history.size))) },
            confirmButton = {
                TextButton(onClick = {
                    showClearHistoryDialog = false
                    onClearHistory()
                }) { Text(stringResource(R.string.quran_clear_all), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) { Text(stringResource(R.string.quran_cancel)) }
            },
        )
    }
}

@Composable
private fun highlighted(text: String, query: String) = buildAnnotatedString {
    val stripped = ArabicText.stripTashkeel(text)
    val nQ = ArabicText.normalize(query)
    if (nQ.isEmpty()) {
        append(stripped)
        return@buildAnnotatedString
    }
    // تطبيع النص المعروض مع خريطة فهارس تربط كل حرف مطبَّع بموضعه الأصلي،
    // فيقع التظليل على الكلمة الصحيحة تمامًا مهما اختلفت الهمزات والفراغات.
    val (norm, map) = ArabicText.normalizeWithMap(stripped)
    val idx = norm.indexOf(nQ)
    if (idx < 0 || map.isEmpty()) {
        append(stripped)
        return@buildAnnotatedString
    }
    val start = map[idx.coerceIn(0, map.size - 1)]
    val endNorm = (idx + nQ.length - 1).coerceIn(0, map.size - 1)
    val end = (map[endNorm] + 1).coerceAtMost(stripped.length)
    append(stripped.substring(0, start))
    withStyle(SpanStyle(color = Gold, fontWeight = FontWeight.Bold, background = MaterialTheme.colorScheme.primaryContainer)) {
        append(stripped.substring(start, end))
    }
    append(stripped.substring(end))
}
