package com.josephlawyer.app.core.util

import android.content.Context
import java.io.File

/**
 * ===================== تجزئة Exporter =====================
 * ملفات التصدير المؤقتة داخل cacheDir/exports. تُنشر لاحقًا إلى المجلد العام
 * Download/Lawyer/exports عبر [FileManager.writeExportFile] عند استدعاء
 * [Exporter.share]. منقول حرفيًا من [Exporter] بلا أي تغيير في السلوك.
 */
internal object ExportFiles {
    /**
     * إنشاء ملف تصدير مؤقت داخل مساحة التخزين الخاصة بالتطبيق (cacheDir).
     * هذه المساحة متاحة دائمًا للكتابة دون أي إذن. الملف النهائي يُنشر بعد ذلك
     * إلى المجلد العام Download/Lawyer/exports عبر FileManager.writeExportFile
     * (تُستدعى من share()) بمجرد الانتهاء من بنائه.
     */
    fun exportFile(context: Context, name: String): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        return File(dir, name)
    }

    /**
     * كتابة محتوى إلى ملف تصدير مؤقت داخل مساحة التخزين الخاصة بالتطبيق (cacheDir).
     * الملف يُنشر لاحقًا إلى المجلد العام Download/Lawyer/exports عند استدعاء share().
     */
    fun writeToFile(context: Context, fileName: String, writeAction: (File) -> Unit): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, fileName)
        writeAction(file)
        return file
    }
}
