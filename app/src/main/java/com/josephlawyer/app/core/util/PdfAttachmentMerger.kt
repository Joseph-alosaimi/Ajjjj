package com.josephlawyer.app.core.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

/**
 * ===================== تجزئة Exporter =====================
 * دمج تقرير PDF مع مرفقات القضية (صور وصفحات PDF) في ملف واحد.
 * منقول كما هو من [Exporter]، وتستدعيه [Exporter.mergeReportWithAttachments]
 * بنفس التوقيع العام تمامًا.
 */
internal object PdfAttachmentMerger {
    /**
     * يدمج ملف تقرير PDF (المُنشأ عبر buildPdf) مع مرفقات القضية التي بصيغة PDF أو
     * صور في ملف PDF واحد. تُتجاهل المرفقات من أي نوع آخر (Word/Excel/صوت...).
     *
     * الترتيب: صفحات التقرير أولًا، ثم المرفقات بالترتيب المعطى، كل صورة أو صفحة PDF
     * في صفحة A4 مستقلة مع ترويسة صغيرة تحمل اسم المرفق. يُعاد ملف PDF مدمج جديد.
     *
     * @param reportFile ملف تقرير القضية الأساسي (يُقرأ ثم يُدمج).
     * @param attachments قائمة (اسم، رابط، نوع) للمرفقات.
     * @param mergedFileName اسم الملف المدمج الناتج.
     */
    fun merge(
        context: Context,
        reportFile: File,
        attachments: List<Triple<String, String, String>>,
        mergedFileName: String,
    ): File {
        val pageWidth = 595
        val pageHeight = 842
        val margin = 24f
        val topHeadingTypeface = PdfFonts.getPtBoldTypeface(context)
        val navyColor = Color.rgb(26, 43, 74)
        val goldColor = Color.rgb(176, 141, 46)

        val out = PdfDocument()

        /**
         * ينسخ كل صفحات ملف PDF مصدر إلى مستند الإخراج بحجمها الأصلي (نقاط الصفحة كما
         * هي)، لكن يُعاد رسم كل صفحة داخليًا على خامة (bitmap) أعلى دقة بعدة أضعاف
         * (raster scale) قبل رسمها مصغّرة إلى حجم الصفحة الحقيقي. الصفحات الأصلية
         * (مثل صفحات تقرير القضية النصية) عادة تُصدَّر بدقة 72 نقطة/بوصة (نفس دقة
         * الشاشة تقريبًا)، وهي دقة منخفضة جدًا لأي طباعة أو تكبير — لذلك تظهر النصوص
         * والمرفقات مموّهة/ضعيفة الجودة عند الدمج. رفع دقة الرسم الداخلي (raster) قبل
         * التصغير يمنح تنعيمًا أفضل للحواف (anti-aliasing) ووضوحًا أعلى بكثير للنص
         * والرسومات دون تغيير أبعاد الصفحة النهائية أو حجم ملف PDF بشكل كبير.
         */
        fun copyPdfPages(srcFile: File) {
            // دقة الرسم الداخلي المستهدفة: نضاعف الأبعاد الأصلية بحد أقصى منطقي (نحو
            // 4 أضعاف) حتى لا تتضخم الذاكرة أو حجم الملف لصفحات كبيرة الحجم أصلًا.
            val targetLongSide = 2400
            var pfd: ParcelFileDescriptor? = null
            var renderer: PdfRenderer? = null
            try {
                pfd = ParcelFileDescriptor.open(srcFile, ParcelFileDescriptor.MODE_READ_ONLY)
                renderer = PdfRenderer(pfd)
                for (i in 0 until renderer.pageCount) {
                    val srcPage = renderer.openPage(i)
                    val w = srcPage.width.coerceAtLeast(1)
                    val h = srcPage.height.coerceAtLeast(1)
                    val info = PdfDocument.PageInfo.Builder(w, h, out.pages.size + 1).create()
                    val page = out.startPage(info)
                    page.canvas.drawColor(Color.WHITE)

                    // معامل التكبير: يرفع الدقة حتى ~2400 بكسل على الضلع الأطول
                    // (من ~72 نقطة/بوصة الافتراضية إلى ما يقارب 290 نقطة/بوصة لصفحة A4)،
                    // مع سقف أعلى 4x لمنع تضخم الذاكرة على صفحات كبيرة أصلًا.
                    val scale = (targetLongSide.toFloat() / maxOf(w, h)).coerceIn(1f, 4f)
                    val bmpW = (w * scale).toInt().coerceAtLeast(1)
                    val bmpH = (h * scale).toInt().coerceAtLeast(1)
                    val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(Color.WHITE)
                    val renderMatrix = Matrix().apply { setScale(scale, scale) }
                    srcPage.render(bmp, null, renderMatrix, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    // رسم الخامة عالية الدقة مصغّرة إلى حجم الصفحة الحقيقي مع تنعيم الحواف
                    // وتفعيل تصفية الصورة (filterBitmap) لأفضل جودة تصغير ممكنة.
                    val dst = RectF(0f, 0f, w.toFloat(), h.toFloat())
                    page.canvas.drawBitmap(bmp, null, dst, Paint().apply { isAntiAlias = true; isFilterBitmap = true })
                    bmp.recycle()
                    out.finishPage(page)
                    srcPage.close()
                }
            } finally {
                renderer?.close()
                pfd?.close()
            }
        }

        /** يرسم ترويسة صغيرة أعلى صفحة المرفق تحمل اسمه. تُعيد إحداثي y بعد الترويسة. */
        fun drawAttachmentHeader(canvas: Canvas, label: String): Float {
            val headerBg = Paint().apply { isAntiAlias = true; color = navyColor }
            val rect = RectF(margin, margin, pageWidth - margin, margin + 26f)
            canvas.drawRoundRect(rect, 6f, 6f, headerBg)
            val tp = Paint().apply {
                isAntiAlias = true; textAlign = Paint.Align.RIGHT
                color = Color.WHITE; textSize = 10f; typeface = topHeadingTypeface
            }
            val arabicLabel = label.toArabicNumerals()
            val clipped = if (arabicLabel.length > 70) arabicLabel.take(69) + "…" else arabicLabel
            canvas.drawText("\u200Fمرفق: $clipped\u200F", pageWidth - margin - 8f, margin + 17f, tp)
            val line = Paint().apply { isAntiAlias = true; color = goldColor; strokeWidth = 1.2f }
            canvas.drawLine(margin, margin + 26f, pageWidth - margin, margin + 26f, line)
            return margin + 26f + 10f
        }

        /** يرسم صورة مرفق داخل صفحة A4 مع الحفاظ على نسبتها وترويسة باسمها. */
        fun drawImageAttachment(bmp: Bitmap, label: String) {
            val info = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, out.pages.size + 1).create()
            val page = out.startPage(info)
            page.canvas.drawColor(Color.WHITE)
            val topY = drawAttachmentHeader(page.canvas, label)
            val availW = pageWidth - margin * 2
            val availH = pageHeight - topY - margin
            val scale = minOf(availW / bmp.width, availH / bmp.height).coerceAtMost(1f).coerceAtLeast(0.01f)
            val drawW = bmp.width * scale
            val drawH = bmp.height * scale
            val left = margin + (availW - drawW) / 2f
            val top = topY + (availH - drawH) / 2f
            val dst = RectF(left, top, left + drawW, top + drawH)
            page.canvas.drawBitmap(bmp, null, dst, Paint().apply { isAntiAlias = true; isFilterBitmap = true })
            out.finishPage(page)
        }

        try {
            // 1) صفحات التقرير الأساسي أولًا
            copyPdfPages(reportFile)

            // 2) المرفقات المدعومة فقط (PDF أو صور)
            for ((name, uri, mime) in attachments) {
                val lower = name.lowercase(Locale.ROOT)
                val isPdf = mime.contains("pdf", true) || lower.endsWith(".pdf")
                val isImage = mime.startsWith("image", true) ||
                    listOf(".jpg", ".jpeg", ".png", ".webp", ".gif", ".bmp", ".heic", ".heif").any { lower.endsWith(it) }
                if (!isPdf && !isImage) continue

                if (isPdf) {
                    // ننسخ المرفق مؤقتًا إلى cacheDir (PdfRenderer يتطلب واصف ملف قابل للبحث)
                    val tmp = File(File(context.cacheDir, "exports").apply { mkdirs() }, "att_${System.nanoTime()}.pdf")
                    val ok = try {
                        FileManager.openAttachmentStream(context, uri)?.use { input ->
                            FileOutputStream(tmp).use { input.copyTo(it) }; true
                        } ?: false
                    } catch (_: Exception) { false }
                    if (ok) {
                        try { copyPdfPages(tmp) } catch (_: Exception) { /* ملف PDF تالف يُتجاهل */ }
                    }
                    tmp.delete()
                } else {
                    val bmp = try {
                        FileManager.openAttachmentStream(context, uri)?.use { BitmapFactory.decodeStream(it) }
                    } catch (_: Exception) { null }
                    if (bmp != null) {
                        try { drawImageAttachment(bmp, name) } finally { bmp.recycle() }
                    }
                }
            }

            // إن لم تُضَف أي صفحة (نادِر) نضمن صفحة واحدة على الأقل بنسخ التقرير
            if (out.pages.isEmpty()) copyPdfPages(reportFile)

            return ExportFiles.writeToFile(context, mergedFileName) { f ->
                FileOutputStream(f).use { out.writeTo(it) }
            }
        } finally {
            out.close()
        }
    }

}
