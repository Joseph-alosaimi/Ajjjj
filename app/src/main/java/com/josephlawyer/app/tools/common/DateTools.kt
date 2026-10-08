package com.josephlawyer.app.tools.common
import com.josephlawyer.app.tools.common.*
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.icu.util.IslamicCalendar
import android.widget.Toast
import com.josephlawyer.app.R
import com.josephlawyer.app.core.util.toArabicNumerals
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.GregorianCalendar
import java.util.Locale
import java.util.TimeZone

internal const val DAY_MILLIS = 86_400_000L
internal val dateUtc: TimeZone get() = TimeZone.getTimeZone("UTC")

internal val gregorianMonthNames = listOf(
    "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
    "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر",
)
internal val hijriMonthNames = listOf(
    "محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
    "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة",
)
internal val solarMonthNames = listOf(
    "الحمل", "الثور", "الجوزاء", "السرطان", "الأسد", "العذراء",
    "الميزان", "العقرب", "القوس", "الجدي", "الدلو", "الحوت",
)

internal fun gregorianMonthLabel(month: Int): String = "${gregorianMonthNames[month - 1]}(${month.toString().toArabicNumerals()})"
internal fun hijriMonthLabel(month: Int): String = "${hijriMonthNames[month - 1]}(${month.toString().toArabicNumerals()})"
internal fun solarMonthLabel(month: Int): String = "${solarMonthNames[month - 1]}(${month.toString().toArabicNumerals()})"
internal val gregorianMonthLabels get() = (1..12).map(::gregorianMonthLabel)
internal val hijriMonthLabels get() = (1..12).map(::hijriMonthLabel)

internal data class ToolDate(val year: Int, val month: Int, val day: Int)
internal data class DateSpan(
    val years: Int,
    val months: Int,
    val days: Int,
    val totalDays: Long,
    val fullWeeks: Long,
    val remainingDays: Long,
)

internal fun todayAsUtcDate(): Long {
    val local = Calendar.getInstance()
    return GregorianCalendar(dateUtc, Locale.US).apply {
        isLenient = false
        clear()
        set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
    }.timeInMillis
}

internal fun gregorianParts(millis: Long): ToolDate {
    val cal = GregorianCalendar(dateUtc, Locale.US).apply { timeInMillis = millis }
    return ToolDate(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
}

internal fun gregorianMillis(year: Int, month: Int, day: Int): Long =
    GregorianCalendar(dateUtc, Locale.US).apply {
        isLenient = false
        clear()
        set(year, month - 1, day)
    }.timeInMillis

internal fun daysInGregorianMonth(year: Int, month: Int): Int =
    GregorianCalendar(dateUtc, Locale.US).apply {
        isLenient = false
        clear()
        set(year, month - 1, 1)
    }.getActualMaximum(Calendar.DAY_OF_MONTH)

internal fun gregorianToHijri(millis: Long): ToolDate {
    val cal = IslamicCalendar().apply {
        timeZone = android.icu.util.TimeZone.getTimeZone("UTC")
        setCalculationType(IslamicCalendar.CalculationType.ISLAMIC_UMALQURA)
        timeInMillis = millis
    }
    return ToolDate(
        cal.get(IslamicCalendar.YEAR),
        cal.get(IslamicCalendar.MONTH) + 1,
        cal.get(IslamicCalendar.DAY_OF_MONTH),
    )
}

internal fun gregorianToSolar(millis: Long): ToolDate {
    // تحويل ميلادي إلى التقويم الهجري الشمسي (الجلالي) بخوارزمية حسابية
    // مستقلة، لتعمل على جميع إصدارات أندرويد المدعومة دون مكتبة خارجية.
    val g = gregorianParts(millis)
    var gy = g.year
    val gm = g.month
    val gd = g.day
    val gregorianDayOffsets = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
    var jy: Int
    if (gy > 1600) {
        jy = 979
        gy -= 1600
    } else {
        jy = 0
        gy -= 621
    }
    val gy2 = if (gm > 2) gy + 1 else gy
    var days = 365 * gy + (gy2 + 3) / 4 - (gy2 + 99) / 100 +
        (gy2 + 399) / 400 - 80 + gd + gregorianDayOffsets[gm - 1]
    jy += 33 * (days / 12053)
    days %= 12053
    jy += 4 * (days / 1461)
    days %= 1461
    if (days > 365) {
        jy += (days - 1) / 365
        days = (days - 1) % 365
    }
    val jm: Int
    val jd: Int
    if (days < 186) {
        jm = 1 + days / 31
        jd = 1 + days % 31
    } else {
        jm = 7 + (days - 186) / 30
        jd = 1 + (days - 186) % 30
    }
    return ToolDate(jy, jm, jd)
}

internal fun hijriMillis(year: Int, month: Int, day: Int): Long {
    require(year in 1300..1600) { "السنة الهجرية خارج النطاق المدعوم" }
    require(month in 1..12) { "الشهر الهجري غير صالح" }
    val maxDay = daysInHijriMonth(year, month)
    require(day in 1..maxDay) { "هذا الشهر يحتوي على $maxDay يومًا" }
    return IslamicCalendar().apply {
        timeZone = android.icu.util.TimeZone.getTimeZone("UTC")
        setCalculationType(IslamicCalendar.CalculationType.ISLAMIC_UMALQURA)
        isLenient = false
        clear()
        set(IslamicCalendar.YEAR, year)
        set(IslamicCalendar.MONTH, month - 1)
        set(IslamicCalendar.DAY_OF_MONTH, day)
    }.timeInMillis
}

internal fun daysInHijriMonth(year: Int, month: Int): Int =
    IslamicCalendar().apply {
        timeZone = android.icu.util.TimeZone.getTimeZone("UTC")
        setCalculationType(IslamicCalendar.CalculationType.ISLAMIC_UMALQURA)
        isLenient = false
        clear()
        set(IslamicCalendar.YEAR, year)
        set(IslamicCalendar.MONTH, month - 1)
        set(IslamicCalendar.DAY_OF_MONTH, 1)
    }.getActualMaximum(IslamicCalendar.DAY_OF_MONTH)

internal fun formatGregorianDateOnly(millis: Long): String {
    val d = gregorianParts(millis)
    return "${d.day} ${gregorianMonthLabel(d.month)} ${d.year} م"
}

internal fun formatGregorianFull(millis: Long): String =
    "${currentDayName(millis)}، ${formatGregorianDateOnly(millis)}"

internal fun formatGregorianNumeric(millis: Long): String =
    SimpleDateFormat("yyyy/MM/dd", Locale.US).apply { timeZone = dateUtc }.format(Date(millis))

internal fun formatHijriFull(date: ToolDate): String =
    "${date.day} ${hijriMonthLabel(date.month)} ${date.year} هـ"

internal fun formatSolarFull(millis: Long): String {
    val d = gregorianToSolar(millis)
    return "${d.day} ${solarMonthLabel(d.month)} ${d.year}"
}

internal fun currentDayName(millis: Long): String =
    SimpleDateFormat("EEEE", Locale("ar")).apply { timeZone = dateUtc }.format(Date(millis))

internal fun zodiacName(millis: Long): String {
    val date = gregorianParts(millis)
    val marker = date.month * 100 + date.day
    return when (marker) {
        in 120..218 -> "الدلو"
        in 219..320 -> "الحوت"
        in 321..419 -> "الحمل"
        in 420..520 -> "الثور"
        in 521..620 -> "الجوزاء"
        in 621..722 -> "السرطان"
        in 723..822 -> "الأسد"
        in 823..922 -> "العذراء"
        in 923..1022 -> "الميزان"
        in 1023..1121 -> "العقرب"
        in 1122..1221 -> "القوس"
        else -> "الجدي"
    }
}

internal fun calculateDateSpan(first: Long, second: Long): DateSpan {
    val sign = if (second >= first) 1 else -1
    val startMillis = minOf(first, second)
    val endMillis = maxOf(first, second)
    val start = GregorianCalendar(dateUtc, Locale.US).apply { timeInMillis = startMillis }
    val end = GregorianCalendar(dateUtc, Locale.US).apply { timeInMillis = endMillis }
    val cursor = start.clone() as GregorianCalendar

    var years = end.get(Calendar.YEAR) - cursor.get(Calendar.YEAR)
    cursor.add(Calendar.YEAR, years)
    if (cursor.after(end)) {
        years--
        cursor.timeInMillis = startMillis
        cursor.add(Calendar.YEAR, years)
    }

    var months = (end.get(Calendar.YEAR) - cursor.get(Calendar.YEAR)) * 12 +
        (end.get(Calendar.MONTH) - cursor.get(Calendar.MONTH))
    val candidate = cursor.clone() as GregorianCalendar
    candidate.add(Calendar.MONTH, months)
    if (candidate.after(end)) months--
    cursor.add(Calendar.MONTH, months)

    val days = ((endMillis - cursor.timeInMillis) / DAY_MILLIS).toInt()
    val total = (endMillis - startMillis) / DAY_MILLIS
    return DateSpan(
        years = years * sign,
        months = months * sign,
        days = days * sign,
        totalDays = total * sign,
        fullWeeks = (total / 7) * sign,
        remainingDays = (total % 7) * sign,
    )
}

internal fun copyToolText(context: Context, label: String, text: String) {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    manager.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, context.getString(R.string.date_tools_copy_toast), Toast.LENGTH_SHORT).show()
}

internal fun shareToolText(context: Context, title: String, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    runCatching { context.startActivity(Intent.createChooser(intent, context.getString(R.string.date_tools_share_chooser))) }
        .onFailure { Toast.makeText(context, context.getString(R.string.date_tools_share_unavailable), Toast.LENGTH_SHORT).show() }
}
