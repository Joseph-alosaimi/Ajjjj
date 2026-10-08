package com.josephlawyer.app.office.files
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.josephlawyer.app.R
import com.josephlawyer.app.core.data.LawyerSettings
import com.josephlawyer.app.core.data.OfficeFile
import com.josephlawyer.app.core.ui.components.EmptyState
import com.josephlawyer.app.core.util.Exporter
import com.josephlawyer.app.core.util.formatCaseNumber
import com.josephlawyer.app.office.viewmodel.AppViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import com.josephlawyer.app.office.components.InputFieldLabel

private val officeFileSortOptions = listOf("رقم الملف", "تاريخ الإضافة", "الموضوع", "اللون")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfficeFilesScreen(vm: AppViewModel, listState: LazyListState) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val paged by vm.pagedOfficeFiles.collectAsStateWithLifecycle(initialValue = emptyList())
    val cases by vm.cases.collectAsStateWithLifecycle()
    val clients by vm.clients.collectAsStateWithLifecycle()
    val lawyerName by LawyerSettings.getLawyerName(context).collectAsStateWithLifecycle(initialValue = "")
    val lawyerPhone by LawyerSettings.getLawyerPhone(context).collectAsStateWithLifecycle(initialValue = "")

    var showAdd by remember { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<OfficeFile?>(null) }
    var deleteTarget by remember { mutableStateOf<OfficeFile?>(null) }

    // === مربع بحث الملفات ===
    // rememberSaveable حتى تبقى كلمة البحث عند مغادرة التبويب والعودة إليه.
    // البحث مؤجّل (debounce) حتى لا يُنفّذ استعلام عند كل حرف يُكتب.
    var query by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(query) {
        kotlinx.coroutines.delay(300L)
        vm.setOfficeFileQuery(query.trim())
    }

    // الفرز الافتراضي: رقم الملف تصاعديًا، مع حفظ الاختيار في DataStore
    val savedSortBy by LawyerSettings.getOfficeFileSortBy(context).collectAsStateWithLifecycle(initialValue = "رقم الملف")
    val savedSortAscending by LawyerSettings.getOfficeFileSortAscending(context).collectAsStateWithLifecycle(initialValue = true)
    var sortBy by remember { mutableStateOf(savedSortBy) }
    var sortAscending by remember { mutableStateOf(savedSortAscending) }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var userTouchedSort by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(savedSortBy) { if (!userTouchedSort) sortBy = savedSortBy }
    LaunchedEffect(savedSortAscending) { if (!userTouchedSort) sortAscending = savedSortAscending }

    fun updateSort(newSortBy: String = sortBy, newAscending: Boolean = sortAscending) {
        userTouchedSort = true
        sortBy = newSortBy
        sortAscending = newAscending
        scope.launch { LawyerSettings.saveOfficeFileSort(context, newSortBy, newAscending) }
    }

    val sorted = remember(paged, sortBy, sortAscending) {
        when (sortBy) {
            "رقم الملف" -> if (sortAscending) paged.sortedBy { it.fileNumber } else paged.sortedByDescending { it.fileNumber }
            "الموضوع" -> if (sortAscending) paged.sortedBy { it.title } else paged.sortedByDescending { it.title }
            "اللون" -> {
                val cmp = compareBy<OfficeFile> { OfficeFileColors.rank(it.color) }
                    .thenBy { it.fileNumber }
                if (sortAscending) paged.sortedWith(cmp) else paged.sortedWith(cmp.reversed())
            }
            else -> if (sortAscending) paged.sortedBy { it.createdAt } else paged.sortedByDescending { it.createdAt }
        }
    }

    val exportFailedToast = stringResource(R.string.common_export_failed_toast)
    val exportReportTitle = stringResource(R.string.office_files_export_report_title)
    val exportFileName = stringResource(R.string.office_files_export_file_name)

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAdd = true },
                containerColor = MaterialTheme.colorScheme.secondary,
                icon = { Icon(Icons.Default.Folder, contentDescription = null) },
                text = { Text(stringResource(R.string.office_files_new_label)) },
            )
        },
    ) { pad ->
        if (sorted.isEmpty() && query.isBlank()) {
            Box(Modifier.padding(pad).fillMaxSize()) {
                EmptyState(
                    Icons.Default.Folder,
                    stringResource(R.string.office_files_empty_title),
                    stringResource(R.string.office_files_empty_subtitle),
                )
            }
        } else {
            Column(Modifier.padding(pad).fillMaxSize()) {
                // مربع البحث في ملفات المكتب
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.office_files_search_placeholder), style = MaterialTheme.typography.bodyMedium) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.common_clear_search_cd), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                )

                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ExposedDropdownMenuBox(
                        expanded = sortMenuExpanded,
                        onExpandedChange = { sortMenuExpanded = it },
                        modifier = Modifier.weight(1f),
                    ) {
                        OutlinedTextField(
                            value = com.josephlawyer.app.core.data.stableKeyLabel(sortBy),
                            onValueChange = {},
                            readOnly = true,
                            label = { com.josephlawyer.app.office.components.InputFieldLabel(stringResource(R.string.common_sort_by_label)) },
                            leadingIcon = {
                                Icon(Icons.Default.Sort, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = sortMenuExpanded) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium,
                        )
                        ExposedDropdownMenu(
                            expanded = sortMenuExpanded,
                            onDismissRequest = { sortMenuExpanded = false },
                        ) {
                            officeFileSortOptions.forEach { option ->
                                DropdownMenuItem(
                                    text = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(com.josephlawyer.app.core.data.stableKeyLabel(option), style = MaterialTheme.typography.bodyMedium)
                                            if (option == sortBy) {
                                                Spacer(Modifier.size(8.dp))
                                                Text("✓", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    },
                                    onClick = {
                                        updateSort(newSortBy = option)
                                        sortMenuExpanded = false
                                    },
                                )
                            }
                        }
                    }
                    Spacer(Modifier.size(8.dp))
                    IconButton(
                        onClick = { updateSort(newAscending = !sortAscending) },
                        colors = IconButtonDefaults.iconButtonColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            if (sortAscending) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Spacer(Modifier.size(8.dp))
                    IconButton(
                        onClick = {
                            scope.launch {
                                try {
                                    val all = vm.officeFilesForExport()
                                    val ordered = when (sortBy) {
                                        "رقم الملف" -> if (sortAscending) all.sortedBy { it.fileNumber } else all.sortedByDescending { it.fileNumber }
                                        "الموضوع" -> if (sortAscending) all.sortedBy { it.title } else all.sortedByDescending { it.title }
                                        "اللون" -> {
                                            val cmp = compareBy<OfficeFile> { OfficeFileColors.rank(it.color) }
                                                .thenBy { it.fileNumber }
                                            if (sortAscending) all.sortedWith(cmp) else all.sortedWith(cmp.reversed())
                                        }
                                        else -> if (sortAscending) all.sortedBy { it.createdAt } else all.sortedByDescending { it.createdAt }
                                    }
                                    val sections = ordered.map { f ->
                                        f.fileNumber to buildList {
                                            val colorOpt = OfficeFileColors.option(f.color)
                                            add(
                                                context.getString(
                                                    R.string.office_files_pdf_color,
                                                    "${colorOpt.emoji} ${context.getString(colorOpt.labelRes)}",
                                                ),
                                            )
                                            if (f.title.isNotBlank()) add(context.getString(R.string.office_files_pdf_subject, f.title))
                                            if (f.caseNumber.isNotBlank() || f.caseYear.isNotBlank()) {
                                                add(
                                                    context.getString(
                                                        R.string.office_files_pdf_case_no,
                                                        formatCaseNumber(f.caseNumber, f.caseYear),
                                                    ),
                                                )
                                            }
                                            if (f.caseType.isNotBlank()) add(context.getString(R.string.office_files_pdf_type, f.caseType))
                                            if (f.court.isNotBlank()) add(context.getString(R.string.office_files_pdf_court, f.court))
                                            if (f.clientName.isNotBlank()) add(context.getString(R.string.office_files_pdf_client, f.clientName))
                                            if (f.clientPhone.isNotBlank()) add(context.getString(R.string.office_files_pdf_phone, f.clientPhone))
                                            if (f.capacity.isNotBlank()) add(context.getString(R.string.office_files_pdf_capacity, f.capacity))
                                            if (f.opponent.isNotBlank()) add(context.getString(R.string.office_files_pdf_opponent, f.opponent))
                                            if (f.details.isNotBlank()) add(context.getString(R.string.office_files_pdf_details, f.details))
                                        }
                                    }
                                    val file = Exporter.buildPdf(
                                        context,
                                        exportFileName,
                                        exportReportTitle,
                                        sections,
                                        lawyerName,
                                        lawyerPhone,
                                    )
                                    Exporter.share(context, file, "application/pdf")
                                } catch (_: Exception) {
                                    android.widget.Toast.makeText(context, exportFailedToast, android.widget.Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        colors = IconButtonDefaults.iconButtonColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = stringResource(R.string.common_export_pdf_cd), tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(24.dp))
                    }
                }

                if (sorted.isEmpty()) {
                    // لا توجد نتائج مطابقة لكلمة البحث — يبقى مربع البحث ظاهرًا لمسحها
                    Box(Modifier.fillMaxSize()) {
                        EmptyState(Icons.Default.Search, stringResource(R.string.common_search_no_results_title), stringResource(R.string.common_search_no_results_subtitle))
                    }
                    return@Column
                }

                var appliedListSortKey by rememberSaveable { mutableStateOf("$sortBy|$sortAscending") }
                LaunchedEffect(sortBy, sortAscending) {
                    val newKey = "$sortBy|$sortAscending"
                    if (newKey != appliedListSortKey) {
                        listState.scrollToItem(0)
                        appliedListSortKey = newKey
                    }
                }
                LaunchedEffect(listState, sorted.size) {
                    snapshotFlow {
                        val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                        sorted.isNotEmpty() && lastVisible >= sorted.size - 5
                    }
                        .distinctUntilChanged()
                        .filter { it }
                        .collect { vm.loadMoreOfficeFiles() }
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(sorted, key = { it.id }) { f ->
                        OfficeFileCard(
                            file = f,
                            onEdit = { editTarget = f },
                            onDelete = { deleteTarget = f },
                        )
                    }
                    item { Spacer(Modifier.height(70.dp)) }
                }
            }
        }
    }

    val f = deleteTarget
    if (f != null) {
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(stringResource(R.string.office_files_delete_dialog_title)) },
            text = { Text(stringResource(R.string.office_files_delete_confirm, f.fileNumber, f.title.ifBlank { "—" })) },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.deleteOfficeFile(f)
                        deleteTarget = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text(stringResource(R.string.common_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }

    if (showAdd) {
        OfficeFileFormDialog(
            initial = null,
            cases = cases,
            clients = clients,
            vm = vm,
            onDismiss = { showAdd = false },
            onSave = { vm.saveOfficeFile(it) },
        )
    }
    editTarget?.let { target ->
        OfficeFileFormDialog(
            initial = target,
            cases = cases,
            clients = clients,
            vm = vm,
            onDismiss = { editTarget = null },
            onSave = { vm.saveOfficeFile(it) },
        )
    }
}

@Composable
private fun OfficeFileCard(
    file: OfficeFile,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val colorOpt = OfficeFileColors.option(file.color)
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth(),
        onClick = onEdit,
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(colorOpt.swatch.copy(alpha = if (colorOpt.key == "white") 1f else 0.22f))
                    .border(
                        width = 1.5.dp,
                        color = if (colorOpt.key == "white") {
                            MaterialTheme.colorScheme.outline
                        } else {
                            colorOpt.swatch
                        },
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (colorOpt.key == "box") {
                    Text(colorOpt.emoji, fontSize = 18.sp)
                } else {
                    Icon(
                        Icons.Default.Folder,
                        contentDescription = null,
                        tint = if (colorOpt.key == "white" || colorOpt.key == "yellow") {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            colorOpt.swatch
                        },
                    )
                }
            }
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(50),
                    ) {
                        Text(
                            file.fileNumber,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                    Spacer(Modifier.size(6.dp))
                    Text(colorOpt.emoji, fontSize = 14.sp)
                    if (file.caseType.isNotBlank()) {
                        Spacer(Modifier.size(6.dp))
                        Text(
                            file.caseType,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    file.title.ifBlank { "—" },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = buildList {
                    if (file.caseNumber.isNotBlank() || file.caseYear.isNotBlank()) {
                        add(formatCaseNumber(file.caseNumber, file.caseYear))
                    }
                    if (file.clientName.isNotBlank()) add(file.clientName)
                    if (file.court.isNotBlank()) add(file.court)
                }.joinToString(" • ")
                if (meta.isNotBlank()) {
                    Text(
                        meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (file.opponent.isNotBlank()) {
                    Text(
                        stringResource(R.string.office_files_opponent_line, file.opponent),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.common_edit), tint = MaterialTheme.colorScheme.primary)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}
