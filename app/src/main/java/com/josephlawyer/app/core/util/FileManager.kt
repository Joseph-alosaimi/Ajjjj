/**
 * FileManager - مدير الملفات
 *
 * يدير عمليتين منفصلتين:
 *
 * 1) المرفقات (Attachments):
 *    لا يتم نسخ ملف المرفق إلى أي مكان على الإطلاق. يُحتفظ فقط برابط (Uri) الملف
 *    الأصلي الذي اختاره المستخدم (عبر منتقي الملفات النظامي SAF)، مع طلب صلاحية
 *    قراءة دائمة (Persistable URI Permission) لهذا الرابط بحيث يبقى صالحًا للفتح
 *    لاحقًا حتى بعد إغلاق التطبيق أو إعادة تشغيل الجهاز. هذا النمط لا يتطلب أي إذن
 *    تخزين إطلاقًا (لا MANAGE_EXTERNAL_STORAGE ولا WRITE/READ_EXTERNAL_STORAGE).
 *
 * 2) الملفات المصدّرة (Exports - PDF/Excel/نص):
 *    تُحفظ في المجلد العام: Download/Lawyer/exports
 *    - أندرويد 10 (API 29) فأحدث: تُكتب عبر MediaStore (مجموعة التنزيلات العامة)
 *      التي تنشئ المسار النسبي المطلوب تلقائيًا إن لم يكن موجودًا، دون أي إذن خاص
 *      (لا MANAGE_EXTERNAL_STORAGE ولا READ/WRITE_EXTERNAL_STORAGE).
 *    - أندرويد 9 (API 28) فأقل: تُكتب مباشرة بواسطة File API إلى المجلد العام
 *      Download/Lawyer/exports مع إنشاء المجلد تلقائيًا إن لم يكن موجودًا،
 *      ويتطلب إذن WRITE_EXTERNAL_STORAGE العادي (يُطلب تلقائيًا عند بدء التطبيق
 *      على هذه الإصدارات القديمة فقط).
 *
 * في كل الحالتين لا حاجة أبدًا لإذن "الوصول لجميع الملفات" (All Files Access).
 */
package com.josephlawyer.app.core.util

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.widget.Toast
import com.josephlawyer.app.R
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import com.josephlawyer.app.core.data.Attachment

object FileManager {

    /** المسار النسبي العام لمجلد التصدير (يُستخدم مع MediaStore على أندرويد 10 فأحدث) */
    private const val RELATIVE_EXPORTS_DIR = "Download/Lawyer/exports/"

    /** المسار الفرعي لمجلد التصدير أسفل مجلد التنزيلات العام (للإصدارات الأقدم من أندرويد 10) */
    private const val LEGACY_EXPORTS_SUBPATH = "Lawyer/exports"

    /**
     * المسار الفرعي لمجلد التصدير داخل مساحة التطبيق الخاصة على التخزين الخارجي،
     * ويُستخدم كملاذ أخير فقط إذا تعذّرت الكتابة في المجلد العام. اسمه مطابق لبنية
     * المجلد العام (Lawyer/exports) حتى تبقى كل ملفات PDF المصدَّرة في مجلد exports.
     */
    private const val APP_EXTERNAL_EXPORTS_SUBPATH = "Lawyer/exports"

    /**
     * === إصلاح: مجلد النسخة الاحتياطية التلقائية ===
     * النسخ اليومية تُحفظ الآن في Download/Lawyer/Backup (كانت تُكتب مباشرة في
     * Download/Lawyer فتختلط مع بقية مجلدات التطبيق). المجلد يُنشأ تلقائيًا إن لم يكن
     * موجودًا: عبر RELATIVE_PATH في MediaStore (أندرويد 10+)، وعبر mkdirs() فيما دونه.
     */
    private const val RELATIVE_BACKUPS_DIR = "Download/Lawyer/Backup/"
    private const val LEGACY_BACKUPS_SUBPATH = "Lawyer/Backup"

    /** مجلد نسخ المرفقات العام (Download/Lawyer/Attachments) — بلا أي إذن عبر MediaStore. */
    private const val RELATIVE_ATTACHMENTS_DIR = "Download/Lawyer/Attachments/"
    private const val LEGACY_ATTACHMENTS_SUBPATH = "Lawyer/Attachments"

    // ==================================================================
    // ===================== المرفقات (بدون نسخ) =======================
    // ==================================================================

    /**
     * طلب صلاحية قراءة دائمة لرابط ملف مرفق تم اختياره عبر منتقي الملفات (SAF)،
     * بحيث يبقى صالحًا للوصول إليه لاحقًا (بعد إغلاق التطبيق أو إعادة التشغيل)
     * دون الحاجة لنسخ الملف الأصلي إلى أي مكان.
     */
    fun takePersistableAccess(context: Context, uri: Uri) {
        try {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: Exception) {
            // بعض مزوّدي المحتوى لا يدعمون الصلاحية الدائمة؛ يبقى الرابط صالحًا خلال الجلسة الحالية على الأقل
        }
    }

    /** تحرير صلاحية القراءة الدائمة لرابط مرفق عند حذفه (لا يحذف الملف الأصلي، فقط يُنهي وصول التطبيق إليه) */
    fun releasePersistableAccess(context: Context, uri: String) {
        try {
            if (uri.startsWith("content://")) {
                context.contentResolver.releasePersistableUriPermission(Uri.parse(uri), Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } catch (_: Exception) {
        }
    }

    /** الحصول على اسم الملف المعروض من رابطه (يُستخدم عند إضافة مرفق جديد) */
    fun getFileName(context: Context, uri: Uri): String {
        var name = "مرفق"
        try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIndex >= 0) {
                        cursor.getString(nameIndex)?.let { name = it }
                    }
                }
            }
        } catch (_: Exception) {
        }
        return name
    }

    /**
     * فتح تيار قراءة (InputStream) لمرفق من رابطه، سواء كان رابط محتوى (content://)
     * أو مسارًا مطلقًا قديمًا. تُستخدم لقراءة بايتات المرفق عند دمجه في تقرير PDF.
     * تُعيد null إذا تعذّر الوصول (ملف محذوف/منقول أو صلاحية مفقودة).
     */
    fun openAttachmentStream(context: Context, uri: String): java.io.InputStream? {
        return try {
            if (uri.startsWith("/") || uri.startsWith("file://")) {
                val path = if (uri.startsWith("file://")) uri.removePrefix("file://") else uri
                val file = File(path)
                if (file.exists()) file.inputStream() else null
            } else {
                context.contentResolver.openInputStream(Uri.parse(uri))
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * مجلد المرفقات المُستعادة داخل التخزين الخاص للتطبيق.
     * المرفقات في النسخة الاحتياطية تُضمَّن كبايتات وتُكتب هنا عند الاستعادة، فتبقى
     * قابلة للفتح دائمًا حتى بعد مسح البيانات أو النقل لجهاز آخر (لا تعتمد على
     * صلاحيات content:// المؤقتة التي تُفقد بعد المسح).
     */
    fun restoredAttachmentsDir(context: Context): File =
        File(context.filesDir, "restored_attachments").apply { mkdirs() }

    private fun safeAttachmentName(fileName: String): String =
        fileName.replace(Regex("[\\\\/:*?\"<>|]"), "_").ifBlank { "attachment" }

    private fun uniqueTarget(dir: File, fileName: String): File {
        val safeName = safeAttachmentName(fileName)
        var target = File(dir, safeName)
        if (target.exists()) {
            val dot = safeName.lastIndexOf('.')
            val base = if (dot > 0) safeName.substring(0, dot) else safeName
            val ext = if (dot > 0) safeName.substring(dot) else ""
            target = File(dir, "${base}_${System.nanoTime()}$ext")
        }
        return target
    }

    /** نسخ تيار بحجم محدود دون تحميله كاملًا في الذاكرة. */
    private fun copyLimited(input: InputStream, output: OutputStream, maxBytes: Long): Long {
        val buffer = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            if (total > maxBytes) throw IllegalArgumentException("Attachment exceeds allowed size")
            output.write(buffer, 0, count)
        }
        return total
    }

    /** مجلد مؤقت خاص بمحاولة استعادة واحدة؛ يُحذف كاملًا في finally. */
    fun createRestoreStagingDir(context: Context): File {
        val parent = File(context.cacheDir, "restore_staging").apply { mkdirs() }
        // تنظيف محاولات قديمة انقطعت بسبب قتل العملية قبل تنفيذ finally.
        parent.listFiles()?.forEach { it.deleteRecursively() }
        return File(parent, "${System.currentTimeMillis()}_${System.nanoTime()}")
            .apply { if (!mkdirs() && !exists()) error("Unable to create restore staging directory") }
    }

    /** يكتب مدخل ZIP الحالي إلى مجلد الاستعادة المؤقت بذاكرة ثابتة وحد أقصى للحجم. */
    fun writeStagedAttachment(
        stagingDir: File,
        fileName: String,
        input: InputStream,
        maxBytes: Long,
    ): File? {
        val target = uniqueTarget(stagingDir, fileName)
        return try {
            FileOutputStream(target).use { output -> copyLimited(input, output, maxBytes) }
            target
        } catch (_: Exception) {
            target.delete()
            null
        }
    }

    /** نقل ملف تم التحقق منه من staging إلى التخزين الدائم للمرفقات المستعادة. */
    fun promoteStagedAttachment(context: Context, staged: File, fileName: String): String? {
        if (!staged.exists() || !staged.isFile) return null
        val target = uniqueTarget(restoredAttachmentsDir(context), fileName)
        return try {
            if (!staged.renameTo(target)) {
                staged.inputStream().use { input ->
                    FileOutputStream(target).use { output -> input.copyTo(output, 64 * 1024) }
                }
                staged.delete()
            }
            target.absolutePath
        } catch (_: Exception) {
            target.delete()
            null
        }
    }

    /** كتابة مرفق مستعاد من تيار مباشرةً دون ByteArray وسيط. */
    fun writeRestoredAttachmentFromStream(
        context: Context,
        fileName: String,
        input: InputStream,
        maxBytes: Long,
    ): String? {
        val target = uniqueTarget(restoredAttachmentsDir(context), fileName)
        return try {
            FileOutputStream(target).use { output -> copyLimited(input, output, maxBytes) }
            target.absolutePath
        } catch (_: Exception) {
            target.delete()
            null
        }
    }

    /** توافق مع النسخ JSON القديمة التي تحمل المحتوى كـBase64. */
    fun writeRestoredAttachment(context: Context, fileName: String, bytes: ByteArray): String? =
        bytes.inputStream().use { input ->
            writeRestoredAttachmentFromStream(context, fileName, input, bytes.size.toLong())
        }

    fun deletePrivateAttachmentPath(context: Context, path: String): Boolean = runCatching {
        val file = File(path.removePrefix("file://")).canonicalFile
        val root = restoredAttachmentsDir(context).canonicalFile
        val insideRoot = file.path.startsWith(root.path + File.separator)
        insideRoot && (!file.exists() || file.delete())
    }.getOrDefault(false)

    /** حذف أي ملف مستعاد خاص لا يشير إليه سجل مرفق حالي (تنظيف بعد انقطاع العملية). */
    fun cleanupOrphanedRestoredAttachments(context: Context, referencedPaths: Set<String>) {
        val referenced = referencedPaths.mapNotNull { path ->
            runCatching { File(path.removePrefix("file://")).canonicalPath }.getOrNull()
        }.toSet()
        restoredAttachmentsDir(context).listFiles()?.forEach { file ->
            val canonical = runCatching { file.canonicalPath }.getOrNull()
            if (canonical != null && canonical !in referenced) file.deleteRecursively()
        }
    }

    // ==================================================================
    // ===== نسخ المرفقات إلى مجلد التنزيلات العام (Download/Lawyer/Attachments)
    // ==================================================================

    /**
     * نتيجة نسخ مرفق إلى مجلد التنزيلات: الاسم المخزّن (للبحث لاحقًا) والرابط الجديد.
     */
    data class DownloadCopyResult(val storedName: String, val uri: String)

    /**
     * ينسخ محتوى مرفق (من رابطه الأصلي) إلى المجلد العام Download/Lawyer/Attachments
     * دون أي إذن (عبر MediaStore على أندرويد 10+، وFile API على ما دونه). يُعيد الاسم
     * المخزّن والرابط الجديد، أو null عند الفشل (فيُلجأ إلى التضمين داخل النسخة).
     *
     * الاسم المخزّن فريد ببادئة زمنية لتفادي التصادم بين مرفقات بنفس الاسم. بعد حذف
     * بيانات التطبيق (لا إلغاء تثبيته) يبقى OWNER_PACKAGE_NAME في MediaStore محفوظًا،
     * فيقرأ التطبيق نسخته لاحقًا دون أي إذن.
     */
    fun copyAttachmentToDownloads(context: Context, displayName: String, srcUri: String): DownloadCopyResult? {
        val safe = displayName.replace(Regex("[\\\\/:*?\"<>|]"), "_").ifBlank { "attachment" }
        val storedName = "lawyer_att_${System.currentTimeMillis()}_${System.nanoTime() % 100000}_$safe"
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
                // حذف نسخة سابقة بنفس الاسم لتفادي التكرار بلاحقة (1)
                deleteDownloadByName(context, storedName, RELATIVE_ATTACHMENTS_DIR)
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, storedName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/octet-stream")
                    put(MediaStore.Downloads.RELATIVE_PATH, RELATIVE_ATTACHMENTS_DIR)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = resolver.insert(collection, values) ?: return null
                val ok = try {
                    openAttachmentStream(context, srcUri)?.use { input ->
                        resolver.openOutputStream(uri)?.use { out -> input.copyTo(out); out.flush(); true } ?: false
                    } ?: false
                } catch (_: Exception) {
                    false
                }
                // أي فشل يحذف السجل المعلّق فورًا حتى لا يتبقى ملف باسم يبدأ بـ ".pending-"
                if (!ok) { deleteQuietly(context, uri); return null }
                values.clear(); values.put(MediaStore.Downloads.IS_PENDING, 0)
                if (resolver.update(uri, values, null, null) <= 0) { deleteQuietly(context, uri); return null }
                DownloadCopyResult(storedName, uri.toString())
            } else {
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), LEGACY_ATTACHMENTS_SUBPATH)
                if (!dir.exists() && !dir.mkdirs() && !dir.exists()) return null
                val file = File(dir, storedName)
                val ok = openAttachmentStream(context, srcUri)?.use { input ->
                    FileOutputStream(file).use { out -> input.copyTo(out) }; true
                } ?: false
                if (!ok) return null
                DownloadCopyResult(storedName, file.absolutePath)
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * يستخرج اسم الملف المخزّن (DISPLAY_NAME) لرابط نسخة مرفق في مجلد التنزيلات، أو
     * null إن لم يكن رابط تنزيلات صالحًا. يُستخدم وقت النسخ الاحتياطي لحفظ الاسم فقط
     * (بدل المحتوى) فتبقى النسخة صغيرة، ويُعاد حلّه عند الاستعادة.
     */
    fun getDownloadStoredName(context: Context, uri: String): String? {
        if (uri.startsWith("/") || uri.startsWith("file://")) {
            return File(uri.removePrefix("file://")).name.takeIf { it.startsWith("lawyer_att_") }
        }
        if (!uri.startsWith("content://")) return null
        return try {
            context.contentResolver.query(Uri.parse(uri), arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val n = if (idx >= 0) c.getString(idx) else null
                    n?.takeIf { it.startsWith("lawyer_att_") }
                } else null
            }
        } catch (_: Exception) { null }
    }

    /**
     * يعيد حلّ رابط نسخة مرفق في مجلد التنزيلات بالاسم المخزّن، ويُعيد الرابط الجديد
     * (content:// على أندرويد 10+، أو مسار مطلق على ما دونه) أو null إن لم يُعثر عليه.
     * يُستخدم عند الاستعادة لربط المرفق بنسخته الباقية في التنزيلات دون أي إذن.
     */
    fun resolveDownloadUriByName(context: Context, storedName: String): String? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
                // البحث بالاسم فقط (فريد عالميًا ببادئة زمنية) لتفادي هشاشة مطابقة
                // RELATIVE_PATH التي قد تُطبَّع بصور مختلفة داخل MediaStore.
                val selection = "${MediaStore.Downloads.DISPLAY_NAME} = ?"
                val args = arrayOf(storedName)
                resolver.query(collection, arrayOf(MediaStore.Downloads._ID), selection, args, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Downloads._ID))
                        return ContentUris.withAppendedId(collection, id).toString()
                    }
                }
                null
            } else {
                val file = File(
                    File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), LEGACY_ATTACHMENTS_SUBPATH),
                    storedName,
                )
                if (file.exists()) file.absolutePath else null
            }
        } catch (_: Exception) {
            null
        }
    }

    /** حذف مُدخل تنزيل سابق بنفس الاسم في مسار معيّن (لاستبداله بدل التكرار). */
    private fun deleteDownloadByName(context: Context, fileName: String, relativePath: String) {
        try {
            val resolver = context.contentResolver
            val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
            val selection = "${MediaStore.Downloads.DISPLAY_NAME} = ? AND ${MediaStore.Downloads.RELATIVE_PATH} = ?"
            val args = arrayOf(fileName, relativePath)
            resolver.query(collection, arrayOf(MediaStore.Downloads._ID), selection, args, null)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads._ID)
                while (cursor.moveToNext()) {
                    resolver.delete(ContentUris.withAppendedId(collection, cursor.getLong(idCol)), null, null)
                }
            }
        } catch (_: Exception) {
        }
    }

    /**
     * يُسمح بمشاركة ملف عبر FileProvider فقط إن كان داخل مجلد معلَن في file_paths.xml:
     * المرفقات المستعادة أو Download/Lawyer. جذر filesDir (قاعدة البيانات وكاش الموسوعات) مرفوض.
     */
    private fun isShareableViaFileProvider(context: Context, file: File): Boolean {
        val canonical = runCatching { file.canonicalFile }.getOrNull() ?: return false
        if (!canonical.isFile) return false
        val path = canonical.path
        val restored = runCatching { restoredAttachmentsDir(context).canonicalFile }.getOrNull()
        if (restored != null && path.startsWith(restored.path + File.separator)) return true
        val lawyerDownloads = runCatching {
            File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Lawyer").canonicalFile
        }.getOrNull()
        if (lawyerDownloads != null && path.startsWith(lawyerDownloads.path + File.separator)) return true
        val appExtDir = runCatching {
            context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)?.canonicalFile
        }.getOrNull()
        return appExtDir != null && path.startsWith(appExtDir.path + File.separator)
    }

    /**
     * فتح مرفق باستخدام التطبيقات المناسبة.
     * يدعم روابط content:// (الوضع الحالي) والمسارات المطلقة القديمة (/...)
     * التي كانت تُستخدم في نسخ سابقة من التطبيق قبل التحوّل لاستعمال الروابط مباشرة.
     */
    fun openAttachment(context: Context, uri: String, mime: String) {
        try {
            val intent = if (uri.startsWith("/") || uri.startsWith("file://")) {
                // مسار مطلق قديم أو مرفق مستعاد — يُستخدم FileProvider فقط للمسارات المسموحة
                val filePath = if (uri.startsWith("file://")) uri.removePrefix("file://") else uri
                val file = File(filePath)
                if (file.exists() && isShareableViaFileProvider(context, file)) {
                    val fileUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                    Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(fileUri, mime.ifEmpty { "*/*" })
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                } else null
            } else {
                // رابط المرفق الأصلي (content://) - يُفتح مباشرة دون أي نسخ
                Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(Uri.parse(uri), mime.ifEmpty { "*/*" })
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }

            if (intent != null) {
                context.startActivity(intent)
            } else {
                Toast.makeText(context, "لم يتم العثور على الملف، قد يكون تم نقله أو حذفه من مكانه الأصلي", Toast.LENGTH_SHORT).show()
            }
        } catch (_: Exception) {
            Toast.makeText(context, "لا يوجد تطبيق لفتح هذا الملف", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * "حذف" مرفق قديم كان منسوخًا فعليًا (مسار مطلق) من نسخ سابقة من التطبيق.
     * المرفقات الجديدة تُحفظ كروابط فقط ولا حاجة لحذف أي ملف فعلي عند إزالتها.
     */
    fun deleteAttachmentFile(filePath: String): Boolean {
        return try {
            if (filePath.startsWith("/") || filePath.startsWith("file://")) {
                val path = if (filePath.startsWith("file://")) filePath.removePrefix("file://") else filePath
                val file = File(path)
                if (file.exists()) file.delete() else false
            } else false
        } catch (_: Exception) {
            false
        }
    }

    // ==================================================================
    // ================= الملفات المصدّرة (Download/Lawyer/exports) ====
    // ==================================================================

    /**
     * كتابة ملف تصدير جديد في المجلد العام Download/Lawyer/exports.
     * يُنشئ المجلد تلقائيًا إن لم يكن موجودًا، ولا يتطلب أي إذن وصول شامل للملفات.
     *
     * @param fileName اسم الملف النهائي (بامتداده، مثل "تقرير.pdf")
     * @param mimeType نوع الملف (مثل "application/pdf")
     * @param writer دالة تكتب محتوى الملف إلى OutputStream المُعطى
     * @return رابط (Uri) قابل للمشاركة والفتح للملف المحفوظ، أو null عند الفشل الكامل
     */
    /**
     * إصلاح 10: تصنيف سبب آخر فشل كتابة (MediaStore/filesDir) لعرض رسالة واضحة للمستخدم
     * بدل «تعذّر التصدير» العامة. مسارات الكتابة حسب مستوى API:
     * - API 26–28: File API في Download/Lawyer (يتطلب WRITE_EXTERNAL_STORAGE).
     * - API 29+: MediaStore.Downloads مع RELATIVE_PATH (بلا إذن).
     */
    enum class WriteFailure { NONE, PERMISSION_DENIED, STORAGE_UNAVAILABLE, NO_SPACE, MEDIASTORE_REJECTED, IO_ERROR }

    @Volatile var lastWriteFailure: WriteFailure = WriteFailure.NONE
        private set

    private fun recordFailure(reason: WriteFailure): Nothing? {
        lastWriteFailure = reason
        return null
    }

    // ==================================================================
    // ===== إصلاح ملفات «.pending-» المتبقية بعد فشل التصدير =====
    // ==================================================================

    /**
     * === إصلاح: ظهور ملفات تبدأ بـ ".pending-" عند فشل تصدير PDF ===
     * عند الكتابة عبر MediaStore يُنشأ السجل أولاً بـ IS_PENDING = 1، وفي هذه الحالة يسمّي
     * النظام الملف على القرص ".pending-<طابع زمني>-<الاسم>". كان الكود السابق يعيد
     * null عند أي استثناء أثناء الكتابة دون حذف السجل، فتظهر رسالة الفشل للمستخدم
     * ويبقى في المجلد ملف مخفي باسم يبدأ بنقطة.
     *
     * الحل: أي فشل (استثناء أو تعذّر فتح التيار) يحذف سجل MediaStore فورًا، ويُتحقق من أن
     * IS_PENDING قد صفُّر فعليًا عند النجاح، مع تنظيف أي بقايا قديمة قبل كل عملية كتابة.
     */
    private fun writePendingDownload(
        context: Context,
        relativePath: String,
        fileName: String,
        mimeType: String,
        writer: (OutputStream) -> Unit,
    ): Uri? {
        val resolver = context.contentResolver
        val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
        // تنظيف أي ملفات ".pending-" متبقية من محاولات سابقة فاشلة (قبل هذا الإصلاح)
        cleanupStalePendingDownloads(context)
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, fileName)
            put(MediaStore.Downloads.MIME_TYPE, mimeType)
            put(MediaStore.Downloads.RELATIVE_PATH, relativePath)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = try {
            resolver.insert(collection, values)
        } catch (e: Exception) {
            return recordFailure(classifyFailure(e))
        } ?: return recordFailure(WriteFailure.MEDIASTORE_REJECTED)

        return try {
            val stream = resolver.openOutputStream(uri)
                ?: throw java.io.FileNotFoundException("openOutputStream returned null")
            stream.use { out ->
                writer(out)
                // ضمان نزول كل البايتات إلى القرص قبل إنهاء حالة pending
                out.flush()
            }
            // إنهاء حالة pending: محاولة تحديث IS_PENDING = 0
            val done = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
            runCatching { resolver.update(uri, done, null, null) }
            lastWriteFailure = WriteFailure.NONE
            uri
        } catch (e: Exception) {
            // الحذف الفوري للسجل المعلّق عند فشل الكتابة في Stream
            deleteQuietly(context, uri)
            recordFailure(classifyFailure(e))
        }
    }

    private fun deleteQuietly(context: Context, uri: Uri) {
        try { context.contentResolver.delete(uri, null, null) } catch (_: Exception) {}
    }

    /**
     * يحذف سجلات MediaStore المعلّقة (IS_PENDING = 1) التي أنشأها التطبيق داخل مجلدات
     * Download/Lawyer ومضى على إنشائها أكثر من خمس دقائق — وهي بالضرورة بقايا محاولات
     * تصدير فاشلة سابقة تظهر للمستخدم بأسماء تبدأ بـ ".pending-". شرط الخمس دقائق يمنع
     * حذف عملية كتابة جارية في الوقت نفسه (مثل تصدير ملف كبير).
     */
    fun cleanupStalePendingDownloads(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        try {
            val resolver = context.contentResolver
            val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
            val projection = arrayOf(MediaStore.Downloads._ID, MediaStore.Downloads.DATE_ADDED)
            val selection = "${MediaStore.Downloads.IS_PENDING} = 1 AND " +
                "${MediaStore.Downloads.OWNER_PACKAGE_NAME} = ? AND " +
                "${MediaStore.Downloads.RELATIVE_PATH} LIKE ?"
            val args = arrayOf(context.packageName, "Download/Lawyer%")
            val cutoffSeconds = (System.currentTimeMillis() / 1000L) - 300L
            val stale = mutableListOf<Long>()
            queryIncludingPending(context, collection, projection, selection, args)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads._ID)
                val dateCol = cursor.getColumnIndex(MediaStore.Downloads.DATE_ADDED)
                while (cursor.moveToNext()) {
                    val added = if (dateCol >= 0) cursor.getLong(dateCol) else 0L
                    if (added == 0L || added < cutoffSeconds) stale.add(cursor.getLong(idCol))
                }
            }
            stale.forEach { id ->
                runCatching { resolver.delete(ContentUris.withAppendedId(collection, id), null, null) }
            }
        } catch (_: Exception) {
        }
    }

    /** استعلام يشمل السجلات المعلّقة (pending) على اختلاف إصدارات أندرويد. */
    private fun queryIncludingPending(
        context: Context,
        collection: Uri,
        projection: Array<String>,
        selection: String,
        args: Array<String>,
    ): android.database.Cursor? {
        val resolver = context.contentResolver
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bundle = android.os.Bundle().apply {
                putString(android.content.ContentResolver.QUERY_ARG_SQL_SELECTION, selection)
                putStringArray(android.content.ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, args)
                putInt(MediaStore.QUERY_ARG_MATCH_PENDING, MediaStore.MATCH_INCLUDE)
            }
            resolver.query(collection, projection, bundle, null)
        } else {
            @Suppress("DEPRECATION")
            resolver.query(MediaStore.setIncludePending(collection), projection, selection, args, null)
        }
    }

    private fun classifyFailure(e: Exception): WriteFailure = when {
        e is SecurityException -> WriteFailure.PERMISSION_DENIED
        (e.message ?: "").contains("ENOSPC", ignoreCase = true) || (e.message ?: "").contains("No space", ignoreCase = true) -> WriteFailure.NO_SPACE
        e is java.io.FileNotFoundException -> WriteFailure.STORAGE_UNAVAILABLE
        else -> WriteFailure.IO_ERROR
    }

    /** رسالة عربية/إنجليزية مترجمة لسبب آخر فشل كتابة. */
    fun lastWriteFailureMessage(context: Context): String = context.getString(
        when (lastWriteFailure) {
            WriteFailure.PERMISSION_DENIED -> R.string.export_failure_permission
            WriteFailure.STORAGE_UNAVAILABLE -> R.string.export_failure_storage
            WriteFailure.NO_SPACE -> R.string.export_failure_space
            WriteFailure.MEDIASTORE_REJECTED -> R.string.export_failure_mediastore
            else -> R.string.export_failure_io
        },
    )

    fun writeExportFile(context: Context, fileName: String, mimeType: String, writer: (OutputStream) -> Unit): Uri? {
        lastWriteFailure = WriteFailure.NONE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val viaMediaStore = writeExportFileViaMediaStore(context, fileName, mimeType, writer)
            if (viaMediaStore != null) return viaMediaStore
            // مسار بديل مباشر عند تعذر الكتابة عبر MediaStore
            val fallback = writeExportFileDirect(context, fileName, mimeType, writer)
            if (fallback != null) {
                lastWriteFailure = WriteFailure.NONE
                return fallback
            }
            return null
        }
        if (Environment.getExternalStorageState() != Environment.MEDIA_MOUNTED) {
            val fallback = writeExportFileDirect(context, fileName, mimeType, writer)
            if (fallback != null) {
                lastWriteFailure = WriteFailure.NONE
                return fallback
            }
            return recordFailure(WriteFailure.STORAGE_UNAVAILABLE)
        }
        val result = writeExportFileLegacy(context, fileName, writer)
        if (result != null) return result
        return writeExportFileDirect(context, fileName, mimeType, writer)
    }

    /**
     * يحفظ النسخ اليومية التلقائية في Download/Lawyer/Backup (لا في مجلد exports).
     *
     * === إصلاح النسخة الاحتياطية التلقائية ===
     * 1. المجلد أصبح Download/Lawyer/Backup ويُنشأ تلقائيًا إن لم يكن موجودًا.
     * 2. الكتابة تمرّ عبر [writePendingDownload] فلا تتبقى ملفات ".pending-" عند أي فشل.
     * 3. عند رفض MediaStore لأي سبب (بعض الأجهزة/المسارات المخصصة) يُجرّب مسار بديل
     *    مباشر عبر File API إلى نفس المجلد، فلا تفشل النسخة اليومية إلا لانعدام التخزين فعليًا.
     */
    fun writeAutomaticBackupFile(context: Context, fileName: String, mimeType: String = "application/json", writer: (OutputStream) -> Unit): Uri? {
        lastWriteFailure = WriteFailure.NONE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val viaMediaStore = writePendingDownload(context, RELATIVE_BACKUPS_DIR, fileName, mimeType, writer)
            if (viaMediaStore != null) {
                // نسخة واحدة لكل يوم: بعد نجاح الكتابة تُحذف النسخة الأقدم بنفس الاسم
                // ويُثبَّت الاسم المطلوب تمامًا (بدل "(1)" الذي يضيفه MediaStore عند التكرار).
                replaceSameNameBackup(context, viaMediaStore, fileName)
                return viaMediaStore
            }
            // مسار بديل مباشر (الكتابة في مجلد التنزيلات مسموحة للتطبيق دون أي إذن)
            val fallback = writeBackupFileDirect(context, fileName, mimeType, writer)
            if (fallback != null) {
                lastWriteFailure = WriteFailure.NONE
                return fallback
            }
            return null
        }
        if (Environment.getExternalStorageState() != Environment.MEDIA_MOUNTED) {
            return recordFailure(WriteFailure.STORAGE_UNAVAILABLE)
        }
        return writeBackupFileDirect(context, fileName, mimeType, writer)
    }

    /**
     * كتابة مباشرة لملف النسخة الاحتياطية إلى Download/Lawyer/Backup عبر File API، مع إنشاء
     * المجلد (وكل مجلداته الأب) تلقائيًا إن لم يكن موجودًا، ثم إخبار فاحص الوسائط
     * ليظهر الملف فورًا في تطبيقات إدارة الملفات.
     */
    private fun writeBackupFileDirect(
        context: Context,
        fileName: String,
        mimeType: String,
        writer: (OutputStream) -> Unit,
    ): Uri? {
        return try {
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                LEGACY_BACKUPS_SUBPATH,
            )
            // إنشاء المجلد تلقائيًا — والتحقق من exists() بعد mkdirs() يمنع فشلًا زائفًا
            // عندما يرجع mkdirs() قيمة false لأن عملية أخرى أنشأت المجلد في الوقت نفسه.
            if (!dir.exists() && !dir.mkdirs() && !dir.exists()) {
                return recordFailure(WriteFailure.STORAGE_UNAVAILABLE)
            }
            val file = File(dir, fileName)
            // الكتابة إلى ملف مؤقت أولًا ثم استبدال الملف بنفس الاسم (إن وُجد) بعد النجاح فقط،
            // فلا تُفقد نسخة اليوم السابقة إذا فشلت الكتابة الجديدة.
            val temp = File(dir, "$fileName.tmp")
            try {
                FileOutputStream(temp).use { out ->
                    writer(out)
                    out.flush()
                }
                if (file.exists()) file.delete()
                if (!temp.renameTo(file)) {
                    temp.copyTo(file, overwrite = true)
                    temp.delete()
                }
            } finally {
                if (temp.exists()) runCatching { temp.delete() }
            }
            try {
                MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf(mimeType), null)
            } catch (_: Exception) {
            }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        } catch (e: Exception) {
            recordFailure(classifyFailure(e))
        }
    }

    /**
     * === إصلاح: تراكم لا نهائي لملفات النسخ الاحتياطي التلقائي اليومية ===
     * يحتفظ بآخر [maxToKeep] نسخة فقط من النسخ الاحتياطية التلقائية المطابقة لبادئة
     * الاسم [namePrefix] داخل Download/Lawyer، ويحذف كل ما يزيد عن هذا الحد (الأقدم
     * فالأقدم). تُستدعى بعد كل نسخة تلقائية جديدة ناجحة في [AutomaticBackupManager]،
     * فلا يتراكم عدد الملفات إلى ما لا نهاية (~365 ملفًا بعد سنة واحدة من الاستخدام
     * اليومي بدون هذا الإصلاح).
     *
     * الاسم يتضمن طابعًا زمنيًا بصيغة قابلة للترتيب الأبجدي مباشرة
     * (`yyyy-MM-dd_HH-mm-ss`، انظر [com.josephlawyer.app.core.util.AutomaticBackupManager]),
     * لذا فالترتيب الأبجدي التنازلي للاسم الكامل يطابق تمامًا الترتيب الزمني التنازلي
     * (الأحدث أولًا) دون الحاجة لقراءة عمود DATE_ADDED من MediaStore.
     */
    fun pruneAutomaticBackups(context: Context, namePrefix: String, maxToKeep: Int) {
        // تنظيف المجلد على القرص في كل الإصدارات: النسخ المكتوبة عبر المسار البديل المباشر
        // (عند رفض MediaStore) لا تظهر في استعلام RELATIVE_PATH، فتُقلَّم هنا أيضًا.
        pruneBackupDirectory(namePrefix, maxToKeep)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val resolver = context.contentResolver
                val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
                val projection = arrayOf(MediaStore.Downloads._ID, MediaStore.Downloads.DISPLAY_NAME)
                val selection = "${MediaStore.Downloads.RELATIVE_PATH} = ? AND ${MediaStore.Downloads.DISPLAY_NAME} LIKE ?"
                val args = arrayOf(RELATIVE_BACKUPS_DIR, "$namePrefix%")
                val entries = mutableListOf<Pair<Long, String>>()
                resolver.query(collection, projection, selection, args, null)?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads._ID)
                    val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads.DISPLAY_NAME)
                    while (cursor.moveToNext()) {
                        entries.add(cursor.getLong(idCol) to cursor.getString(nameCol))
                    }
                }
                val sortedNewestFirst = entries.sortedByDescending { it.second }
                if (sortedNewestFirst.size > maxToKeep) {
                    sortedNewestFirst.drop(maxToKeep).forEach { (id, _) ->
                        runCatching { resolver.delete(ContentUris.withAppendedId(collection, id), null, null) }
                    }
                }
            } catch (_: Exception) {
            }
        }
    }

    /**
     * بعد كتابة نسخة تلقائية جديدة عبر MediaStore: يحذف أي نسخة سابقة بالاسم نفسه
     * (أو بالاسم مع لاحقة MediaStore مثل " (1)") في Download/Lawyer/Backup، ثم يُعيد
     * تسمية النسخة الجديدة إلى [fileName] تمامًا — فتبقى نسخة واحدة لكل يوم.
     */
    private fun replaceSameNameBackup(context: Context, newUri: Uri, fileName: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        try {
            val resolver = context.contentResolver
            val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
            val newId = ContentUris.parseId(newUri)
            val base = fileName.substringBeforeLast('.')
            val ext = fileName.substringAfterLast('.', "")
            val projection = arrayOf(MediaStore.Downloads._ID, MediaStore.Downloads.DISPLAY_NAME)
            val selection = "${MediaStore.Downloads.RELATIVE_PATH} = ? AND ${MediaStore.Downloads.DISPLAY_NAME} LIKE ?"
            val args = arrayOf(RELATIVE_BACKUPS_DIR, "$base%")
            val sameNameIds = mutableListOf<Long>()
            resolver.query(collection, projection, selection, args, null)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads.DISPLAY_NAME)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val name = cursor.getString(nameCol) ?: continue
                    if (id == newId) continue
                    val isSame = name == fileName ||
                        Regex("^" + Regex.escape(base) + " \\(\\d+\\)" +
                            (if (ext.isNotEmpty()) Regex.escape(".$ext") else "") + "$").matches(name)
                    if (isSame) sameNameIds.add(id)
                }
            }
            sameNameIds.forEach { id ->
                runCatching { resolver.delete(ContentUris.withAppendedId(collection, id), null, null) }
            }
            // ملف مكتوب سابقًا عبر المسار المباشر (خارج فهرس MediaStore) بالاسم نفسه
            runCatching {
                val legacy = File(
                    File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), LEGACY_BACKUPS_SUBPATH),
                    fileName,
                )
                var currentName: String? = null
                resolver.query(newUri, arrayOf(MediaStore.Downloads.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) currentName = c.getString(0)
                }
                if (currentName != fileName && legacy.exists()) legacy.delete()
            }
            val rename = ContentValues().apply { put(MediaStore.Downloads.DISPLAY_NAME, fileName) }
            runCatching { resolver.update(newUri, rename, null, null) }
        } catch (_: Exception) {
        }
    }

    /**
     * يحتفظ بآخر [maxToKeep] نسخة تلقائية فقط من النسخ التي يحتوي اسمها على [nameMarker]
     * (مثل "2026-09-17م نسخة احتياطية تلقائية.json"). الاسم يبدأ بالتاريخ (yyyy-MM-dd)
     * فيطابق الترتيب الأبجدي التنازلي الترتيب الزمني التنازلي (الأحدث أولًا).
     */
    fun pruneAutomaticBackupsBySuffix(context: Context, nameMarker: String, maxToKeep: Int) {
        try {
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), LEGACY_BACKUPS_SUBPATH)
            if (dir.exists()) {
                val files = dir.listFiles { f -> f.isFile && f.name.contains(nameMarker) && f.name.endsWith(".json") }
                if (files != null) {
                    val sortedNewestFirst = files.sortedByDescending { it.name }
                    if (sortedNewestFirst.size > maxToKeep) {
                        sortedNewestFirst.drop(maxToKeep).forEach { runCatching { it.delete() } }
                    }
                }
            }
        } catch (_: Exception) {
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val resolver = context.contentResolver
                val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
                val projection = arrayOf(MediaStore.Downloads._ID, MediaStore.Downloads.DISPLAY_NAME)
                val selection = "${MediaStore.Downloads.RELATIVE_PATH} = ? AND ${MediaStore.Downloads.DISPLAY_NAME} LIKE ?"
                val args = arrayOf(RELATIVE_BACKUPS_DIR, "%$nameMarker%.json")
                val entries = mutableListOf<Pair<Long, String>>()
                resolver.query(collection, projection, selection, args, null)?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads._ID)
                    val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads.DISPLAY_NAME)
                    while (cursor.moveToNext()) {
                        entries.add(cursor.getLong(idCol) to (cursor.getString(nameCol) ?: ""))
                    }
                }
                val sortedNewestFirst = entries.sortedByDescending { it.second }
                if (sortedNewestFirst.size > maxToKeep) {
                    sortedNewestFirst.drop(maxToKeep).forEach { (id, _) ->
                        runCatching { resolver.delete(ContentUris.withAppendedId(collection, id), null, null) }
                    }
                }
            } catch (_: Exception) {
            }
        }
    }

    /** تقليم ملفات النسخ الاحتياطية مباشرةً من مجلد Download/Lawyer/Backup على القرص. */
    private fun pruneBackupDirectory(namePrefix: String, maxToKeep: Int) {
        try {
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), LEGACY_BACKUPS_SUBPATH)
            if (!dir.exists()) return
            val files = dir.listFiles { f -> f.isFile && f.name.startsWith(namePrefix) } ?: return
            val sortedNewestFirst = files.sortedByDescending { it.name }
            if (sortedNewestFirst.size > maxToKeep) {
                sortedNewestFirst.drop(maxToKeep).forEach { runCatching { it.delete() } }
            }
        } catch (_: Exception) {
        }
    }

    /**
     * أندرويد 10 (API 29) فأحدث: الكتابة عبر MediaStore في مجموعة التنزيلات العامة.
     * تحديد RELATIVE_PATH ينشئ المجلد المطلوب تلقائيًا إن لم يكن موجودًا،
     * ولا يتطلب أي إذن (لا MANAGE_EXTERNAL_STORAGE ولا WRITE/READ_EXTERNAL_STORAGE).
     */
    private fun writeExportFileViaMediaStore(context: Context, fileName: String, mimeType: String, writer: (OutputStream) -> Unit): Uri? {
        // حذف أي ملف سابق بنفس الاسم في نفس المسار لاستبداله بدلًا من تكرار الاسم بلاحقة (1)، (2)...
        deleteExistingDownload(context, fileName)
        // الكتابة عبر المسار الموحّد الذي يحذف السجل المعلّق عند أي فشل، فلا يظهر
        // للمستخدم ملف باسم يبدأ بـ ".pending-" مع رسالة الفشل (إصلاح مشكلة تصدير PDF).
        return writePendingDownload(context, RELATIVE_EXPORTS_DIR, fileName, mimeType, writer)
    }

    /** حذف مُدخل MediaStore سابق بنفس اسم الملف داخل مجلد التصدير (لاستبداله بدلًا من التكرار) */
    private fun deleteExistingDownload(context: Context, fileName: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        try {
            val resolver = context.contentResolver
            val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
            val projection = arrayOf(MediaStore.Downloads._ID)
            val selection = "${MediaStore.Downloads.DISPLAY_NAME} = ? AND (${MediaStore.Downloads.RELATIVE_PATH} = ? OR ${MediaStore.Downloads.RELATIVE_PATH} LIKE ?)"
            val args = arrayOf(fileName, RELATIVE_EXPORTS_DIR, "Download/Lawyer%")
            resolver.query(collection, projection, selection, args, null)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads._ID)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    runCatching { resolver.delete(ContentUris.withAppendedId(collection, id), null, null) }
                }
            }
        } catch (_: Exception) {
        }
    }

    /**
     * مسار كتابة مباشر لملف التصدير إلى Download/Lawyer/exports عبر File API كبديل موثوق.
     *
     * === توحيد مجلد ملفات PDF المصدَّرة على Download/Lawyer/exports ===
     * كلا محاولتي هذا المسار البديل تكتبان الآن داخل مجلد `exports` نفسه:
     *  1. المجلد العام Download/Lawyer/exports (عبر [LEGACY_EXPORTS_SUBPATH]).
     *  2. عند تعذّره: مجلد التطبيق الخاص .../files/Download/Lawyer/exports
     *     (عبر [APP_EXTERNAL_EXPORTS_SUBPATH]) بدل ‎Lawyer‎ المجرّد سابقًا، فلا يُحفظ
     *     أي ملف PDF مصدَّر خارج مجلد exports مهما كان المسار الذي نجح.
     */
    fun writeExportFileDirect(
        context: Context,
        fileName: String,
        mimeType: String,
        writer: (OutputStream) -> Unit
    ): Uri? {
        // 1. المحاولة في مجلد التنزيلات العام Download/Lawyer
        try {
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val dir = File(downloadsDir, LEGACY_EXPORTS_SUBPATH)
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, fileName)
            FileOutputStream(file).use { out ->
                writer(out)
                out.flush()
            }
            try {
                MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf(mimeType), null)
            } catch (_: Exception) {
            }
            lastWriteFailure = WriteFailure.NONE
            return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        } catch (_: Exception) {
        }

        // 2. المحاولة في المجلد الخاص بالتطبيق أسفل مساحة التخزين الخارجية
        //    (نفس بنية المجلدات: .../Download/Lawyer/exports)
        return try {
            val appExtDir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), APP_EXTERNAL_EXPORTS_SUBPATH)
            if (!appExtDir.exists()) appExtDir.mkdirs()
            val appFile = File(appExtDir, fileName)
            FileOutputStream(appFile).use { out ->
                writer(out)
                out.flush()
            }
            lastWriteFailure = WriteFailure.NONE
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", appFile)
        } catch (e: Exception) {
            recordFailure(classifyFailure(e))
        }
    }

    /**
     * أندرويد 9 (API 28) فأقل: الكتابة المباشرة عبر File API إلى المجلد العام
     * /storage/emulated/0/Download/Lawyer مع إنشاء المجلد تلقائيًا إن لم يكن
     * موجودًا. يتطلب إذن WRITE_EXTERNAL_STORAGE العادي (مُعرّف بحد أقصى SDK 28 في
     * AndroidManifest، ويُطلب تلقائيًا عند بدء التطبيق على هذه الإصدارات فقط).
     */
    private fun writeExportFileLegacy(context: Context, fileName: String, writer: (OutputStream) -> Unit): Uri? {
        return try {
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val dir = File(downloadsDir, LEGACY_EXPORTS_SUBPATH)
            if (!dir.exists() && !dir.mkdirs() && !dir.exists()) return recordFailure(WriteFailure.STORAGE_UNAVAILABLE)

            val file = File(dir, fileName)
            FileOutputStream(file).use { out -> writer(out) }

            // إخبار فاحص الوسائط بالملف الجديد ليظهر فورًا في تطبيقات إدارة الملفات الأخرى
            try {
                MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), null, null)
            } catch (_: Exception) {
            }

            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        } catch (e: Exception) {
            recordFailure(classifyFailure(e))
        }
    }
}
