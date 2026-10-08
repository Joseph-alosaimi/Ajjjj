package com.josephlawyer.app.office.clients

import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.josephlawyer.app.R
import com.josephlawyer.app.core.data.LawyerSettings
import com.josephlawyer.app.core.ui.components.EmptyState
import com.josephlawyer.app.core.ui.components.InfoRow
import com.josephlawyer.app.core.ui.components.StatusBadge
import com.josephlawyer.app.core.ui.components.statusColor
import com.josephlawyer.app.core.util.Exporter
import com.josephlawyer.app.core.util.FileManager
import com.josephlawyer.app.core.util.formatCaseNumber
import com.josephlawyer.app.core.util.formatDate
import com.josephlawyer.app.core.util.formatDateTime
import com.josephlawyer.app.core.util.formatMoney
import com.josephlawyer.app.office.viewmodel.AppViewModel
import kotlinx.coroutines.launch
import com.josephlawyer.app.office.cases.CaseFormDialog




@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClientDetailScreen(vm: AppViewModel, clientId: Long, onBack: () -> Unit, onOpenCase: (Long) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clients by vm.clients.collectAsStateWithLifecycle()
    val cases by vm.cases.collectAsStateWithLifecycle()
    val client = clients.firstOrNull { it.id == clientId }
    var editClient by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    // نافذة إضافة قضية جديدة لهذا الموكل (يظهر اسمه محددًا تلقائيًا)
    var showAddCase by remember { mutableStateOf(false) }

    val lawyerName by LawyerSettings.getLawyerName(context).collectAsStateWithLifecycle(initialValue = "")
    val lawyerPhone by LawyerSettings.getLawyerPhone(context).collectAsStateWithLifecycle(initialValue = "")

    if (client == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(stringResource(R.string.client_detail_not_found)) }
        return
    }

    val clientCases = cases.filter { it.clientId == client.id }.sortedByDescending { it.createdAt }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(client.name, maxLines = 1) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.client_detail_back_cd)) } },
                actions = {
                    IconButton(onClick = {
                        scope.launch {
                            try {
                                val clientCasesForExport = cases.filter { it.clientId == client.id }.sortedByDescending { it.createdAt }
                                // البيانات بنفس ترتيب نموذج إضافة الموكل
                                val clientSection = client.name to listOfNotNull(
                                    "النوع: ${client.type}",
                                    if (client.phone.isNotBlank()) "الهاتف: ${client.phone}" else null,
                                    if (client.nationalId.isNotBlank()) "المهنة / العمل: ${client.nationalId}" else null,
                                    if (client.address.isNotBlank()) "الموطن: ${client.address}" else null,
                                    if (client.email.isNotBlank()) "البريد الإلكتروني: ${client.email}" else null,
                                    "تاريخ الإضافة: ${formatDate(client.createdAt)}",
                                    if (client.notes.isNotBlank()) "ملاحظات: ${client.notes}" else null,
                                    "عدد القضايا: ${clientCasesForExport.size}",
                                )
                                val caseSections = clientCasesForExport.map { c ->
                                    "${formatCaseNumber(c.caseNumber, c.caseYear)} - ${c.title}" to listOf(
                                        "الخصم: ${c.opponent.ifEmpty { "—" }}",
                                        "المحكمة: ${c.court.ifEmpty { "—" }}",
                                        "النوع: ${c.caseType}",
                                        "الحالة: ${c.status}",
                                        "الأتعاب: ${formatMoney(c.fees)} - المحصل: ${formatMoney(c.paid)}",
                                    )
                                }
                                val sections = listOf(clientSection) + caseSections
                                val file = Exporter.buildPdf(context, "تقرير_الموكل_${client.id}.pdf", "تقرير الموكل - ${client.name}", sections, lawyerName, lawyerPhone)
                                Exporter.share(context, file, "application/pdf")
                            } catch (_: Exception) {
                                android.widget.Toast.makeText(context, context.getString(R.string.client_detail_export_failed), android.widget.Toast.LENGTH_SHORT).show()
                            }
                        }
                    }) { Icon(Icons.Default.PictureAsPdf, contentDescription = stringResource(R.string.client_detail_export_pdf_cd)) }
                    IconButton(onClick = { editClient = true }) { Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.client_detail_edit_cd)) }
                    IconButton(onClick = { showDeleteConfirm = true }) { Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.client_detail_delete_cd)) }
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
        LazyColumn(
            modifier = Modifier.padding(pad).fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // === بطاقة معلومات الموكل ===
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier.size(56.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    if (client.type == "شركة") Icons.Default.Business else Icons.Default.Person,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                            Spacer(Modifier.size(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(client.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(client.type, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        // البيانات بنفس ترتيب نموذج إضافة الموكل:
                        // (الاسم والنوع في الترويسة أعلاه) ثم الهاتف، المهنة، الموطن، البريد
                        InfoRow(stringResource(R.string.client_detail_phone_label), client.phone)
                    if (client.phone.isNotBlank()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                            Button(onClick = {
                                runCatching {
                                    context.startActivity(android.content.Intent(android.content.Intent.ACTION_DIAL, android.net.Uri.parse("tel:${client.phone.trim()}")))
                                }
                            }) { Text("اتصال") }
                            Button(
                                onClick = {
                                    val digits = client.phone.filter { it.isDigit() || it == '+' }
                                    val intl = when {
                                        digits.startsWith("+") -> digits.drop(1)
                                        digits.startsWith("00") -> digits.drop(2)
                                        digits.startsWith("0") -> "967" + digits.drop(1)
                                        digits.startsWith("967") -> digits
                                        else -> "967$digits"
                                    }
                                    runCatching {
                                        context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://wa.me/$intl")))
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)),
                            ) { Text("واتساب") }
                        }
                    }
                        InfoRow(stringResource(R.string.client_detail_work_label), client.nationalId)
                        InfoRow(stringResource(R.string.client_detail_address_label), client.address)
                        InfoRow(stringResource(R.string.client_detail_email_label), client.email)
                        InfoRow(stringResource(R.string.client_detail_added_date_label), formatDateTime(client.createdAt))
                        InfoRow(stringResource(R.string.client_detail_updated_date_label), formatDateTime(client.updatedAt.takeIf { it > 0L } ?: client.createdAt))
                    }
                }
            }

            if (client.notes.isNotBlank()) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text(stringResource(R.string.client_detail_notes_label), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(6.dp))
                            Text(client.notes, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            // === عنوان قسم القضايا المرتبطة ===
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Gavel, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.size(8.dp))
                    Text(stringResource(R.string.client_detail_linked_cases, clientCases.size), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }

            if (clientCases.isEmpty()) {
                item { EmptyState(Icons.Default.Gavel, stringResource(R.string.client_detail_no_cases)) }
            } else {
                items(clientCases) { c ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onOpenCase(c.id) },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    formatCaseNumber(c.caseNumber, c.caseYear),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f),
                                )
                                StatusBadge(c.status, statusColor(c.status))
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(c.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(4.dp))
                            Text(stringResource(R.string.client_detail_case_opponent_type, c.opponent.ifEmpty { stringResource(R.string.common_dash_placeholder) }, c.caseType), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            // === زر إضافة قضية جديدة لهذا الموكل (في نهاية قائمة القضايا) ===
            // يفتح نموذج إضافة قضية مع اختيار اسم الموكل الحالي تلقائيًا
            item {
                Button(
                    onClick = { showAddCase = true },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary,
                    ),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.size(8.dp))
                    Text(stringResource(R.string.client_detail_add_case), fontWeight = FontWeight.Bold)
                }
            }
            item { Spacer(Modifier.height(70.dp)) }
        }
    }

    if (editClient) ClientFormDialog(client, vm, { editClient = false }, { vm.saveClient(it) })

    // نموذج إضافة قضية جديدة مع تحديد الموكل الحالي مسبقًا (defaultClientId)
    if (showAddCase) {
        CaseFormDialog(
            initial = null,
            clients = clients,
            vm = vm,
            defaultClientId = client.id,
            onDismiss = { showAddCase = false },
            onSave = { vm.saveCase(it) },
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(stringResource(R.string.client_detail_delete_title)) },
            text = {
                Text(
                    if (clientCases.isNotEmpty())
                        stringResource(R.string.client_detail_delete_with_cases, client.name, clientCases.size)
                    else
                        stringResource(R.string.client_detail_delete_without_cases, client.name)
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.deleteClient(client)
                        showDeleteConfirm = false
                        onBack()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text(stringResource(R.string.common_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }
}