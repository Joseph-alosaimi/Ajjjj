package com.josephlawyer.app.office.notes.util

import android.content.Context
import android.icu.util.IslamicCalendar
import android.icu.util.ULocale
import android.os.Build
import com.josephlawyer.app.R
import com.josephlawyer.app.core.util.SessionLocale
import com.josephlawyer.app.core.util.toArabicNumerals
import com.josephlawyer.app.core.util.toWesternDigits
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object DateUtils {

    /**
     * === توحيد أرقام التاريخ في شريط الإشعار المثبت ===
     * كان سطر التاريخ يخلط بين الأرقام العربية (٠١٢٣) والإنجليزية (0123) لأن اليوم كان
     * يُمرّر كنص (%s) فيبقى بالأرقام الغربية، بينما السنة كانت تُمرّر كعدد (%d) فتُنسّقها
     * أندرويد تلقائيًا بالأرقام العربية الهندية حسب لغة الجهاز. النتيجة: «10 صفر ١٤٤٨هـ».
     *
     * الحل: تنسيق كل الأرقام يدويًا بنفس النمط قبل تمريرها للنص، فتظهر كلها بالأرقام
     * العربية (٠-٩) عندما تكون واجهة التطبيق بالعربية، وكلها بالأرقام الغربية (0-9)
     * عندما تكون الواجهة بالإنجليزية — دون أي خلط بين النمطين.
     */
    private fun isArabicUi(context: Context?): Boolean {
        val fromContext = runCatching {
            val locales = context?.resources?.configuration?.locales
            if (locales != null && !locales.isEmpty) locales[0].language else null
        }.getOrNull()
        val language = fromContext ?: SessionLocale.currentTag()
        return language.startsWith("ar", ignoreCase = true)
    }

    /** يُوحّد نمط الأرقام في أي نص حسب لغة الواجهة (عربية كاملة أو غربية كاملة). */
    fun unifyDigits(text: String, context: Context?): String =
        if (isArabicUi(context)) text.toArabicNumerals() else text.toWesternDigits()

    private val HIJRI_MONTH_RES = intArrayOf(
        R.string.notes_month_muharram,
        R.string.notes_month_safar,
        R.string.notes_month_rabi1,
        R.string.notes_month_rabi2,
        R.string.notes_month_jumada1,
        R.string.notes_month_jumada2,
        R.string.notes_month_rajab,
        R.string.notes_month_shaban,
        R.string.notes_month_ramadan,
        R.string.notes_month_shawwal,
        R.string.notes_month_dhulqadah,
        R.string.notes_month_dhulhijjah,
    )

    private val GREGORIAN_MONTH_RES = intArrayOf(
        R.string.notes_gmonth_jan,
        R.string.notes_gmonth_feb,
        R.string.notes_gmonth_mar,
        R.string.notes_gmonth_apr,
        R.string.notes_gmonth_may,
        R.string.notes_gmonth_jun,
        R.string.notes_gmonth_jul,
        R.string.notes_gmonth_aug,
        R.string.notes_gmonth_sep,
        R.string.notes_gmonth_oct,
        R.string.notes_gmonth_nov,
        R.string.notes_gmonth_dec,
    )

    private val DAY_RES = intArrayOf(
        R.string.notes_day_sun,
        R.string.notes_day_mon,
        R.string.notes_day_tue,
        R.string.notes_day_wed,
        R.string.notes_day_thu,
        R.string.notes_day_fri,
        R.string.notes_day_sat,
    )

    private fun hijriMonth(context: Context?, index: Int): String {
        if (context != null && index in HIJRI_MONTH_RES.indices) {
            return context.getString(HIJRI_MONTH_RES[index])
        }
        val fallback = arrayOf(
            "محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
            "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة",
        )
        return fallback.getOrNull(index) ?: context?.getString(R.string.notes_month_fallback, index + 1) ?: "شهر ${index + 1}"
    }

    private fun gregorianMonth(context: Context?, index: Int): String {
        if (context != null && index in GREGORIAN_MONTH_RES.indices) {
            return context.getString(GREGORIAN_MONTH_RES[index])
        }
        val fallback = arrayOf(
            "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
            "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر",
        )
        return fallback.getOrNull(index) ?: context?.getString(R.string.notes_month_fallback, index + 1) ?: "شهر ${index + 1}"
    }

    private fun dayName(context: Context?, index: Int): String {
        if (context != null && index in DAY_RES.indices) {
            return context.getString(DAY_RES[index])
        }
        val fallback = arrayOf("الأحد", "الإثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت")
        return fallback.getOrElse(index) { "" }
    }

    /**
     * Returns formatted Gregorian date in Arabic, e.g.:
     * "الثلاثاء، 8 سبتمبر 2026 م"
     */
    fun getGregorianDateFormatted(
        timeMillis: Long = System.currentTimeMillis(),
        context: Context? = null,
    ): String {
        return try {
            val cal = Calendar.getInstance().apply { timeInMillis = timeMillis }
            val dayOfWeekIndex = cal.get(Calendar.DAY_OF_WEEK) - 1
            val dayOfMonth = cal.get(Calendar.DAY_OF_MONTH)
            val monthIndex = cal.get(Calendar.MONTH)
            val year = cal.get(Calendar.YEAR)

            val day = dayName(context, dayOfWeekIndex)
            val monthName = gregorianMonth(context, monthIndex)
            if (context != null) {
                context.getString(R.string.notes_gregorian_date, day, dayOfMonth, monthName, year)
            } else {
                "$day، $dayOfMonth $monthName ${year}م"
            }
        } catch (e: Exception) {
            val locale = if (context?.resources?.configuration?.locales?.isEmpty == false) {
                context.resources.configuration.locales[0]
            } else {
                Locale("ar")
            }
            val sdf = SimpleDateFormat("EEEE, d MMMM yyyy", locale)
            sdf.format(Date(timeMillis))
        }
    }

    /**
     * Returns formatted Hijri date in Arabic, e.g.:
     * "26 ربيع الأول 1448 هـ"
     */
    fun getHijriDateFormatted(
        timeMillis: Long = System.currentTimeMillis(),
        context: Context? = null,
    ): String {
        fun formatHijri(day: Int, monthIndex: Int, year: Int): String {
            val monthName = hijriMonth(context, monthIndex)
            return if (context != null) {
                context.getString(R.string.notes_hijri_date, day, monthName, year)
            } else {
                "$day $monthName ${year}هـ"
            }
        }
        // Try Android ICU IslamicCalendar (available on API 24+)
        try {
            val date = Date(timeMillis)
            val icuCalendar = IslamicCalendar(ULocale("ar_SA@calendar=islamic-umalqura")).apply {
                timeZone = android.icu.util.TimeZone.getTimeZone(java.util.TimeZone.getDefault().id)
                time = date
            }
            val day = icuCalendar.get(IslamicCalendar.DAY_OF_MONTH)
            val month = icuCalendar.get(IslamicCalendar.MONTH)
            val year = icuCalendar.get(IslamicCalendar.YEAR)
            return formatHijri(day, month, year)
        } catch (_: Throwable) {
            // Fallback to java.time.chrono.HijrahDate if API 26+
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                try {
                    val instant = java.time.Instant.ofEpochMilli(timeMillis)
                    val zone = java.time.ZoneId.systemDefault()
                    val localDate = java.time.LocalDate.ofInstant(instant, zone)
                    val hijrahDate = java.time.chrono.HijrahChronology.INSTANCE.date(localDate)
                    val day = hijrahDate.get(java.time.temporal.ChronoField.DAY_OF_MONTH)
                    val month = hijrahDate.get(java.time.temporal.ChronoField.MONTH_OF_YEAR)
                    val year = hijrahDate.get(java.time.temporal.ChronoField.YEAR)
                    return formatHijri(day, month - 1, year)
                } catch (_: Throwable) {
                    // ignore and use algorithmic fallback
                }
            }
        }

        // Algorithmic estimation fallback
        return getEstimatedHijriDate(timeMillis, context)
    }

    /**
     * Returns a combined header string of both dates.
     */
    fun getFullDateSummary(timeMillis: Long = System.currentTimeMillis()): String {
        val gregorian = getGregorianDateFormatted(timeMillis)
        val hijri = getHijriDateFormatted(timeMillis)
        return "$hijri • $gregorian"
    }

    /**
     * يُرجع اسم اليوم بالعربية (الأحد، الإثنين، ...).
     */
    fun getDayName(timeMillis: Long = System.currentTimeMillis(), context: Context? = null): String {
        return try {
            val cal = Calendar.getInstance().apply { timeInMillis = timeMillis }
            val idx = cal.get(Calendar.DAY_OF_WEEK) - 1
            dayName(context, idx)
        } catch (_: Exception) {
            ""
        }
    }

    /**
     * التاريخ الهجري بالصيغة الرقمية المختصرة للشريط: `01/صفر(2)/1448ه‍`
     * - اليوم بصيغة رقمية مع بادئ صفر.
     * - الشهر باسمه العربي مع رقمه بين قوسين (1-12).
     * - السنة بصيغة 4 أرقام مع حرف "ه‍" ملاصق للسنة دون فراغ.
     */
    fun getHijriCompact(timeMillis: Long = System.currentTimeMillis(), context: Context? = null): String {
        return try {
            val date = Date(timeMillis)
            val icuCalendar = IslamicCalendar(ULocale("ar_SA@calendar=islamic-umalqura")).apply {
                timeZone = android.icu.util.TimeZone.getTimeZone(java.util.TimeZone.getDefault().id)
                time = date
            }
            val day = icuCalendar.get(IslamicCalendar.DAY_OF_MONTH)
            // === إصلاح الشهر الهجري: IslamicCalendar.MONTH يبدأ من 0 (0 = محرم) ===
            // بينما buildCompact تتوقع رقم شهر يبدأ من 1 (1 = محرم)، لذا كان يُعرض
            // الشهر السابق للشهر الصحيح (مثال: "صفر" بدل "ربيع الأول"). نضيف 1 هنا
            // كما هو معمول به في المسار الميلادي (getGregorianCompact).
            val month = icuCalendar.get(IslamicCalendar.MONTH) + 1
            val year = icuCalendar.get(IslamicCalendar.YEAR)
            buildCompact(day, month, year, context = context)
        } catch (_: Throwable) {
            // Fallback إلى java.time
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                try {
                    val instant = java.time.Instant.ofEpochMilli(timeMillis)
                    val zone = java.time.ZoneId.systemDefault()
                    val localDate = java.time.LocalDate.ofInstant(instant, zone)
                    val hijrahDate = java.time.chrono.HijrahChronology.INSTANCE.date(localDate)
                    val day = hijrahDate.get(java.time.temporal.ChronoField.DAY_OF_MONTH)
                    val month = hijrahDate.get(java.time.temporal.ChronoField.MONTH_OF_YEAR)
                    val year = hijrahDate.get(java.time.temporal.ChronoField.YEAR)
                    buildCompact(day, month, year, context = context)
                } catch (_: Throwable) {
                    compactFromEstimated(timeMillis, context)
                }
            } else {
                compactFromEstimated(timeMillis, context)
            }
        }
    }

    /**
     * التاريخ الميلادي بالصيغة الرقمية المختصرة للشريط: `01/فبراير(2)/2026م`
     * - اليوم بصيغة رقمية مع بادئ صفر.
     * - الشهر باسمه العربي مع رقمه بين قوسين (1-12).
     * - السنة بصيغة 4 أرقام مع حرف "م" ملاصق للسنة دون فراغ.
     */
    fun getGregorianCompact(timeMillis: Long = System.currentTimeMillis(), context: Context? = null): String {
        return try {
            val cal = Calendar.getInstance().apply { timeInMillis = timeMillis }
            val day = cal.get(Calendar.DAY_OF_MONTH)
            val month = cal.get(Calendar.MONTH) // 0-based
            val year = cal.get(Calendar.YEAR)
            buildCompact(day, month + 1, year, useHijriMonths = false, context = context)
        } catch (_: Exception) {
            ""
        }
    }

    fun toSuperscript(number: Int): String {
        val digits = mapOf(
            '0' to '⁰',
            '1' to '¹',
            '2' to '²',
            '3' to '³',
            '4' to '⁴',
            '5' to '⁵',
            '6' to '⁶',
            '7' to '⁷',
            '8' to '⁸',
            '9' to '⁹'
        )
        return number.toString().map { digits[it] ?: it }.joinToString("")
    }

    /**
     * يُنسّق اليوم/الشهر/السنة بالصيغة: `DD/شهر(N)/YYYYحرف`
     * - [useHijriMonths] = true لاختيار الأشهر الهجرية، false للميلادية.
     */
    private fun buildCompact(
        day: Int,
        monthNumber: Int,
        year: Int,
        useHijriMonths: Boolean = true,
        context: Context? = null,
    ): String {
        // الأرقام تُنسّق يدويًا (وليس عبر %d) حتى لا تخلط أندرويد بين نمطي الأرقام
        val dayStr = unifyDigits(day.toString().padStart(2, '0'), context)
        val yearStr = unifyDigits(year.toString(), context)
        val baseMonthName = if (useHijriMonths) {
            hijriMonth(context, monthNumber - 1)
        } else {
            gregorianMonth(context, monthNumber - 1)
        }
        val monthName = "$baseMonthName${unifyDigits(monthNumber.toString(), context)}"
        val suffix = if (context != null) {
            context.getString(if (useHijriMonths) R.string.notes_suffix_hijri else R.string.notes_suffix_gregorian)
        } else {
            if (useHijriMonths) "ﮬ" else "م"
        }
        // === الصيغة المصحّحة: "00 الشهر السنةهـ/م" مع رقم الشهر كرمز علوي بعد اسم الشهر ===
        return if (context != null) {
            context.getString(R.string.notes_compact_date, dayStr, monthName, yearStr, suffix)
        } else {
            "$dayStr $monthName $yearStr$suffix"
        }
    }

    private fun compactFromEstimated(timeMillis: Long, context: Context? = null): String {
        val cal = Calendar.getInstance().apply { timeInMillis = timeMillis }
        val mDay = cal.get(Calendar.DAY_OF_MONTH)
        val mMonth = cal.get(Calendar.MONTH) + 1
        val mYear = cal.get(Calendar.YEAR)

        var jd = (1461 * (mYear + 4800 + (mMonth - 14) / 12)) / 4 +
                (367 * (mMonth - 2 - 12 * ((mMonth - 14) / 12))) / 12 -
                (3 * ((mYear + 4900 + (mMonth - 14) / 12) / 100)) / 4 +
                mDay - 32075

        val l = jd - 1948440 + 10632
        val n = (l - 1) / 10631
        val lPrime = l - 10631 * n + 354
        val j = ((10985 - lPrime) / 5316) * ((50 * lPrime) / 17719) +
                (lPrime / 5670) * ((43 * lPrime) / 15238)
        val lDPrime = lPrime - ((30 - j) / 15) * ((17719 * j) / 50) -
                (j / 16) * ((15238 * j) / 43) + 29
        val m = (24 * lDPrime) / 709
        val d = lDPrime - (709 * m) / 24
        val y = 30 * n + j - 30
        return buildCompact(d, m, y, useHijriMonths = true, context = context)
    }

    private fun getEstimatedHijriDate(timeMillis: Long, context: Context? = null): String {
        val cal = Calendar.getInstance().apply { timeInMillis = timeMillis }
        val mDay = cal.get(Calendar.DAY_OF_MONTH)
        val mMonth = cal.get(Calendar.MONTH) + 1
        val mYear = cal.get(Calendar.YEAR)

        var jd = (1461 * (mYear + 4800 + (mMonth - 14) / 12)) / 4 +
                (367 * (mMonth - 2 - 12 * ((mMonth - 14) / 12))) / 12 -
                (3 * ((mYear + 4900 + (mMonth - 14) / 12) / 100)) / 4 +
                mDay - 32075

        val l = jd - 1948440 + 10632
        val n = (l - 1) / 10631
        val lPrime = l - 10631 * n + 354
        val j = ((10985 - lPrime) / 5316) * ((50 * lPrime) / 17719) +
                (lPrime / 5670) * ((43 * lPrime) / 15238)
        val lDPrime = lPrime - ((30 - j) / 15) * ((17719 * j) / 50) -
                (j / 16) * ((15238 * j) / 43) + 29
        val m = (24 * lDPrime) / 709
        val d = lDPrime - (709 * m) / 24
        val y = 30 * n + j - 30

        val monthName = hijriMonth(context, m - 1)
        return if (context != null) {
            context.getString(R.string.notes_hijri_date, d, monthName, y)
        } else {
            "$d $monthName ${y}هـ"
        }
    }
}
