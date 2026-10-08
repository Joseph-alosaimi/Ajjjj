/**
 * HijriCalendarPicker - منتقي تاريخ هجري بنفس تنسيق وخصائص منتقي التاريخ الميلادي
 * (FullWeekdayCalendarPicker): شبكة أيام بأسماء الأسبوع الكاملة، ورأس تنقّل
 * بين الأشهر والسنوات الهجرية بصيغة مطابقة، مع شبكتَي اختيار (Grid) للشهر والسنة.
 *
 * القيمة الممرَّرة والمُعادة (selectedDateMillis) تبقى ميلادية دائمًا (نفس اتفاقية
 * UmmAlQuraHijriPicker السابقة) حتى يبقى مصدر الحقيقة الوحيد للتاريخ المخزَّن في
 * التطبيق ميلاديًا، وتُطبَّق إزاحة التقويم الهجري (hijriOffset) عند التحويل.
 */
package com.josephlawyer.app.office.components

import android.icu.util.IslamicCalendar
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josephlawyer.app.core.util.toArabicNumerals
import java.util.Calendar

internal val hijriPickerMonthNames = listOf(
    "محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
    "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة",
)

private fun newUmmAlQuraCalendar(): IslamicCalendar = IslamicCalendar().apply {
    timeZone = android.icu.util.TimeZone.getTimeZone(java.util.TimeZone.getDefault().id)
    setCalculationType(IslamicCalendar.CalculationType.ISLAMIC_UMALQURA)
}

/** يصوغ اسم الشهر الهجري مع رقمه بين قوسين، مثال: «رمضان(٠٩)». */
private fun hijriMonthNumberLabel(monthIndex0: Int): String =
    "${hijriPickerMonthNames[monthIndex0]}(${(monthIndex0 + 1).toString().padStart(2, '0').toArabicNumerals()})"

/** يحوّل تاريخًا ميلاديًا (مع إزاحة هجرية) إلى (سنة، شهر 0-11، يوم) هجري. */
internal fun gregorianMillisToHijriYmd(millis: Long, hijriOffset: Int): Triple<Int, Int, Int> {
    val cal = newUmmAlQuraCalendar()
    cal.timeInMillis = millis
    if (hijriOffset != 0) cal.add(IslamicCalendar.DATE, -hijriOffset)
    return Triple(
        cal.get(IslamicCalendar.YEAR),
        cal.get(IslamicCalendar.MONTH),
        cal.get(IslamicCalendar.DAY_OF_MONTH),
    )
}

/** يحوّل (سنة، شهر 0-11، يوم) هجري إلى تاريخ ميلادي (مليثانية عند منتصف الليل). */
internal fun hijriYmdToGregorianMillis(year: Int, month0: Int, day: Int, hijriOffset: Int): Long {
    val cal = newUmmAlQuraCalendar()
    cal.isLenient = false
    cal.clear()
    cal.set(IslamicCalendar.YEAR, year)
    cal.set(IslamicCalendar.MONTH, month0)
    cal.set(IslamicCalendar.DAY_OF_MONTH, day)
    if (hijriOffset != 0) cal.add(IslamicCalendar.DATE, hijriOffset)
    return Calendar.getInstance().apply {
        timeInMillis = cal.timeInMillis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}

private val fullArabicWeekdaysHijri = listOf("سبت", "أحد", "إثنين", "ثلاثاء", "أربعاء", "خميس", "جمعة")

/**
 * تقويم هجري شهري بنفس شكل وخصائص [FullWeekdayCalendarPicker] تمامًا: شبكة أيام
 * بأسماء الأسبوع الكاملة، ورأس تنقّل موحّد بين الشهر والسنة الهجريَين مع شبكتَي
 * اختيار (Grid) منفصلتين للشهر (3×4) والسنة (3 أعمدة وعدة صفوف).
 */
@Composable
fun HijriCalendarPicker(
    selectedDateMillis: Long,
    hijriOffset: Int,
    onDateSelected: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedHijri = remember(selectedDateMillis, hijriOffset) {
        gregorianMillisToHijriYmd(selectedDateMillis, hijriOffset)
    }
    var displayedMonthIndex by rememberSaveable(hijriOffset) {
        mutableIntStateOf(selectedHijri.first * 12 + selectedHijri.second)
    }
    LaunchedEffect(selectedDateMillis, hijriOffset) {
        displayedMonthIndex = selectedHijri.first * 12 + selectedHijri.second
    }

    var showMonthPicker by rememberSaveable { mutableStateOf(false) }
    var showYearPicker by rememberSaveable { mutableStateOf(false) }

    val year = displayedMonthIndex / 12
    val month = displayedMonthIndex % 12

    val monthInfo = remember(year, month) {
        val cal = newUmmAlQuraCalendar()
        cal.isLenient = false
        cal.clear()
        cal.set(IslamicCalendar.YEAR, year)
        cal.set(IslamicCalendar.MONTH, month)
        cal.set(IslamicCalendar.DAY_OF_MONTH, 1)
        val firstDow = cal.get(IslamicCalendar.DAY_OF_WEEK)
        val daysInMonth = cal.getActualMaximum(IslamicCalendar.DAY_OF_MONTH)
        firstDow to daysInMonth
    }
    val firstDayOffset = (monthInfo.first - IslamicCalendar.SATURDAY + 7) % 7
    val daysInMonth = monthInfo.second
    val selectedYear = selectedHijri.first
    val selectedMonth = selectedHijri.second
    val selectedDay = selectedHijri.third

    val today = remember(hijriOffset) {
        gregorianMillisToHijriYmd(System.currentTimeMillis(), hijriOffset)
    }

    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp)) {
        MonthYearNavigatorHeader(
            monthLabel = hijriMonthNumberLabel(month),
            yearLabel = year.toString().toArabicNumerals(),
            onPrevMonth = { displayedMonthIndex -= 1 },
            onNextMonth = { displayedMonthIndex += 1 },
            onMonthDropdownClick = { showMonthPicker = true },
            onPrevYear = { displayedMonthIndex -= 12 },
            onNextYear = { displayedMonthIndex += 12 },
            onYearDropdownClick = { showYearPicker = true },
        )

        Row(
            modifier = Modifier.fillMaxWidth().offset(y = (-3).dp).padding(bottom = 8.dp, top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            fullArabicWeekdaysHijri.forEach { dayName ->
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
                            val isToday = year == today.first && month == today.second && day == today.third
                            Surface(
                                onClick = {
                                    onDateSelected(hijriYmdToGregorianMillis(year, month, day, hijriOffset))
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

    if (showMonthPicker) {
        MonthGridPickerDialog(
            title = "اختر الشهر الهجري",
            monthNames = hijriPickerMonthNames,
            selectedMonthIndex = month,
            onMonthSelected = { idx ->
                displayedMonthIndex = year * 12 + idx
                showMonthPicker = false
            },
            onDismiss = { showMonthPicker = false },
        )
    }

    if (showYearPicker) {
        YearGridPickerDialog(
            title = "اختر السنة الهجرية",
            years = (1300..1500).toList(),
            currentYear = year,
            onYearSelected = { yr ->
                displayedMonthIndex = yr * 12 + month
                showYearPicker = false
            },
            onDismiss = { showYearPicker = false },
        )
    }
}
