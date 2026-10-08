package com.josephlawyer.app.library.sanhoury
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/** خيارات نوع الخط في قارئ السنهوري (تُطبَّق على المتن دون العناوين الكبرى). */
enum class SanhouryFontChoice { TIMES, DTNASKH, DEFAULT }

/**
 * إعدادات قراءة موسوعة السنهوري (حجم الخط ونوعه ولونه ولون الخلفية).
 *
 * تُحفظ في الذاكرة داخل عملية التطبيق فقط عبر Compose state، فتبقى ثابتة أثناء
 * التنقّل والقراءة ما دام التطبيق يعمل، وتعود إلى الافتراضي تلقائيًا عند إغلاق
 * عملية التطبيق (لا تُكتب إلى DataStore أو القرص) — كما طلب المستخدم.
 *
 * القيم اللونية null تعني «الافتراضي» (ألوان سمة التطبيق الحالية).
 */
object SanhouryReaderSettings {
    /** حجم الخط الأساسي للمتن (13–22). */
    var fontSize by mutableIntStateOf(16)

    /** نوع الخط؛ الافتراضي = خط Times (‎times.ttf‎). */
    var fontChoice by mutableStateOf(SanhouryFontChoice.TIMES)

    /** لون نص المتن؛ null = لون السمة الافتراضي. */
    var textColor by mutableStateOf<Color?>(null)

    /** لون خلفية صفحة القراءة؛ null = لون السمة الافتراضي. */
    var backgroundColor by mutableStateOf<Color?>(null)

    /** لوحة ألوان النص المتاحة (أول عنصر = الافتراضي/null). */
    val textColorPalette: List<Color?> = listOf(
        null,
        Color(0xFF000000), // أسود
        Color(0xFF2A2A2A), // رمادي داكن
        Color(0xFF3E2723), // بنّي داكن
        Color(0xFF0D223F), // كحلي
        Color(0xFF14421F), // أخضر داكن
        Color(0xFFECECEC), // فاتح (لخلفية داكنة)
    )

    /** لوحة ألوان الخلفية المتاحة (أول عنصر = الافتراضي/null). */
    val backgroundColorPalette: List<Color?> = listOf(
        null,
        Color(0xFFFFFFFF), // أبيض
        Color(0xFFF5ECD9), // سيبيا
        Color(0xFFFBF3E4), // كريمي
        Color(0xFFE8F1E4), // أخضر فاتح مريح
        Color(0xFF12161C), // ليلي داكن
        Color(0xFF0E1B2A), // كحلي داكن
    )

    /** إعادة كل الخيارات إلى الافتراضي (خط Times هو الافتراضي). */
    fun reset() {
        fontSize = 16
        fontChoice = SanhouryFontChoice.TIMES
        textColor = null
        backgroundColor = null
    }
}
