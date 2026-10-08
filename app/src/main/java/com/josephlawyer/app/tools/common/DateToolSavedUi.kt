package com.josephlawyer.app.tools.common
import com.josephlawyer.app.tools.common.*
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.josephlawyer.app.R
import com.josephlawyer.app.core.data.LawyerSettings
import com.josephlawyer.app.core.data.SavedDateToolItem
import com.josephlawyer.app.core.ui.components.EmptyState
import com.josephlawyer.app.office.components.InputFieldLabel
import com.josephlawyer.app.office.components.SimpleSortControls
import com.josephlawyer.app.core.util.Exporter
import com.josephlawyer.app.core.util.formatDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun DateToolBookmarksButton(kind: String, onOpenSaved: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val items by LawyerSettings.getSavedDateTools(context).collectAsStateWithLifecycle(initialValue = emptyList())
    val count = remember(items, kind) { items.count { it.kind == kind } }
    IconButton(onClick = onOpenSaved, modifier = modifier) {
        if (count > 0) {
            BadgedBox(badge = { Badge { Text(count.toString()) } }) {
                Icon(
                    Icons.Default.Bookmarks,
                    contentDescription = stringResource(R.string.date_tools_saved_cd),
                )
            }
        } else {
            Icon(
                Icons.Default.Bookmarks,
                contentDescription = stringResource(R.string.date_tools_saved_cd),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateToolSavedScreen(kind: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val items by LawyerSettings.getSavedDateTools(context).collectAsStateWithLifecycle(initialValue = emptyList())
    val filtered = remember(items, kind) { items.filter { it.kind == kind } }
    val scope = rememberCoroutineScope()
    val officeName by LawyerSettings.getLawyerName(context).collectAsStateWithLifecycle(initialValue = "")
    val officePhone by LawyerSettings.getLawyerPhone(context).collectAsStateWithLifecycle(initialValue = "")

    // عنوان الصفحة يتضمن تسمية المحفوظات واسم الأداة
    val pageTitle = when (kind) {
        "converter" -> stringResource(R.string.date_tools_saved_title_converter)
        "duration" -> stringResource(R.string.date_tools_saved_title_duration)
        "mirath" -> "محفوظات حساب المواريث"
        else -> stringResource(R.string.date_tools_saved_title)
    }
    val pdfFileName = when (kind) {
        "converter" -> stringResource(R.string.date_tools_saved_pdf_name_converter)
        "duration" -> stringResource(R.string.date_tools_saved_pdf_name_duration)
        "mirath" -> "محفوظات_حساب_المواريث"
        else -> stringResource(R.string.date_tools_saved_pdf_name)
    }

    // مفاتيح ترتيب ثابتة (لا تعتمد على لغة الواجهة) حتى لا يختل rememberSaveable.
    val sortOptions = listOf(
        "date" to stringResource(R.string.date_tools_sort_by_date),
        "title" to stringResource(R.string.date_tools_sort_by_title),
    )
    val sortLabels = sortOptions.map { it.second }
    var sortByKey by rememberSaveable { mutableStateOf("date") }
    var sortAscending by rememberSaveable { mutableStateOf(false) }
    val sortByLabel = sortOptions.firstOrNull { it.first == sortByKey }?.second
        ?: stringResource(R.string.date_tools_sort_by_date)

    val sorted = remember(filtered, sortByKey, sortAscending) {
        val ordered = when (sortByKey) {
            "title" -> filtered.sortedBy { it.title }
            else -> filtered.sortedBy { it.savedAt }
        }
        if (sortAscending) ordered else ordered.asReversed()
    }

    var expandedIds by remember { mutableStateOf(setOf<Long>()) }
    var deleteTarget by remember { mutableStateOf<SavedDateToolItem?>(null) }
    var noteTarget by remember { mutableStateOf<SavedDateToolItem?>(null) }
    var noteDrafts by remember { mutableStateOf(mapOf<Long, String>()) }
    var exporting by remember { mutableStateOf(false) }

    fun itemPdfLines(item: SavedDateToolItem): List<String> {
        val allLines = item.body.lines().map { it.trim() }.filter { it.isNotEmpty() }
        // حذف السطر الأول (اسم الصفحة) من فقرات البيدي إف لأنه مُضمَّن في العنوان
        val lines = if (allLines.isNotEmpty()) allLines.drop(1).toMutableList() else mutableListOf()
        if (item.note.isNotBlank()) {
            lines += context.getString(R.string.date_tools_note_pdf_line, item.note)
        }
        return lines
    }

    fun itemClipboardText(item: SavedDateToolItem): String = buildString {
        appendLine(item.title)
        append(item.body.trim())
        if (item.note.isNotBlank()) {
            appendLine()
            appendLine()
            append(context.getString(R.string.date_tools_note_pdf_line, item.note))
        }
    }.trim()

    Scaffold(
        modifier = Modifier.navigationBarsPadding(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text(pageTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_cancel))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        },
    ) { pad ->
        if (filtered.isEmpty()) {
            EmptyState(
                Icons.Default.Bookmarks,
                stringResource(R.string.date_tools_saved_empty),
                stringResource(R.string.date_tools_saved_empty_subtitle),
            )
        } else {
            Column(Modifier.fillMaxSize().padding(pad)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.directory_saved_count, filtered.size),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = {
                            if (exporting || sorted.isEmpty()) return@IconButton
                            exporting = true
                            scope.launch {
                                try {
                                    val sections = sorted.map { it.title to itemPdfLines(it) }
                                    val file = withContext(Dispatchers.IO) {
                                        Exporter.buildPdf(
                                            context,
                                            pdfFileName,
                                            pageTitle,
                                            sections,
                                            officeName,
                                            officePhone,
                                        )
                                    }
                                    Exporter.share(context, file, "application/pdf")
                                } finally {
                                    exporting = false
                                }
                            }
                        },
                        enabled = !exporting,
                        colors = IconButtonDefaults.iconButtonColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        modifier = Modifier.size(44.dp),
                    ) {
                        Icon(
                            Icons.Default.PictureAsPdf,
                            contentDescription = stringResource(R.string.directory_export_list_pdf_cd),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                SimpleSortControls(
                    sortBy = sortByLabel,
                    options = sortLabels,
                    ascending = sortAscending,
                    onSortByChange = { label ->
                        sortByKey = sortOptions.firstOrNull { it.second == label }?.first ?: "date"
                    },
                    onToggleAscending = { sortAscending = !sortAscending },
                )

                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(sorted, key = { it.id }) { item ->
                        val expanded = item.id in expandedIds
                        SavedDateToolCard(
                            item = item,
                            expanded = expanded,
                            onToggleExpand = {
                                expandedIds = if (expanded) expandedIds - item.id else expandedIds + item.id
                            },
                            onCopy = {
                                copyToolText(
                                    context,
                                    pageTitle,
                                    itemClipboardText(item),
                                )
                            },
                            onExportPdf = {
                                if (exporting) return@SavedDateToolCard
                                exporting = true
                                scope.launch {
                                    try {
                                        val safeName = item.title.take(40).ifBlank {
                                            pdfFileName
                                        }
                                        val file = withContext(Dispatchers.IO) {
                                            Exporter.buildPdf(
                                                context,
                                                safeName,
                                                item.title,
                                                listOf(item.title to itemPdfLines(item)),
                                                officeName,
                                                officePhone,
                                            )
                                        }
                                        Exporter.share(context, file, "application/pdf")
                                    } finally {
                                        exporting = false
                                    }
                                }
                            },
                            onNote = { noteTarget = item },
                            onDelete = { deleteTarget = item },
                        )
                    }
                    item { Spacer(Modifier.height(8.dp)) }
                }
            }
        }
    }

    deleteTarget?.let { target ->
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surface,
            onDismissRequest = { deleteTarget = null },
            icon = { Icon(Icons.Default.Delete, contentDescription = null) },
            title = { Text(stringResource(R.string.directory_delete_saved_title)) },
            text = { Text(stringResource(R.string.date_tools_delete_saved_message, target.title)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            LawyerSettings.deleteSavedDateTool(context, target.id)
                            deleteTarget = null
                        }
                    },
                ) { Text(stringResource(R.string.common_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }

    noteTarget?.let { target ->
        var noteText by remember(target.id) {
            mutableStateOf(noteDrafts[target.id] ?: target.note)
        }
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surface,
            onDismissRequest = {
                noteDrafts = noteDrafts + (target.id to noteText)
                noteTarget = null
            },
            title = { Text(stringResource(R.string.date_tools_note_dialog_title, target.title)) },
            text = {
                OutlinedTextField(
                    value = noteText,
                    onValueChange = {
                        noteText = it
                        noteDrafts = noteDrafts + (target.id to it)
                    },
                    label = { InputFieldLabel(stringResource(R.string.directory_note_field_label)) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            LawyerSettings.updateSavedDateToolNote(context, target.id, noteText)
                            noteDrafts = noteDrafts - target.id
                            noteTarget = null
                        }
                    },
                ) { Text(stringResource(R.string.common_save)) }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        noteDrafts = noteDrafts + (target.id to noteText)
                        noteTarget = null
                    },
                ) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }
}

@Composable
private fun SavedDateToolCard(
    item: SavedDateToolItem,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onCopy: () -> Unit,
    onExportPdf: () -> Unit,
    onNote: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        onClick = onToggleExpand,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                            RoundedCornerShape(12.dp),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Default.Bookmarks,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        item.title.ifBlank { "—" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = if (expanded) 4 else 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(R.string.date_tools_saved_at, formatDate(item.savedAt)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline,
                    )
                }
                Icon(
                    if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (!expanded) {
                Spacer(Modifier.height(8.dp))
                Text(
                    item.body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Column {
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            item.body,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                    if (item.note.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                stringResource(R.string.date_tools_note_value, item.note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onCopy) {
                    Icon(
                        Icons.Default.ContentCopy,
                        contentDescription = stringResource(R.string.directory_copy_cd),
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(onClick = onExportPdf) {
                    Icon(
                        Icons.Default.PictureAsPdf,
                        contentDescription = stringResource(R.string.directory_export_pdf_cd),
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                }
                IconButton(onClick = onNote) {
                    Icon(
                        Icons.Default.EditNote,
                        contentDescription = stringResource(R.string.directory_note_cd),
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = stringResource(R.string.directory_delete_cd),
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

@Composable
fun DateToolSaveDialog(
    visible: Boolean,
    example: String,
    body: String,
    kind: String,
    onDismiss: () -> Unit,
) {
    if (!visible) return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var title by remember(visible) { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.date_tools_save_dialog_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.date_tools_save_name_label)) },
                    placeholder = {
                        Text(example, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f))
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Row {
                TextButton(
                    onClick = {
                        val name = title.trim()
                        if (name.isBlank() || saving) return@TextButton
                        saving = true
                        scope.launch {
                            LawyerSettings.addSavedDateTool(
                                context,
                                SavedDateToolItem(kind = kind, title = name, body = body),
                            )
                            onDismiss()
                        }
                    },
                    enabled = title.trim().isNotBlank() && !saving,
                ) { Text(stringResource(R.string.common_save)) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
            }
        },
        dismissButton = {},
    )
}
