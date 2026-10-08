package com.josephlawyer.app.core.util

/**
 * ===================== واجهة التصدير الموحّدة =====================
 *
 * كان هذا الملف يتجاوز 1000 سطر ويجمع الخطوط والشعار ولفّ النص وبناء تقرير PDF
 * ودمج المرفقات وتصدير Excel معًا. قُسّم إلى ملفات متخصصة داخل الحزمة نفسها،
 * وبقي [Exporter] واجهةً عامة بنفس الأسماء والتواقيع بالضبط فلا يتغيّر أي مستدعٍ:
 *   • PdfFonts.kt            — خطوط التقارير وذاكرتها المؤقتة.
 *   • PdfLogo.kt             — شعار الترويسة ورسمه عالي الجودة.
 *   • PdfTextWrap.kt         — لفّ النص العربي على أسطر.
 *   • PdfReportBuilder.kt    — بناء تقرير PDF كاملًا.
 *   • PdfAttachmentMerger.kt — دمج التقرير مع مرفقات القضية.
 *   • ExportFiles.kt         — ملفات التصدير المؤقتة في cacheDir.
 *   • ExcelExporter.kt       — بناء ملفات XLSX (كان مفصولًا مسبقًا).
 */

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.content.FileProvider
import com.josephlawyer.app.R
import java.io.File
import com.josephlawyer.app.online.data.SavedAdenCassation
import com.josephlawyer.app.online.data.SavedCassation
import com.josephlawyer.app.online.data.SavedJudicialRule
import com.josephlawyer.app.online.data.SavedLawArticle
import com.josephlawyer.app.online.data.SavedLawyer
import com.josephlawyer.app.online.data.SavedNotice

object Exporter {

    /**
     * نشر ملف التصدير المؤقت (من cacheDir) إلى المجلد العام Download/Lawyer/exports
     * ثم فتحه/مشاركته للمستخدم.
     *
     * آلية العمل:
     * 1. تُنسخ محتويات الملف المؤقت إلى المجلد العام Download/Lawyer/exports عبر
     *    FileManager.writeExportFile، التي تُنشئ المجلد تلقائيًا إن لم يكن موجودًا
     *    (بدون أي إذن وصول شامل للملفات).
     * 2. عند النجاح: يُفتح الملف المنشور من مكانه العام الجديد.
     * 3. عند الفشل (نادرًا): يُفتح الملف المؤقت من cacheDir كخطة بديلة عبر
     *    FileProvider، لمنع انهيار التطبيق أو ضياع نتيجة التصدير على المستخدم.
     */
    fun share(context: Context, file: File, mime: String) {
        try {
            // إصلاح 18: إذن التخزين (أندرويد 9 وأقل) يُطلب وقت التصدير فقط مع توضيح السبب؛
            // التصدير الحالي يكتمل عبر الملف المؤقت، ويُحفظ في التنزيلات في المرات التالية.
            if (android.os.Build.VERSION.SDK_INT <= android.os.Build.VERSION_CODES.P &&
                androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
                android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                (context as? android.app.Activity)?.let { activity ->
                    Toast.makeText(context, context.getString(R.string.permission_storage_rationale), Toast.LENGTH_LONG).show()
                    androidx.core.app.ActivityCompat.requestPermissions(activity, arrayOf(android.Manifest.permission.WRITE_EXTERNAL_STORAGE), 1002)
                }
            }
            val publishedUri = FileManager.writeExportFile(context, file.name, mime) { out ->
                file.inputStream().use { it.copyTo(out) }
            }

            val uri = publishedUri ?: FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            // إصلاح 10: رسالة فشل أوضح تشرح سبب عدم الحفظ في مجلد التنزيلات (إذن/تخزين/مساحة/MediaStore)
            val message = if (publishedUri != null) {
                context.getString(R.string.pdf_saved_in_folder)
            } else {
                context.getString(R.string.export_saved_temp_only, FileManager.lastWriteFailureMessage(context))
            }
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            context.startActivity(Intent.createChooser(intent, context.getString(R.string.pdf_share_chooser)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            Toast.makeText(context, context.getString(R.string.pdf_open_failed), Toast.LENGTH_LONG).show()
        }
    }

    /**
     * بناء تقرير PDF بتصميم احترافي جميل مع أيقونة التطبيق.
     * المنطق الكامل في [PdfReportBuilder] بعد تجزئة الملف.
     */
    fun buildPdf(
        context: Context,
        fileName: String,
        title: String,
        sections: List<Pair<String, List<String>>>,
        lawyerName: String = "",
        lawyerPhone: String = "",
    ): File {
        val named = if (fileName.matches(Regex("""^\d{4}-\d{2}-\d{2}م .*"""))) fileName
        else datedExportFileName(fileName.removeSuffix(".pdf"), "pdf")
        return PdfReportBuilder.build(context, named, title, sections, lawyerName, lawyerPhone)
    }

    /**
     * يدمج ملف تقرير PDF (المُنشأ عبر buildPdf) مع مرفقات القضية التي بصيغة PDF أو
     * صور في ملف PDF واحد. تُتجاهل المرفقات من أي نوع آخر (Word/Excel/صوت...).
     *
     * الترتيب: صفحات التقرير أولًا، ثم المرفقات بالترتيب المعطى، كل صورة أو صفحة PDF
     * في صفحة A4 مستقلة مع ترويسة صغيرة تحمل اسم المرفق. يُعاد ملف PDF مدمج جديد.
     * المنطق الكامل في [PdfAttachmentMerger] بعد تجزئة الملف.
     *
     * @param reportFile ملف تقرير القضية الأساسي (يُقرأ ثم يُدمج).
     * @param attachments قائمة (اسم، رابط، نوع) للمرفقات.
     * @param mergedFileName اسم الملف المدمج الناتج.
     */
    fun mergeReportWithAttachments(
        context: Context,
        reportFile: File,
        attachments: List<Triple<String, String, String>>,
        mergedFileName: String,
    ): File = PdfAttachmentMerger.merge(context, reportFile, attachments, mergedFileName)

    fun writeText(context: Context, fileName: String, content: String): File {
        return ExportFiles.writeToFile(context, fileName) { f -> f.writeText(content, Charsets.UTF_8) }
    }

    fun buildXlsx(
        context: Context,
        fileName: String,
        sheetName: String,
        headers: List<String>,
        rows: List<List<String>>,
    ): File = ExcelExporter.buildXlsx(context, fileName, sheetName, headers, rows)

    data class SheetData(
        val name: String,
        val headers: List<String>,
        val rows: List<List<String>>,
    )

    fun buildMultiSheetXlsx(
        context: Context,
        fileName: String,
        sheets: List<SheetData>,
    ): File = ExcelExporter.buildMultiSheetXlsx(
        context,
        fileName,
        sheets.map { ExcelExporter.SheetData(it.name, it.headers, it.rows) },
    )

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
    ): File = ExcelExporter.buildExcelBackup(
        context, fileName, clients, cases, sessions, judgments, executions, alerts, adminTasks,
        savedLawyers, savedCassations, savedNotices, savedAdenCassations, savedJudicialRules,
        savedLawArticles, officeFiles, savedDateTools, zakatHistory, savedAlraayaArticles, notes,
    )
}
