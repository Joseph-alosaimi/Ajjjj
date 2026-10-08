/**
 * AgendaCalendarView - عرض أجندة الجلسات في منتقي تقويم شهري
 *
 * تقويم شهري تفاعلي:
 * - أزرار تنقل بين الأشهر (السابق/التالي) مع زر العودة لليوم الحالي.
 * - الأيام التي فيها جلسات تُميّز بنقطة وعدد.
 * - النقر على يوم يعرض جلساته أسفل التقويم، والنقر على جلسة يفتح قضيتها.
 */
package com.josephlawyer.app.office.agenda
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.josephlawyer.app.R
import com.josephlawyer.app.core.data.CaseEntity
import com.josephlawyer.app.core.data.Client
import com.josephlawyer.app.core.data.Session
import com.josephlawyer.app.core.util.formatCaseNumber
import com.josephlawyer.app.core.util.rememberDayTick
import com.josephlawyer.app.core.util.toArabicNumerals
import com.josephlawyer.app.office.viewmodel.AppViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** عنصر جلسة معروض في التقويم (تاريخ الجلسة أو تاريخ الجلسة القادمة) */
private data class CalendarSessionItem(
    val session: Session,
    val displayDate: Long,
    val isNextDate: Boolean,
)

/** بداية اليوم (منتصف الليل) لطابع زمني معين */
private fun dayStart(millis: Long): Long {
    val c = Calendar.getInstance()
    c.timeInMillis = millis
    c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0)
    c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
    return c.timeInMillis
}

@Composable
fun AgendaCalendarView(vm: AppViewModel, onOpenCase: (Long) -> Unit) {
    val sessions by vm.sessions.collectAsStateWithLifecycle()
    val cases by vm.cases.collectAsStateWithLifecycle()
    val clients by vm.clients.collectAsStateWithLifecycle()

    // الشهر المعروض (طابع زمني لأول يوم في الشهر) — محفوظ عبر التنقل
    var displayedMonth by rememberSaveable {
        mutableLongStateOf(
            Calendar.getInstance().apply {
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        )
    }
    // اليوم المحدد (بداية يوم) — افتراضيًا اليوم الحالي
    var selectedDay by rememberSaveable { mutableLongStateOf(dayStart(System.currentTimeMillis())) }

    // تجميع كل مواعيد الجلسات (تاريخ الجلسة + تاريخ الجلسة القادمة) حسب اليوم
    val sessionsByDay = remember(sessions) {
        val map = mutableMapOf<Long, MutableList<CalendarSessionItem>>()
        sessions.forEach { s ->
            if (s.date > 0L) {
                map.getOrPut(dayStart(s.date)) { mutableListOf() }
                    .add(CalendarSessionItem(s, s.date, false))
            }
            if (s.nextDate > 0L) {
                map.getOrPut(dayStart(s.nextDate)) { mutableListOf() }
                    .add(CalendarSessionItem(s, s.nextDate, true))
            }
        }
        map
    }

    val monthCal = remember(displayedMonth) { Calendar.getInstance().apply { timeInMillis = displayedMonth } }
    val monthLabel = remember(displayedMonth) {
        SimpleDateFormat("MMMM yyyy", Locale("ar")).format(Date(displayedMonth))
    }
    val todayTick by rememberDayTick()
    val today = remember(todayTick) { dayStart(todayTick) }

    // أيام الشهر مرتبة في شبكة أسابيع (السبت أول أيام الأسبوع — المعتاد في اليمن)
    val weeks = remember(displayedMonth) {
        val firstDay = monthCal.clone() as Calendar
        val daysInMonth = firstDay.getActualMaximum(Calendar.DAY_OF_MONTH)
        // موقع أول يوم في الأسبوع (السبت = 0)
        val firstWeekday = (firstDay.get(Calendar.DAY_OF_WEEK) - Calendar.SATURDAY + 7) % 7
        val cells = mutableListOf<Long?>()
        repeat(firstWeekday) { cells.add(null) }
        for (d in 1..daysInMonth) {
            val c = firstDay.clone() as Calendar
            c.set(Calendar.DAY_OF_MONTH, d)
            cells.add(c.timeInMillis)
        }
        while (cells.size % 7 != 0) cells.add(null)
        cells.chunked(7)
    }

    val selectedItems = remember(selectedDay, sessionsByDay) {
        (sessionsByDay[selectedDay] ?: emptyList()).sortedBy { it.displayDate }
    }

    Column(Modifier.fillMaxSize()) {
        // === رأس التقويم: التنقل بين الأشهر ===
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        ) {
            Column(Modifier.padding(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // في RTL: ChevronRight يشير للشهر السابق
                    IconButton(onClick = {
                        val c = Calendar.getInstance().apply { timeInMillis = displayedMonth }
                        c.add(Calendar.MONTH, -1)
                        displayedMonth = c.timeInMillis
                    }) { Icon(Icons.Default.ChevronRight, contentDescription = stringResource(R.string.agenda_calendar_previous_month_cd)) }

                    Text(
                        monthLabel,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )

                    // زر العودة لليوم الحالي
                    IconButton(onClick = {
                        displayedMonth = Calendar.getInstance().apply {
                            set(Calendar.DAY_OF_MONTH, 1)
                            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
                            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                        }.timeInMillis
                        selectedDay = today
                    }) { Icon(Icons.Default.Today, contentDescription = stringResource(R.string.agenda_calendar_today), tint = MaterialTheme.colorScheme.secondary) }

                    IconButton(onClick = {
                        val c = Calendar.getInstance().apply { timeInMillis = displayedMonth }
                        c.add(Calendar.MONTH, 1)
                        displayedMonth = c.timeInMillis
                    }) { Icon(Icons.Default.ChevronLeft, contentDescription = stringResource(R.string.agenda_calendar_next_month_cd)) }
                }

                // === أسماء أيام الأسبوع (السبت أولاً) ===
                Row(Modifier.fillMaxWidth()) {
                    stringArrayResource(R.array.agenda_calendar_weekdays).forEach { d ->
                        Text(
                            d,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f).padding(vertical = 4.dp),
                        )
                    }
                }

                // === شبكة الأيام ===
                weeks.forEach { week ->
                    Row(Modifier.fillMaxWidth()) {
                        week.forEach { dayMillis ->
                            Box(
                                modifier = Modifier.weight(1f).aspectRatio(1f).padding(2.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (dayMillis != null) {
                                    val isSelected = dayMillis == selectedDay
                                    val isToday = dayMillis == today
                                    val count = sessionsByDay[dayMillis]?.size ?: 0
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                when {
                                                    isSelected -> MaterialTheme.colorScheme.primary
                                                    isToday -> MaterialTheme.colorScheme.primaryContainer
                                                    else -> androidx.compose.ui.graphics.Color.Transparent
                                                },
                                                RoundedCornerShape(10.dp),
                                            )
                                            .clickable { selectedDay = dayMillis },
                                    ) {
                                        val dayNum = Calendar.getInstance()
                                            .apply { timeInMillis = dayMillis }
                                            .get(Calendar.DAY_OF_MONTH)
                                        Text(
                                            dayNum.toString().toArabicNumerals(),
                                            style = MaterialTheme.typography.bodySmall,
                                            fontSize = 13.sp,
                                            fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                                            color = when {
                                                isSelected -> MaterialTheme.colorScheme.onPrimary
                                                isToday -> MaterialTheme.colorScheme.primary
                                                else -> MaterialTheme.colorScheme.onSurface
                                            },
                                        )
                                        // نقطة تمييز الأيام التي فيها جلسات
                                        if (count > 0) {
                                            Box(
                                                Modifier
                                                    .size(6.dp)
                                                    .background(
                                                        if (isSelected) MaterialTheme.colorScheme.onPrimary
                                                        else MaterialTheme.colorScheme.secondary,
                                                        CircleShape,
                                                    ),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // === جلسات اليوم المحدد ===
        val selectedLabel = SimpleDateFormat("EEEE، dd MMMM yyyy", Locale("ar")).format(Date(selectedDay))
        Text(
            stringResource(R.string.agenda_calendar_sessions_title, selectedLabel, selectedItems.size.toString().toArabicNumerals()),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )

        if (selectedItems.isEmpty()) {
            Column(
                Modifier.fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(Icons.Default.EventAvailable, contentDescription = null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(42.dp))
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.agenda_calendar_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(selectedItems) { item ->
                    CalendarSessionCard(item, cases, clients, onOpenCase)
                }
                item { Spacer(Modifier.height(70.dp)) }
            }
        }
    }
}

@Composable
private fun CalendarSessionCard(
    item: CalendarSessionItem,
    cases: List<CaseEntity>,
    clients: List<Client>,
    onOpenCase: (Long) -> Unit,
) {
    val s = item.session
    val case = cases.firstOrNull { it.id == s.caseId }
    val clientName = case?.let { c -> clients.firstOrNull { it.id == c.clientId }?.name }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (item.isNextDate)
                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.3f)
            else MaterialTheme.colorScheme.surface,
        ),
        modifier = Modifier.fillMaxWidth(),
        onClick = { onOpenCase(s.caseId) },
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (item.isNextDate) Icons.Default.Schedule else Icons.Default.EventAvailable,
                contentDescription = null,
                tint = if (item.isNextDate) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.size(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(clientName ?: stringResource(R.string.agenda_calendar_case_fallback), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (item.isNextDate) {
                        Spacer(Modifier.size(6.dp))
                        Text(stringResource(R.string.agenda_calendar_next_session), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    }
                }
                Text(
                    "${case?.let { formatCaseNumber(it.caseNumber, it.caseYear) } ?: ""} • ${s.purpose.ifBlank { "—" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val displayCourt = s.court.ifBlank { case?.court.orEmpty() }
                if (displayCourt.isNotBlank()) {
                    Text(displayCourt, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}
