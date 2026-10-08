package com.josephlawyer.app.core.util

import android.content.Context
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.josephlawyer.app.R

/**
 * ===================== تجزئة Exporter =====================
 * خطوط تقارير PDF: تُحمَّل من الموارد مرة واحدة وتُخزَّن مؤقتًا في الذاكرة.
 * كانت هذه المساعدات خاصة داخل [Exporter]؛ نُقلت كما هي إلى كائن مستقل ليبقى
 * ملف المصدّر الرئيسي مقتصرًا على الواجهة العامة. لا تغيير في السلوك.
 */
internal object PdfFonts {
    /** خط النسخ (DecoType Naskh) - عادي - يُحمّل مرة واحدة ويُخزّن مؤقتًا */
    @Volatile
    private var cachedRegularTypeface: Typeface? = null

    /** خط النسخ (DecoType Naskh) - عريض - يُحمّل مرة واحدة ويُخزّن مؤقتًا */
    @Volatile
    private var cachedBoldTypeface: Typeface? = null

    /** الحصول على خط النسخ العادي لكل متن وتفاصيل تقارير PDF. */
    fun getRegularTypeface(context: Context): Typeface {
        cachedRegularTypeface?.let { return it }
        return try {
            (ResourcesCompat.getFont(context, R.font.dtnaskh0) ?: Typeface.DEFAULT).also { cachedRegularTypeface = it }
        } catch (_: Exception) {
            Typeface.SERIF.also { cachedRegularTypeface = it }
        }
    }

    /** الحصول على خط النسخ العريض (يُشتقّ من خط النسخ نفسه بنمط عريض) لتقارير PDF */
    fun getBoldTypeface(context: Context): Typeface {
        cachedBoldTypeface?.let { return it }
        return try {
            // إصلاح 5: fallback بدل !! عند فشل تحميل الخط
            val base = ResourcesCompat.getFont(context, R.font.dtnaskh0) ?: Typeface.DEFAULT_BOLD
            Typeface.create(base, Typeface.BOLD).also { cachedBoldTypeface = it }
        } catch (_: Exception) {
            Typeface.create(Typeface.SERIF, Typeface.BOLD).also { cachedBoldTypeface = it }
        }
    }

    /** خط العناوين (MANALBLACK) — لعناوين الفقرات والأقسام في تقارير PDF */
    @Volatile
    private var cachedHeadingTypeface: Typeface? = null

    /** الحصول على خط MANALBLACK لعناوين الفقرات. */
    fun getHeadingTypeface(context: Context): Typeface {
        cachedHeadingTypeface?.let { return it }
        return try {
            (ResourcesCompat.getFont(context, R.font.manalblack) ?: Typeface.DEFAULT_BOLD).also { cachedHeadingTypeface = it }
        } catch (_: Exception) {
            Typeface.create(Typeface.SERIF, Typeface.BOLD).also { cachedHeadingTypeface = it }
        }
    }

    /** خط PT Bold Heading — لاسم المحامي ورقم هاتفه وعنوان الملف في أعلى التقرير. */
    @Volatile
    private var cachedPtBoldTypeface: Typeface? = null

    fun getPtBoldTypeface(context: Context): Typeface {
        cachedPtBoldTypeface?.let { return it }
        return try {
            (ResourcesCompat.getFont(context, R.font.ptbldhad) ?: Typeface.DEFAULT_BOLD).also { cachedPtBoldTypeface = it }
        } catch (_: Exception) {
            Typeface.create(Typeface.SERIF, Typeface.BOLD).also { cachedPtBoldTypeface = it }
        }
    }
}
