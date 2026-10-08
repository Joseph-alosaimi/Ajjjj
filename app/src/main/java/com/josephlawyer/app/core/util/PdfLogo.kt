package com.josephlawyer.app.core.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.josephlawyer.app.R
import java.io.File

/**
 * ===================== تجزئة Exporter =====================
 * شعار رأس تقارير PDF: فك التشفير بالحجم الأصلي (دون تصغير حسب كثافة الشاشة)
 * والرسم بترشيح عالي الجودة. منقول حرفيًا من [Exporter] بلا أي تغيير في السلوك.
 */
internal object PdfLogo {
    /** خيارات فك تشفير الشعار دون تصغير حسب كثافة الشاشة (لتفادي الشعار المكسّر في PDF). */
    private fun unscaledBitmapOptions(): BitmapFactory.Options = BitmapFactory.Options().apply {
        inPreferredConfig = Bitmap.Config.ARGB_8888
        inScaled = false
        inDither = false
        inPremultiplied = true
        inDensity = 0
        inTargetDensity = 0
    }

    /**
     * شعار ترويسة PDF بأعلى دقة متاحة: شعار المكتب المخصّص إن وُجد، وإلا شعار التطبيق
     * دون تطبيق مقياس الكثافة حتى لا تُصغَّر الصورة قبل رسمها في الصفحة.
     */
    fun decodePdfHeaderLogo(context: Context): Bitmap? {
        return try {
            val customLogo = File(context.filesDir, "lawyer_logo.png")
            if (customLogo.exists()) {
                BitmapFactory.decodeFile(customLogo.absolutePath, unscaledBitmapOptions())
                    ?: decodeAppLogoUnscaled(context)
            } else {
                decodeAppLogoUnscaled(context)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun decodeAppLogoUnscaled(context: Context): Bitmap? =
        BitmapFactory.decodeResource(context.resources, R.drawable.app_icon_logo, unscaledBitmapOptions())

    /** رسم صورة الشعار داخل مستطيل الوجهة بترشيح عالي الجودة (بدون createScaledBitmap المبكّر). */
    fun drawHqBitmap(canvas: Canvas, bitmap: Bitmap, dest: RectF) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            isDither = true
            isFilterBitmap = true
        }
        val src = android.graphics.Rect(0, 0, bitmap.width, bitmap.height)
        canvas.drawBitmap(bitmap, src, dest, paint)
    }
}
