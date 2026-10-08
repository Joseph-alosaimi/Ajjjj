package com.josephlawyer.app.office.admin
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.josephlawyer.app.R
import com.josephlawyer.app.core.data.AdminTask
import com.josephlawyer.app.core.data.LawyerSettings
import com.josephlawyer.app.office.components.ChipSelector
import com.josephlawyer.app.office.components.DatePickerField
import com.josephlawyer.app.core.ui.components.EmptyState
import com.josephlawyer.app.office.components.FieldLabel
import com.josephlawyer.app.office.components.FormSheet
import com.josephlawyer.app.office.components.LabeledField
import com.josephlawyer.app.core.util.Exporter
import com.josephlawyer.app.core.util.FileManager
import com.josephlawyer.app.core.util.daysUntil
import com.josephlawyer.app.core.util.formatCaseNumber
import com.josephlawyer.app.core.util.formatDate
import com.josephlawyer.app.office.viewmodel.AppViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminTasksScreen(vm: AppViewModel, listState: LazyListState) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // المهام محمّلة تدريجيًا من قاعدة البيانات (دفعة محدودة تُوسَّع عند التمرير)
    val tasks by vm.pagedAdminTasks.collectAsStateWithLifecycle(initialValue = emptyList())
    val pinnedTasks by LawyerSettings.getPinnedAdminTasks(context).collectAsStateWithLifecycle(initialValue = emptySet())
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val cases by vm.cases.collectAsStateWithLifecycle()
    val clients by vm.clients.collectAsStateWithLifecycle()

    // === إصلاح البحث الخطي O(n) المتكرر داخل كل صف مهمة معروضة ===
    // خريطة تُبنى مرة واحدة بدل بحث firstOrNull الخطي المتكرر لكل مهمة في
    // القائمة المعروضة أو عند تصدير التقرير — انظر تقرير الأداء للتفاصيل.
    val caseById = remember(cases) { cases.associateBy { it.id } }
    val clientById = remember(clients) { clients.associateBy { it.id } }
    val noClientLabel = stringResource(R.string.common_client_none)
    fun linkedCaseDisplay(case: com.josephlawyer.app.core.data.CaseEntity): String {
        val clientName = case.clientId?.let { clientById[it]?.name }.orEmpty().ifBlank { noClientLabel }
        return "$clientName - ${formatCaseNumber(case.caseNumber, case.caseYear)} - ${case.title}"
    }
    var showAdd by remember { mutableStateOf(false) }
    var editTask by remember { mutableStateOf<AdminTask?>(null) }
    var deleteTaskTarget by remember { mutableStateOf<AdminTask?>(null) }

    val lawyerName by LawyerSettings.getLawyerName(context).collectAsStateWithLifecycle(initialValue = "")
    val lawyerPhone by LawyerSettings.getLawyerPhone(context).collectAsStateWithLifecycle(initialValue = "")

    // === قوالب نصوص PDF/Toast — تُقرأ هنا (سياق @Composable) وتُستخدم لاحقًا داخل ===
    // === scope.launch { ... } لأن stringResource() لا يُستدعى إلا من composable ===
    val exportFailedToast = stringResource(R.string.common_export_failed_toast)
    val pdfDescriptionLabelTemplate = stringResource(R.string.admin_pdf_description_label)
    val pdfDueDateLabelTemplate = stringResource(R.string.admin_pdf_due_date_label)
    val pdfPriorityLabelTemplate = stringResource(R.string.admin_pdf_priority_label)
    val pdfCategoryLabelTemplate = stringResource(R.string.admin_pdf_category_label)
    val pdfCaseLabelTemplate = stringResource(R.string.admin_pdf_case_label)
    val pdfStatusLabelTemplate = stringResource(R.string.admin_pdf_status_label)
    val statusDoneLabel = stringResource(R.string.admin_status_done)
    val statusNotDoneLabel = stringResource(R.string.admin_status_not_done)
    val exportReportTitle = stringResource(R.string.admin_export_report_title)
    val exportFileName = stringResource(R.string.admin_export_file_name)

    // فلتر: غير منجزة (افتراضي) - منجزة - الكل
    var filter by rememberSaveable { mutableStateOf("غير منجزة") }
    val filters = listOf("غير منجزة", "منجزة", "الكل")

    // تحويل التسمية القديمة إذا استعاد النظام حالة الشاشة بعد تحديث التطبيق.
    LaunchedEffect(Unit) { if (filter == "المنجزة") filter = "منجزة" }
    // إبلاغ الـ ViewModel بالفلتر الحالي ليُحمّل الدفعة المناسبة من قاعدة البيانات
    LaunchedEffect(filter) { vm.setAdminFilter(filter) }

    // المهام تأتي مفلترة ومرتّبة مسبقًا من قاعدة البيانات وتُحمّل تدريجيًا. لا حاجة لإعادة التصفية.
    LaunchedEffect(searchQuery) { kotlinx.coroutines.delay(300); vm.setAdminQuery(searchQuery.trim()) }
    val filteredTasks = remember(tasks, pinnedTasks) { tasks.sortedByDescending { it.id in pinnedTasks } }

    Scaffold(
        // تصفير حواف النظام لأن الـ Scaffold الخارجي في MainActivity طبّقها بالفعل،
        // وإعادة تطبيقها هنا تُنتج هامشًا مكررًا أعلى الصفحة وأسفلها فوق شريط التنقل
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAdd = true },
                containerColor = MaterialTheme.colorScheme.secondary,
                icon = { Icon(Icons.Default.Assignment, contentDescription = null) },
                text = { Text(stringResource(R.string.admin_new_label)) },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            // شريط واحد يجمع فلاتر الحالة (غير منجزة/المنجزة/الكل) وزر تصدير PDF على نفس المستوى
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ChipSelector(options = filters, selected = filter, modifier = Modifier.weight(1f)) { filter = it }
                IconButton(onClick = { searchExpanded = !searchExpanded }) { Icon(Icons.Default.Search, contentDescription = "Search") }
                Spacer(Modifier.size(8.dp))
                IconButton(
                    onClick = {
                        scope.launch {
                            try {
                                // التصدير يشمل كل المهام المطابقة للفلتر لا الصفحة المعروضة فقط
                                val exportTasks = vm.adminTasksForExport(filter)
                                val sections = exportTasks.map { t ->
                                    val linkedCase = t.caseId?.let { id -> caseById[id] }
                                    t.title to listOfNotNull(
                                        if (t.description.isNotBlank()) pdfDescriptionLabelTemplate.format(t.description) else null,
                                        if (t.dueDate > 0L) pdfDueDateLabelTemplate.format(formatDate(t.dueDate)) else null,
                                        pdfPriorityLabelTemplate.format(t.priority),
                                        pdfCategoryLabelTemplate.format(t.category),
                                        linkedCase?.let { pdfCaseLabelTemplate.format(linkedCaseDisplay(it)) },
                                        pdfStatusLabelTemplate.format(if (t.done) statusDoneLabel else statusNotDoneLabel),
                                    )
                                }
                                val file = Exporter.buildPdf(context, exportFileName, exportReportTitle, sections, lawyerName, lawyerPhone)
                                Exporter.share(context, file, "application/pdf")
                            } catch (_: Exception) {
                                android.widget.Toast.makeText(context, exportFailedToast, android.widget.Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                    ),
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = stringResource(R.string.common_export_pdf_cd), tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(24.dp))
                }
            }

            if (searchExpanded) OutlinedTextField(value = searchQuery, onValueChange = { searchQuery = it }, placeholder = { Text(stringResource(R.string.cases_search_placeholder)) }, leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp))

            if (filteredTasks.isEmpty()) {
                val (icon, title, subtitle) = when (filter) {
                    "غير منجزة" -> Triple(Icons.Default.Assignment, stringResource(R.string.admin_empty_pending_title), stringResource(R.string.admin_empty_pending_subtitle))
                    "منجزة" -> Triple(Icons.Default.CheckCircle, stringResource(R.string.admin_empty_done_title), stringResource(R.string.admin_empty_done_subtitle))
                    else -> Triple(Icons.Default.Assignment, stringResource(R.string.admin_empty_all_title), stringResource(R.string.admin_empty_all_subtitle))
                }
                Box(Modifier.fillMaxSize()) { EmptyState(icon, title, subtitle) }
            } else {
                // الحالة مرفوعة إلى MainApp للحفاظ على موضع القائمة والصفحات
                // المحمّلة بعد إغلاق تفاصيل المهمة أو الرجوع من صفحة مرتبطة.
                // كشف الاقتراب من نهاية القائمة وتحميل دفعة إضافية (تحميل تدريجي)
                LaunchedEffect(listState, filteredTasks.size) {
                    snapshotFlow {
                        val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                        filteredTasks.isNotEmpty() && lastVisible >= filteredTasks.size - 5
                    }
                        .distinctUntilChanged()
                        .filter { it }
                        .collect { vm.loadMoreAdminTasks() }
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(filteredTasks) { task ->
                        val linkedCase = task.caseId?.let { id -> caseById[id] }
                        AdminTaskCard(
                            task = task,
                            linkedCaseLabel = linkedCase?.let(::linkedCaseDisplay),
                            onToggle = { vm.toggleAdminTask(task) },
                            pinned = task.id in pinnedTasks,
                            onPin = { scope.launch { LawyerSettings.togglePinnedAdminTask(context, task.id) } },
                            onEdit = { editTask = task },
                            onDelete = { deleteTaskTarget = task }
                        )
                    }
                    item { Spacer(Modifier.height(70.dp)) }
                }
            }
        }
    }

    // نافذة تأكيد حذف المهمة الإدارية
    val t = deleteTaskTarget
    if (t != null) {
        AlertDialog(
            onDismissRequest = { deleteTaskTarget = null },
            title = { Text(stringResource(R.string.admin_delete_dialog_title)) },
            text = { Text(stringResource(R.string.admin_delete_dialog_message, t.title)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.deleteAdminTask(t)
                        deleteTaskTarget = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text(stringResource(R.string.common_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTaskTarget = null }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }

    if (showAdd) {
        AdminTaskFormDialog(null, cases, clients, vm, onDismiss = { showAdd = false }, onSave = { vm.saveAdminTask(it); showAdd = false })
    }

    editTask?.let { task ->
        AdminTaskFormDialog(task, cases, clients, vm, onDismiss = { editTask = null }, onSave = { vm.saveAdminTask(it); editTask = null })
    }
}

@Composable
private fun AdminTaskCard(
    task: AdminTask,
    linkedCaseLabel: String?,
    onToggle: () -> Unit,
    pinned: Boolean,
    onPin: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val days = if (task.dueDate > 0) daysUntil(task.dueDate) else Long.MAX_VALUE

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (task.done)
                MaterialTheme.colorScheme.surfaceVariant
            else
                MaterialTheme.colorScheme.surface
        ),
        modifier = Modifier.fillMaxWidth(),
        onClick = onEdit
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = task.done,
                onCheckedChange = { onToggle() }
            )

            Column(Modifier.weight(1f).padding(start = 8.dp)) {
                Text(
                    task.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    textDecoration = if (task.done) TextDecoration.LineThrough else null
                )

                if (task.description.isNotBlank()) {
                    var expandedDesc by remember(task.id) { mutableStateOf(false) }
                    val lines = task.description.lines()
                    val needsMore = lines.size > 20 || task.description.length > 800
                    Text(
                        text = if (!expandedDesc && needsMore) lines.take(20).joinToString("\n") else task.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = if (expandedDesc) Int.MAX_VALUE else 20,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                    if (needsMore) {
                        TextButton(onClick = { expandedDesc = !expandedDesc }) {
                            Text(if (expandedDesc) "إخفاء التفاصيل" else "إظهار بقية التفاصيل")
                        }
                    }
                }

                // اسم القضية المرتبطة (إن وُجدت)
                if (linkedCaseLabel != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Gavel, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.tertiary)
                        Spacer(Modifier.size(4.dp))
                        Text(
                            linkedCaseLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.tertiary,
                            maxLines = 3,
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (task.dueDate > 0) {
                        Text(
                            formatDate(task.dueDate),
                            style = MaterialTheme.typography.labelMedium,
                            color = when {
                                task.done -> MaterialTheme.colorScheme.outline
                                days < 0 -> MaterialTheme.colorScheme.error
                                days in 0..3 -> Color(0xFFB58900)
                                else -> MaterialTheme.colorScheme.primary
                            }
                        )
                        if (!task.done && days < 0) {
                            Text(stringResource(R.string.admin_overdue_label), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                        } else if (!task.done && days in 0..3) {
                            Text(stringResource(R.string.admin_urgent_label), style = MaterialTheme.typography.labelSmall, color = Color(0xFFB58900))
                        }
                    }

                    val priorityColor = when (task.priority) {
                        "عالية" -> MaterialTheme.colorScheme.error
                        "متوسطة" -> Color(0xFFB58900)
                        else -> MaterialTheme.colorScheme.outline
                    }
                    Text(
                        task.priority,
                        style = MaterialTheme.typography.labelSmall,
                        color = priorityColor
                    )

                    Text(
                        task.category,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            Column {
                IconButton(onClick = onPin) { Icon(Icons.Default.PushPin, contentDescription = if (pinned) "Unpin" else "Pin", tint = if (pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline) }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Default.Edit, contentDescription = "تعديل", tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminTaskFormDialog(
    initial: AdminTask?,
    cases: List<com.josephlawyer.app.core.data.CaseEntity>,
    clients: List<com.josephlawyer.app.core.data.Client>,
    vm: AppViewModel,
    onDismiss: () -> Unit,
    onSave: (AdminTask) -> Unit,
    fixedCaseId: Long? = null,
) {
    // === إصلاح البحث الخطي O(n) المتكرر داخل قائمة اختيار القضية المنسدلة ===
    val clientById = remember(clients) { clients.associateBy { it.id } }
    // === الاحتفاظ المؤقت بالمسودة (عند الإضافة فقط) ===
    // عند إضافة مهمة جديدة تُربط الحقول بمسودة محفوظة في الـ ViewModel، بحيث إذا
    // أُغلق النموذج بالخطأ (زر الرجوع أو النقر خارج النافذة) قبل الحفظ، تبقى
    // البيانات المدخلة وتظهر مجددًا عند إعادة فتح النموذج. تُمسح المسودة فقط
    // بعد الحفظ الناجح. أما عند التعديل فتُعرض بيانات المهمة نفسها.
    val titleState = if (initial != null) remember { mutableStateOf(initial.title) } else vm.adminTaskDraft.title
    val descriptionState = if (initial != null) remember { mutableStateOf(initial.description) } else vm.adminTaskDraft.description
    val dueDateState = if (initial != null) remember { mutableLongStateOf(initial.dueDate) } else vm.adminTaskDraft.dueDate
    val priorityState = if (initial != null) remember { mutableStateOf(initial.priority) } else vm.adminTaskDraft.priority
    val categoryState = if (initial != null) remember { mutableStateOf(initial.category) } else vm.adminTaskDraft.category
    val linkedCaseIdState = when {
        fixedCaseId != null -> remember(fixedCaseId) { mutableLongStateOf(fixedCaseId) }
        initial != null -> remember { mutableLongStateOf(initial.caseId ?: 0L) }
        else -> vm.adminTaskDraft.caseId
    }

    var title by titleState
    var description by descriptionState
    var dueDate by dueDateState
    var priority by priorityState
    var category by categoryState
    var linkedCaseId by linkedCaseIdState
    var caseMenuExpanded by remember { mutableStateOf(false) }

    FormSheet(
        title = if (initial == null) stringResource(R.string.admin_form_title_add) else stringResource(R.string.admin_form_title_edit),
        confirmEnabled = title.isNotBlank(),
        onDismiss = onDismiss,
        onConfirm = {
            onSave(
                (initial ?: AdminTask(title = "")).copy(
                    title = title.trim(),
                    description = description.trim(),
                    dueDate = dueDate,
                    priority = priority,
                    category = category,
                    caseId = fixedCaseId ?: linkedCaseId.takeIf { it > 0L },
                )
            )
            // تُمسح المسودة فقط بعد الحفظ الفعلي (وليس عند الإغلاق بالخطأ)
            if (initial == null) vm.clearDraftAdminTask()
        }
    ) {
        // عند الفتح من تفاصيل قضية يكون الربط ثابتًا ومخفيًا؛ أما من القائمة
        // العامة فيبقى مربع اختيار القضية متاحًا كما هو.
        if (fixedCaseId == null) {
        FieldLabel(stringResource(R.string.common_link_case_label))
        ExposedDropdownMenuBox(
            expanded = caseMenuExpanded,
            onExpandedChange = { caseMenuExpanded = it },
        ) {
            val selectedCase = cases.firstOrNull { it.id == linkedCaseId }
            val selectedClientName = selectedCase?.let { c -> clientById[c.clientId]?.name }
            val noClientLabel = stringResource(R.string.common_client_none)
            val noCaseLabel = stringResource(R.string.common_case_none)
            OutlinedTextField(
                value = selectedCase?.let {
                    val clientPart = selectedClientName ?: noClientLabel
                    "$clientPart - ${formatCaseNumber(it.caseNumber, it.caseYear)} - ${it.title}"
                } ?: noCaseLabel,
                onValueChange = {},
                readOnly = true,
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = caseMenuExpanded) },
                modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
            )
            ExposedDropdownMenu(expanded = caseMenuExpanded, onDismissRequest = { caseMenuExpanded = false }) {
                DropdownMenuItem(
                    text = { Text(noCaseLabel) },
                    onClick = { linkedCaseId = 0L; caseMenuExpanded = false },
                )
                cases.forEach { c ->
                    val clientName = clientById[c.clientId]?.name ?: noClientLabel
                    DropdownMenuItem(
                        text = { Text("$clientName - ${formatCaseNumber(c.caseNumber, c.caseYear)} - ${c.title}") },
                        onClick = { linkedCaseId = c.id; caseMenuExpanded = false },
                    )
                }
            }
        }
        }

        LabeledField(title, { title = it }, stringResource(R.string.admin_title_field_label))
        LabeledField(description, { description = it }, stringResource(R.string.common_description_label), singleLine = false, minLines = 2)

        if (dueDate > 0) {
            DatePickerField(stringResource(R.string.admin_due_date_field_label), dueDate) { dueDate = it }
        } else {
            DatePickerField(stringResource(R.string.admin_due_date_field_label_optional), dueDate) { dueDate = it }
        }

        FieldLabel(stringResource(R.string.admin_priority_field_label))
        ChipSelector(listOf("منخفضة", "متوسطة", "عالية"), priority) { priority = it }

        FieldLabel(stringResource(R.string.admin_category_field_label))
        ChipSelector(listOf("متابعة", "تسليم", "مراجعة", "أخرى"), category) { category = it }
    }
}
