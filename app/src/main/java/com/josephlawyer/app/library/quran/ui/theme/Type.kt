package com.josephlawyer.app.library.quran.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.josephlawyer.app.R

val AmiriFont = FontFamily(
    Font(R.font.amiri_regular, FontWeight.Normal),
    Font(R.font.amiri_regular, FontWeight.Medium),
    Font(R.font.amiri_bold, FontWeight.SemiBold),
    Font(R.font.amiri_bold, FontWeight.Bold),
    Font(R.font.amiri_bold, FontWeight.ExtraBold),
)

val TajawalFont = FontFamily(
    Font(R.font.tajawal_medium_q, FontWeight.Normal),
    Font(R.font.tajawal_medium_q, FontWeight.Medium),
    Font(R.font.tajawal_bold_q, FontWeight.Bold),
)

val NaskhFont = FontFamily(
    Font(R.font.dtnaskh0, FontWeight.Normal),
    Font(R.font.dtnaskh0, FontWeight.Bold),
)

/** مفاتيح خطوط المصحف المتاحة في الإعدادات */
object QuranFonts {
    const val AMIRI = "amiri"
    const val NASKH = "naskh"
    const val TAJAWAL = "tajawal"
    const val SYSTEM = "system"

    data class Option(val key: String, val label: String)

    val options = listOf(
        Option(AMIRI, "أميري"),
        Option(NASKH, "النسخ"),
        Option(TAJAWAL, "تجوّل"),
        Option(SYSTEM, "خط الجهاز"),
    )

    fun familyOf(key: String): FontFamily? = when (key.lowercase().trim()) {
        AMIRI, "أميري" -> AmiriFont
        NASKH, "النسخ" -> NaskhFont
        TAJAWAL, "تجوّل" -> TajawalFont
        SYSTEM, "خط الجهاز" -> null
        else -> AmiriFont
    }
}

/**
 * خطوط واجهة القرآن (العناوين، الأزرار، الإعدادات، القوائم…) تستخدم خط النظام الافتراضي.
 * خط آيات القرآن مستقل عن هذا ويُحدَّد من الإعدادات (QuranFonts).
 */
val QuranTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 42.sp,
    ),
    displayMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 36.sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 34.sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 30.sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 18.sp,
        lineHeight = 26.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 28.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 22.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 18.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
    ),
)
