/**
 * SearchHistoryRow - شريط سجل عمليات البحث السابقة
 *
 * يُستخدم في دليل المحامين ودليل النقض معًا. يعرض آخر المصطلحات التي بُحث عنها
 * كشرائح قابلة للنقر (لإعادة البحث) مع إمكانية حذف مصطلح واحد أو مسح السجل كاملًا.
 */
package com.josephlawyer.app.online
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.josephlawyer.app.R

@Composable
fun SearchHistoryRow(
    history: List<String>,
    onSelect: (String) -> Unit,
    onRemove: (String) -> Unit,
    onClearAll: () -> Unit,
) {
    if (history.isEmpty()) return

    var pendingRemove by remember { mutableStateOf<String?>(null) }
    var confirmClearAll by remember { mutableStateOf(false) }
    // السجل مخفي افتراضيًا لتوفير أكبر مساحة ممكنة لنتائج البحث.
    var historyVisible by rememberSaveable { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Default.History,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(6.dp))
        Text(
            stringResource(R.string.search_history_count, history.size),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.weight(1f))
        if (historyVisible) {
            TextButton(onClick = { confirmClearAll = true }) {
                Text(stringResource(R.string.search_history_clear_all), style = MaterialTheme.typography.labelMedium)
            }
        }
        IconButton(onClick = { historyVisible = !historyVisible }) {
            Icon(
                // الأيقونة تعبّر عن الحالة الحالية: عين عادية عند ظهور السجل،
                // وعين مشطوبة عند إخفائه.
                if (historyVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                contentDescription = if (historyVisible) stringResource(R.string.search_history_hide_cd) else stringResource(R.string.search_history_show_cd),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }

    if (historyVisible) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(history, key = { it }) { term ->
                SuggestionChip(
                    onClick = { onSelect(term) },
                    label = {
                        Text(
                            term,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    },
                    icon = {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = stringResource(R.string.search_history_remove_item_cd),
                            modifier = Modifier
                                .size(16.dp)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { pendingRemove = term },
                                ),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    colors = SuggestionChipDefaults.suggestionChipColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
    }

    pendingRemove?.let { term ->
        AlertDialog(
            onDismissRequest = { pendingRemove = null },
            title = { Text(stringResource(R.string.search_history_remove_dialog_title)) },
            text = { Text(stringResource(R.string.search_history_remove_dialog_message, term)) },
            confirmButton = {
                TextButton(onClick = {
                    onRemove(term)
                    pendingRemove = null
                }) { Text(stringResource(R.string.common_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemove = null }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }

    if (confirmClearAll) {
        AlertDialog(
            onDismissRequest = { confirmClearAll = false },
            title = { Text(stringResource(R.string.search_history_clear_all_dialog_title)) },
            text = { Text(stringResource(R.string.search_history_clear_all_dialog_message)) },
            confirmButton = {
                TextButton(onClick = {
                    onClearAll()
                    confirmClearAll = false
                }) { Text(stringResource(R.string.search_history_clear_all)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearAll = false }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }
}
