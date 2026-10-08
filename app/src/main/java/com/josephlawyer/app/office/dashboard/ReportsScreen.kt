package com.josephlawyer.app.office.dashboard
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.josephlawyer.app.R
import com.josephlawyer.app.core.data.LawyerSettings
import com.josephlawyer.app.core.util.Exporter
import com.josephlawyer.app.core.util.FileManager
import com.josephlawyer.app.core.util.formatCaseNumber
import com.josephlawyer.app.core.util.formatDate
import com.josephlawyer.app.core.util.formatMoney
import com.josephlawyer.app.core.util.formatMoneyEnglish
import com.josephlawyer.app.office.viewmodel.AppViewModel

import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.Settings

@Composable
fun ReportsScreen(vm: AppViewModel) {
    val context = LocalContext.current
    val cases by vm.cases.collectAsStateWithLifecycle()
    val clients by vm.clients.collectAsStateWithLifecycle()
    val sessions by vm.sessions.collectAsStateWithLifecycle()
    val executions by vm.executions.collectAsStateWithLifecycle()
    val alerts by vm.alerts.collectAsStateWithLifecycle()
    var financialVisible by rememberSaveable { mutableStateOf(false) }

    // === إصلاح البحث الخطي O(n) المتكرر عند بناء كل تقرير (PDF/XLSX) ===
    // خريطتان تُبنيان مرة واحدة فقط بدل بحث firstOrNull الخطي المتكرر لكل قضية/
    // جلسة/تنفيذ/تنبيه عند تصدير تقارير قد تضم مئات أو آلاف السطور — انظر تقرير الأداء.
    val caseById = remember(cases) { cases.associateBy { it.id } }
    val clientById = remember(clients) { clients.associateBy { it.id } }

    val lawyerName by LawyerSettings.getLawyerName(context).collectAsStateWithLifecycle(initialValue = "")
    val lawyerPhone by LawyerSettings.getLawyerPhone(context).collectAsStateWithLifecycle(initialValue = "")

    val totalFees = cases.sumOf { it.fees }
    val totalPaid = cases.sumOf { it.paid }
    val byType = cases.groupBy { it.caseType }.mapValues { it.value.size }
    val byStatus = cases.groupBy { it.status }.mapValues { it.value.size }
        .toList().sortedBy { com.josephlawyer.app.core.ui.components.caseStatusRank(it.first) }.toMap()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text(stringResource(R.string.reports_screen_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(R.string.reports_financial_summary_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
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
                        com.josephlawyer.app.core.ui.components.InfoRow(stringResource(R.string.reports_total_fees_label), formatMoneyEnglish(totalFees))
                        com.josephlawyer.app.core.ui.components.InfoRow(stringResource(R.string.reports_collected_label), formatMoneyEnglish(totalPaid))
                        com.josephlawyer.app.core.ui.components.InfoRow(stringResource(R.string.reports_remaining_label), formatMoneyEnglish(totalFees - totalPaid))
                    }
                    Spacer(Modifier.height(4.dp))
                    com.josephlawyer.app.core.ui.components.InfoRow(stringResource(R.string.reports_cases_count_label), cases.size.toString())
                    com.josephlawyer.app.core.ui.components.InfoRow(stringResource(R.string.reports_clients_count_label), clients.size.toString())
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.reports_cases_by_status_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    val max = (byStatus.values.maxOrNull() ?: 1).coerceAtLeast(1)
                    byStatus.forEach { (status, count) ->
                        Column(Modifier.padding(vertical = 4.dp)) {
                            Row {
                                Text(status, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                Text(count.toString(), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.height(4.dp))
                            androidx.compose.foundation.layout.Box(
                                Modifier.fillMaxWidth().height(8.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(50)),
                            ) {
                                androidx.compose.foundation.layout.Box(
                                    Modifier.fillMaxWidth(count.toFloat() / max).height(8.dp).background(com.josephlawyer.app.core.ui.components.statusColor(status), RoundedCornerShape(50)),
                                )
                            }
                        }
                    }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.reports_cases_by_type_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    byType.forEach { (t, c) -> com.josephlawyer.app.core.ui.components.InfoRow(t, c.toString()) }
                }
            }
        }
        item {
            Text(stringResource(R.string.reports_export_section_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        item {
            ExportCard(stringResource(R.string.reports_cases_pdf_card_title), stringResource(R.string.reports_cases_pdf_card_subtitle), Icons.Default.PictureAsPdf, Color(0xFFC0392B)) {
                val sections = cases.map { c ->
                    "${formatCaseNumber(c.caseNumber, c.caseYear)} - ${c.title}" to listOfNotNull(
                        "الموكل: ${clientById[c.clientId]?.name ?: "بدون موكل"}",
                        "صفة الموكل: ${c.capacity}",
                        "الخصم: ${c.opponent}",
                        "المحكمة: ${c.court}",
                        "النوع: ${c.caseType}",
                        "الحالة: ${c.status}",
                        if (c.description.isNotBlank()) "الملاحظات: ${c.description}" else null,
                    )
                }
                try {
                    val file = Exporter.buildPdf(context, "تقرير_القضايا.pdf", "تقرير القضايا", sections, lawyerName, lawyerPhone)
                    Exporter.share(context, file, "application/pdf")
                } catch (_: Exception) {
                    android.widget.Toast.makeText(context, context.getString(R.string.common_export_failed_toast), android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        }
        item {
            ExportCard(stringResource(R.string.reports_cases_xlsx_card_title), stringResource(R.string.reports_cases_xlsx_card_subtitle), Icons.Default.GridOn, Color(0xFF1E8449)) {
                val headers = listOf("رقم القضية", "لسنة", "موضوع القضية", "الموكل", "نوع القضية", "صفة الموكل", "الخصم", "المحكمة", "اسم القاضي", "الحالة", "الأتعاب", "المدفوع", "المتبقي")
                val rows = cases.map { c ->
                    listOf(
                        c.caseNumber,
                        c.caseYear,
                        c.title,
                        clientById[c.clientId]?.name ?: "بدون موكل",
                        c.caseType,
                        c.capacity,
                        c.opponent,
                        c.court,
                        c.judgeName,
                        c.status,
                        formatMoney(c.fees),
                        formatMoney(c.paid),
                        formatMoney(c.fees - c.paid),
                    )
                }
                try {
                    val file = Exporter.buildXlsx(context, "سجل_القضايا.xlsx", "القضايا", headers, rows)
                    Exporter.share(context, file, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                } catch (_: Exception) {
                    android.widget.Toast.makeText(context, context.getString(R.string.common_export_failed_toast), android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        }
        item {
            ExportCard(stringResource(R.string.reports_sessions_xlsx_card_title), stringResource(R.string.reports_sessions_xlsx_card_subtitle), Icons.Default.GridOn, MaterialTheme.colorScheme.primary) {
                val headers = listOf("رقم القضية", "لسنة", "موضوع القضية", "الموكل", "تاريخ الجلسة", "الغرض من الجلسة", "المحكمة", "اسم القاضي", "القرار", "الجلسة القادمة (تنبيه)", "تمت الجلسة")
                val rows = sessions.sortedByDescending { it.date }.map { s ->
                    val case = caseById[s.caseId]
                    listOf(
                        case?.caseNumber ?: "—",
                        case?.caseYear ?: "",
                        case?.title ?: "—",
                        case?.let { c -> clientById[c.clientId]?.name } ?: "بدون موكل",
                        formatDate(s.date),
                        s.purpose,
                        s.court.ifBlank { case?.court.orEmpty() },
                        s.judgeName,
                        s.decision,
                        if (s.nextDate > 0L) formatDate(s.nextDate) else "",
                        if (s.done) "نعم" else "لا",
                    )
                }
                try {
                    val file = Exporter.buildXlsx(context, "جدول_الجلسات.xlsx", "الجلسات", headers, rows)
                    Exporter.share(context, file, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                } catch (_: Exception) {
                    android.widget.Toast.makeText(context, context.getString(R.string.common_export_failed_toast), android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        }
        item {
            ExportCard(stringResource(R.string.reports_execution_pdf_card_title), stringResource(R.string.reports_execution_pdf_card_subtitle), Icons.Default.PictureAsPdf, MaterialTheme.colorScheme.secondary) {
                val sections = executions.map { e ->
                    val case = caseById[e.caseId]
                    val fileLabel = if (e.fileNumber.isNotBlank()) formatCaseNumber(e.fileNumber, e.fileYear) else "رقم القضية التنفيذية"
                    "$fileLabel - ${case?.let { formatCaseNumber(it.caseNumber, it.caseYear) + " - " + it.title } ?: "—"}" to listOf(
                        "التاريخ: ${formatDate(e.date)}",
                        "المبلغ: ${formatMoney(e.amount)} - المحصل: ${formatMoney(e.collected)}",
                        "الحالة: ${e.status}",
                    )
                }
                try {
                    val file = Exporter.buildPdf(context, "تقرير_التنفيذ.pdf", "تقرير التنفيذ", sections, lawyerName, lawyerPhone)
                    Exporter.share(context, file, "application/pdf")
                } catch (_: Exception) {
                    android.widget.Toast.makeText(context, context.getString(R.string.common_export_failed_toast), android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        }
        item {
            ExportCard(stringResource(R.string.reports_agenda_pdf_card_title), stringResource(R.string.reports_agenda_pdf_card_subtitle), Icons.Default.PictureAsPdf, MaterialTheme.colorScheme.tertiary) {
                data class AgendaEntry(val displayDate: Long, val isNextDate: Boolean, val session: com.josephlawyer.app.core.data.Session)
                val entries = sessions.flatMap { s ->
                    val list = mutableListOf<AgendaEntry>()
                    if (s.date > 0L) list.add(AgendaEntry(s.date, false, s))
                    if (s.nextDate > 0L) list.add(AgendaEntry(s.nextDate, true, s))
                    list
                }.sortedBy { it.displayDate }
                val sections = entries.map { entry ->
                    val s = entry.session
                    val case = caseById[s.caseId]
                    val clientName = case?.let { c -> clientById[c.clientId]?.name } ?: "—"
                    val caseLabel = case?.let { formatCaseNumber(it.caseNumber, it.caseYear) + " - " + it.title } ?: "—"
                    val titlePrefix = if (entry.isNextDate) "جلسة قادمة" else "جلسة"
                    "$titlePrefix - ${formatDate(entry.displayDate)}" to listOf(
                        "القضية: $caseLabel",
                        "الموكل: $clientName",
                        "المحكمة: ${s.court.ifEmpty { "—" }}",
                        "الغرض: ${s.purpose.ifEmpty { "—" }}",
                        "القرار: ${s.decision.ifEmpty { "—" }}",
                        "الحالة: ${if (s.done) "منعقدة" else "قادمة"}",
                    )
                }
                try {
                    val file = Exporter.buildPdf(context, "تقرير_أجندة_الجلسات.pdf", "تقرير أجندة الجلسات", sections, lawyerName, lawyerPhone)
                    Exporter.share(context, file, "application/pdf")
                } catch (_: Exception) {
                    android.widget.Toast.makeText(context, context.getString(R.string.common_export_failed_toast), android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        }
        item {
            ExportCard(stringResource(R.string.reports_alerts_pdf_card_title), stringResource(R.string.reports_alerts_pdf_card_subtitle), Icons.Default.PictureAsPdf, Color(0xFF8E44AD)) {
                val sections = alerts.sortedByDescending { it.date }.map { a ->
                    val case = a.caseId?.let { id -> caseById[id] }
                    a.title to listOfNotNull(
                        "التاريخ: ${formatDate(a.date)}",
                        "النوع: ${a.type}",
                        if (a.description.isNotBlank()) "الوصف: ${a.description}" else null,
                        case?.let { "القضية: ${formatCaseNumber(it.caseNumber, it.caseYear)} - ${it.title}" },
                        "الحالة: ${if (a.done) "منجز" else "غير منجز"}",
                    )
                }
                try {
                    val file = Exporter.buildPdf(context, "تقرير_التنبيهات.pdf", "تقرير التنبيهات", sections, lawyerName, lawyerPhone)
                    Exporter.share(context, file, "application/pdf")
                } catch (_: Exception) {
                    android.widget.Toast.makeText(context, context.getString(R.string.common_export_failed_toast), android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        }
        item {
            ExportCard(stringResource(R.string.reports_clients_pdf_card_title), stringResource(R.string.reports_clients_pdf_card_subtitle), Icons.Default.PictureAsPdf, Color(0xFF2980B9)) {
                val sections = clients.sortedBy { it.name }.map { c ->
                    val caseCount = cases.count { it.clientId == c.id }
                    c.name to listOfNotNull(
                        "النوع: ${c.type}",
                        if (c.phone.isNotBlank()) "الهاتف: ${c.phone}" else null,
                        if (c.email.isNotBlank()) "البريد الإلكتروني: ${c.email}" else null,
                        if (c.address.isNotBlank()) "العنوان: ${c.address}" else null,
                        "عدد القضايا: $caseCount",
                    )
                }
                try {
                    val file = Exporter.buildPdf(context, "تقرير_الموكلين.pdf", "تقرير الموكلين", sections, lawyerName, lawyerPhone)
                    Exporter.share(context, file, "application/pdf")
                } catch (_: Exception) {
                    android.widget.Toast.makeText(context, context.getString(R.string.common_export_failed_toast), android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        }
        item { Spacer(Modifier.height(70.dp)) }
    }
}

@Composable
private fun ExportCard(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, onClick: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.foundation.layout.Box(
                Modifier.size(44.dp).background(tint.copy(alpha = 0.15f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) { Icon(icon, contentDescription = null, tint = tint) }
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            OutlinedButton(onClick = onClick) { Text(stringResource(R.string.reports_export_button)) }
        }
    }
}