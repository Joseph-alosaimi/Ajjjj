package com.josephlawyer.app.core.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import com.josephlawyer.app.R
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

/**
 * ===================== تجزئة Exporter =====================
 * باني تقرير PDF الكامل (الترويسة والشعار والأقسام والجداول وترقيم الصفحات).
 * كان يشكّل أكثر من نصف ملف [Exporter]؛ نُقل كما هو إلى كائن مستقل، وتستدعيه
 * [Exporter.buildPdf] بنفس التوقيع العام تمامًا فلا تتأثر أي شاشة.
 */
internal object PdfReportBuilder {
    /**
     * بناء تقرير PDF بتصميم احترافي جميل مع أيقونة التطبيق
     */
    fun build(
        context: Context,
        fileName: String,
        title: String,
        sections: List<Pair<String, List<String>>>,
        lawyerName: String = "",
        lawyerPhone: String = "",
    ): File {
        // === تطبيع فواصل الأسطر ===
        // canvas.drawText لا يدعم فواصل الأسطر ويرسمها كرمز مربع (tofu).
        // تُستبدل كل فاصل أسطر أدخله المستخدم في مربعات النص بشرطة " – ".
        fun stripNewlines(s: String): String =
            if (!s.contains('\n') && !s.contains('\r')) s
            else s.replace("\r\n", "\n").replace('\r', '\n')
                .split('\n').map { it.trim() }.filter { it.isNotEmpty() }
                .joinToString(" – ")

        // كل رقم في ملفات PDF يُضمَّن كرقم عربي، بصرف النظر عن شكل إدخاله.
        fun pdfText(value: String): String = stripNewlines(value).toArabicNumerals()

        val pdfTitle = pdfText(title)
        val pdfLawyerName = pdfText(lawyerName)
        val pdfLawyerPhone = pdfText(lawyerPhone)
        val cleanSections = sections.map { (heading, rows) ->
            pdfText(heading) to rows.map(::pdfText)
        }

        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 30f
        val rightEdge = pageWidth - margin
        val leftEdge = margin
        val contentWidth = rightEdge - leftEdge

        // === تحميل شعار الترويسة ===
        // الأولوية لشعار مكتب المحامي المخصّص (إن أضافه المستخدم من الشاشة الرئيسية)
        // ليظهر أعلى صفحات التقرير؛ وإلا يُستخدم شعار التطبيق الافتراضي عالي الدقة.
        val appIcon: Bitmap? = PdfLogo.decodePdfHeaderLogo(context)

        // بنية الخطوط المعتمدة: PT Bold Heading للترويسة، MANALBLACK لعناوين
        // الفقرات، وDecoType Naskh لكل بقية النصوص والأرقام العربية.
        val rtl = SessionLocale.isArabic()
        val regularTypeface = PdfFonts.getRegularTypeface(context)
        val boldTypeface = PdfFonts.getBoldTypeface(context)
        val headingTypeface = PdfFonts.getHeadingTypeface(context)
        val ptBoldTypeface = PdfFonts.getPtBoldTypeface(context)
        val mark = if (rtl) "\u200F" else "\u200E"
        val pageLabel = context.getString(R.string.pdf_page_of)
        val phoneLabel = context.getString(R.string.pdf_phone_label)
        val reportDateLabel = context.getString(R.string.pdf_report_date)
        val addNameHint = context.getString(R.string.pdf_add_lawyer_name)

        // === الألوان ===
        val navyColor = Color.rgb(26, 43, 74)       // #1A2B4A
        val goldColor = Color.rgb(176, 141, 46)      // #B08D2E
        val tealColor = Color.rgb(46, 107, 107)       // #2E6B6B
        val blueColor = navyColor                     // لون شارة ترقيم الصفحات - نفس لون الترويسة
        val darkTextColor = Color.rgb(30, 35, 45)
        val subtitleColor = Color.rgb(80, 90, 105)
        val lightGrayColor = Color.rgb(235, 238, 245)
        val medGrayColor = Color.rgb(200, 205, 215)
        val whiteBgColor = Color.rgb(250, 251, 253)
        val accentBgColor = Color.rgb(240, 243, 250)

        // === أدوات الرسم ===

        /** رسم مستطيل بزوايا مستديرة */
        fun drawRoundRect(canvas: Canvas, left: Float, top: Float, right: Float, bottom: Float, radius: Float, paint: Paint) {
            val rect = RectF(left, top, right, bottom)
            canvas.drawRoundRect(rect, radius, radius, paint)
        }

        fun marked(text: String): String = "$mark$text$mark"

        /** رسم نص بمحاذاة جهة البداية (يمين في العربية، يسار في الإنجليزية) */
        fun drawStart(canvas: Canvas, text: String, x: Float, y: Float, paint: Paint) {
            canvas.drawText(marked(text), x, y, paint)
        }

        /** رسم نص بمحاذاة جهة النهاية */
        fun drawEnd(canvas: Canvas, text: String, x: Float, y: Float, paint: Paint) {
            canvas.drawText(marked(text), x, y, paint)
        }

        /** رسم نص RTL مع خلفية ملونة */
        fun drawRtlWithBg(
            canvas: Canvas,
            text: String,
            xRight: Float,
            y: Float,
            textPaint: Paint,
            bgColor: Int,
            paddingH: Float = 8f,
            paddingV: Float = 4f,
            radius: Float = 4f
        ) {
            val textWidth = textPaint.measureText(marked(text))
            val bgLeft: Float
            val bgRight: Float
            if (rtl) {
                bgLeft = xRight - textWidth - paddingH * 2
                bgRight = xRight + paddingH
            } else {
                bgLeft = xRight - paddingH
                bgRight = xRight + textWidth + paddingH * 2
            }
            val bgTop = y - textPaint.textSize - paddingV + 4f
            val bgBottom = y + paddingV

            val bgPaint = Paint().apply { color = bgColor; isAntiAlias = true }
            drawRoundRect(canvas, bgLeft, bgTop, bgRight, bgBottom, radius, bgPaint)

            drawStart(canvas, text, xRight, y, textPaint)
        }

        // === أنماط النص ===

        val titlePaint = Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            color = Color.WHITE
            textSize = 13f
            typeface = ptBoldTypeface
        }

        val startAlign = if (rtl) Paint.Align.RIGHT else Paint.Align.LEFT
        val endAlign = if (rtl) Paint.Align.LEFT else Paint.Align.RIGHT

        val officePaint = Paint().apply {
            isAntiAlias = true
            textAlign = startAlign
            color = Color.rgb(240, 243, 255)
            textSize = 11f
            typeface = ptBoldTypeface
        }

        val phonePaint = Paint().apply {
            isAntiAlias = true
            textAlign = endAlign
            color = Color.rgb(210, 220, 240)
            textSize = 10f
            typeface = ptBoldTypeface
        }

        val datePaint = Paint().apply {
            isAntiAlias = true
            textAlign = startAlign
            color = subtitleColor
            textSize = 10f
            typeface = regularTypeface
        }

        val sectionNumPaint = Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            color = Color.WHITE
            textSize = 12f
            typeface = regularTypeface
        }

        val headPaint = Paint().apply {
            isAntiAlias = true
            textAlign = startAlign
            color = navyColor
            textSize = 13f
            typeface = headingTypeface
        }

        val bodyPaint = Paint().apply {
            isAntiAlias = true
            textAlign = startAlign
            color = darkTextColor
            textSize = 10.5f
            typeface = regularTypeface
        }

        val bodyLabelPaint = Paint().apply {
            isAntiAlias = true
            textAlign = startAlign
            color = goldColor
            textSize = 10.5f
            typeface = boldTypeface
        }

        val badgeTextPaint = Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            color = Color.WHITE
            textSize = 9.5f
            typeface = regularTypeface
        }

        val dividerPaint = Paint().apply {
            isAntiAlias = true
            color = medGrayColor
            strokeWidth = 0.5f
        }

        val goldLinePaint = Paint().apply {
            isAntiAlias = true
            color = goldColor
            strokeWidth = 2f
        }

        val headerBgPaint = Paint().apply {
            isAntiAlias = true
            color = navyColor
        }

        val pageBadgeBgPaint = Paint().apply {
            isAntiAlias = true
            color = blueColor
        }

        val cardBgPaint = Paint().apply {
            isAntiAlias = true
            color = whiteBgColor
        }

        val accentBgPaint = Paint().apply {
            isAntiAlias = true
            color = accentBgColor
        }

        // خلفية شارة ترقيم الفقرات (الأقسام) — أزرق غامق بنفس لون الترويسة
        // وخلفية أرقام الصفحات (بدلاً من الأخضر المزرق السابق)
        val sectionBadgePaint = Paint().apply {
            isAntiAlias = true
            color = navyColor
        }

        // ============================
        // === حساب إجمالي عدد الصفحات ===
        // ============================
        // ارتفاع الترويسة زِيد لإتاحة مسافة كافية بين الشعار وعنوان التقرير أسفله
        // بحيث لا تتداخل الصورة مع العنوان.
        val headerHeight = 112f
        // مساحة سفلية محجوزة لشارة ترقيم الصفحات (لا يُسمح لأي محتوى بالدخول فيها)
        // مُعرّفة هنا لاستخدامها في كل من محاكاة حساب عدد الصفحات ورسم المحتوى الفعلي
        val bottomReservedZone = pageHeight - 54f
        // === محاكاة مطابقة حرفيًا لمسار الرسم الفعلي ===
        // أي اختلاف في الثوابت (ارتفاع السطر، الهوامش، نقطة بداية الصفحة الجديدة،
        // مسافات الفواصل بين الأقسام، والتذييل) كان يجعل العدد المحسوب أقل من
        // الصفحات الفعلية فتظهر أرقام مثل "صفحة 100 من 90". الآن كل القيم مطابقة:
        // - بداية المحتوى: margin + headerHeight + 10 + 26 + 12 (الترويسة + التاريخ + الخط)
        // - بداية الصفحة الجديدة: margin + 36 (margin + 6 ثم +30 للشريط العلوي)
        // - ارتفاع السطر: 15.5 وعروض الأعمدة نفسها (-20/-6/+12)
        // - بعد كل قسم: +8، وفاصل +8 إضافي بين الأقسام (ليس بعد الأخير)
        // - التذييل قد يضيف صفحة أخيرة إذا لم تتسع له المساحة
        val newPageContentStartY = margin + 36f
        var simulatedY = margin + headerHeight + 10f + 26f + 12f
        var calculatedTotalPages = 1

        val simValuePaint = Paint().apply {
            isAntiAlias = true; textAlign = startAlign; color = darkTextColor; textSize = 10.5f; typeface = regularTypeface
        }

        for ((sectionIdx, pair) in cleanSections.withIndex()) {
            val heading = pair.first
            val rows = pair.second
            val headingMaxWidth = (rightEdge - 16f) - (leftEdge + 40f)
            val headingLines = PdfTextWrap.wrapText(heading, headPaint, headingMaxWidth, mark)
            val sectionHeaderHeight = maxOf(28f, headingLines.size * 18f + 10f)

            if (simulatedY + sectionHeaderHeight > bottomReservedZone) {
                calculatedTotalPages++
                simulatedY = newPageContentStartY
            }
            simulatedY += sectionHeaderHeight + 6f

            for (row in rows) {
                val colonIndex = row.indexOf(':')
                val lineHeight = 15.5f

                val lines = if (colonIndex > 0 && colonIndex < row.length - 1) {
                    val label = row.substring(0, colonIndex + 1)
                    val value = row.substring(colonIndex + 1).trim()
                    val labelWidth = bodyLabelPaint.measureText(marked(label))
                    val availableWidth = if (rtl) {
                        (rightEdge - 20f - labelWidth - 6f) - (leftEdge + 12f)
                    } else {
                        (rightEdge - 12f) - (leftEdge + 20f + labelWidth + 6f)
                    }
                    PdfTextWrap.wrapText(value, simValuePaint, availableWidth.coerceAtLeast(40f), mark)
                } else {
                    val availableWidth = (rightEdge - 20f) - (leftEdge + 12f)
                    PdfTextWrap.wrapText(row, bodyPaint, availableWidth, mark)
                }

                // === محاكاة تدفّق الأسطر عبر الصفحات ===
                // الفقرة الطويلة لم تعد كتلة واحدة: تُقسَّم أسطرها بين الصفحات كما في
                // مسار الرسم الفعلي، مع padding علوي/سفلي 6 لكل شريحة من الفقرة.
                val topPad = 6f
                val bottomPad = 6f
                var lineIdx = 0
                while (lineIdx < lines.size) {
                    if (simulatedY + topPad + lineHeight > bottomReservedZone) {
                        calculatedTotalPages++
                        simulatedY = newPageContentStartY
                    }
                    var chunkY = simulatedY + topPad
                    // ارسم أكبر عدد من الأسطر يتّسع في بقية الصفحة
                    while (lineIdx < lines.size && chunkY + lineHeight <= bottomReservedZone) {
                        chunkY += lineHeight
                        lineIdx++
                    }
                    simulatedY = chunkY + bottomPad + 2f
                }
            }
            simulatedY += 8f
            if (sectionIdx < cleanSections.size - 1) simulatedY += 8f // الخط الفاصل بين الأقسام
        }

        // التذييل (نفس فحص مسار الرسم الفعلي): قد يضيف صفحة أخيرة
        if (simulatedY + (8f + 12f + 36f) > bottomReservedZone) {
            calculatedTotalPages++
        }

        val totalPages = calculatedTotalPages.coerceAtLeast(1)

        // === رسم شارة الترقيم أسفل كل صفحة ===
        fun drawPageBadge(c: Canvas, pNum: Int) {
            val pStr = (if (totalPages >= 10) String.format(Locale.US, "%02d", pNum) else pNum.toString()).toArabicNumerals()
            val totalStr = (if (totalPages >= 10) String.format(Locale.US, "%02d", totalPages) else totalPages.toString()).toArabicNumerals()
            val text = pageLabel.format(pStr, totalStr).toArabicNumerals()

            val badgeWidth = badgeTextPaint.measureText(marked(text)) + 24f
            val badgeHeight = 20f
            val badgeX = (pageWidth - badgeWidth) / 2f
            val badgeY = pageHeight - 28f

            // خلفية ملونة شاردية مستديرة أسفل الصفحة
            drawRoundRect(c, badgeX, badgeY - badgeHeight + 4f, badgeX + badgeWidth, badgeY + 4f, 10f, pageBadgeBgPaint)
            // إطار ذهبي رقيق
            val borderPaint = Paint().apply { isAntiAlias = true; color = goldColor; style = Paint.Style.STROKE; strokeWidth = 1f }
            val borderRect = RectF(badgeX, badgeY - badgeHeight + 4f, badgeX + badgeWidth, badgeY + 4f)
            c.drawRoundRect(borderRect, 10f, 10f, borderPaint)

            c.drawText(marked(text), pageWidth / 2f, badgeY - 2f, badgeTextPaint)
        }

        // === بدء إنشاء الصفحات الرسمية ===
        var pageNum = 1
        var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
        var page = doc.startPage(pageInfo)
        var canvas = page.canvas
        var y = 0f

        /** إنشاء صفحة جديدة مع الترويسة */
        fun newPage() {
            // رسم شارة ترقيم الصفحة الحالية
            drawPageBadge(canvas, pageNum)

            doc.finishPage(page)
            pageNum++
            pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
            page = doc.startPage(pageInfo)
            canvas = page.canvas
            y = margin + 6f

            // شريط علوي صغير مدمج في الصفحات اللاحقة
            drawRoundRect(canvas, leftEdge, y, rightEdge, y + 22f, 6f, headerBgPaint)
            drawStart(canvas, pdfTitle, if (rtl) rightEdge - 10f else leftEdge + 10f, y + 15f, Paint().apply {
                isAntiAlias = true; textAlign = startAlign; color = Color.WHITE; textSize = 9.5f; typeface = ptBoldTypeface
            })
            // أيقونة صغيرة في الشريط
            appIcon?.let { icon ->
                val dest = RectF(leftEdge + 6f, y + 1f, leftEdge + 26f, y + 21f)
                PdfLogo.drawHqBitmap(canvas, icon, dest)
            }
            y += 30f
        }

        // ============================
        // === الترويسة الرئيسية ===
        // ============================

        // عند عدم إضافة اسم المحامي من الواجهة الرئيسية يظهر نص إرشادي بدلاً منه
        val displayName = pdfLawyerName.ifBlank { addNameHint }
        val displayPhone = pdfLawyerPhone.ifBlank { "—" }

        y = margin
        drawRoundRect(canvas, leftEdge, y, rightEdge, y + headerHeight, 10f, headerBgPaint)
        canvas.drawLine(leftEdge + 15f, y + headerHeight - 2f, rightEdge - 15f, y + headerHeight - 2f, goldLinePaint)

        // 1. شعار PDF عالي الدقة في المنتصف: يُرسم من الصورة الأصلية بترشيح
        // FILTER_BITMAP دون تصغير مسبق حتى تبقى التفاصيل واضحة على الصفحة.
        appIcon?.let { icon ->
            val iconSize = 70f
            val iconX = (pageWidth - iconSize) / 2f
            val iconY = y + 6f
            val dest = RectF(iconX, iconY, iconX + iconSize, iconY + iconSize)

            val iconBgPaint = Paint().apply { isAntiAlias = true; color = Color.WHITE }
            drawRoundRect(canvas, dest.left - 4f, dest.top - 4f, dest.right + 4f, dest.bottom + 4f, 8f, iconBgPaint)
            PdfLogo.drawHqBitmap(canvas, icon, dest)
        }

        // 2. اسم المحامي على اليمين بجوار الشعار
        drawStart(canvas, displayName, if (rtl) rightEdge - 14f else leftEdge + 14f, y + 26f, officePaint)
        drawEnd(canvas, "$phoneLabel $displayPhone", if (rtl) leftEdge + 14f else rightEdge - 14f, y + 26f, phonePaint)

        // 4. عنوان التقرير في أسفل الترويسة.
        // الشعار ينتهي تقريبًا عند y+54 (يبدأ من y+8 بارتفاع 42 مع هامش 4)،
        // ويُرسم العنوان عند y+96 (قاعدة النص) لترك مسافة واضحة (أكثر من 30 نقطة فوق
        // أعلى حروف العنوان) تمنع نهائيًا تداخل الصورة مع العنوان في جميع ملفات PDF.
        canvas.drawText("\u200F$pdfTitle\u200F", pageWidth / 2f, y + 96f, titlePaint)

        y += headerHeight + 10f

        // تاريخ التقرير في بطاقة صغيرة
        val dateText = (reportDateLabel + " " + formatDate(System.currentTimeMillis())).toArabicNumerals()
        drawRtlWithBg(canvas, dateText, if (rtl) rightEdge else leftEdge, y + 12f, datePaint, lightGrayColor, paddingH = 8f, paddingV = 4f, radius = 5f)
        y += 26f

        canvas.drawLine(leftEdge + 15f, y, rightEdge - 15f, y, goldLinePaint)
        y += 12f

        // ============================
        // === رسم الأقسام ===
        // ============================

        for ((index, heading, rows) in cleanSections.mapIndexed { idx, pair -> Triple(idx, pair.first, pair.second) }) {
            // === بطاقة القسم ===
            val headingMaxWidth = (rightEdge - 16f) - (leftEdge + 40f)
            val headingLines = PdfTextWrap.wrapText(heading, headPaint, headingMaxWidth, mark)
            val headingLineHeight = 18f
            val sectionHeaderHeight = maxOf(28f, headingLines.size * headingLineHeight + 10f)

            // التحقق من وجود مساحة كافية لعنوان القسم كاملاً قبل رسمه
            if (y + sectionHeaderHeight > bottomReservedZone) newPage()

            drawRoundRect(canvas, leftEdge, y, rightEdge, y + sectionHeaderHeight, 6f, accentBgPaint)

            val barPaint = Paint().apply { isAntiAlias = true; color = goldColor }
            drawRoundRect(canvas, rightEdge - 4f, y, rightEdge, y + sectionHeaderHeight, 2f, barPaint)

            // حجم الدائرة يتسع تلقائيًا مع عدد خانات الرقم — الأرقام فوق 100 كانت تتجاوز عرضها
            val badgeNum = "${index + 1}".toArabicNumerals()
            val badgeRadius = when {
                badgeNum.length >= 3 -> 13f
                else -> 10.5f
            }
            val badgeCenterX = leftEdge + 18f
            val badgeCenterY = y + sectionHeaderHeight / 2f
            canvas.drawCircle(badgeCenterX, badgeCenterY, badgeRadius, sectionBadgePaint)
            // خط أصغر قليلاً للأرقام ذات 3 خانات فأكثر لتبقى داخل الدائرة
            val numPaint = if (badgeNum.length >= 3) {
                Paint(sectionNumPaint).apply { textSize = 9.5f }
            } else sectionNumPaint
            canvas.drawText(badgeNum, badgeCenterX, badgeCenterY + 3.5f, numPaint)

            val headingStartY = y + (sectionHeaderHeight - headingLines.size * headingLineHeight) / 2f + headingLineHeight
            headingLines.forEachIndexed { lineIdx, line ->
                drawStart(canvas, line, if (rtl) rightEdge - 14f else leftEdge + 40f, headingStartY + lineIdx * headingLineHeight, headPaint)
            }
            y += sectionHeaderHeight + 6f

            // === صفوف البيانات ===
            for ((rowIdx, row) in rows.withIndex()) {
                val colonIndex = row.indexOf(':')
                val lineHeight = 15.5f
                val valuePaint = Paint().apply {
                    isAntiAlias = true; textAlign = startAlign
                    color = darkTextColor; textSize = 10.5f; typeface = regularTypeface
                }

                val label: String
                val lines: List<String>
                val labelWidth: Float
                val valueX: Float

                if (colonIndex > 0 && colonIndex < row.length - 1) {
                    label = row.substring(0, colonIndex + 1)
                    val value = row.substring(colonIndex + 1).trim()
                    labelWidth = bodyLabelPaint.measureText(marked(label))
                    valueX = if (rtl) rightEdge - 20f - labelWidth - 6f else leftEdge + 20f + labelWidth + 6f
                    val availableWidth = if (rtl) valueX - (leftEdge + 12f) else (rightEdge - 12f) - valueX
                    lines = PdfTextWrap.wrapText(value, valuePaint, availableWidth.coerceAtLeast(40f), mark)
                } else {
                    label = ""
                    labelWidth = 0f
                    valueX = if (rtl) rightEdge - 20f else leftEdge + 20f
                    val availableWidth = (rightEdge - 20f) - (leftEdge + 12f)
                    lines = PdfTextWrap.wrapText(row, bodyPaint, availableWidth, mark)
                }

                // === تدفّق الفقرة عبر عدة صفحات ===
                // بدل معاملة الفقرة ككتلة واحدة (التي كانت تُدفَع لصفحة جديدة كاملةً
                // وتُقصّ أسطرها الزائدة فوق شارة الترقيم)، تُقسَّم أسطرها إلى شرائح؛
                // كل شريحة تملأ ما تبقّى من الصفحة ثم يُكمَل الباقي في الصفحة التالية.
                val rowBgColor = if (rowIdx % 2 == 0) whiteBgColor else Color.rgb(245, 247, 252)
                val topPad = 6f      // مسافة أعلى نص الشريحة (كان 14 للسطر الأول)
                val bottomPad = 6f   // مسافة أسفل الشريحة داخل خلفيتها
                val rowBgPaint = Paint().apply { isAntiAlias = true; color = rowBgColor }

                var lineIdx = 0
                var firstChunk = true
                while (lineIdx < lines.size) {
                    // إن لم يتّسع حتى سطر واحد في بقية الصفحة، انتقل لصفحة جديدة
                    if (y + topPad + lineHeight > bottomReservedZone) newPage()

                    val chunkTop = y
                    var drawY = y + topPad + (lineHeight - 4f) // خط الأساس لأول سطر في الشريحة
                    val chunkFirstLineIdx = lineIdx
                    // احسب كم سطرًا يتّسع في بقية الصفحة
                    var probeY = y + topPad
                    val chunkLines = mutableListOf<String>()
                    while (lineIdx < lines.size && probeY + lineHeight <= bottomReservedZone) {
                        chunkLines.add(lines[lineIdx])
                        probeY += lineHeight
                        lineIdx++
                    }
                    val chunkHeight = topPad + chunkLines.size * lineHeight + bottomPad

                    // خلفية الشريحة
                    drawRoundRect(canvas, leftEdge + 6f, chunkTop, rightEdge - 6f, chunkTop + chunkHeight, 4f, rowBgPaint)
                    // نقطة ذهبية بجانب أول شريحة فقط
                    if (firstChunk) {
                        val dotX = if (rtl) rightEdge - 12f else leftEdge + 12f
                        canvas.drawCircle(dotX, chunkTop + topPad + lineHeight / 2f, 2.5f, Paint().apply {
                            isAntiAlias = true; color = goldColor
                        })
                    }

                    if (label.isNotEmpty() && firstChunk) {
                        drawStart(canvas, label, if (rtl) rightEdge - 20f else leftEdge + 20f, drawY, bodyLabelPaint)
                    }
                    chunkLines.forEachIndexed { i, line ->
                        val x = when {
                            label.isEmpty() -> if (rtl) rightEdge - 20f else leftEdge + 20f
                            firstChunk -> valueX
                            else -> if (rtl) rightEdge - 20f else leftEdge + 20f
                        }
                        val paintToUse = if (label.isEmpty()) bodyPaint else valuePaint
                        drawStart(canvas, line, x, drawY + i * lineHeight, paintToUse)
                    }

                    y = chunkTop + chunkHeight + 2f
                    firstChunk = false
                }
                // فقرة فارغة تمامًا (بلا أسطر) تحجز ارتفاعًا بسيطًا
                if (lines.isEmpty()) y += lineHeight + 2f
            }

            y += 8f

            if (index < cleanSections.size - 1) {
                canvas.drawLine(leftEdge + 30f, y, rightEdge - 30f, y, dividerPaint)
                y += 8f
            }
        }

        // ============================
        // === التذييل ===
        // ============================
        // إجمالي ارتفاع التذييل (الخط الفاصل + الفراغ + بطاقة التذييل)
        // يجب أن يكون فوق منطقة شارة ترقيم الصفحات المحجوزة تمامًا دون أي تداخل
        val footerTotalHeight = 8f + 12f + 36f
        if (y + footerTotalHeight > bottomReservedZone) newPage()

        y += 8f
        canvas.drawLine(leftEdge + 15f, y, rightEdge - 15f, y, goldLinePaint)
        y += 12f

        val footerBgPaint = Paint().apply { isAntiAlias = true; color = lightGrayColor }
        drawRoundRect(canvas, leftEdge + 15f, y, rightEdge - 15f, y + 36f, 6f, footerBgPaint)

        val footerTextPaint = Paint().apply {
            isAntiAlias = true; textAlign = Paint.Align.CENTER
            color = subtitleColor; textSize = 8.5f; typeface = regularTypeface
        }
        val footerName = pdfLawyerName.ifBlank { addNameHint }
        canvas.drawText(marked(footerName), pageWidth / 2f, y + 14f, footerTextPaint)
        canvas.drawText(marked("$phoneLabel $displayPhone"), pageWidth / 2f, y + 27f, footerTextPaint)

        // رسم شارة الترقيم للصفحة الأخيرة
        drawPageBadge(canvas, pageNum)

        doc.finishPage(page)
        val file = ExportFiles.writeToFile(context, fileName) { f ->
            FileOutputStream(f).use { doc.writeTo(it) }
        }
        doc.close()
        return file
    }

}
