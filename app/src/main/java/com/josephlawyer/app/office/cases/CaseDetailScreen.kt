package com.josephlawyer.app.office.cases
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.TextButton
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.josephlawyer.app.R
import com.josephlawyer.app.core.data.AdminTask
import com.josephlawyer.app.core.data.Attachment
import com.josephlawyer.app.core.data.Execution
import com.josephlawyer.app.core.data.Judgment
import com.josephlawyer.app.core.data.LawyerSettings
import com.josephlawyer.app.core.data.Session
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
import com.josephlawyer.app.office.admin.AdminTaskFormDialog
import com.josephlawyer.app.office.dashboard.ExecutionFormDialog
import com.josephlawyer.app.office.dashboard.JudgmentFormDialog
import com.josephlawyer.app.office.dashboard.SessionFormDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CaseDetailScreen(vm: AppViewModel, caseId: Long, onBack: () -> Unit, onOpenClient: (Long) -> Unit = {}) {
    val cases by vm.cases.collectAsStateWithLifecycle()
    val case = cases.firstOrNull { it.id == caseId }
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }
    var editCase by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var sessionDialog by remember { mutableStateOf<Session?>(null) }
    var showSessionAdd by remember { mutableStateOf(false) }
    var adminTaskDialog by remember { mutableStateOf<AdminTask?>(null) }
    var showAdminTaskAdd by remember { mutableStateOf(false) }
    var deleteAdminTaskTarget by remember { mutableStateOf<AdminTask?>(null) }
    var judgmentDialog by remember { mutableStateOf<Judgment?>(null) }
    var showJudgmentAdd by remember { mutableStateOf(false) }
    var executionDialog by remember { mutableStateOf<Execution?>(null) }
    var showExecutionAdd by remember { mutableStateOf(false) }
    var deleteAttachmentTarget by remember { mutableStateOf<Attachment?>(null) }
    var showDeleteAttachmentConfirm by remember { mutableStateOf(false) }
    // حالة تصدير تقرير القضية مع المرفقات (PDF/صور) بصيغة PDF واحد
    var exportingAttachmentsPdf by remember { mutableStateOf(false) }
    var deleteSessionTarget by remember { mutableStateOf<Session?>(null) }
    var deleteJudgmentTarget by remember { mutableStateOf<Judgment?>(null) }
    var deleteExecutionTarget by remember { mutableStateOf<Execution?>(null) }
    // يحدد الجلسة المقصودة قبل فتح منتقي الملفات، لضمان حفظ معرّف الجلسة مع المرفق.
    var selectedSessionForAttachment by remember { mutableStateOf<Session?>(null) }

    val lawyerName by LawyerSettings.getLawyerName(context).collectAsStateWithLifecycle(initialValue = "")
    val lawyerPhone by LawyerSettings.getLawyerPhone(context).collectAsStateWithLifecycle(initialValue = "")

    // === نصوص جاهزة (سياق composable) — تُستخدم في دوال/دوال lambda أدناه ===
    val clientNoneLabel = stringResource(R.string.cd_client_none)
    val exportFailedToast = stringResource(R.string.cd_export_failed_toast)
    val exportFailedWithReasonToast = stringResource(R.string.cd_export_failed_with_reason_toast)
    val unexpectedErrorText = stringResource(R.string.cd_unexpected_error)

    val clients by vm.clients.collectAsStateWithLifecycle()
    val sessionsFlow = remember(caseId) { vm.sessionsByCase(caseId) }
    val sessions by sessionsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val adminTasksFlow = remember(caseId) { vm.adminTasksByCase(caseId) }
    val adminTasks by adminTasksFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val judgmentsFlow = remember(caseId) { vm.judgmentsByCase(caseId) }
    val judgments by judgmentsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val executionsFlow = remember(caseId) { vm.executionsByCase(caseId) }
    val executions by executionsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val attachmentsFlow = remember(caseId) { vm.attachmentsFor(caseId) }
    val attachments by attachmentsFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    val pdfScope = rememberCoroutineScope()

    // مشغّل اختيار ملف مرفق — يُنسخ فورًا إلى Download/Lawyer/Attachments (بلا إذن)
    // ويُربط عنوانه بالنسخة الجديدة، فيبقى قابلًا للفتح دائمًا حتى بعد مسح البيانات
    // واستعادة النسخة الاحتياطية (لأن ملكية MediaStore للتطبيق تبقى بعد مسح البيانات).
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && case != null) {
            val sessionId = selectedSessionForAttachment?.id ?: 0L
            selectedSessionForAttachment = null
            // طلب صلاحية قراءة دائمة للرابط الأصلي (لازمة للقراءة أثناء النسخ)
            FileManager.takePersistableAccess(context, uri)
            val name = FileManager.getFileName(context, uri)
            val mime = context.contentResolver.getType(uri) ?: ""
            pdfScope.launch {
                // النسخ إلى مجلد التنزيلات في خيط خلفي
                val copied = withContext(Dispatchers.IO) {
                    FileManager.copyAttachmentToDownloads(context, name, uri.toString())
                }
                // عند نجاح النسخ نربط الرابط الجديد؛ وإلا نُبقي الرابط الأصلي كخطة بديلة
                vm.saveAttachment(
                    Attachment(
                        caseId = caseId,
                        name = name,
                        uri = copied?.uri ?: uri.toString(),
                        mime = mime,
                        sessionId = sessionId,
                    )
                )
            }
        } else {
            selectedSessionForAttachment = null
        }
    }

    if (case == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(stringResource(R.string.cd_case_not_found)) }
        return
    }

    // لكل جلسة نحتفظ بآخر ملف تمت إضافته إليها ليُفتح مباشرة من بطاقة الجلسة.
    val latestAttachmentBySession = remember(attachments) {
        attachments.filter { it.sessionId > 0L }
            .groupBy { it.sessionId }
            .mapValues { (_, files) -> files.maxByOrNull { it.addedAt } }
    }

    val tabs = listOf(
        stringResource(R.string.cd_tab_info),
        stringResource(R.string.cd_tab_sessions, sessions.size),
        stringResource(R.string.cd_tab_admin_tasks, adminTasks.size),
        stringResource(R.string.cd_tab_judgments, judgments.size),
        stringResource(R.string.cd_tab_executions, executions.size),
        stringResource(R.string.cd_tab_attachments, attachments.size),
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(case.title, maxLines = 1) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back_cd)) } },
                actions = {
                    IconButton(onClick = {
                        pdfScope.launch {
                            try {
                                val file = buildCasePdf(context, vm, case.id, lawyerName, lawyerPhone)
                                Exporter.share(context, file, "application/pdf")
                            } catch (_: Exception) {
                                android.widget.Toast.makeText(context, exportFailedToast, android.widget.Toast.LENGTH_SHORT).show()
                            }
                        }
                    }) { Icon(Icons.Default.PictureAsPdf, contentDescription = stringResource(R.string.cd_export_pdf_cd)) }
                    IconButton(onClick = { editCase = true }) { Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.cd_edit_cd)) }
                    IconButton(onClick = { showDeleteConfirm = true }) { Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.cd_delete_cd)) }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        },
        floatingActionButton = {
            when (tab) {
                1 -> ExtendedFloatingActionButton(onClick = { showSessionAdd = true }, icon = { Icon(Icons.Default.Add, null) }, text = { Text(stringResource(R.string.cd_fab_session)) })
                2 -> ExtendedFloatingActionButton(onClick = { showAdminTaskAdd = true }, icon = { Icon(Icons.Default.Add, null) }, text = { Text(stringResource(R.string.cd_fab_admin_task)) })
                3 -> ExtendedFloatingActionButton(onClick = { showJudgmentAdd = true }, icon = { Icon(Icons.Default.Add, null) }, text = { Text(stringResource(R.string.cd_fab_judgment)) })
                4 -> ExtendedFloatingActionButton(onClick = { showExecutionAdd = true }, icon = { Icon(Icons.Default.Add, null) }, text = { Text(stringResource(R.string.cd_fab_execution)) })
                5 -> ExtendedFloatingActionButton(
                    onClick = {
                        selectedSessionForAttachment = null
                        pickFile.launch(arrayOf("*/*"))
                    },
                    icon = { Icon(Icons.Default.AttachFile, null) },
                    text = { Text(stringResource(R.string.cd_fab_attachment)) }
                )
            }
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            ScrollableTabRow(selectedTabIndex = tab, edgePadding = 8.dp) {
                tabs.forEachIndexed { i, t ->
                    Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t, maxLines = 1) })
                }
            }
            when (tab) {
                0 -> CaseInfoTab(case, clients.firstOrNull { it.id == case.clientId }?.name ?: clientNoneLabel, sessions, onOpenClient = { case.clientId?.let { onOpenClient(it) } }, onEditSession = { sessionDialog = it })
                1 -> SessionsTab(
                    sessions,
                    fallbackCourt = case.court,
                    onEdit = { sessionDialog = it },
                    onDelete = { deleteSessionTarget = it },
                    latestAttachmentBySession = latestAttachmentBySession,
                    onAddAttachment = { session ->
                        selectedSessionForAttachment = session
                        pickFile.launch(arrayOf("*/*"))
                    },
                    onOpenAttachment = { attachment -> FileManager.openAttachment(context, attachment.uri, attachment.mime) },
                    onExportPdf = { session ->
                        pdfScope.launch {
                            try {
                                val file = buildSessionPdf(context, case, session, clients.firstOrNull { it.id == case.clientId }?.name ?: clientNoneLabel, lawyerName, lawyerPhone)
                                Exporter.share(context, file, "application/pdf")
                            } catch (_: Exception) {
                                android.widget.Toast.makeText(context, exportFailedToast, android.widget.Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                )
                2 -> CaseAdminTasksTab(
                    tasks = adminTasks,
                    onToggle = vm::toggleAdminTask,
                    onEdit = { adminTaskDialog = it },
                    onDelete = { deleteAdminTaskTarget = it },
                )
                3 -> JudgmentsTab(judgments, onEdit = { judgmentDialog = it }, onDelete = { deleteJudgmentTarget = it })
                4 -> ExecutionsTab(executions, onEdit = { executionDialog = it }, onDelete = { deleteExecutionTarget = it })
                5 -> AttachmentsTab(
                    attachments,
                    onDelete = {
                        deleteAttachmentTarget = it
                        showDeleteAttachmentConfirm = true
                    },
                    onReorder = vm::reorderAttachments,
                    context = context,
                    onExportPdf = {
                        if (case != null && !exportingAttachmentsPdf) {
                            exportingAttachmentsPdf = true
                            pdfScope.launch {
                                try {
                                    val file = withContext(Dispatchers.IO) {
                                        // 1) بناء تقرير القضية
                                        val report = buildCasePdf(context, vm, caseId, lawyerName, lawyerPhone)
                                        // 2) دمج المرفقات (PDF/صور فقط) في نهاية التقرير
                                        val supported = attachments
                                            .map { Triple(it.name, it.uri, it.mime) }
                                        val safeCaseNumber = case.caseNumber.replace('/', '-').replace(" ", "")
                                        val yearPart = if (case.caseYear.isNotBlank()) "-${case.caseYear}" else ""
                                        com.josephlawyer.app.core.util.Exporter.mergeReportWithAttachments(
                                            context, report, supported,
                                            "قضية_${safeCaseNumber}${yearPart}_مع_المرفقات.pdf",
                                        )
                                    }
                                    com.josephlawyer.app.core.util.Exporter.share(context, file, "application/pdf")
                                } catch (e: Exception) {
                                    android.widget.Toast.makeText(context, exportFailedWithReasonToast.format(e.message ?: unexpectedErrorText), android.widget.Toast.LENGTH_LONG).show()
                                } finally {
                                    exportingAttachmentsPdf = false
                                }
                            }
                        }
                    },
                    exporting = exportingAttachmentsPdf,
                )
            }
        }
    }

    if (editCase) CaseFormDialog(case, clients, vm, onDismiss = { editCase = false }, onSave = { vm.saveCase(it) })

    if (showDeleteConfirm && case != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(stringResource(R.string.cd_delete_case_dialog_title)) },
            text = { Text(stringResource(R.string.cd_delete_case_dialog_message, case.title)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.deleteCase(case)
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

    if (showSessionAdd) SessionFormDialog(case, null, vm, { showSessionAdd = false }, { vm.saveSession(it) })
    sessionDialog?.let { s -> SessionFormDialog(case, s, vm, { sessionDialog = null }, { vm.saveSession(it) }) }
    if (showAdminTaskAdd) {
        AdminTaskFormDialog(
            initial = null,
            cases = cases,
            clients = clients,
            vm = vm,
            onDismiss = { showAdminTaskAdd = false },
            onSave = { vm.saveAdminTask(it); showAdminTaskAdd = false },
            fixedCaseId = caseId,
        )
    }
    adminTaskDialog?.let { task ->
        AdminTaskFormDialog(
            initial = task,
            cases = cases,
            clients = clients,
            vm = vm,
            onDismiss = { adminTaskDialog = null },
            onSave = { vm.saveAdminTask(it); adminTaskDialog = null },
            fixedCaseId = caseId,
        )
    }
    if (showJudgmentAdd) JudgmentFormDialog(case, null, vm, { showJudgmentAdd = false }, { vm.saveJudgment(it) })
    judgmentDialog?.let { j -> JudgmentFormDialog(case, j, vm, { judgmentDialog = null }, { vm.saveJudgment(it) }) }
    if (showExecutionAdd) ExecutionFormDialog(caseId, null, vm, { showExecutionAdd = false }, { vm.saveExecution(it) })
    executionDialog?.let { e -> ExecutionFormDialog(caseId, e, vm, { executionDialog = null }, { vm.saveExecution(it) }) }

    // نافذة تأكيد حذف العمل الإداري المرتبط بالقضية
    deleteAdminTaskTarget?.let { task ->
        AlertDialog(
            onDismissRequest = { deleteAdminTaskTarget = null },
            title = { Text(stringResource(R.string.admin_delete_dialog_title)) },
            text = { Text(stringResource(R.string.admin_delete_dialog_message, task.title)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.deleteAdminTask(task)
                        deleteAdminTaskTarget = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text(stringResource(R.string.common_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteAdminTaskTarget = null }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }

    // نافذة تأكيد حذف الجلسة
    val s = deleteSessionTarget
    if (s != null) {
        AlertDialog(
            onDismissRequest = { deleteSessionTarget = null },
            title = { Text(stringResource(R.string.cd_delete_session_dialog_title)) },
            text = { Text(stringResource(R.string.cd_delete_session_dialog_message, formatDate(s.date))) },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.deleteSession(s)
                        deleteSessionTarget = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text(stringResource(R.string.common_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteSessionTarget = null }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }

    // نافذة تأكيد حذف الحكم
    val j = deleteJudgmentTarget
    if (j != null) {
        AlertDialog(
            onDismissRequest = { deleteJudgmentTarget = null },
            title = { Text(stringResource(R.string.cd_delete_judgment_dialog_title)) },
            text = { Text(stringResource(R.string.cd_delete_judgment_dialog_message, formatDate(j.date))) },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.deleteJudgment(j)
                        deleteJudgmentTarget = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text(stringResource(R.string.common_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteJudgmentTarget = null }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }

    // نافذة تأكيد حذف التنفيذ
    val e = deleteExecutionTarget
    if (e != null) {
        AlertDialog(
            onDismissRequest = { deleteExecutionTarget = null },
            title = { Text(stringResource(R.string.cd_delete_execution_dialog_title)) },
            text = { Text(stringResource(R.string.cd_delete_execution_dialog_message, if (e.fileNumber.isNotBlank()) formatCaseNumber(e.fileNumber, e.fileYear) else "")) },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.deleteExecution(e)
                        deleteExecutionTarget = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text(stringResource(R.string.common_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteExecutionTarget = null }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }

    // نافذة تأكيد حذف المرفق
    if (showDeleteAttachmentConfirm && deleteAttachmentTarget != null) {
        AlertDialog(
            onDismissRequest = { showDeleteAttachmentConfirm = false; deleteAttachmentTarget = null },
            title = { Text(stringResource(R.string.cd_delete_attachment_dialog_title)) },
            text = { Text(stringResource(R.string.cd_delete_attachment_dialog_message, deleteAttachmentTarget?.name ?: "")) },
            confirmButton = {
                TextButton(
                    onClick = {
                        deleteAttachmentTarget?.let {
                            // إزالة صلاحية القراءة الدائمة للرابط (بدون حذف الملف الأصلي)
                            FileManager.releasePersistableAccess(context, it.uri)
                            // حذف الملف الفعلي فقط إذا كان مرفقًا قديمًا منسوخًا (مسار مطلق) من نسخة سابقة
                            FileManager.deleteAttachmentFile(it.uri)
                            vm.deleteAttachment(it)
                        }
                        showDeleteAttachmentConfirm = false
                        deleteAttachmentTarget = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text(stringResource(R.string.common_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAttachmentConfirm = false; deleteAttachmentTarget = null }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }
}

@Composable
private fun CaseInfoTab(
    case: com.josephlawyer.app.core.data.CaseEntity,
    clientName: String,
    sessions: List<Session> = emptyList(),
    onOpenClient: () -> Unit = {},
    onEditSession: (Session) -> Unit = {},
) {
    var financialVisible by rememberSaveable(case.id) { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(formatCaseNumber(case.caseNumber, case.caseYear), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        StatusBadge(case.status, statusColor(case.status))
                    }
                    Spacer(Modifier.height(8.dp))
                    InfoRow(stringResource(R.string.cd_info_case_subject), case.title)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        // RTL: يظهر يمينًا أولًا: الموكل ثم زر عرض الموكل ثم الاسم
                        Text(
                            stringResource(R.string.cd_info_client),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if ((case.clientId ?: 0L) > 0L) {
                            Spacer(Modifier.width(8.dp))
                            androidx.compose.material3.Button(
                                onClick = onOpenClient,
                                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary,
                                    contentColor = MaterialTheme.colorScheme.onSecondary,
                                ),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            ) {
                                Text("عرض الموكل", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        Text(
                            clientName.ifEmpty { "—" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    InfoRow(stringResource(R.string.cd_info_client_capacity), case.capacity)
                    InfoRow(stringResource(R.string.cd_info_opponent), case.opponent)
                    InfoRow(stringResource(R.string.cd_info_case_type), case.caseType)
                    InfoRow(stringResource(R.string.cd_info_court), case.court)
                    InfoRow(stringResource(R.string.cd_info_registration_date), formatDateTime(case.createdAt))
                    InfoRow(stringResource(R.string.cd_info_updated_date), formatDateTime(case.updatedAt.takeIf { it > 0L } ?: case.createdAt))
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.cd_financial_section_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        IconButton(onClick = { financialVisible = !financialVisible }) {
                            Icon(
                                if (financialVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                contentDescription = if (financialVisible) stringResource(R.string.cd_hide_financial_cd) else stringResource(R.string.cd_show_financial_cd),
                                tint = MaterialTheme.colorScheme.tertiary,
                            )
                        }
                    }
                    if (financialVisible) {
                        Spacer(Modifier.height(8.dp))
                        InfoRow(stringResource(R.string.cd_fees_label), formatMoney(case.fees))
                        InfoRow(stringResource(R.string.cd_paid_label), formatMoney(case.paid))
                        InfoRow(stringResource(R.string.cd_remaining_label), formatMoney(case.fees - case.paid))
                    }
                }
            }
        }
        // === قسم الجلسات تحت الجانب المالي ===
        if (sessions.isNotEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Event, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.size(8.dp))
                            Text(stringResource(R.string.cd_sessions_section_title, sessions.size), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(8.dp))
                        // ترتيب تصاعدي: الأقدم أولاً ثم الأحدث في الأسفل
                        val sortedSessions = sessions.sortedBy { it.date }
                        sortedSessions.forEachIndexed { index, s ->
                            if (index > 0) {
                                Spacer(Modifier.height(8.dp))
                                androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                Spacer(Modifier.height(8.dp))
                            }
                            Column(modifier = Modifier.fillMaxWidth().clickable { onEditSession(s) }) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(formatDate(s.date), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.weight(1f))
                                    if (s.done) {
                                        StatusBadge(stringResource(R.string.cd_session_status_done), MaterialTheme.colorScheme.tertiary)
                                    } else {
                                        StatusBadge(stringResource(R.string.cd_session_status_upcoming), MaterialTheme.colorScheme.secondary)
                                    }
                                }
                                if (s.purpose.isNotBlank()) {
                                    Text(stringResource(R.string.cd_purpose_label, s.purpose), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (s.court.isNotBlank()) {
                                    Text(stringResource(R.string.cd_court_label, s.court), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (s.decision.isNotBlank()) {
                                    Text(stringResource(R.string.cd_decision_label, s.decision), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                }
                                if (s.nextDate > 0L) {
                                    Text(stringResource(R.string.cd_next_session_label, formatDate(s.nextDate)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                }
                            }
                        }
                    }
                }
            }
        }
        if (case.description.isNotBlank()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(stringResource(R.string.cd_details_section_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Text(case.description, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionsTab(
    sessions: List<Session>,
    fallbackCourt: String = "",
    onEdit: (Session) -> Unit,
    onDelete: (Session) -> Unit,
    latestAttachmentBySession: Map<Long, Attachment?>,
    onAddAttachment: (Session) -> Unit,
    onOpenAttachment: (Attachment) -> Unit,
    onExportPdf: (Session) -> Unit
) {
    if (sessions.isEmpty()) { com.josephlawyer.app.core.ui.components.EmptyState(Icons.Default.Description, stringResource(R.string.cd_empty_sessions)); return }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(sessions) { s ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth(), onClick = { onEdit(s) }) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(formatDate(s.date), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        if (s.done) StatusBadge(stringResource(R.string.cd_session_status_done), MaterialTheme.colorScheme.tertiary) else StatusBadge(stringResource(R.string.cd_session_status_upcoming), MaterialTheme.colorScheme.secondary)
                        IconButton(onClick = { onAddAttachment(s) }) { Icon(Icons.Default.AttachFile, contentDescription = stringResource(R.string.cd_add_session_attachment_cd), tint = MaterialTheme.colorScheme.secondary) }
                        latestAttachmentBySession[s.id]?.let { attachment ->
                            IconButton(onClick = { onOpenAttachment(attachment) }) {
                                Icon(Icons.Default.OpenInNew, contentDescription = stringResource(R.string.cd_open_last_session_attachment_cd), tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                        IconButton(onClick = { onExportPdf(s) }) { Icon(Icons.Default.PictureAsPdf, contentDescription = stringResource(R.string.cd_export_session_pdf_cd), tint = MaterialTheme.colorScheme.primary) }
                        IconButton(onClick = { onDelete(s) }) { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) }
                    }
                    if (s.purpose.isNotBlank()) Text(stringResource(R.string.cd_purpose_label, s.purpose), style = MaterialTheme.typography.bodyMedium)
                    val displayCourt = s.court.ifBlank { fallbackCourt }
                    if (displayCourt.isNotBlank()) Text(stringResource(R.string.cd_court_label, displayCourt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (s.decision.isNotBlank()) Text(stringResource(R.string.cd_decision_label, s.decision), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    if (s.nextDate > 0L) Text(stringResource(R.string.cd_next_session_label, formatDate(s.nextDate)), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                    latestAttachmentBySession[s.id]?.let { attachment ->
                        Text(stringResource(R.string.cd_last_file_label, attachment.name), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(70.dp)) }
    }
}

@Composable
private fun CaseAdminTasksTab(
    tasks: List<AdminTask>,
    onToggle: (AdminTask) -> Unit,
    onEdit: (AdminTask) -> Unit,
    onDelete: (AdminTask) -> Unit,
) {
    if (tasks.isEmpty()) {
        EmptyState(Icons.Default.Assignment, stringResource(R.string.cd_empty_admin_tasks))
        return
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(tasks, key = { it.id }) { task ->
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (task.done) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
                ),
                modifier = Modifier.fillMaxWidth(),
                onClick = { onEdit(task) },
            ) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = task.done, onCheckedChange = { onToggle(task) })
                    Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                        Text(task.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        if (task.description.isNotBlank()) {
                            Text(task.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (task.dueDate > 0L) {
                                Text(formatDate(task.dueDate), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                            Text(task.priority, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            Text(task.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                        }
                    }
                    IconButton(onClick = { onDelete(task) }) {
                        Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.common_delete), tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(70.dp)) }
    }
}

@Composable
private fun JudgmentsTab(judgments: List<Judgment>, onEdit: (Judgment) -> Unit, onDelete: (Judgment) -> Unit) {
    if (judgments.isEmpty()) { com.josephlawyer.app.core.ui.components.EmptyState(Icons.Default.Description, stringResource(R.string.cd_empty_judgments)); return }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(judgments) { j ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth(), onClick = { onEdit(j) }) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val numberLabel = if (j.judgmentNumber.isNotBlank()) formatCaseNumber(j.judgmentNumber, j.judgmentYear) else formatDate(j.date)
                        Text(numberLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        StatusBadge(if (j.inFavor) stringResource(R.string.cd_judgment_in_favor) else stringResource(R.string.cd_judgment_against), if (j.inFavor) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error)
                        IconButton(onClick = { onDelete(j) }) { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) }
                    }
                    if (j.judgmentNumber.isNotBlank()) Text(formatDate(j.date), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(j.summary, style = MaterialTheme.typography.bodyMedium)
                    if (j.court.isNotBlank()) Text(j.court, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (j.appealable && j.appealDeadline > 0L) Text(stringResource(R.string.cd_appeal_deadline_label, formatDate(j.appealDeadline)), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
                }
            }
        }
        item { Spacer(Modifier.height(70.dp)) }
    }
}

@Composable
private fun ExecutionsTab(executions: List<Execution>, onEdit: (Execution) -> Unit, onDelete: (Execution) -> Unit) {
    if (executions.isEmpty()) { com.josephlawyer.app.core.ui.components.EmptyState(Icons.Default.Description, stringResource(R.string.cd_empty_executions)); return }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(executions) { e ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth(), onClick = { onEdit(e) }) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val numberLabel = if (e.fileNumber.isNotBlank()) formatCaseNumber(e.fileNumber, e.fileYear) else stringResource(R.string.cd_execution_file_number_fallback)
                        Text(numberLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        StatusBadge(e.status, statusColor("تنفيذ"))
                        IconButton(onClick = { onDelete(e) }) { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) }
                    }
                    Text(formatDate(e.date), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    InfoRow(stringResource(R.string.cd_amount_label), formatMoney(e.amount))
                    InfoRow(stringResource(R.string.cd_collected_label), formatMoney(e.collected))
                    InfoRow(stringResource(R.string.cd_remaining_label), formatMoney(e.amount - e.collected))
                }
            }
        }
        item { Spacer(Modifier.height(70.dp)) }
    }
}

@Composable
private fun AttachmentsTab(
    attachments: List<Attachment>,
    onDelete: (Attachment) -> Unit,
    onReorder: (List<Attachment>) -> Unit,
    context: android.content.Context,
    onExportPdf: () -> Unit,
    exporting: Boolean,
) {
    if (attachments.isEmpty()) { com.josephlawyer.app.core.ui.components.EmptyState(Icons.Default.AttachFile, stringResource(R.string.cd_empty_attachments_title), stringResource(R.string.cd_empty_attachments_subtitle)); return }
    var ordered by remember { mutableStateOf(attachments) }
    LaunchedEffect(attachments) { ordered = attachments }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // تعليمات المرفقات + زر تصدير PDF بجوارها
        item {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                    modifier = Modifier.weight(1f),
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(stringResource(R.string.cd_attachments_instructions_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.tertiary)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                stringResource(R.string.cd_attachments_instructions_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                // زر تصدير القضية + المرفقات (PDF/صور) بصيغة PDF واحد
                androidx.compose.material3.FilledTonalIconButton(
                    onClick = onExportPdf,
                    enabled = !exporting,
                    modifier = Modifier.size(56.dp),
                    colors = androidx.compose.material3.IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    if (exporting) {
                        androidx.compose.material3.CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.error,
                        )
                    } else {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = stringResource(R.string.cd_export_case_attachments_pdf_cd), modifier = Modifier.size(28.dp))
                    }
                }
            }
        }
        itemsIndexed(ordered, key = { _, a -> a.id }) { index, a ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(index, ordered.size) {
                        var acc = 0f
                        detectDragGesturesAfterLongPress(
                            onDragEnd = { onReorder(ordered) },
                            onDragCancel = { onReorder(ordered) },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                acc += dragAmount.y
                                if (acc > 56f && index < ordered.lastIndex) {
                                    ordered = ordered.toMutableList().apply { add(index + 1, removeAt(index)) }
                                    acc = 0f
                                } else if (acc < -56f && index > 0) {
                                    ordered = ordered.toMutableList().apply { add(index - 1, removeAt(index)) }
                                    acc = 0f
                                }
                            },
                        )
                    },
                onClick = {
                    FileManager.openAttachment(context, a.uri, a.mime)
                },
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.DragHandle,
                        contentDescription = stringResource(R.string.cd_reorder_attachment_cd),
                        tint = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.pointerInput(index, ordered.size) {
                            var acc = 0f
                            detectVerticalDragGestures(
                                onDragEnd = { onReorder(ordered) },
                                onVerticalDrag = { change, dragAmount ->
                                    change.consume()
                                    acc += dragAmount
                                    if (acc > 48f && index < ordered.lastIndex) {
                                        ordered = ordered.toMutableList().apply { add(index + 1, removeAt(index)) }
                                        acc = 0f
                                    } else if (acc < -48f && index > 0) {
                                        ordered = ordered.toMutableList().apply { add(index - 1, removeAt(index)) }
                                        acc = 0f
                                    }
                                },
                            )
                        },
                    )
                    Icon(Icons.Default.AttachFile, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(a.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                        Text(formatDate(a.addedAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { onDelete(a) }) { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) }
                }
            }
        }
        item { Spacer(Modifier.height(70.dp)) }
    }
}

suspend fun buildCasePdf(context: android.content.Context, vm: AppViewModel, caseId: Long, lawyerName: String = "", lawyerPhone: String = ""): java.io.File {
    val case = vm.caseByIdOnce(caseId) ?: throw IllegalStateException(context.getString(R.string.cd_pdf_case_not_found))
    val sessions = vm.sessionsFor(caseId)
    val judgments = vm.judgmentsFor(caseId)
    val executions = vm.executionsFor(caseId)
    val sections = mutableListOf<Pair<String, List<String>>>()
    sections.add(
        context.getString(R.string.cd_pdf_case_info_title) to listOf(
            context.getString(R.string.cd_pdf_case_number_label, formatCaseNumber(case.caseNumber, case.caseYear)),
            context.getString(R.string.cd_pdf_case_subject_label, case.title),
            context.getString(R.string.cd_pdf_client_label, vm.clientNameById(case.clientId)),
            context.getString(R.string.cd_pdf_client_capacity_label, case.capacity.ifBlank { "—" }),
            context.getString(R.string.cd_pdf_opponent_label, case.opponent),
            context.getString(R.string.cd_pdf_court_label, case.court),
            context.getString(R.string.cd_pdf_type_label, case.caseType),
            context.getString(R.string.cd_pdf_status_label, case.status),
        ),
    )
    if (sessions.isNotEmpty()) sections.add(context.getString(R.string.cd_pdf_sessions_section_title) to sessions.map {
        context.getString(R.string.cd_pdf_session_line, formatDate(it.date), it.purpose.ifBlank { "—" }, if (it.decision.isNotBlank()) context.getString(R.string.cd_pdf_session_decision_suffix, it.decision) else "")
    })
    if (judgments.isNotEmpty()) sections.add(context.getString(R.string.cd_pdf_judgments_section_title) to judgments.map {
        context.getString(R.string.cd_pdf_judgment_line, formatCaseNumber(it.judgmentNumber, it.judgmentYear), formatDate(it.date), it.summary)
    })
    if (executions.isNotEmpty()) sections.add(context.getString(R.string.cd_pdf_executions_section_title) to executions.map { "${formatCaseNumber(it.fileNumber, it.fileYear)} - ${formatMoney(it.collected)}/${formatMoney(it.amount)} - ${it.status}" })

    // === بناء اسم الملف: رقم القضية-السنة_اسم الموكل ===
    val clientName = vm.clientNameById(case.clientId)
    val safeClientName = clientName.replace(context.getString(R.string.cd_client_none), context.getString(R.string.cd_filename_no_client)).replace(" ", "_").replace(Regex("[\\\\/:*?\"<>|]"), "")
    val safeCaseNumber = case.caseNumber.replace('/', '-').replace(" ", "")
    val caseYearPart = if (case.caseYear.isNotBlank()) "-${case.caseYear}" else ""
    val fileName = "$safeCaseNumber$caseYearPart" + "_" + safeClientName

    return Exporter.buildPdf(context, "$fileName.pdf", context.getString(R.string.cd_pdf_report_title), sections, lawyerName, lawyerPhone)
}

/**
 * بناء تقرير PDF لجلسة واحدة محددة من قضية معينة.
 */
suspend fun buildSessionPdf(
    context: android.content.Context,
    case: com.josephlawyer.app.core.data.CaseEntity,
    session: Session,
    clientName: String,
    lawyerName: String = "",
    lawyerPhone: String = "",
): java.io.File {
    val sections = mutableListOf<Pair<String, List<String>>>()
    sections.add(
        context.getString(R.string.cd_pdf_session_info_title) to listOfNotNull(
            context.getString(R.string.cd_pdf_case_number_label, formatCaseNumber(case.caseNumber, case.caseYear)),
            context.getString(R.string.cd_pdf_case_subject_label, case.title),
            context.getString(R.string.cd_pdf_client_label, clientName),
            context.getString(R.string.cd_pdf_session_date_label, formatDate(session.date)),
            (session.court.ifBlank { case.court }).let { if (it.isNotBlank()) context.getString(R.string.cd_pdf_court_label, it) else null },
            if (session.judgeName.isNotBlank()) context.getString(R.string.cd_pdf_judge_name_label, session.judgeName) else null,
            if (session.purpose.isNotBlank()) context.getString(R.string.cd_pdf_session_purpose_label, session.purpose) else null,
            if (session.decision.isNotBlank()) context.getString(R.string.cd_decision_label, session.decision) else null,
            context.getString(R.string.cd_pdf_status_label, if (session.done) context.getString(R.string.cd_session_status_done) else context.getString(R.string.cd_session_status_upcoming)),
            if (session.nextDate > 0L) context.getString(R.string.cd_next_session_label, formatDate(session.nextDate)) else null,
            if (session.notes.isNotBlank()) context.getString(R.string.cd_pdf_notes_label, session.notes) else null,
        ),
    )

    // === بناء اسم الملف: رقم القضية-السنة_تاريخ الجلسة ===
    val safeCaseNumber = case.caseNumber.replace('/', '-').replace(" ", "")
    val caseYearPart = if (case.caseYear.isNotBlank()) "-${case.caseYear}" else ""
    val dateForFile = formatDate(session.date).replace("/", "-")
    val fileName = "جلسة_$safeCaseNumber$caseYearPart" + "_" + dateForFile

    return Exporter.buildPdf(context, "$fileName.pdf", context.getString(R.string.cd_pdf_session_report_title), sections, lawyerName, lawyerPhone)
}
