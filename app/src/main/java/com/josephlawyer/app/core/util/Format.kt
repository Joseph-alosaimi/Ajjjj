package com.josephlawyer.app.core.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val arLocale = Locale("ar")

/** تحويل الأرقام الإنجليزية والفارسية إلى أرقام عربية (٠-٩). */
fun String.toArabicNumerals(): String {
    val arabicDigits = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')
    return this.map { char ->
        when (char) {
            in '0'..'9' -> arabicDigits[char - '0']
            in '۰'..'۹' -> arabicDigits[char - '۰']
            else -> char
        }
    }.joinToString("")
}

/** تحويل الأرقام العربية/الفارسية إلى أرقام إنجليزية غربية (0-9). */
fun String.toWesternDigits(): String = map { char ->
    when (char) {
        in '٠'..'٩' -> '0' + (char - '٠')
        in '۰'..'۹' -> '0' + (char - '۰')
        else -> char
    }
}.joinToString("")

fun formatDate(millis: Long): String {
    if (millis <= 0L) return "—"
    return SimpleDateFormat("yyyy/MM/dd", arLocale).format(Date(millis))
}

fun formatDateTime(millis: Long): String {
    if (millis <= 0L) return "—"
    return SimpleDateFormat("yyyy/MM/dd  hh:mm a", arLocale).format(Date(millis))
}

/** رموز العملات المتاحة للأتعاب من الإعدادات. */
val FEE_CURRENCY_OPTIONS = listOf("ر.ي", "ر.س", "$", "€", "¥", "£", "¢", "₽", "₿")

/** كاش متزامن لرمز العملة الحالي (يُحدَّث من الإعدادات دون حجب الواجهة). */
object FeeCurrencyCache {
    @Volatile
    private var _symbol: String = "ر.ي"
    val symbol: String get() = _symbol

    fun update(symbol: String) {
        _symbol = symbol.ifBlank { "ر.ي" }
    }
}

fun formatMoney(value: Double, currency: String = FeeCurrencyCache.symbol): String {
    val unit = currency.ifBlank { "ر.ي" }
    val longVal = value.toLong()
    return if (value == longVal.toDouble()) {
        String.format(Locale.US, "%,d", longVal).toArabicNumerals() + " " + unit
    } else {
        String.format(Locale.US, "%,.2f", value).replace("\\.0+$".toRegex(), "").toArabicNumerals() + " " + unit
    }
}

/** تنسيق الأرقام بملخص المالي بالأرقام الإنجليزية بدون أكسار عشري مضاعف .0 */
fun formatMoneyEnglish(value: Double, currency: String = FeeCurrencyCache.symbol): String {
    val unit = currency.ifBlank { "ر.ي" }
    val longVal = value.toLong()
    return if (value == longVal.toDouble()) {
        String.format(Locale.US, "%,d", longVal) + " " + unit
    } else {
        String.format(Locale.US, "%,.2f", value).replace("\\.0+$".toRegex(), "") + " " + unit
    }
}

/** اسم ملف PDF للتصدير: تاريخ إنجليزي ثم م ثم اسم التقرير. مثال: 2025-01-01م جلسات الأسبوع.pdf */
fun datedExportFileName(reportName: String, extension: String = "pdf"): String {
    val stamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    val clean = reportName
        .removeSuffix(".pdf")
        .removeSuffix(".xlsx")
        .removeSuffix(".PDF")
        .replace('_', ' ')
        .replace(Regex("\\s+"), " ")
        .trim()
        .ifBlank { "تقرير" }
    val ext = extension.removePrefix(".").ifBlank { "pdf" }
    return "${stamp}م ${clean}.${ext}"
}

/** تنسيق ميلادي + هجري (أم القرى) لعرض منتقي التاريخ. */
fun formatDateWithHijri(millis: Long, hijriOffsetDays: Int = 0): String {
    if (millis <= 0L) return "—"
    val gregorian = formatDate(millis)
    val hijri = formatHijriUmmAlQura(millis, hijriOffsetDays)
    return "$gregorian - $hijri"
}

fun formatHijriUmmAlQura(millis: Long, dayOffset: Int = 0): String {
    if (millis <= 0L) return "—"
    return try {
        val cal = android.icu.util.IslamicCalendar()
        cal.timeZone = android.icu.util.TimeZone.getTimeZone(java.util.TimeZone.getDefault().id)
        cal.setCalculationType(android.icu.util.IslamicCalendar.CalculationType.ISLAMIC_UMALQURA)
        cal.timeInMillis = millis
        if (dayOffset != 0) cal.add(android.icu.util.IslamicCalendar.DATE, dayOffset)
        val day = cal.get(android.icu.util.IslamicCalendar.DAY_OF_MONTH)
        val month = cal.get(android.icu.util.IslamicCalendar.MONTH) + 1
        val year = cal.get(android.icu.util.IslamicCalendar.YEAR)
        String.format(Locale.US, "%04d/%02d/%02d", year, month, day).toArabicNumerals()
    } catch (_: Exception) {
        "—"
    }
}

/** تنسيق أي رقم مزدوج (Double) كنص نظيف بدون الأرقام العشرية الزائدة مثل .0 */
fun formatNumClean(value: Double): String {
    val longVal = value.toLong()
    return if (value == longVal.toDouble()) {
        longVal.toString()
    } else {
        String.format(Locale.US, "%.2f", value).replace("\\.0+$".toRegex(), "")
    }
}

/** تنسيق رقم القضية مع السنة على النحو: 10/ 1447 */
fun formatCaseNumber(caseNumber: String, caseYear: String): String {
    val num = caseNumber.trim()
    val year = caseYear.trim()
    return if (year.isNotEmpty()) "$num/ $year".toArabicNumerals() else num.toArabicNumerals()
}

fun daysUntil(millis: Long): Long {
    if (millis <= 0L) return Long.MAX_VALUE
    val diff = millis - System.currentTimeMillis()
    return diff / (1000L * 60 * 60 * 24)
}

/**
 * تنسيق الوقت المتبقي بالأيام والساعات والدقائق.
 * مثال: "بعد ٣ أيام و ٥ ساعات و ١٢ دقيقة"
 * إذا كان الوقت في الماضي: "منذ ٢ يوم و ٣ ساعات"
 */
fun formatTimeRemaining(millis: Long): String {
    if (millis <= 0L) return "—"
    val diff = millis - System.currentTimeMillis()
    val isPast = diff < 0
    val absDiff = kotlin.math.abs(diff)

    val days = absDiff / (1000L * 60 * 60 * 24)
    val hours = (absDiff % (1000L * 60 * 60 * 24)) / (1000L * 60 * 60)
    val minutes = (absDiff % (1000L * 60 * 60)) / (1000L * 60)
    val seconds = (absDiff % (1000L * 60)) / 1000L

    val parts = mutableListOf<String>()
    if (days > 0) parts.add("${days.toString().toArabicNumerals()} يوم")
    if (hours > 0) parts.add("${hours.toString().toArabicNumerals()} ساعة")
    if (minutes > 0 && days == 0L) parts.add("${minutes.toString().toArabicNumerals()} دقيقة")

    return when {
        parts.isEmpty() -> {
            // أقل من دقيقة
            if (seconds > 0) {
                if (isPast) "منذ ثوانٍ" else "بعد ثوانٍ"
            } else {
                if (isPast) "منذ لحظات" else "بعد لحظات"
            }
        }
        isPast -> "منذ " + parts.joinToString(" و ")
        else -> "بعد " + parts.joinToString(" و ")
    }
}
