package com.josephlawyer.app.office.agenda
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.josephlawyer.app.R
import com.josephlawyer.app.core.data.LawyerSettings
import com.josephlawyer.app.core.data.Session
import com.josephlawyer.app.office.components.ChipSelector
import com.josephlawyer.app.core.ui.components.EmptyState
import com.josephlawyer.app.core.util.Exporter
import com.josephlawyer.app.core.util.FileManager
import com.josephlawyer.app.core.util.formatCaseNumber
import com.josephlawyer.app.core.util.formatDate
import com.josephlawyer.app.office.viewmodel.AppViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.josephlawyer.app.core.util.AppClock

private data class AgendaItem(
    val session: Session,
    val displayDate: Long,
    val isNextDate: Boolean,
)

@Composable
fun AgendaScreen(vm: AppViewModel, listState: LazyListState, onOpenCase: (Long) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sessions by vm.agendaSessions.collectAsStateWithLifecycle(initialValue = emptyList())
    val cases by vm.cases.collectAsStateWithLifecycle()
    val clients by vm.clients.collectAsStateWithLifecycle()

    // === إصلاح البحث الخطي O(n) المتكرر داخل كل عنصر أجندة معروض ===
    // خريطتان تُبنيان مرة واحدة فقط بدل بحث firstOrNull الخطي المتكرر
    // لكل عنصر (جلسة/تنبيه) في القائمة — انظر تقرير الأداء للتفاصيل.
    val caseById = remember(cases) { cases.associateBy { it.id } }
    val clientById = remember(clients) { clients.associateBy { it.id } }
    // rememberSaveable حتى يبقى الفلتر كما هو عند الانتقال إلى قضية والعودة بزر الرجوع
    // يتضمن خيار "التقويم" (بعد "الكل") الذي يعرض الجلسات في منتقي تقويم شهري
    var filter by rememberSaveable { mutableStateOf("القادمة") }
    // الوقت الحالي (بدقّة الدقيقة) من الساعة المشتركة AppClock — لضمان دقة تصنيف
    // الجلسات (قادمة/سابقة) عبر منتصف الليل، بمؤقّت واحد مشترك بدل مؤقّت لكل شاشة.
    val now by com.josephlawyer.app.core.util.rememberMinuteTick()

    val lawyerName by LawyerSettings.getLawyerName(context).collectAsStateWithLifecycle(initialValue = "")
    val lawyerPhone by LawyerSettings.getLawyerPhone(context).collectAsStateWithLifecycle(initialValue = "")

    // === قوالب نصوص PDF/Toast — تُقرأ هنا (سياق @Composable) وتُستخدم لاحقًا داخل ===
    // === scope.launch { ... } لأن stringResource() لا يُستدعى إلا من composable ===
    val agendaDash = stringResource(R.string.common_dash_placeholder)
    val attachmentAddedToast = stringResource(R.string.agenda_attachment_added_toast)
    val exportFailedToast = stringResource(R.string.common_export_failed_toast)
    val pdfSessionTitleUpcoming = stringResource(R.string.agenda_pdf_session_title_upcoming)
    val pdfSessionTitleRegular = stringResource(R.string.agenda_pdf_session_title_regular)
    val pdfCaseLabelTemplate = stringResource(R.string.agenda_pdf_case_label)
    val pdfClientLabelTemplate = stringResource(R.string.agenda_pdf_client_label)
    val pdfCourtLabelTemplate = stringResource(R.string.agenda_pdf_court_label)
    val pdfPurposeLabelTemplate = stringResource(R.string.agenda_pdf_purpose_label)
    val pdfDecisionLabelTemplate = stringResource(R.string.agenda_pdf_decision_label)
    val pdfStatusLabelTemplate = stringResource(R.string.agenda_pdf_status_label)
    val statusDoneLabel = stringResource(R.string.agenda_status_done)
    val statusUpcomingLabel = stringResource(R.string.agenda_status_upcoming)
    val exportReportTitle = stringResource(R.string.agenda_export_report_title)
    val exportFileName = stringResource(R.string.agenda_export_file_name)

    var selectedSessionForAttachment by remember { mutableStateOf<Session?>(null) }
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val targetSession = selectedSessionForAttachment
        if (uri != null && targetSession != null) {
            FileManager.takePersistableAccess(context, uri)
            val name = FileManager.getFileName(context, uri)
            val mime = context.contentResolver.getType(uri) ?: ""
            vm.saveAttachment(
                com.josephlawyer.app.core.data.Attachment(
                    caseId = targetSession.caseId,
                    name = name,
                    uri = uri.toString(),
                    mime = mime,
                    sessionId = targetSession.id
                )
            )
            android.widget.Toast.makeText(context, attachmentAddedToast, android.widget.Toast.LENGTH_SHORT).show()
            selectedSessionForAttachment = null
        }
    }

    // تحديث فلتر الأجندة على مستوى قاعدة البيانات (خيار التقويم له مصدر بيانات مستقل)
    LaunchedEffect(filter) { if (filter != "التقويم") vm.setAgendaFilter(filter) }

    // بناء عناصر الأجندة من الجلسات المفلترة في SQL
    val allItems = remember(sessions, filter, now) {
        sessions.flatMap { s ->
            val items = mutableListOf<AgendaItem>()
            when (filter) {
                "القادمة" -> {
                    if (!s.done && s.date >= now - 86_400_000L) items.add(AgendaItem(s, s.date, false))
                    if (s.nextDate > 0L && s.nextDate >= now - 86_400_000L) items.add(AgendaItem(s, s.nextDate, true))
                }
                "السابقة" -> {
                    if (s.done || s.date < now) items.add(AgendaItem(s, s.date, false))
                    if (s.nextDate > 0L && s.nextDate < now) items.add(AgendaItem(s, s.nextDate, true))
                }
                else -> {
                    items.add(AgendaItem(s, s.date, false))
                    if (s.nextDate > 0L) items.add(AgendaItem(s, s.nextDate, true))
                }
            }
            items
        }
    }

    val list = remember(allItems, filter, now) {
        when (filter) {
            "القادمة" -> allItems.sortedBy { it.displayDate }
            "السابقة" -> allItems.sortedByDescending { it.displayDate }
            else -> allItems.sortedByDescending { it.displayDate }
        }
    }
    val grouped = list.groupBy { SimpleDateFormat("yyyy/MM", Locale("ar")).format(Date(it.displayDate)) }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ChipSelector(options = listOf("القادمة", "السابقة", "الكل", "التقويم"), selected = filter, modifier = Modifier.weight(1f)) { filter = it }
            if (filter != "التقويم") {
                Spacer(Modifier.size(8.dp))
                IconButton(
                    onClick = {
                        scope.launch {
                            try {
                                // جلب كل الجلسات المطابقة للفلتر من قاعدة البيانات (لا الصفحة المحمّلة فقط)
                                val exportSessions = vm.agendaSessionsForExport(filter)
                                // بناء عناصر الأجندة بنفس منطق العرض
                                val exportItems = exportSessions.flatMap { s ->
                                    val items = mutableListOf<AgendaItem>()
                                    when (filter) {
                                        "القادمة" -> {
                                            if (!s.done && s.date >= now - 86_400_000L) items.add(AgendaItem(s, s.date, false))
                                            if (s.nextDate > 0L && s.nextDate >= now - 86_400_000L) items.add(AgendaItem(s, s.nextDate, true))
                                        }
                                        "السابقة" -> {
                                            if (s.done || s.date < now) items.add(AgendaItem(s, s.date, false))
                                            if (s.nextDate > 0L && s.nextDate < now) items.add(AgendaItem(s, s.nextDate, true))
                                        }
                                        else -> {
                                            items.add(AgendaItem(s, s.date, false))
                                            if (s.nextDate > 0L) items.add(AgendaItem(s, s.nextDate, true))
                                        }
                                    }
                                    items
                                }
                                val exportList = when (filter) {
                                    "القادمة" -> exportItems.sortedBy { it.displayDate }
                                    else -> exportItems.sortedByDescending { it.displayDate }
                                }
                                val sections = exportList.map { item ->
                                    val s = item.session
                                    val case = caseById[s.caseId]
                                    val clientName = case?.let { c -> clientById[c.clientId]?.name } ?: agendaDash
                                    val dateLabel = formatDate(item.displayDate)
                                    val titlePrefix = if (item.isNextDate) pdfSessionTitleUpcoming else pdfSessionTitleRegular
                                    val caseLabel = case?.let { formatCaseNumber(it.caseNumber, it.caseYear) + " - " + it.title } ?: agendaDash
                                    // اسم المحكمة: من الجلسة إن وُجد، وإلا يُجلب تلقائيًا من بيانات القضية
                                    val courtName = s.court.ifBlank { case?.court.orEmpty() }.ifEmpty { agendaDash }
                                    "$titlePrefix - $dateLabel" to listOf(
                                        pdfCaseLabelTemplate.format(caseLabel),
                                        pdfClientLabelTemplate.format(clientName),
                                        pdfCourtLabelTemplate.format(courtName),
                                        pdfPurposeLabelTemplate.format(s.purpose.ifEmpty { agendaDash }),
                                        pdfDecisionLabelTemplate.format(s.decision.ifEmpty { agendaDash }),
                                        pdfStatusLabelTemplate.format(if (s.done) statusDoneLabel else statusUpcomingLabel),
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
        }
        if (filter == "التقويم") {
            // عرض التقويم الشهري: النقر على يوم يعرض جلساته
            AgendaCalendarView(vm = vm, onOpenCase = onOpenCase)
        } else if (list.isEmpty()) {
            EmptyState(Icons.Default.EventAvailable, stringResource(R.string.agenda_empty_title))
        } else {
            // الحالة مرفوعة إلى MainApp حتى تبقى القائمة عند موضعها بعد فتح القضية
            // المرتبطة والرجوع، بما في ذلك العناصر المحمّلة بعد أول 20 جلسة.
            // كشف التمرير للأسفل وتحميل المزيد عند الاقتراب من نهاية القائمة
            LaunchedEffect(listState, list.size) {
                snapshotFlow {
                    val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                    list.isNotEmpty() && lastVisible >= list.size - 5
                }
                    .distinctUntilChanged()
                    .filter { it }
                    .collect { vm.loadMoreAgenda() }
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                grouped.forEach { (month, items) ->
                    item {
                        Text(month, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary, modifier = Modifier.padding(vertical = 6.dp))
                    }
                    items(items) { item ->
                        val s = item.session
                        val case = caseById[s.caseId]
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (item.isNextDate)
                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.3f)
                                else
                                    MaterialTheme.colorScheme.surface
                            ),
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { onOpenCase(s.caseId) }
                        ) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier.size(54.dp).background(
                                        if (item.isNextDate)
                                            MaterialTheme.colorScheme.secondaryContainer
                                        else
                                            MaterialTheme.colorScheme.primaryContainer,
                                        RoundedCornerShape(12.dp)
                                    ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            SimpleDateFormat("dd", Locale.US).format(Date(item.displayDate)),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (item.isNextDate)
                                                MaterialTheme.colorScheme.secondary
                                            else
                                                MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            SimpleDateFormat("MMM", Locale("ar")).format(Date(item.displayDate)),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (item.isNextDate)
                                                MaterialTheme.colorScheme.secondary
                                            else
                                                MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                Spacer(Modifier.size(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        val clientName = case?.let { c -> clientById[c.clientId]?.name }
                                        Text(
                                            clientName ?: stringResource(R.string.agenda_case_fallback_title),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (item.isNextDate) {
                                            Spacer(Modifier.size(6.dp))
                                            Icon(
                                                Icons.Default.Schedule,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                                tint = MaterialTheme.colorScheme.secondary
                                            )
                                            Text(
                                                stringResource(R.string.agenda_alert_suffix),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.secondary,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                    }
                                    Text(
                                        "${case?.let { formatCaseNumber(it.caseNumber, it.caseYear) } ?: ""} • ${s.purpose}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    val displayCourt = s.court.ifBlank { case?.court.orEmpty() }
                                    if (displayCourt.isNotBlank()) {
                                        Text(displayCourt, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                val sessionAttachments by vm.attachmentsForSession(s.id).collectAsStateWithLifecycle(initialValue = emptyList())
                                IconButton(onClick = {
                                    selectedSessionForAttachment = s
                                    pickFile.launch(arrayOf("*/*"))
                                }) {
                                    Icon(Icons.Default.AttachFile, contentDescription = stringResource(R.string.agenda_add_attachment_cd), tint = MaterialTheme.colorScheme.secondary)
                                }
                                if (sessionAttachments.isNotEmpty()) {
                                    IconButton(onClick = {
                                        val attachment = sessionAttachments.first()
                                        FileManager.openAttachment(context, attachment.uri, attachment.mime)
                                    }) {
                                        Icon(Icons.Default.OpenInNew, contentDescription = stringResource(R.string.agenda_open_attachment_cd), tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(70.dp)) }
            }
        }
    }
}