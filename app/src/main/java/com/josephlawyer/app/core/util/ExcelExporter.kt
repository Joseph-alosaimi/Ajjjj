package com.josephlawyer.app.core.util

import android.content.Context
import com.josephlawyer.app.online.data.SavedAdenCassation
import com.josephlawyer.app.online.data.SavedCassation
import com.josephlawyer.app.online.data.SavedJudicialRule
import com.josephlawyer.app.online.data.SavedLawArticle
import com.josephlawyer.app.online.data.SavedLawyer
import com.josephlawyer.app.online.data.SavedNotice
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * مُصدّر Excel / OpenXML (إصلاح 1.1).
 * فُصل عن [Exporter] (PDF) لتقليل حجم الملف ومسؤولية واحدة.
 */
object ExcelExporter {

    private fun writeToFile(context: Context, fileName: String, writeAction: (File) -> Unit): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, fileName)
        writeAction(file)
        return file
    }

    fun buildXlsx(
        context: Context,
        fileName: String,
        sheetName: String,
        headers: List<String>,
        rows: List<List<String>>,
    ): File {
        // === بناء جدول السلاسل المشتركة (Shared Strings) ===
        val allStrings = mutableListOf<String>()
        val stringMap = mutableMapOf<String, Int>()

        fun addString(s: String): Int {
            return stringMap.getOrPut(s) {
                val idx = allStrings.size
                allStrings.add(s)
                idx
            }
        }

        headers.forEach { addString(it) }
        rows.forEach { row -> row.forEach { cell -> addString(cell) } }

        // === sharedStrings.xml ===
        val sharedStringsXml = buildString {
            append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n")
            append("<sst xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"")
            append(" count=\"${allStrings.size}\" uniqueCount=\"${allStrings.size}\">")
            allStrings.forEach { s ->
                append("<si><t xml:space=\"preserve\">")
                append(escapeXml(forceRtlText(s)))
                append("</t></si>")
            }
            append("</sst>")
        }

        // === sheet1.xml ===
        val sheetXml = buildString {
            append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n")
            append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">")
            // تفعيل عرض الورقة من اليمين إلى اليسار (RTL)
            append("<sheetViews><sheetView rightToLeft=\"1\" workbookViewId=\"0\"/></sheetViews>")
            // === عرض الأعمدة — محسوب ديناميكيًا من طول المحتوى، بمقياس نسبي بين 8 و 15 ===
            // كل عمود يُقاس بأقصى طول نص فيه (العنوان أو أطول قيمة بيانات)، ثم تُوزَّع
            // الأعمدة على مقياس 8-15 نسبيًا: أقصر عمود (مثل رقم القضية) يقترب من 8،
            // وأطول عمود (مثل موضوع القضية) يقترب من 15.
            append("<cols>")
            val colCount = maxOf(headers.size, rows.maxOfOrNull { it.size } ?: 0)
            val rawLens = (0 until colCount).map { col ->
                val headerLen = headers.getOrNull(col)?.length ?: 0
                val maxDataLen = rows.maxOfOrNull { row -> row.getOrNull(col)?.length ?: 0 } ?: 0
                maxOf(headerLen, maxDataLen)
            }
            val minRawLen = rawLens.minOrNull() ?: 0
            val maxRawLen = rawLens.maxOrNull() ?: 0
            val minColWidth = 8.0
            val maxColWidth = 15.0
            val colWidths = rawLens.map { len ->
                val width = if (maxRawLen == minRawLen) {
                    (minColWidth + maxColWidth) / 2.0
                } else {
                    minColWidth + (len - minRawLen).toDouble() / (maxRawLen - minRawLen) * (maxColWidth - minColWidth)
                }
                String.format(Locale.US, "%.1f", width.coerceIn(minColWidth, maxColWidth))
            }
            colWidths.forEachIndexed { i, width ->
                append("<col min=\"${i + 1}\" max=\"${i + 1}\" width=\"$width\" customWidth=\"1\"/>")
            }
            append("</cols>")
            append("<sheetData>")
            // صف الترويسة (بنمط غامق بخلفية زرقاء)
            append("<row r=\"1\">")
            headers.forEachIndexed { col, h ->
                val cellRef = colName(col) + "1"
                val idx = stringMap[h] ?: 0
                append("<c r=\"$cellRef\" t=\"s\" s=\"2\"><v>$idx</v></c>")
            }
            append("</row>")
            // صفوف البيانات — s="0" يُطبّق تنسيق المحاذاة RTL المعرّف في styles.xml
            rows.forEachIndexed { rowIdx, row ->
                val r = rowIdx + 2
                append("<row r=\"$r\">")
                row.forEachIndexed { col, cell ->
                    val cellRef = colName(col) + r
                    val idx = stringMap[cell] ?: 0
                    append("<c r=\"$cellRef\" t=\"s\" s=\"1\"><v>$idx</v></c>")
                }
                append("</row>")
            }
            append("</sheetData>")
            append("</worksheet>")
        }

        // === workbook.xml ===
        val workbookXml = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n" +
            "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" " +
            "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">" +
            "<bookViews><workbookView rightToLeft=\"1\"/></bookViews>" +
            "<sheets><sheet name=\"${escapeXml(sheetName)}\" sheetId=\"1\" r:id=\"rId1\"/></sheets>" +
            "</workbook>"

        // === styles.xml (ترويسة غامقة بخلفية زرقاء، خط Times New Roman، محاذاة RTL) ===
        val stylesXml = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n" +
            "<styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">" +
            "<fonts count=\"2\">" +
            "<font><sz val=\"11\"/><name val=\"Times New Roman\"/></font>" +
            "<font><b/><sz val=\"11\"/><color rgb=\"FFFFFFFF\"/><name val=\"Times New Roman\"/></font>" +
            "</fonts>" +
            "<fills count=\"3\">" +
            "<fill><patternFill patternType=\"none\"/></fill>" +
            "<fill><patternFill patternType=\"gray125\"/></fill>" +
            "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FF1A2B4A\"/><bgColor indexed=\"64\"/></patternFill></fill>" +
            "</fills>" +
            "<borders count=\"1\"><border><left/><right/><top/><bottom/><diagonal/></border></borders>" +
            "<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>" +
            "<cellXfs count=\"3\">" +
            "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/>" +
            "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyAlignment=\"1\">" +
            "<alignment horizontal=\"right\" vertical=\"top\" readingOrder=\"2\" wrapText=\"0\"/>" +
            "</xf>" +
            "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"2\" borderId=\"0\" xfId=\"0\" applyFont=\"1\" applyFill=\"1\" applyAlignment=\"1\">" +
            "<alignment horizontal=\"right\" vertical=\"top\" readingOrder=\"2\" wrapText=\"0\"/>" +
            "</xf>" +
            "</cellXfs>" +
            "</styleSheet>"

        // === [Content_Types].xml ===
        val contentTypesXml = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n" +
            "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">" +
            "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>" +
            "<Default Extension=\"xml\" ContentType=\"application/xml\"/>" +
            "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>" +
            "<Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>" +
            "<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>" +
            "<Override PartName=\"/xl/sharedStrings.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sharedStrings+xml\"/>" +
            "</Types>"

        // === _rels/.rels ===
        val relsXml = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n" +
            "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
            "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>" +
            "</Relationships>"

        // === xl/_rels/workbook.xml.rels ===
        val workbookRelsXml = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n" +
            "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
            "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet1.xml\"/>" +
            "<Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/>" +
            "<Relationship Id=\"rId3\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/sharedStrings\" Target=\"sharedStrings.xml\"/>" +
            "</Relationships>"

        // === إنشاء ملف ZIP بصيغة xlsx ===
        val file = writeToFile(context, fileName) { f ->
            ZipOutputStream(FileOutputStream(f)).use { zip ->
                fun writeEntry(name: String, content: String) {
                    zip.putNextEntry(ZipEntry(name))
                    zip.write(content.toByteArray(Charsets.UTF_8))
                    zip.closeEntry()
                }
                writeEntry("[Content_Types].xml", contentTypesXml)
                writeEntry("_rels/.rels", relsXml)
                writeEntry("xl/workbook.xml", workbookXml)
                writeEntry("xl/_rels/workbook.xml.rels", workbookRelsXml)
                writeEntry("xl/styles.xml", stylesXml)
                writeEntry("xl/sharedStrings.xml", sharedStringsXml)
                writeEntry("xl/worksheets/sheet1.xml", sheetXml)
            }
        }
        return file
    }


    private fun colName(col: Int): String {
        var result = ""
        var c = col
        while (c >= 0) {
            result = ('A' + (c % 26)) + result
            c = c / 26 - 1
        }
        return result
    }

    /**
     * علامة RTL غير مرئية داخل النص نفسه، إضافةً إلى readingOrder=2 في نمط الخلية.
     * هذا يمنع Excel من اختيار اتجاه LTR تلقائيًا عند بدء الخلية برقم/رمز/نص لاتيني.
     */
    private fun forceRtlText(s: String): String = if (s.isBlank()) s else "\u200F$s"

    private fun escapeXml(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    fun writeText(context: Context, fileName: String, content: String): File {
        return writeToFile(context, fileName) { f -> f.writeText(content, Charsets.UTF_8) }
    }

    /**
     * @param name اسم الورقة (يظهر في تبويب الصفحة أسفل Excel)
     * @param headers رؤوس الأعمدة
     * @param rows صفوف البيانات
     */
    data class SheetData(
        val name: String,
        val headers: List<String>,
        val rows: List<List<String>>,
    )

    /**
     * تنقية اسم الورقة ليتوافق مع قيود Excel:
     * لا يتجاوز 31 حرفًا ولا يحتوي على الرموز الممنوعة ( \ / ? * [ ] : ).
     */
    private fun sanitizeSheetName(name: String): String {
        var s = name.replace(Regex("[\\\\/?*\\[\\]:]"), " ").trim()
        if (s.length > 31) s = s.substring(0, 31)
        return s.ifEmpty { "ورقة" }
    }

    /**
     * أنماط styles.xml المشتركة للنسخة الاحتياطية متعددة الأوراق.
     * يجب أن تبقى مطابقة لترقيم أنماط buildXlsx المنفردة:
     * 0 = افتراضي، 1 = خلايا بيانات بمحاذاة RTL، 2 = عناوين بخط أبيض وخلفية زرقاء.
     * كان الملف سابقًا يعلن cellXfs count=2 بينما تستخدم الخلايا s=2 للعناوين؛
     * هذا يجعل Excel يصلح الملف ويفتحه أحيانًا للقراءة فقط ويعكس/يفسد الألوان.
     */
    private val backupStylesXml: String =
        "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n" +
        "<styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">" +
        "<fonts count=\"2\">" +
        "<font><sz val=\"11\"/><name val=\"Times New Roman\"/></font>" +
        "<font><b/><sz val=\"11\"/><color rgb=\"FFFFFFFF\"/><name val=\"Times New Roman\"/></font>" +
        "</fonts>" +
        "<fills count=\"3\">" +
        "<fill><patternFill patternType=\"none\"/></fill>" +
        "<fill><patternFill patternType=\"gray125\"/></fill>" +
        "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FF1A2B4A\"/><bgColor indexed=\"64\"/></patternFill></fill>" +
        "</fills>" +
        "<borders count=\"1\"><border><left/><right/><top/><bottom/><diagonal/></border></borders>" +
        "<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>" +
        "<cellXfs count=\"3\">" +
        "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/>" +
        "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyAlignment=\"1\">" +
        "<alignment horizontal=\"right\" vertical=\"top\" readingOrder=\"2\" wrapText=\"0\"/>" +
        "</xf>" +
        "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"2\" borderId=\"0\" xfId=\"0\" applyFont=\"1\" applyFill=\"1\" applyAlignment=\"1\">" +
        "<alignment horizontal=\"right\" vertical=\"top\" readingOrder=\"2\" wrapText=\"0\"/>" +
        "</xf>" +
        "</cellXfs>" +
        "</styleSheet>"

    /**
     * بناء ملف Excel واحد (.xlsx) يحتوي على عدة أوراق (صفحات) مسماة بالعربية.
     * جميع الأوراق تشترك في جدول سلاسل واحد (Shared Strings) لتصغير حجم الملف.
     */
    fun buildMultiSheetXlsx(
        context: Context,
        fileName: String,
        sheets: List<SheetData>,
    ): File {
        // === جدول السلاسل المشتركة (مشترك بين كل الأوراق) ===
        val allStrings = mutableListOf<String>()
        val stringMap = mutableMapOf<String, Int>()
        fun addString(s: String): Int = stringMap.getOrPut(s) {
            val idx = allStrings.size
            allStrings.add(s)
            idx
        }
        sheets.forEach { sheet ->
            sheet.headers.forEach { addString(it) }
            sheet.rows.forEach { row -> row.forEach { cell -> addString(cell) } }
        }

        val sharedStringsXml = buildString {
            append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n")
            append("<sst xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"")
            append(" count=\"${allStrings.size}\" uniqueCount=\"${allStrings.size}\">")
            allStrings.forEach { s ->
                append("<si><t xml:space=\"preserve\">")
                append(escapeXml(forceRtlText(s)))
                append("</t></si>")
            }
            append("</sst>")
        }

        // === بناء XML لورقة واحدة ===
        fun buildSheetXml(sheet: SheetData): String = buildString {
            append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n")
            append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">")
            append("<sheetViews><sheetView rightToLeft=\"1\" workbookViewId=\"0\"/></sheetViews>")
            append("<cols>")
            val colCount = maxOf(sheet.headers.size, sheet.rows.maxOfOrNull { it.size } ?: 0)
            val rawLens = (0 until colCount).map { col ->
                val headerLen = sheet.headers.getOrNull(col)?.length ?: 0
                val maxDataLen = sheet.rows.maxOfOrNull { row -> row.getOrNull(col)?.length ?: 0 } ?: 0
                maxOf(headerLen, maxDataLen)
            }
            val minRawLen = rawLens.minOrNull() ?: 0
            val maxRawLen = rawLens.maxOrNull() ?: 0
            val minColWidth = 8.0
            val maxColWidth = 15.0
            val colWidths = rawLens.map { len ->
                val width = if (maxRawLen == minRawLen) {
                    (minColWidth + maxColWidth) / 2.0
                } else {
                    minColWidth + (len - minRawLen).toDouble() / (maxRawLen - minRawLen) * (maxColWidth - minColWidth)
                }
                String.format(Locale.US, "%.1f", width.coerceIn(minColWidth, maxColWidth))
            }
            colWidths.forEachIndexed { i, width ->
                append("<col min=\"${i + 1}\" max=\"${i + 1}\" width=\"$width\" customWidth=\"1\"/>")
            }
            append("</cols>")
            append("<sheetData>")
            // صف الترويسة (نمط غامق بخلفية زرقاء)
            append("<row r=\"1\">")
            sheet.headers.forEachIndexed { col, h ->
                val cellRef = colName(col) + "1"
                val idx = stringMap[h] ?: 0
                append("<c r=\"$cellRef\" t=\"s\" s=\"2\"><v>$idx</v></c>")
            }
            append("</row>")
            // صفوف البيانات — s="0" يطبّق محاذاة RTL
            sheet.rows.forEachIndexed { rowIdx, row ->
                val r = rowIdx + 2
                append("<row r=\"$r\">")
                row.forEachIndexed { col, cell ->
                    val cellRef = colName(col) + r
                    val idx = stringMap[cell] ?: 0
                    append("<c r=\"$cellRef\" t=\"s\" s=\"1\"><v>$idx</v></c>")
                }
                append("</row>")
            }
            append("</sheetData>")
            append("</worksheet>")
        }

        // === workbook.xml — يسرد كل الأوراق ===
        val workbookXml = buildString {
            append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n")
            append("<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" ")
            append("xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">")
            append("<bookViews><workbookView rightToLeft=\"1\"/></bookViews>")
            append("<sheets>")
            sheets.forEachIndexed { i, sheet ->
                val sheetId = i + 1
                append("<sheet name=\"${escapeXml(sanitizeSheetName(sheet.name))}\" sheetId=\"$sheetId\" r:id=\"rId$sheetId\"/>")
            }
            append("</sheets>")
            append("</workbook>")
        }

        // === workbook.xml.rels — يربط الأوراق والأنماط والسلاسل المشتركة ===
        val workbookRelsXml = buildString {
            append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n")
            append("<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">")
            sheets.forEachIndexed { i, _ ->
                val id = i + 1
                append("<Relationship Id=\"rId$id\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet$id.xml\"/>")
            }
            val stylesId = sheets.size + 1
            val sharedId = sheets.size + 2
            append("<Relationship Id=\"rId$stylesId\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/>")
            append("<Relationship Id=\"rId$sharedId\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/sharedStrings\" Target=\"sharedStrings.xml\"/>")
            append("</Relationships>")
        }

        // === [Content_Types].xml — Override لكل ورقة ===
        val contentTypesXml = buildString {
            append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n")
            append("<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">")
            append("<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>")
            append("<Default Extension=\"xml\" ContentType=\"application/xml\"/>")
            append("<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>")
            sheets.forEachIndexed { i, _ ->
                val id = i + 1
                append("<Override PartName=\"/xl/worksheets/sheet$id.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>")
            }
            append("<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>")
            append("<Override PartName=\"/xl/sharedStrings.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sharedStrings+xml\"/>")
            append("</Types>")
        }

        val relsXml = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n" +
            "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
            "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>" +
            "</Relationships>"

        return writeToFile(context, fileName) { f ->
            ZipOutputStream(FileOutputStream(f)).use { zip ->
                fun writeEntry(name: String, content: String) {
                    zip.putNextEntry(ZipEntry(name))
                    zip.write(content.toByteArray(Charsets.UTF_8))
                    zip.closeEntry()
                }
                writeEntry("[Content_Types].xml", contentTypesXml)
                writeEntry("_rels/.rels", relsXml)
                writeEntry("xl/workbook.xml", workbookXml)
                writeEntry("xl/_rels/workbook.xml.rels", workbookRelsXml)
                writeEntry("xl/styles.xml", backupStylesXml)
                writeEntry("xl/sharedStrings.xml", sharedStringsXml)
                sheets.forEachIndexed { i, sheet ->
                    writeEntry("xl/worksheets/sheet${i + 1}.xml", buildSheetXml(sheet))
                }
            }
        }
    }

    /**
     * بناء نسخة احتياطية كاملة بصيغة Excel في ملف واحد (.xlsx).
     * الملف يحتوي على عدة صفحات (أوراق) مسماة بالعربية — صفحة لكل نوع بيانات
     * (الموكلين، القضايا، الجلسات، الأحكام، التنفيذ، التنبيهات، الأعمال الإدارية،
     * ومحفوظات الخدمات الأونلاين)، بدلاً من عدة ملفات منفصلة داخل ملف مضغوط.
     */
    fun buildExcelBackup(
        context: Context,
        fileName: String,
        clients: List<com.josephlawyer.app.core.data.Client>,
        cases: List<com.josephlawyer.app.core.data.CaseEntity>,
        sessions: List<com.josephlawyer.app.core.data.Session>,
        judgments: List<com.josephlawyer.app.core.data.Judgment>,
        executions: List<com.josephlawyer.app.core.data.Execution>,
        alerts: List<com.josephlawyer.app.core.data.Alert>,
        adminTasks: List<com.josephlawyer.app.core.data.AdminTask>,
        savedLawyers: List<SavedLawyer>,
        savedCassations: List<SavedCassation>,
        savedNotices: List<SavedNotice>,
        savedAdenCassations: List<SavedAdenCassation>,
        savedJudicialRules: List<SavedJudicialRule>,
        savedLawArticles: List<SavedLawArticle>,
        officeFiles: List<com.josephlawyer.app.core.data.OfficeFile> = emptyList(),
        savedDateTools: List<com.josephlawyer.app.core.data.SavedDateToolItem> = emptyList(),
        zakatHistory: List<com.josephlawyer.app.tools.zakat.data.ZakatHistoryEntry> = emptyList(),
        savedAlraayaArticles: List<com.josephlawyer.app.library.alraaya.data.SavedAlraayaArticleEntity> = emptyList(),
        notes: List<com.josephlawyer.app.office.notes.data.model.Note> = emptyList(),
    ): File {
        val clientMap = clients.associate { it.id to it.name }
        val caseMap = cases.associate { it.id to (if (it.caseYear.isNotBlank()) "${it.caseNumber}/${it.caseYear}" else it.caseNumber) + " - " + it.title }
        val caseClientMap = cases.associate { it.id to (clientMap[it.clientId] ?: "بدون موكل") }
        val caseCourtMap = cases.associate { it.id to it.court }

        val sheets = listOf(
            SheetData(
                "الموكلين",
                listOf("المعرف", "الاسم الكامل", "نوع الموكل", "رقم الهاتف", "المهنة / العمل", "الموطن", "البريد الإلكتروني", "الملاحظات", "تاريخ الإضافة"),
                clients.map { c ->
                    listOf(c.id.toString(), c.name, c.type, c.phone, c.nationalId, c.address, c.email, c.notes, formatDateTime(c.createdAt))
                },
            ),
            SheetData(
                "القضايا",
                listOf("المعرف", "رقم القضية", "لسنة", "موضوع القضية", "الموكل", "نوع القضية", "تصنيف القضية الجنائية", "صفة الموكل", "الحالة", "المحكمة", "اسم القاضي", "الخصم", "الأتعاب", "المدفوع", "المتبقي", "التفاصيل", "تاريخ التسجيل"),
                cases.map { c ->
                    listOf(
                        c.id.toString(), c.caseNumber, c.caseYear, c.title, clientMap[c.clientId] ?: "بدون موكل",
                        c.caseType, c.criminalType, c.capacity, c.status, c.court, c.judgeName, c.opponent,
                        formatNumClean(c.fees), formatNumClean(c.paid), formatNumClean(c.fees - c.paid), c.description, formatDateTime(c.createdAt),
                    )
                },
            ),
            SheetData(
                "الجلسات",
                listOf("المعرف", "رقم وموضوع القضية", "الموكل", "تاريخ الجلسة", "الغرض من الجلسة", "المحكمة", "اسم القاضي", "القرار", "الجلسة القادمة (تنبيه)", "تمت الجلسة", "ملاحظات"),
                sessions.map { s ->
                    listOf(
                        s.id.toString(), caseMap[s.caseId] ?: "—", caseClientMap[s.caseId] ?: "—",
                        formatDateTime(s.date), s.purpose, s.court.ifBlank { caseCourtMap[s.caseId].orEmpty() }, s.judgeName, s.decision,
                        if (s.nextDate > 0L) formatDateTime(s.nextDate) else "", if (s.done) "نعم" else "لا", s.notes,
                    )
                },
            ),
            SheetData(
                "الأحكام",
                listOf("المعرف", "رقم وموضوع القضية", "الموكل", "رقم الحكم", "لسنة", "تاريخ الحكم", "المحكمة", "اسم القاضي", "نص الحكم", "الحكم لصالح الموكل", "قابل للاستئناف", "آخر موعد للاستئناف", "ملاحظات"),
                judgments.map { j ->
                    listOf(
                        j.id.toString(), caseMap[j.caseId] ?: "—", caseClientMap[j.caseId] ?: "—",
                        j.judgmentNumber, j.judgmentYear, formatDateTime(j.date), j.court, j.judgeName, j.summary,
                        if (j.inFavor) "نعم" else "لا", if (j.appealable) "نعم" else "لا",
                        if (j.appealDeadline > 0L) formatDateTime(j.appealDeadline) else "", j.notes,
                    )
                },
            ),
            SheetData(
                "التنفيذ",
                listOf("المعرف", "رقم وموضوع القضية", "الموكل", "رقم القضية التنفيذية", "لسنة", "تاريخ التنفيذ", "المبلغ المطلوب", "المحصل", "المتبقي", "الحالة", "ملاحظات"),
                executions.map { e ->
                    listOf(
                        e.id.toString(), caseMap[e.caseId] ?: "—", caseClientMap[e.caseId] ?: "—",
                        e.fileNumber, e.fileYear, formatDateTime(e.date), formatNumClean(e.amount), formatNumClean(e.collected),
                        formatNumClean(e.amount - e.collected), e.status, e.notes,
                    )
                },
            ),
            SheetData(
                "التنبيهات",
                listOf("المعرف", "العنوان", "الوصف", "التاريخ", "رقم وموضوع القضية", "النوع", "منجز"),
                alerts.map { a ->
                    listOf(a.id.toString(), a.title, a.description, formatDateTime(a.date), a.caseId?.let { caseMap[it] } ?: "—", a.type, if (a.done) "نعم" else "لا")
                },
            ),
            SheetData(
                "الأعمال الإدارية",
                listOf("المعرف", "عنوان المهمة", "الوصف", "تاريخ الاستحقاق", "الأولوية", "التصنيف", "القضية المرتبطة", "منجزة", "تاريخ الإضافة"),
                adminTasks.map { t ->
                    listOf(
                        t.id.toString(), t.title, t.description, if (t.dueDate > 0L) formatDateTime(t.dueDate) else "",
                        t.priority, t.category, t.caseId?.let { caseMap[it] } ?: "—", if (t.done) "نعم" else "لا", formatDateTime(t.createdAt),
                    )
                },
            ),
            SheetData(
                "محفوظات المحامين",
                listOf("المعرف", "رقم القيد", "الاسم", "الدرجة", "الفرع", "موبايل", "موبايل آخر", "يو", "سبأفون", "واي", "المكتب", "المنزل", "فاكس", "العنوان", "البريد الإلكتروني", "ملاحظة", "تاريخ الحفظ"),
                savedLawyers.map { l ->
                    listOf(
                        l.id.toString(), l.registryNo, l.name, l.degree, l.branch, l.mobile, l.mobile2, l.yo,
                        l.sabafon, l.why, l.office, l.home, l.fax, l.address, l.email, l.note, formatDateTime(l.savedAt),
                    )
                },
            ),
            SheetData(
                "محفوظات النقض صنعاء",
                listOf("المعرف", "رقم SMS", "الطاعن", "المطعون ضده", "نوع القضية", "تاريخ الورود", "الحالة", "التصنيف", "ملاحظة", "تاريخ الحفظ"),
                savedCassations.map { c ->
                    listOf(
                        c.id.toString(), c.smsCode, c.appellant, c.respondent, c.caseType, c.receivedDate,
                        c.status, c.statusLabel, c.note, formatDateTime(c.savedAt),
                    )
                },
            ),
            SheetData(
                "محفوظات البلاغات",
                listOf("المعرف", "رقم البلاغ", "رقم القرار", "الاسم", "التاريخ", "القرار", "ملاحظة", "تاريخ الحفظ"),
                savedNotices.map { n ->
                    listOf(n.id.toString(), n.reportNo, n.decisionNo, n.name, n.date, n.decision, n.note, formatDateTime(n.savedAt))
                },
            ),
            SheetData(
                "محفوظات النقض عدن",
                listOf("المعرف", "المعرف البعيد", "رقم القضية", "نوع القضية", "تاريخ الورود م", "تاريخ الورود هـ", "جهة الورود", "الطاعن", "المطعون ضده", "تاريخ الصدور م", "تاريخ الصدور هـ", "أرسلت إلى", "الحالة", "ملاحظة", "تاريخ الحفظ"),
                savedAdenCassations.map { c ->
                    listOf(
                        c.id.toString(), c.remoteId.toString(), c.issueNumber, c.issueType, c.arrivalDateM,
                        c.arrivalDateH, c.arrivalSide, c.appellantName, c.againstAppellantName,
                        c.releaseDateM, c.releaseDateH, c.sentTo, c.statusLabel, c.note, formatDateTime(c.savedAt),
                    )
                },
            ),
            SheetData(
                "محفوظات القواعد القضائية",
                listOf("المعرف", "التسلسل", "نوع القاعدة ورقمها", "العدد", "رقم الصفحة", "رقم الطعن", "موجز القاعدة", "موضوع القاعدة", "ملاحظة", "تاريخ الحفظ"),
                savedJudicialRules.map { r ->
                    listOf(
                        r.id.toString(), r.serial, r.typeNumber, r.issue, r.page, r.appeal,
                        r.summary, r.subject, r.note, formatDateTime(r.savedAt),
                    )
                },
            ),
            SheetData(
                "محفوظات مواد القوانين",
                listOf("المعرف", "التسلسل", "القانون", "المادة", "الكتاب", "القسم", "الباب", "الفصل", "الفرع/العنوان", "النص", "ملاحظة", "تاريخ الحفظ"),
                savedLawArticles.map { a ->
                    listOf(
                        a.id.toString(), a.serial, a.law, a.articleLabel, a.book, a.section,
                        a.chapter, a.part, a.subheading.ifBlank { a.amendment }, a.body, a.note, formatDateTime(a.savedAt),
                    )
                },
            ),
        ) + buildList {
            // تبويب الملفات (ملفات المكتب)
            if (officeFiles.isNotEmpty()) {
                add(
                    SheetData(
                        "ملفات المكتب",
                        listOf("رقم الملف", "الموضوع", "رقم القضية", "لسنة", "نوع القضية", "المحكمة", "اسم الموكل", "هاتف الموكل", "صفة الموكل", "الخصم", "اللون", "التفاصيل", "تاريخ الإضافة"),
                        officeFiles.map { f ->
                            listOf(
                                f.fileNumber, f.title, f.caseNumber, f.caseYear, f.caseType, f.court,
                                f.clientName, f.clientPhone, f.capacity, f.opponent, f.color, f.details,
                                formatDateTime(f.createdAt),
                            )
                        },
                    )
                )
            }
            // محفوظات أدوات هامة (محول التاريخ وحساب المدة وحساب المواريث)
            if (savedDateTools.isNotEmpty()) {
                val converterItems = savedDateTools.filter { it.kind == "converter" }
                val durationItems = savedDateTools.filter { it.kind == "duration" }
                val mirathItems = savedDateTools.filter { it.kind == "mirath" }
                if (converterItems.isNotEmpty()) {
                    add(
                        SheetData(
                            "محفوظات محول التاريخ",
                            listOf("المعرف", "العنوان", "المحتوى", "ملاحظة", "تاريخ الحفظ"),
                            converterItems.map { item ->
                                listOf(item.id.toString(), item.title, item.body, item.note, formatDateTime(item.savedAt))
                            },
                        )
                    )
                }
                if (durationItems.isNotEmpty()) {
                    add(
                        SheetData(
                            "محفوظات حساب المدة",
                            listOf("المعرف", "العنوان", "المحتوى", "ملاحظة", "تاريخ الحفظ"),
                            durationItems.map { item ->
                                listOf(item.id.toString(), item.title, item.body, item.note, formatDateTime(item.savedAt))
                            },
                        )
                    )
                }
                if (mirathItems.isNotEmpty()) {
                    add(
                        SheetData(
                            "محفوظات حساب المواريث",
                            listOf("المعرف", "العنوان", "المحتوى", "ملاحظة", "تاريخ الحفظ"),
                            mirathItems.map { item ->
                                listOf(item.id.toString(), item.title, item.body, item.note, formatDateTime(item.savedAt))
                            },
                        )
                    )
                }
            }
            // محفوظات حساب الزكاة
            if (zakatHistory.isNotEmpty()) {
                add(
                    SheetData(
                        "محفوظات حساب الزكاة",
                        listOf("المعرف", "العنوان", "التفاصيل", "نص الزكاة", "تاريخ الحفظ"),
                        zakatHistory.map { item ->
                            listOf(item.id, item.title, item.details, item.zakatText, formatDateTime(item.timestamp))
                        },
                    )
                )
            }
            // محفوظات موسوعة الراية
            if (savedAlraayaArticles.isNotEmpty()) {
                add(
                    SheetData(
                        "محفوظات موسوعة الراية",
                        listOf("المفتاح", "القانون", "رقم المادة", "نص المادة", "ملاحظة", "تاريخ الحفظ"),
                        savedAlraayaArticles.map { a ->
                            listOf(a.key, a.lawName, a.articleNumber, a.articleText, a.note, formatDateTime(a.savedAt))
                        },
                    )
                )
            }
            if (notes.isNotEmpty()) {
                add(
                    SheetData(
                        "الملاحظات",
                        listOf("المعرف", "العنوان", "المحتوى", "التصنيف", "مثبتة", "منجزة", "تاريخ الإنشاء", "تاريخ التحديث"),
                        notes.map { n ->
                            listOf(
                                n.id.toString(), n.title, n.content, n.category,
                                if (n.isPinned) "نعم" else "لا",
                                if (n.isCompleted) "نعم" else "لا",
                                formatDateTime(n.createdAt), formatDateTime(n.updatedAt),
                            )
                        },
                    )
                )
            }
        }
        return buildMultiSheetXlsx(context, fileName, sheets)
    }

    private fun escape(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
}
