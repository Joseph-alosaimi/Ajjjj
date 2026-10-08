package com.josephlawyer.app.office.cases
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.josephlawyer.app.R
import com.josephlawyer.app.office.components.ChipSelector
import com.josephlawyer.app.core.ui.components.EmptyState
import com.josephlawyer.app.core.ui.components.StatusBadge
import com.josephlawyer.app.core.ui.components.caseStatusRank
import com.josephlawyer.app.core.ui.components.statusColor
import com.josephlawyer.app.core.util.Exporter
import com.josephlawyer.app.core.util.FileManager
import com.josephlawyer.app.core.util.formatCaseNumber
import com.josephlawyer.app.core.util.formatMoney
import com.josephlawyer.app.core.data.CaseEntity
import com.josephlawyer.app.core.data.LawyerSettings
import com.josephlawyer.app.office.viewmodel.AppViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import com.josephlawyer.app.office.components.InputFieldLabel

/** خيارات فرز القضايا */
private val caseSortOptions = listOf("رقم القضية", "تاريخ الإضافة", "الموكل", "النوع", "الحالة")

/** يحوّل الأرقام العربية/الفارسية/الإنجليزية إلى مفتاح رقمي موحد للفرز. */
private fun caseIdentifierNumber(value: String): java.math.BigInteger {
    val digits = value.mapNotNull { char ->
        when (char) {
            in '0'..'9' -> char
            in '٠'..'٩' -> '0' + (char - '٠')
            in '۰'..'۹' -> '0' + (char - '۰')
            else -> null
        }
    }.joinToString("")
    return digits.toBigIntegerOrNull() ?: java.math.BigInteger.valueOf(-1L)
}

/** فرز حصري: سنة القضية أولاً، ثم رقم القضية، بلا أي مفتاح ثالث. */
private fun sortByCaseYearThenNumber(items: List<CaseEntity>, ascending: Boolean): List<CaseEntity> {
    val comparator = compareBy<CaseEntity>(
        { caseIdentifierNumber(it.caseYear) },
        { caseIdentifierNumber(it.caseNumber) },
    )
    return items.sortedWith(if (ascending) comparator else comparator.reversed())
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CasesScreen(vm: AppViewModel, listState: LazyListState, onOpenCase: (Long) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cases by vm.filteredCases.collectAsStateWithLifecycle(initialValue = emptyList())
    val pinnedCases by LawyerSettings.getPinnedCases(context).collectAsStateWithLifecycle(initialValue = emptySet())
    val sessions by vm.sessions.collectAsStateWithLifecycle()
    val clients by vm.clients.collectAsStateWithLifecycle()

    // === إصلاح البحث الخطي O(n) المتكرر داخل كل صف ===
    // بدل البحث الخطي firstOrNull { it.id == x } عبر كامل قائمة clients/sessions
    // لكل قضية معروضة (وهذا كان يتكرر لكل صف في كل إعادة رسم)، تُبنى خريطتان
    // (Map) وخريطة عدّ مرة واحدة فقط عند تغيّر القوائم المصدر، فيصبح أي استعلام
    // لاحق بحثًا فوريًا O(1) بدل بحث خطي O(n) متكرر — انظر تقرير الأداء للتفاصيل.
    val clientById = remember(clients) { clients.associateBy { it.id } }
    val sessionCountByCase = remember(sessions) { sessions.groupingBy { it.caseId }.eachCount() }
    // rememberSaveable حتى تبقى قيم البحث والفلترة كما هي عند الانتقال إلى قضية والعودة بزر الرجوع
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("الكل") }
    val filters = listOf("الكل", "منظورة", "مؤجلة", "محجوزة", "محكوم فيها", "تنفيذ", "قيد المعاملة")
    // حالة طي/توسيع قسم البحث والفرز والترتيب
    var filtersExpanded by rememberSaveable { mutableStateOf(false) }

    // حالة الفرز - محفوظة في DataStore
    val savedSortBy by LawyerSettings.getCaseSortBy(context).collectAsStateWithLifecycle(initialValue = "تاريخ الإضافة")
    val savedSortAscending by LawyerSettings.getCaseSortAscending(context).collectAsStateWithLifecycle(initialValue = false)
    var sortBy by remember { mutableStateOf(savedSortBy) }
    var sortAscending by remember { mutableStateOf(savedSortAscending) }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var selectionMode by rememberSaveable { mutableStateOf(false) }
    var selectedCaseIds by rememberSaveable { mutableStateOf(emptyList<Long>()) }
    // حالة إظهار الأتعاب تُعاد إلى الإخفاء عند الانتقال لتبويب آخر والرجوع
    var revealedFeeCaseIds by remember { mutableStateOf(emptyList<Long>()) }
    var confirmDeleteSelected by remember { mutableStateOf(false) }
    var editCaseTarget by remember { mutableStateOf<CaseEntity?>(null) }

    // === إصلاح اهتزاز الفرز ===
    // المشكلة السابقة: عند النقر على فرز تتغير الحالة المحلية فورًا، ثم يصل بث
    // DataStore المتأخر فيُعاد كتابة الحالة مرة ثانية (وقد يتقاطع مع نقرة أحدث)،
    // فتُعاد فرز القائمة ورسمها مرتين متتاليتين = اهتزاز مرئي.
    // الحل: بث القيم المحفوظة يُطبّق فقط قبل أول تفاعل من المستخدم (التحميل الأولي)،
    // وبعد أول نقرة تصبح الحالة المحلية هي مصدر الحقيقة الوحيد ولا يُكتب فوقها.
    var userTouchedSort by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(savedSortBy) { if (!userTouchedSort) sortBy = savedSortBy }
    LaunchedEffect(savedSortAscending) { if (!userTouchedSort) sortAscending = savedSortAscending }

    // حفظ الفرز عند تغييره
    fun updateSort(newSortBy: String = sortBy, newAscending: Boolean = sortAscending) {
        userTouchedSort = true
        sortBy = newSortBy
        sortAscending = newAscending
        scope.launch { LawyerSettings.saveCaseSort(context, newSortBy, newAscending) }
    }

    // تحديث الفلترة على مستوى قاعدة البيانات
    // البحث مؤجّل بمهلة قصيرة (ثلث ثانية) بعد توقف الكتابة (debounce):
    // بدلاً من تنفيذ استعلام على قاعدة البيانات عند كل حرف يُكتب، ننتظر حتى يتوقف
    // المستخدم عن الكتابة لحظة واحدة ثم نبحث مرة واحدة فقط. هذا يقلّل عدد الاستعلامات
    // بشكل كبير أثناء الكتابة السريعة ويخفّف الحمل على قاعدة البيانات.
    LaunchedEffect(query) {
        kotlinx.coroutines.delay(300L)
        vm.setCaseQuery(query.trim())
    }
    LaunchedEffect(filter) { vm.setCaseStatusFilter(filter) }

    // الفرز فقط في الذاكرة (الفلترة تمت في SQL)
    val sorted = remember(cases, clientById, sortBy, sortAscending, pinnedCases) {
        fun clientNameFor(caseClientId: Long?): String = clientById[caseClientId]?.name ?: ""
        val ordered = when (sortBy) {
            "رقم القضية" -> sortByCaseYearThenNumber(cases, sortAscending)
            "تاريخ الإضافة" -> if (sortAscending) cases.sortedBy { it.createdAt } else cases.sortedByDescending { it.createdAt }
            "الموكل" -> if (sortAscending) cases.sortedBy { clientNameFor(it.clientId) } else cases.sortedByDescending { clientNameFor(it.clientId) }
            "النوع" -> if (sortAscending) cases.sortedBy { it.caseType } else cases.sortedByDescending { it.caseType }
            "الحالة" -> if (sortAscending) cases.sortedBy { caseStatusRank(it.status) } else cases.sortedByDescending { caseStatusRank(it.status) }
            else -> cases
        }
        ordered.sortedByDescending { it.id in pinnedCases }
    }

    val lawyerName by LawyerSettings.getLawyerName(context).collectAsStateWithLifecycle(initialValue = "")
    val lawyerPhone by LawyerSettings.getLawyerPhone(context).collectAsStateWithLifecycle(initialValue = "")

    // === قوالب نصوص PDF/Toast — تُقرأ هنا (سياق @Composable) وتُستخدم لاحقًا داخل ===
    // === scope.launch { ... } لأن stringResource() لا يُستدعى إلا من composable ===
    val casesDash = stringResource(R.string.common_dash_placeholder)
    val exportFailedToast = stringResource(R.string.common_export_failed_toast)
    val exportReportTitle = stringResource(R.string.cases_export_report_title)
    val exportFileName = stringResource(R.string.cases_export_file_name)
    val pdfClientLabelTemplate = stringResource(R.string.cases_pdf_client_label)
    val pdfCapacityLabelTemplate = stringResource(R.string.cases_pdf_capacity_label)
    val pdfOpponentLabelTemplate = stringResource(R.string.cases_pdf_opponent_label)
    val pdfCourtLabelTemplate = stringResource(R.string.cases_pdf_court_label)
    val pdfTypeLabelTemplate = stringResource(R.string.cases_pdf_type_label)
    val pdfStatusLabelTemplate = stringResource(R.string.cases_pdf_status_label)
    val pdfNotesLabelTemplate = stringResource(R.string.cases_pdf_notes_label)
    val clientNoneLabel = stringResource(R.string.cases_client_none)

    Column(Modifier.fillMaxSize()) {
        // زر طي/توسيع قسم البحث والفرز والترتيب + زر تصدير PDF
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Default.FilterList, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.size(8.dp))
            Text(
                stringResource(R.string.cases_search_sort_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = {
                    selectionMode = !selectionMode
                    if (!selectionMode) selectedCaseIds = emptyList()
                },
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = if (selectionMode) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer,
                ),
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    if (selectionMode) Icons.Default.Close else Icons.Default.CheckBox,
                    contentDescription = if (selectionMode) stringResource(R.string.cases_selection_cancel_cd) else stringResource(R.string.cases_selection_start_cd),
                    tint = if (selectionMode) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(Modifier.size(4.dp))
            IconButton(
                onClick = {
                    scope.launch {
                        try {
                            // جلب كل القضايا المطابقة للبحث والفلتر من قاعدة البيانات (لا الصفحة المحمّلة فقط)
                            val allCases = vm.casesForExport(query, filter)
                            // تطبيق نفس ترتيب العرض على القائمة الكاملة
                            val exportCases = when (sortBy) {
                                "رقم القضية" -> sortByCaseYearThenNumber(allCases, sortAscending)
                                "تاريخ الإضافة" -> if (sortAscending) allCases.sortedBy { it.createdAt } else allCases.sortedByDescending { it.createdAt }
                                "الموكل" -> if (sortAscending) allCases.sortedBy { c -> clientById[c.clientId]?.name ?: "" } else allCases.sortedByDescending { c -> clientById[c.clientId]?.name ?: "" }
                                "النوع" -> if (sortAscending) allCases.sortedBy { it.caseType } else allCases.sortedByDescending { it.caseType }
                                "الحالة" -> if (sortAscending) allCases.sortedBy { caseStatusRank(it.status) } else allCases.sortedByDescending { caseStatusRank(it.status) }
                                else -> allCases
                            }
                            val sections = exportCases.map { c ->
                                "${formatCaseNumber(c.caseNumber, c.caseYear)} - ${c.title}" to listOf(
                                    pdfClientLabelTemplate.format(clientById[c.clientId]?.name ?: clientNoneLabel),
                                    pdfCapacityLabelTemplate.format(c.capacity),
                                    pdfOpponentLabelTemplate.format(c.opponent.ifEmpty { casesDash }),
                                    pdfCourtLabelTemplate.format(c.court.ifEmpty { casesDash }),
                                    pdfTypeLabelTemplate.format(c.caseType),
                                    pdfStatusLabelTemplate.format(c.status),
                                    pdfNotesLabelTemplate.format(c.description.ifEmpty { casesDash }),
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
            Spacer(Modifier.size(4.dp))
            IconButton(onClick = { filtersExpanded = !filtersExpanded }) {
                Icon(
                    if (filtersExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (filtersExpanded) stringResource(R.string.cases_collapse_cd) else stringResource(R.string.cases_expand_cd),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }

        AnimatedVisibility(visible = filtersExpanded, enter = expandVertically(), exit = shrinkVertically()) {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.cases_search_placeholder)) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                )

                // شريط التصفية بحسب الحالة
                ChipSelector(options = filters, selected = filter, labelOf = { com.josephlawyer.app.core.data.stableKeyLabel(it) }, onSelect = { filter = it })

                // شريط الفرز
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // قائمة خيارات الفرز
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
                            caseSortOptions.forEach { option ->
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

                    // زر تبديل اتجاه الفرز (تصاعدي / تنازلي)
                    IconButton(
                        onClick = { updateSort(newAscending = !sortAscending) },
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                        ),
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            if (sortAscending) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                            contentDescription = if (sortAscending) stringResource(R.string.common_sort_ascending_cd) else stringResource(R.string.common_sort_descending_cd),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))
        LaunchedEffect(sorted) {
            val visibleIds = sorted.map { it.id }.toSet()
            selectedCaseIds = selectedCaseIds.filter { it in visibleIds }
            if (selectionMode && selectedCaseIds.isEmpty()) selectionMode = false
        }
        AnimatedVisibility(visible = selectionMode) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.cases_selected_count, selectedCaseIds.size),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(onClick = {
                    val allVisibleIds = sorted.map { it.id }
                    selectedCaseIds = if (selectedCaseIds.containsAll(allVisibleIds)) emptyList() else allVisibleIds
                }) {
                    Text(if (selectedCaseIds.size == sorted.size) stringResource(R.string.cases_deselect_all) else stringResource(R.string.cases_select_all))
                }
                Spacer(Modifier.size(8.dp))
                IconButton(
                    onClick = { if (selectedCaseIds.isNotEmpty()) confirmDeleteSelected = true },
                    enabled = selectedCaseIds.isNotEmpty(),
                    colors = IconButtonDefaults.iconButtonColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.cases_delete_selected_cd), tint = MaterialTheme.colorScheme.error)
                }
            }
        }
        if (sorted.isEmpty()) {
            EmptyState(Icons.Default.Gavel, stringResource(R.string.cases_empty_title), stringResource(R.string.cases_empty_subtitle))
        } else {
            // لا نعيد القائمة للبداية عند الرجوع من التفاصيل. العودة للبداية تحدث
            // فقط عند تغيير معيار الفرز فعليًا أو عند مغادرة تبويب القضايا.
            var appliedListSortKey by rememberSaveable { mutableStateOf("$sortBy|$sortAscending") }
            LaunchedEffect(sortBy, sortAscending) {
                val newKey = "$sortBy|$sortAscending"
                if (newKey != appliedListSortKey) {
                    listState.scrollToItem(0)
                    appliedListSortKey = newKey
                }
            }
            // كشف التمرير للأسفل وتحميل المزيد عند الاقتراب من نهاية القائمة
            LaunchedEffect(listState, sorted.size) {
                snapshotFlow {
                    val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                    sorted.isNotEmpty() && lastVisible >= sorted.size - 5
                }
                    .distinctUntilChanged()
                    .filter { it }
                    .collect { vm.loadMoreCases() }
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // مفتاح ثابت لكل عنصر: يمنع إعادة بناء كل البطاقات عند تغير الترتيب (يقلل الاهتزاز)
                items(sorted, key = { it.id }) { c ->
                    val selected = c.id in selectedCaseIds
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            if (selectionMode) {
                                selectedCaseIds = if (selected) selectedCaseIds - c.id else (selectedCaseIds + c.id).distinct()
                            } else {
                                onOpenCase(c.id)
                            }
                        },
                        colors = CardDefaults.cardColors(
                            containerColor = if (selected) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface,
                        ),
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AnimatedVisibility(visible = selectionMode) {
                                    Checkbox(
                                        checked = selected,
                                        onCheckedChange = { checked ->
                                            selectedCaseIds = if (checked) (selectedCaseIds + c.id).distinct() else selectedCaseIds - c.id
                                        },
                                    )
                                }
                                Text(formatCaseNumber(c.caseNumber, c.caseYear), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                StatusBadge(c.status, statusColor(c.status))
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(c.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                stringResource(
                                    R.string.cases_client_with_capacity,
                                    clientById[c.clientId]?.name ?: stringResource(R.string.cases_client_none),
                                    c.capacity.ifBlank { casesDash },
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                stringResource(R.string.cases_opponent_label, c.opponent.ifEmpty { casesDash }),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            val count = sessionCountByCase[c.id] ?: 0
                            Text(
                                if (count > 0) {
                                    stringResource(R.string.cases_case_type_with_sessions, c.caseType, count)
                                } else {
                                    stringResource(R.string.cases_case_type_label, c.caseType)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(c.court.ifEmpty { stringResource(R.string.cases_court_none) }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                                val feesVisible = c.id in revealedFeeCaseIds
                                if (feesVisible) {
                                    Text(
                                        formatMoney(c.fees),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.tertiary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                IconButton(onClick = { editCaseTarget = c }, modifier = Modifier.size(36.dp)) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit Case", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                }
                                IconButton(onClick = { scope.launch { LawyerSettings.togglePinnedCase(context, c.id) } }, modifier = Modifier.size(36.dp)) {
                                    Icon(Icons.Default.PushPin, contentDescription = if (c.id in pinnedCases) "Unpin" else "Pin", tint = if (c.id in pinnedCases) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, modifier = Modifier.size(20.dp))
                                }
                                // زر نسخ بيانات القضية
                                IconButton(
                                    onClick = {
                                        val clientName = clientById[c.clientId]?.name ?: clientNoneLabel
                                        val sessionCount = sessionCountByCase[c.id] ?: 0
                                        val copyText = buildString {
                                            appendLine("رقم القضية: ${formatCaseNumber(c.caseNumber, c.caseYear)}")
                                            appendLine("الموضوع: ${c.title}")
                                            appendLine("الموكل: $clientName")
                                            appendLine("الصفة: ${c.capacity}")
                                            appendLine("الخصم: ${c.opponent.ifEmpty { "—" }}")
                                            appendLine("نوع القضية: ${c.caseType}")
                                            appendLine("الحالة: ${c.status}")
                                            appendLine("المحكمة: ${c.court.ifEmpty { "—" }}")
                                            if (c.judgeName.isNotBlank()) appendLine("القاضي: ${c.judgeName}")
                                            // لا تُنسخ الأتعاب أو المدفوع أو المتبقي حفاظًا على خصوصية الجانب المالي.
                                            if (sessionCount > 0) appendLine("عدد الجلسات: $sessionCount")
                                            if (c.description.isNotBlank()) append("التفاصيل: ${c.description}")
                                        }.trim()
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        clipboard.setPrimaryClip(ClipData.newPlainText("بيانات القضية", copyText))
                                        Toast.makeText(context, "تم نسخ بيانات القضية", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Icon(
                                        Icons.Default.ContentCopy,
                                        contentDescription = "نسخ بيانات القضية",
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        revealedFeeCaseIds = if (feesVisible) {
                                            revealedFeeCaseIds - c.id
                                        } else {
                                            (revealedFeeCaseIds + c.id).distinct()
                                        }
                                    },
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Icon(
                                        if (feesVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                        contentDescription = if (feesVisible) stringResource(R.string.cases_hide_fees_cd) else stringResource(R.string.cases_show_fees_cd),
                                        tint = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }

                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(70.dp)) }
            }
        }
    }

    if (confirmDeleteSelected) {
        val selectedCases = sorted.filter { it.id in selectedCaseIds }
        AlertDialog(
            onDismissRequest = { confirmDeleteSelected = false },
            title = { Text(stringResource(R.string.cases_delete_dialog_title)) },
            text = { Text(stringResource(R.string.cases_delete_dialog_message, selectedCases.size)) },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteCases(selectedCases)
                    selectedCaseIds = emptyList()
                    selectionMode = false
                    confirmDeleteSelected = false
                }) { Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteSelected = false }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }
    editCaseTarget?.let { c -> CaseFormDialog(c, clients, vm, onDismiss = { editCaseTarget = null }, onSave = { vm.saveCase(it); editCaseTarget = null }) }

}
