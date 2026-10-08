package com.josephlawyer.app.library.quran.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Button
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.josephlawyer.app.R
import com.josephlawyer.app.library.quran.data.ArabicText
import com.josephlawyer.app.library.quran.data.Reciter
import com.josephlawyer.app.library.quran.ui.theme.Gold
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReciterPickerSheet(
    reciters: List<Reciter>,
    selectedId: Int?,
    favIds: Set<Int>,
    onDismiss: () -> Unit,
    onSelect: (Reciter) -> Unit,
    onToggleFav: (Int) -> Unit,
    downloadedCounts: Map<Int, Int> = emptyMap(),
) {
    // نافذة ثابتة (قرار مقصود): لا تُغلق بالسحب ولا بلمس الخلفية، لكن زر الرجوع
    // وزر «إلغاء» يغلقانها دائمًا — بينما الاعتماد النهائي يبقى عبر زر «حفظ».
    // دورة الإغلاق موحّدة: كل المسارات (إلغاء/حفظ/رجوع) تمر عبر dismiss()
    // الذي يُخفي الورقة بحركة سلسة ثم يستدعي المعالج المطلوب مرة واحدة.
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    fun dismiss(action: () -> Unit = onDismiss) {
        scope.launch { sheetState.hide() }.invokeOnCompletion { action() }
    }
    // الاختيار المؤقت: يُعتمد فقط عند الضغط على «حفظ»
    var pendingId by remember(selectedId) { mutableStateOf(selectedId) }
    var query by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf(0) } // 0 = الكل، 1 = المفضلة، 2 = المحمّلة
    val filtered = remember(query, reciters, favIds, filterMode, downloadedCounts) {
        val q = ArabicText.normalize(query)
        val base = if (q.isBlank()) reciters else reciters.filter {
            ArabicText.normalize(it.nameAr).contains(q) ||
                it.nameEn.contains(query, ignoreCase = true) ||
                ArabicText.normalize(it.rewayaAr).contains(q)
        }
        val tabbed = when (filterMode) {
            1 -> base.filter { it.id in favIds }
            2 -> base.filter { (downloadedCounts[it.id] ?: 0) > 0 }
            else -> base
        }
        // ترتيب أبجدي ثابت بحسب الاسم — لا يتغيّر عند التفضيل أو الاختيار أو التحميل
        tabbed.sortedBy { it.nameAr }
    }
    // إظهار القارئ المختار في موضعه مباشرة عند فتح النافذة (مع بقاء الترتيب الأبجدي ثابتًا)
    val listState = rememberLazyListState()
    LaunchedEffect(Unit) {
        val idx = filtered.indexOfFirst { it.id == pendingId }
        if (idx > 0) listState.scrollToItem(idx)
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetGesturesEnabled = false,
        dragHandle = null,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = true),
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxHeight(0.92f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.quran_choose_reciter_count, ArabicText.toEastern(reciters.size)),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { dismiss() }) { Text(stringResource(R.string.quran_cancel)) }
                Button(
                    onClick = {
                        val chosen = pendingId?.let { id -> reciters.firstOrNull { it.id == id } }
                        if (chosen != null && chosen.id != selectedId) dismiss { onSelect(chosen) }
                        else dismiss()
                    },
                ) { Text(stringResource(R.string.quran_bookmark), fontWeight = FontWeight.Bold) }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(R.string.quran_search_reciter_riwaya_hint)) },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    stringResource(R.string.quran_all),
                    stringResource(R.string.quran_favorites),
                    stringResource(R.string.quran_downloaded),
                ).forEachIndexed { index, label ->
                    FilterChip(
                        selected = filterMode == index,
                        onClick = { filterMode = index },
                        label = { Text(label, fontSize = 11.sp) },
                        modifier = Modifier.height(32.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(
                    stringResource(R.string.quran_reciter_count_short, ArabicText.toEastern(filtered.size)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            Spacer(Modifier.height(6.dp))
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(filtered, key = { it.id }) { reciter ->
                    val selected = reciter.id == pendingId
                    val fav = reciter.id in favIds
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (selected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surface,
                            )
                            .clickable { pendingId = reciter.id }
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BoxLetter(reciter.nameAr.firstOrNull()?.toString() ?: stringResource(R.string.quran_reciter_letter))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                reciter.nameAr,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                reciter.rewayaAr,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val downloaded = downloadedCounts[reciter.id] ?: 0
                            if (downloaded > 0) {
                                Spacer(Modifier.height(2.dp))
                                Surface(
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                    shape = RoundedCornerShape(6.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    ) {
                                        Icon(
                                            Icons.Filled.OfflinePin,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(11.dp),
                                        )
                                        Spacer(Modifier.width(3.dp))
                                        Text(
                                            stringResource(R.string.quran_offline_surahs, ArabicText.toEastern(downloaded)),
                                            fontSize = 9.sp,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }
                        if (selected) {
                            Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = { onToggleFav(reciter.id) }) {
                            Icon(
                                imageVector = if (fav) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = stringResource(R.string.quran_favorite_badge),
                                tint = if (fav) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BoxLetter(letter: String) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Gold.copy(alpha = 0.2f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(letter, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
    }
}
