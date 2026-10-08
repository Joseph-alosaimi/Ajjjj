package com.josephlawyer.app.office.components
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josephlawyer.app.core.util.toArabicNumerals
import java.util.Calendar
import java.util.TimeZone

private val fullArabicWeekdays = listOf("سبت", "أحد", "إثنين", "ثلاثاء", "أربعاء", "خميس", "جمعة")
private val arabicGregorianMonths = listOf(
    "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
    "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر",
)

private fun pickerCalendar(useUtc: Boolean): Calendar =
    if (useUtc) Calendar.getInstance(TimeZone.getTimeZone("UTC")) else Calendar.getInstance()

/** يصوغ اسم الشهر مع رقمه بين قوسين، مثال: «يناير(٠١)». */
private fun monthNumberLabel(monthIndex0: Int): String =
    "${arabicGregorianMonths[monthIndex0]}(${(monthIndex0 + 1).toString().padStart(2, '0').toArabicNumerals()})"

/**
 * تقويم شهري محلي بأسماء أيام كاملة بدل الحروف المفردة في منتقي Material.
 * ترتيب العناصر في Row مع RTL يجعل «سبت» في أقصى اليمين و«جمعة» في أقصى اليسار.
 *
 * رأس التنقل بين الشهر والسنة يعرض مجموعتين منفصلتين، كل منهما محاطة بزرَي
 * تنقّل (سابق/تالي) مع سهم ▼ يفتح شبكة اختيار (Grid) مخصصة لكل منهما.
 */
@Composable
fun FullWeekdayCalendarPicker(
    selectedDateMillis: Long,
    onDateSelected: (Long) -> Unit,
    modifier: Modifier = Modifier,
    useUtc: Boolean = false,
) {
    val selectedCalendar = remember(selectedDateMillis, useUtc) {
        pickerCalendar(useUtc).apply { timeInMillis = selectedDateMillis }
    }
    var displayedMonth by rememberSaveable {
        mutableIntStateOf(selectedCalendar.get(Calendar.YEAR) * 12 + selectedCalendar.get(Calendar.MONTH))
    }
    LaunchedEffect(selectedDateMillis, useUtc) {
        displayedMonth = selectedCalendar.get(Calendar.YEAR) * 12 + selectedCalendar.get(Calendar.MONTH)
    }

    // حالة نافذتَي شبكة اختيار الشهر والسنة
    var showMonthPicker by rememberSaveable { mutableStateOf(false) }
    var showYearPicker by rememberSaveable { mutableStateOf(false) }

    val year = displayedMonth / 12
    val month = displayedMonth % 12
    val monthCalendar = remember(displayedMonth, useUtc) {
        pickerCalendar(useUtc).apply {
            clear()
            set(year, month, 1, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }
    val firstDayOffset = (monthCalendar.get(Calendar.DAY_OF_WEEK) - Calendar.SATURDAY + 7) % 7
    val daysInMonth = monthCalendar.getActualMaximum(Calendar.DAY_OF_MONTH)
    val selectedYear = selectedCalendar.get(Calendar.YEAR)
    val selectedMonth = selectedCalendar.get(Calendar.MONTH)
    val selectedDay = selectedCalendar.get(Calendar.DAY_OF_MONTH)
    val today = remember(useUtc) { pickerCalendar(useUtc) }

    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp)) {
        MonthYearNavigatorHeader(
            monthLabel = monthNumberLabel(month),
            yearLabel = year.toString().toArabicNumerals(),
            onPrevMonth = { displayedMonth -= 1 },
            onNextMonth = { displayedMonth += 1 },
            onMonthDropdownClick = { showMonthPicker = true },
            onPrevYear = { displayedMonth -= 12 },
            onNextYear = { displayedMonth += 12 },
            onYearDropdownClick = { showYearPicker = true },
        )

        // رفع الأسماء 3dp وإضافة مسافة سفلية يبعدها بصريًا عن أرقام الأسبوع الأول.
        Row(
            modifier = Modifier.fillMaxWidth().offset(y = (-3).dp).padding(bottom = 8.dp, top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            fullArabicWeekdays.forEach { dayName ->
                Text(
                    text = dayName,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    fontSize = 10.sp,
                    lineHeight = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        repeat(6) { week ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(1.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(7) { column ->
                    val day = week * 7 + column - firstDayOffset + 1
                    Box(
                        modifier = Modifier.weight(1f).padding(vertical = 1.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (day in 1..daysInMonth) {
                            val selected = year == selectedYear && month == selectedMonth && day == selectedDay
                            val isToday = year == today.get(Calendar.YEAR) && month == today.get(Calendar.MONTH) && day == today.get(Calendar.DAY_OF_MONTH)
                            Surface(
                                onClick = {
                                    val picked = pickerCalendar(useUtc).apply {
                                        isLenient = false
                                        clear()
                                        set(year, month, day, 0, 0, 0)
                                        set(Calendar.MILLISECOND, 0)
                                    }.timeInMillis
                                    onDateSelected(picked)
                                },
                                modifier = Modifier.size(39.dp),
                                shape = CircleShape,
                                color = when {
                                    selected -> MaterialTheme.colorScheme.primary
                                    isToday -> MaterialTheme.colorScheme.primaryContainer
                                    else -> MaterialTheme.colorScheme.surface
                                },
                                contentColor = when {
                                    selected -> MaterialTheme.colorScheme.onPrimary
                                    isToday -> MaterialTheme.colorScheme.onPrimaryContainer
                                    else -> MaterialTheme.colorScheme.onSurface
                                },
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        day.toString().toArabicNumerals(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (selected || isToday) FontWeight.Bold else FontWeight.Normal,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // شبكة اختيار الشهر (3 أعمدة × 4 صفوف)
    if (showMonthPicker) {
        MonthGridPickerDialog(
            title = "اختر الشهر",
            monthNames = arabicGregorianMonths,
            selectedMonthIndex = month,
            onMonthSelected = { idx ->
                displayedMonth = year * 12 + idx
                showMonthPicker = false
            },
            onDismiss = { showMonthPicker = false },
        )
    }

    // شبكة اختيار السنة (3 أعمدة وعدة صفوف قابلة للتمرير)
    if (showYearPicker) {
        YearGridPickerDialog(
            title = "اختر السنة",
            years = (1900..2100).toList(),
            currentYear = year,
            onYearSelected = { yr ->
                displayedMonth = yr * 12 + month
                showYearPicker = false
            },
            onDismiss = { showYearPicker = false },
        )
    }
}
