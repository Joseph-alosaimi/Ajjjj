package com.josephlawyer.app.office.alerts
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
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
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.josephlawyer.app.R
import com.josephlawyer.app.core.data.Alert
import com.josephlawyer.app.core.data.LawyerSettings
import com.josephlawyer.app.office.components.ChipSelector
import com.josephlawyer.app.office.components.DatePickerField
import com.josephlawyer.app.core.ui.components.EmptyState
import com.josephlawyer.app.office.components.FieldLabel
import com.josephlawyer.app.office.components.FormSheet
import com.josephlawyer.app.office.components.LabeledField
import com.josephlawyer.app.core.ui.components.StatusBadge
import com.josephlawyer.app.core.util.Exporter
import com.josephlawyer.app.core.util.FileManager
import com.josephlawyer.app.core.util.NotificationHelper
import com.josephlawyer.app.core.util.daysUntil
import com.josephlawyer.app.core.util.formatCaseNumber
import com.josephlawyer.app.core.util.formatDate
import com.josephlawyer.app.core.util.formatTimeRemaining
import com.josephlawyer.app.office.viewmodel.AppViewModel
import kotlinx.coroutines.launch
import com.josephlawyer.app.core.util.AppClock

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlertsScreen(vm: AppViewModel, listState: LazyListState, onOpenCase: (Long) -> Unit = {}, initialFilter: String = "قادمة") {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // التنبيهات محمّلة تدريجيًا من قاعدة البيانات (دفعة محدودة تُوسَّع عند التمرير)
    val alerts by vm.pagedAlerts.collectAsStateWithLifecycle(initialValue = emptyList())
    val pinnedAlerts by LawyerSettings.getPinnedAlerts(context).collectAsStateWithLifecycle(initialValue = emptySet())
    val cases by vm.cases.collectAsStateWithLifecycle()
    val clients by vm.clients.collectAsStateWithLifecycle()

    // === إصلاح البحث الخطي O(n) المتكرر داخل كل صف تنبيه معروض ===
    // خريطتان تُبنيان مرة واحدة فقط بدل بحث firstOrNull الخطي المتكرر لكل تنبيه
    // في القائمة المعروضة — انظر تقرير الأداء للتفاصيل.
    val caseById = remember(cases) { cases.associateBy { it.id } }
    val clientById = remember(clients) { clients.associateBy { it.id } }
    var showAdd by remember { mutableStateOf(false) }
    var deleteAlertTarget by remember { mutableStateOf<Alert?>(null) }
    // التنبيه المحدد لعرض قائمة الخيارات (تعديل / الذهاب إلى القضية)
    var actionMenuTarget by remember { mutableStateOf<Alert?>(null) }
    // التنبيه الجاري تعديله
    var editAlertTarget by remember { mutableStateOf<Alert?>(null) }

    val lawyerName by LawyerSettings.getLawyerName(context).collectAsStateWithLifecycle(initialValue = "")
    val lawyerPhone by LawyerSettings.getLawyerPhone(context).collectAsStateWithLifecycle(initialValue = "")

    // === قوالب نصوص PDF/Toast — تُقرأ هنا (سياق @Composable) وتُستخدم لاحقًا داخل ===
    // === scope.launch { ... } لأن stringResource() لا يُستدعى إلا من composable ===
    val exportFailedToast = stringResource(R.string.common_export_failed_toast)
    val pdfDateLabelTemplate = stringResource(R.string.alerts_pdf_date_label)
    val pdfTypeLabelTemplate = stringResource(R.string.alerts_pdf_type_label)
    val pdfDescriptionLabelTemplate = stringResource(R.string.alerts_pdf_description_label)
    val pdfClientLabelTemplate = stringResource(R.string.alerts_pdf_client_label)
    val pdfCaseLabelTemplate = stringResource(R.string.alerts_pdf_case_label)
    val pdfStatusLabelTemplate = stringResource(R.string.alerts_pdf_status_label)
    val statusDoneLabel = stringResource(R.string.alerts_status_done)
    val statusNotDoneLabel = stringResource(R.string.alerts_status_not_done)
    val exportReportTitle = stringResource(R.string.alerts_export_report_title)
    val exportFileName = stringResource(R.string.alerts_export_file_name)
    val remainingTimeSuffixTemplate = stringResource(R.string.alerts_remaining_time_suffix)

    // الفلتر الافتراضي: قادمة (أو التكيف مع المعامل الممرر عند النقر من الرئيسية).
    // تحويل التسميات القديمة يحافظ على الحالة المستعادة بعد تحديث التطبيق.
    fun canonicalAlertFilter(value: String): String = when (value) {
        "القادمة" -> "قادمة"
        "السابقة" -> "فائتة"
        "المنجزة" -> "منجزة"
        else -> value
    }
    var filter by rememberSaveable(initialFilter) { mutableStateOf(canonicalAlertFilter(initialFilter)) }
    LaunchedEffect(initialFilter) { filter = canonicalAlertFilter(initialFilter) }
    val filters = listOf("قادمة", "فائتة", "منجزة", "الكل")

    // إبلاغ الـ ViewModel بالفلتر الحالي ليُحمّل الدفعة المناسبة من قاعدة البيانات
    LaunchedEffect(filter) { vm.setAlertFilter(filter) }

    // قراءة وقت التذكير من الإعدادات
    val reminderHour by LawyerSettings.getReminderHour(context).collectAsStateWithLifecycle(initialValue = 8)
    val reminderMinute by LawyerSettings.getReminderMinute(context).collectAsStateWithLifecycle(initialValue = 0)

    // الوقت الحالي (بدقّة الدقيقة) من الساعة المشتركة AppClock — لضمان دقة الوقت
    // المتبقي، بمؤقّت واحد مشترك بدل مؤقّت مستقل لكل شاشة.
    val now by com.josephlawyer.app.core.util.rememberMinuteTick()

    // دالة مساعدة لحساب وقت التنبيه الفعلي (التاريخ + وقت التذكير)
    fun alertNotifyTime(alert: Alert): Long {
        return NotificationHelper.computeNotifyTime(alert.date, reminderHour, reminderMinute)
    }

    // التنبيهات المعروضة تأتي مفلترة ومرتّبة مسبقًا من قاعدة البيانات حسب الفلتر المحدد،
    // وتُحمّل تدريجيًا دفعةً بعد دفعة عند التمرير. لا حاجة لإعادة التصفية في الذاكرة.
    val filteredAlerts = remember(alerts, pinnedAlerts) { alerts.sortedByDescending { it.id in pinnedAlerts } }

    Scaffold(
        // تصفير حواف النظام لأن الـ Scaffold الخارجي في MainActivity طبّقها بالفعل،
        // وإعادة تطبيقها هنا تُنتج هامشًا مكررًا أعلى الصفحة وأسفلها فوق شريط التنقل
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAdd = true },
                containerColor = MaterialTheme.colorScheme.secondary,
                icon = { Icon(Icons.Default.Notifications, contentDescription = null) },
                text = { Text(stringResource(R.string.alerts_new_label)) },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ChipSelector(options = filters, selected = filter, modifier = Modifier.weight(1f)) { filter = it }
                Spacer(Modifier.size(8.dp))
                IconButton(
                    onClick = {
                        scope.launch {
                            try {
                                // التصدير يشمل كل التنبيهات المطابقة للفلتر لا الصفحة المعروضة فقط
                                val exportAlerts = vm.alertsForExport(filter)
                                val sections = exportAlerts.map { a ->
                                    val case = a.caseId?.let { id -> caseById[id] }
                                    val clientName = case?.let { c -> clientById[c.clientId]?.name }
                                    a.title to listOfNotNull(
                                        pdfDateLabelTemplate.format(formatDate(a.date)),
                                        pdfTypeLabelTemplate.format(a.type),
                                        if (a.description.isNotBlank()) pdfDescriptionLabelTemplate.format(a.description) else null,
                                        clientName?.let { pdfClientLabelTemplate.format(it) },
                                        case?.let { pdfCaseLabelTemplate.format("${formatCaseNumber(it.caseNumber, it.caseYear)} - ${it.title}") },
                                        pdfStatusLabelTemplate.format(if (a.done) statusDoneLabel else statusNotDoneLabel),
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

            if (filteredAlerts.isEmpty()) {
                val (icon, title, subtitle) = when (filter) {
                    "قادمة" -> Triple(Icons.Default.NotificationsNone, stringResource(R.string.alerts_empty_upcoming_title), stringResource(R.string.alerts_empty_upcoming_subtitle))
                    "فائتة" -> Triple(Icons.Default.NotificationsNone, stringResource(R.string.alerts_empty_past_title), stringResource(R.string.alerts_empty_past_subtitle))
                    "منجزة" -> Triple(Icons.Default.CheckCircle, stringResource(R.string.alerts_empty_done_title), stringResource(R.string.alerts_empty_done_subtitle))
                    else -> Triple(Icons.Default.NotificationsNone, stringResource(R.string.alerts_empty_all_title), stringResource(R.string.alerts_empty_all_subtitle))
                }
                Box(Modifier.fillMaxSize()) { EmptyState(icon, title, subtitle) }
            } else {
                // الحالة مرفوعة إلى MainApp حتى لا تضيع عند فتح القضية المرتبطة
                // والرجوع، ولا تُقيد القائمة مجددًا بأول 20 تنبيهًا.
                // كشف الاقتراب من نهاية القائمة وتحميل دفعة إضافية (تحميل تدريجي)
                LaunchedEffect(listState, filteredAlerts.size) {
                    snapshotFlow {
                        val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                        filteredAlerts.isNotEmpty() && lastVisible >= filteredAlerts.size - 5
                    }
                        .distinctUntilChanged()
                        .filter { it }
                        .collect { vm.loadMoreAlerts() }
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(filteredAlerts, key = { it.id }) { a ->
                        val notifyTime = alertNotifyTime(a)
                        val days = daysUntil(notifyTime)
                        val hasCase = a.caseId != null && a.caseId > 0 && cases.any { it.id == a.caseId }
                        // حالة إظهار/إخفاء المعلومات الحساسة في كل إشعار - تبدأ ظاهرة
                        var alertInfoVisible by remember(a.id) { mutableStateOf(true) }
                        val hiddenText = "••••••"
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { actionMenuTarget = a },
                        ) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = a.done, onCheckedChange = { vm.toggleAlert(a) })
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        if (alertInfoVisible) a.title else hiddenText,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        textDecoration = if (a.done) TextDecoration.LineThrough else null,
                                    )
                                    // حقل ربط بقضية: اسم الموكل - رقم القضية وسنتها - موضوع القضية
                                    if (hasCase) {
                                        val linkedCase = caseById[a.caseId]
                                        if (linkedCase != null) {
                                            val clientName = clientById[linkedCase.clientId]?.name?.trim().orEmpty()
                                            val caseRef = buildString {
                                                if (clientName.isNotBlank()) {
                                                    append(clientName)
                                                    append(" - ")
                                                }
                                                append(formatCaseNumber(linkedCase.caseNumber, linkedCase.caseYear))
                                                if (linkedCase.title.isNotBlank()) {
                                                    append(" - ")
                                                    append(linkedCase.title)
                                                }
                                            }
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Default.Gavel, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.tertiary)
                                                Spacer(Modifier.size(4.dp))
                                                Text(
                                                    if (alertInfoVisible) caseRef else hiddenText,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.tertiary,
                                                    maxLines = 2,
                                                )
                                            }
                                        }
                                    }
                                    // وصف الجلسة/الجلسة القادمة (الغرض أو القرار) يُعرض تحت حقل ربط القضية.
                                    // عند تجاوز الوصف عشرين سطرًا يُختصر ويظهر زر لإظهار المزيد
                                    // (بنفس أسلوب بطاقات صفحة الأعمال الإدارية).
                                    if (a.description.isNotBlank()) {
                                        var expandedDesc by remember(a.id) { mutableStateOf(false) }
                                        val lines = a.description.lines()
                                        val needsMore = lines.size > 20 || a.description.length > 800
                                        Text(
                                            text = when {
                                                !alertInfoVisible -> hiddenText
                                                !expandedDesc && needsMore -> lines.take(20).joinToString("\n")
                                                else -> a.description
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = if (expandedDesc || !alertInfoVisible) Int.MAX_VALUE else 20,
                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                        )
                                        if (needsMore && alertInfoVisible) {
                                            TextButton(onClick = { expandedDesc = !expandedDesc }) {
                                                Text(if (expandedDesc) "إخفاء التفاصيل" else "إظهار بقية التفاصيل")
                                            }
                                        }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(formatDate(a.date), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                        if (!a.done) {
                                            val remaining = formatTimeRemaining(notifyTime)
                                            val isPast = notifyTime <= now
                                            Text(
                                                remainingTimeSuffixTemplate.format(remaining),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (isPast) MaterialTheme.colorScheme.error else if (days in 0..3) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                                            )
                                        }
                                    }
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    IconButton(onClick = { scope.launch { LawyerSettings.togglePinnedAlert(context, a.id) } }) { Icon(Icons.Default.PushPin, contentDescription = if (a.id in pinnedAlerts) "Unpin" else "Pin", tint = if (a.id in pinnedAlerts) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline) }
                                    IconButton(onClick = { editAlertTarget = a }) { Icon(Icons.Default.Edit, contentDescription = "Edit Alert", tint = MaterialTheme.colorScheme.primary) }
                                    StatusBadge(a.type, MaterialTheme.colorScheme.tertiary)
                                    Spacer(Modifier.height(4.dp))
                                    IconButton(onClick = { deleteAlertTarget = a }) { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) }
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(70.dp)) }
                }
            }
        }
    }

    // نافذة قائمة الخيارات عند النقر على التنبيه: تعديل التنبيه أو الانتقال إلى القضية
    val menuAlert = actionMenuTarget
    if (menuAlert != null) {
        val a = menuAlert
        val linkedCaseId = a.caseId
        val hasCase = linkedCaseId != null && linkedCaseId > 0 && cases.any { it.id == linkedCaseId }
        Dialog(onDismissRequest = { actionMenuTarget = null }) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(vertical = 8.dp)) {
                    Text(
                        a.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                        maxLines = 2,
                    )
                    HorizontalDivider()
                    // خيار: تعديل التنبيه
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .clickable { editAlertTarget = a; actionMenuTarget = null }
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.size(16.dp))
                        Text(stringResource(R.string.alerts_menu_edit), style = MaterialTheme.typography.bodyLarge)
                    }
                    // خيار: الانتقال إلى القضية (يظهر فقط إذا كان التنبيه مرتبطًا بقضية)
                    if (hasCase && linkedCaseId != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .clickable { onOpenCase(linkedCaseId); actionMenuTarget = null }
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Default.Gavel, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                            Spacer(Modifier.size(16.dp))
                            Text(stringResource(R.string.alerts_menu_go_to_case), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }

    // نافذة تأكيد حذف التنبيه
    val deleteAlert = deleteAlertTarget
    if (deleteAlert != null) {
        val a = deleteAlert
        AlertDialog(
            onDismissRequest = { deleteAlertTarget = null },
            title = { Text(stringResource(R.string.alerts_delete_dialog_title)) },
            text = { Text(stringResource(R.string.alerts_delete_dialog_message, a.title)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.deleteAlert(a)
                        deleteAlertTarget = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text(stringResource(R.string.common_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteAlertTarget = null }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }

    if (showAdd) {
        AlertFormDialog(vm = vm, cases = cases, clients = clients, initial = null, onDismiss = { showAdd = false })
    }

    if (editAlertTarget != null) {
        AlertFormDialog(vm = vm, cases = cases, clients = clients, initial = editAlertTarget, onDismiss = { editAlertTarget = null })
    }
}

/**
 * نموذج إضافة/تعديل تنبيه — يُستخدم لكل من إنشاء تنبيه جديد وتعديل تنبيه موجود.
 * عند التعديل (initial != null) تُحافظ العملية على نفس معرّف التنبيه بحيث يُحدَّث بدلاً من التكرار.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AlertFormDialog(
    vm: AppViewModel,
    cases: List<com.josephlawyer.app.core.data.CaseEntity>,
    clients: List<com.josephlawyer.app.core.data.Client>,
    initial: Alert?,
    onDismiss: () -> Unit,
) {
    // === إصلاح البحث الخطي O(n) المتكرر داخل قائمة اختيار القضية المنسدلة ===
    // خريطة تُبنى مرة واحدة بدل بحث firstOrNull الخطي المتكرر لكل قضية في
    // القائمة المنسدلة أدناه — انظر تقرير الأداء للتفاصيل.
    val clientById = remember(clients) { clients.associateBy { it.id } }
    val isEdit = initial != null
    // === الاحتفاظ المؤقت بالمسودة (عند الإضافة فقط) ===
    // تُربط الحقول بمسودة محفوظة في الـ ViewModel بحيث لا تضيع البيانات المدخلة
    // إذا أُغلق النموذج بالخطأ (رجوع/نقر خارج النافذة) قبل الحفظ.
    // تُمسح المسودة فقط بعد الحفظ الناجح. عند التعديل تُعرض بيانات التنبيه نفسه.
    // إصلاح 3: بلا !! — smart cast عبر initial != null
    val titleState = if (initial != null) rememberSaveable { mutableStateOf(initial.title) } else vm.alertDraft.title
    val descState = if (initial != null) rememberSaveable { mutableStateOf(initial.description) } else vm.alertDraft.description
    val dateState = if (initial != null) rememberSaveable { mutableLongStateOf(initial.date) } else vm.alertDraft.date
    val typeState = if (initial != null) rememberSaveable { mutableStateOf(initial.type) } else vm.alertDraft.type
    val linkedCaseIdState = if (initial != null) rememberSaveable { mutableLongStateOf(initial.caseId ?: 0L) } else vm.alertDraft.caseId

    var title by titleState
    var desc by descState
    var date by dateState
    var type by typeState
    var linkedCaseId by linkedCaseIdState
    var caseMenuExpanded by remember { mutableStateOf(false) }
    var pendingLinkedSave by remember { mutableStateOf<Alert?>(null) }
    val linkedToWork = initial != null && (initial.adminTaskId != null || (initial.type == "جلسة" && initial.caseId != null))
    if (pendingLinkedSave != null) {
        val linkedMessage = if (initial?.adminTaskId != null) {
            "هل تريد تعديل البيانات المرتبطة بالتنبيه في قائمة الأعمال الإدارية.؟"
        } else {
            "هل تريد تعديل البيانات المرتبطة بالتنبيه في قائمة الجلسات.؟"
        }
        AlertDialog(onDismissRequest = { pendingLinkedSave = null },
            text = { Text(linkedMessage) },
            confirmButton = { TextButton(onClick = { pendingLinkedSave?.let { edited -> initial?.let { original -> vm.saveAlertWithLinkedData(edited, original) } }; pendingLinkedSave = null; onDismiss() }) { Text("نعم") } },
            dismissButton = { TextButton(onClick = { pendingLinkedSave?.let(vm::saveAlert); pendingLinkedSave = null; onDismiss() }) { Text("لا") } })
    }

    FormSheet(
        title = if (isEdit) stringResource(R.string.alerts_form_title_edit) else stringResource(R.string.alerts_form_title_add),
        confirmEnabled = title.isNotBlank(),
        onDismiss = onDismiss,
        onConfirm = {
            val alertToSave = (initial ?: Alert(title = "", date = 0L)).copy(
                title = title.trim(),
                description = desc.trim(),
                date = date,
                type = type,
                caseId = linkedCaseId.takeIf { it > 0L },
            )
            if (linkedToWork) { pendingLinkedSave = alertToSave } else {
                vm.saveAlert(alertToSave)
                if (!isEdit) vm.clearDraftAlert()
                onDismiss()
            }
        },
    ) {
        // === ربط التنبيه بقضية معينة (اختياري) ===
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

        LabeledField(title, { title = it }, stringResource(R.string.alerts_title_field_label))
        LabeledField(desc, { desc = it }, stringResource(R.string.common_description_label), singleLine = false)
        DatePickerField(stringResource(R.string.alerts_date_field_label), date) { date = it }
        FieldLabel(stringResource(R.string.alerts_type_field_label))
        ChipSelector(listOf("موعد", "جلسة", "حكم", "تنفيذ", "عام"), type) { type = it }
    }
}
