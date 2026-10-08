/**
 * ClientsScreen - شاشة إدارة الموكلين
 * يدعم فرز وترتيب الموكلين بحسب الاسم أو تاريخ الإضافة
 */
package com.josephlawyer.app.office.clients

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.automirrored.filled.Chat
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.josephlawyer.app.R
import com.josephlawyer.app.core.data.Client
import com.josephlawyer.app.core.data.LawyerSettings
import com.josephlawyer.app.core.ui.components.EmptyState
import com.josephlawyer.app.core.util.Exporter
import com.josephlawyer.app.core.util.FileManager
import com.josephlawyer.app.office.viewmodel.AppViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import com.josephlawyer.app.office.components.InputFieldLabel

/** خيارات الفرز المتاحة */
private val sortOptions = listOf("الاسم", "تاريخ الإضافة")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClientsScreen(vm: AppViewModel, listState: LazyListState, onOpenClient: (Long) -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pinnedClients by LawyerSettings.getPinnedClients(context).collectAsStateWithLifecycle(initialValue = emptySet())
    val pagedClients by vm.pagedClients.collectAsStateWithLifecycle(initialValue = emptyList())
    val cases by vm.cases.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }
    var editClient by remember { mutableStateOf<Client?>(null) }
    var deleteClientTarget by remember { mutableStateOf<Client?>(null) }

    // === مربع بحث الموكلين ===
    // rememberSaveable حتى تبقى كلمة البحث عند فتح تفاصيل موكل والعودة.
    // البحث مؤجّل (debounce) حتى لا يُنفّذ استعلام عند كل حرف يُكتب.
    var query by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(query) {
        kotlinx.coroutines.delay(300L)
        vm.setClientQuery(query.trim())
    }

    val lawyerName by LawyerSettings.getLawyerName(context).collectAsStateWithLifecycle(initialValue = "")
    val lawyerPhone by LawyerSettings.getLawyerPhone(context).collectAsStateWithLifecycle(initialValue = "")

    // === قوالب نصوص PDF/Toast — تُقرأ هنا (سياق @Composable) وتُستخدم لاحقًا داخل ===
    // === scope.launch { ... } لأن stringResource() لا يُستدعى إلا من composable ===
    val exportFailedToast = stringResource(R.string.common_export_failed_toast)
    val exportReportTitle = stringResource(R.string.clients_export_report_title)
    val exportFileName = stringResource(R.string.clients_export_file_name)
    val pdfTypeLabelTemplate = stringResource(R.string.clients_pdf_type_label)
    val pdfPhoneLabelTemplate = stringResource(R.string.clients_pdf_phone_label)
    val pdfEmailLabelTemplate = stringResource(R.string.clients_pdf_email_label)
    val pdfAddressLabelTemplate = stringResource(R.string.clients_pdf_address_label)
    val pdfCaseCountLabelTemplate = stringResource(R.string.clients_pdf_case_count_label)

    // حالة الفرز - محفوظة في DataStore
    val savedSortBy by LawyerSettings.getClientSortBy(context).collectAsStateWithLifecycle(initialValue = "الاسم")
    val savedSortAscending by LawyerSettings.getClientSortAscending(context).collectAsStateWithLifecycle(initialValue = true)
    var sortBy by remember { mutableStateOf(savedSortBy) }
    var sortAscending by remember { mutableStateOf(savedSortAscending) }
    var sortMenuExpanded by remember { mutableStateOf(false) }

    // === إصلاح اهتزاز الفرز ===
    // بث DataStore المتأخر كان يُعيد كتابة الحالة بعد نقرة المستخدم فيُعاد الفرز
    // والرسم مرتين = اهتزاز. بعد أول تفاعل تصبح الحالة المحلية مصدر الحقيقة الوحيد.
    var userTouchedSort by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(savedSortBy) { if (!userTouchedSort) sortBy = savedSortBy }
    LaunchedEffect(savedSortAscending) { if (!userTouchedSort) sortAscending = savedSortAscending }

    // حفظ الفرز عند تغييره
    fun updateSort(newSortBy: String = sortBy, newAscending: Boolean = sortAscending) {
        userTouchedSort = true
        sortBy = newSortBy
        sortAscending = newAscending
        scope.launch { LawyerSettings.saveClientSort(context, newSortBy, newAscending) }
    }

    // تطبيق الفرز على القائمة
    val sortedClients = remember(pagedClients, sortBy, sortAscending, pinnedClients) {
        val ordered = when (sortBy) {
            "الاسم" -> if (sortAscending) pagedClients.sortedBy { it.name } else pagedClients.sortedByDescending { it.name }
            "تاريخ الإضافة" -> if (sortAscending) pagedClients.sortedBy { it.createdAt } else pagedClients.sortedByDescending { it.createdAt }
            else -> pagedClients
        }
        ordered.sortedByDescending { it.id in pinnedClients }
    }

    Scaffold(
        // تصفير حواف النظام لأن الـ Scaffold الخارجي في MainActivity طبّقها بالفعل،
        // وإعادة تطبيقها هنا تُنتج هامشًا مكررًا أعلى الصفحة وأسفلها فوق شريط التنقل
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAdd = true },
                containerColor = MaterialTheme.colorScheme.secondary,
                icon = { Icon(Icons.Default.Group, contentDescription = null) },
                text = { Text(stringResource(R.string.clients_new_label)) },
            )
        },
    ) { pad ->
        if (sortedClients.isEmpty() && query.isBlank()) {
            Box(Modifier.padding(pad).fillMaxSize()) { EmptyState(Icons.Default.Group, stringResource(R.string.clients_empty_title), stringResource(R.string.clients_empty_subtitle)) }
        } else {
            Column(Modifier.padding(pad).fillMaxSize()) {
                // مربع البحث في الموكلين
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.clients_search_placeholder), style = MaterialTheme.typography.bodyMedium) },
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
                            sortOptions.forEach { option ->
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

                    Spacer(Modifier.size(8.dp))

                    // زر تصدير جميع الموكلين إلى ملف PDF
                    IconButton(
                        onClick = {
                            scope.launch {
                                try {
                                    // جلب كل الموكلين من قاعدة البيانات (لا الصفحة المحمّلة فقط) ثم تطبيق ترتيب العرض
                                    val allClients = vm.clientsForExport()
                                    val exportClients = when (sortBy) {
                                        "الاسم" -> if (sortAscending) allClients.sortedBy { it.name } else allClients.sortedByDescending { it.name }
                                        "تاريخ الإضافة" -> if (sortAscending) allClients.sortedBy { it.createdAt } else allClients.sortedByDescending { it.createdAt }
                                        else -> allClients
                                    }
                                    val sections = exportClients.map { c ->
                                        val caseCount = cases.count { it.clientId == c.id }
                                        c.name to listOfNotNull(
                                            pdfTypeLabelTemplate.format(c.type),
                                            if (c.phone.isNotBlank()) pdfPhoneLabelTemplate.format(c.phone) else null,
                                            if (c.email.isNotBlank()) pdfEmailLabelTemplate.format(c.email) else null,
                                            if (c.address.isNotBlank()) pdfAddressLabelTemplate.format(c.address) else null,
                                            pdfCaseCountLabelTemplate.format(caseCount),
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

                if (sortedClients.isEmpty()) {
                    // لا توجد نتائج مطابقة لكلمة البحث — يبقى مربع البحث ظاهرًا لمسحها
                    Box(Modifier.fillMaxSize()) {
                        EmptyState(Icons.Default.Search, stringResource(R.string.common_search_no_results_title), stringResource(R.string.common_search_no_results_subtitle))
                    }
                    return@Column
                }

                // قائمة الموكلين: الاحتفاظ بموضعها عند فتح التفاصيل والعودة،
                // مع العودة للبداية فقط إذا غيّر المستخدم معيار الفرز فعلًا.
                var appliedListSortKey by rememberSaveable { mutableStateOf("$sortBy|$sortAscending") }
                LaunchedEffect(sortBy, sortAscending) {
                    val newKey = "$sortBy|$sortAscending"
                    if (newKey != appliedListSortKey) {
                        listState.scrollToItem(0)
                        appliedListSortKey = newKey
                    }
                }
                // كشف التمرير للأسفل وتحميل المزيد عند الاقتراب من نهاية القائمة
                LaunchedEffect(listState, sortedClients.size) {
                    snapshotFlow {
                        val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                        sortedClients.isNotEmpty() && lastVisible >= sortedClients.size - 5
                    }
                        .distinctUntilChanged()
                        .filter { it }
                        .collect { vm.loadMoreClients() }
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // مفتاح ثابت لكل عنصر: يمنع إعادة بناء كل البطاقات عند تغير الترتيب (يقلل الاهتزاز)
                    items(sortedClients, key = { it.id }) { c ->
                        val caseCount = cases.count { it.clientId == c.id }
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth(), onClick = { onOpenClient(c.id) }) {
                            Row(Modifier.padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier.size(46.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(if (c.type == "شركة") Icons.Default.Business else Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                }
                                Spacer(Modifier.size(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(c.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    if (c.phone.isNotBlank()) Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Spacer(Modifier.size(4.dp))
                                        Text(c.phone, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (c.address.isNotBlank()) Text("الموطن: ${c.address}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                                    Text(stringResource(R.string.clients_case_count_type, caseCount, c.type), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                                }
                                if (c.phone.isNotBlank()) {
                                    Column {
                                        IconButton(modifier = Modifier.size(36.dp), onClick = {
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${c.phone.trim()}")))
                                            }
                                        }) { Icon(Icons.Default.Call, contentDescription = "اتصال", tint = MaterialTheme.colorScheme.tertiary) }
                                        IconButton(modifier = Modifier.size(36.dp), onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${c.phone.trim()}"))) } }) {
                                            Icon(Icons.Default.Sms, contentDescription = "SMS", tint = MaterialTheme.colorScheme.primary)
                                        }
                                        IconButton(modifier = Modifier.size(36.dp), onClick = {
                                            val digits = c.phone.filter { it.isDigit() || it == '+' }
                                            val intl = when {
                                                digits.startsWith("+") -> digits.drop(1)
                                                digits.startsWith("00") -> digits.drop(2)
                                                digits.startsWith("0") -> "967" + digits.drop(1)
                                                digits.startsWith("967") -> digits
                                                else -> "967$digits"
                                            }
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$intl")))
                                            }
                                        }) {
                                            com.josephlawyer.app.core.ui.components.WhatsAppIcon(
                                                modifier = Modifier.size(22.dp),
                                            )
                                        }
                                    }
                                }
                                Column {
                                    IconButton(modifier = Modifier.size(36.dp), onClick = { scope.launch { LawyerSettings.togglePinnedClient(context, c.id) } }) { Icon(Icons.Default.PushPin, contentDescription = if (c.id in pinnedClients) "Unpin" else "Pin", tint = if (c.id in pinnedClients) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline) }
                                    IconButton(modifier = Modifier.size(36.dp), onClick = { editClient = c }) { Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.common_edit), tint = MaterialTheme.colorScheme.primary) }
                                    IconButton(modifier = Modifier.size(36.dp), onClick = { deleteClientTarget = c }) { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) }
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(70.dp)) }
                }
            }
        }
    }

    // نافذة تأكيد حذف الموكل
    val c = deleteClientTarget
    if (c != null) {
        val caseCount = cases.count { it.clientId == c.id }
        AlertDialog(
            onDismissRequest = { deleteClientTarget = null },
            title = { Text(stringResource(R.string.clients_delete_dialog_title)) },
            text = {
                Text(
                    if (caseCount > 0)
                        stringResource(R.string.clients_delete_confirm_with_cases, c.name, caseCount)
                    else
                        stringResource(R.string.clients_delete_confirm_no_cases, c.name)
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.deleteClient(c)
                        deleteClientTarget = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text(stringResource(R.string.common_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteClientTarget = null }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }

    if (showAdd) ClientFormDialog(null, vm, { showAdd = false }, { vm.saveClient(it) })
    editClient?.let { c -> ClientFormDialog(c, vm, { editClient = null }, { vm.saveClient(it) }) }
}
