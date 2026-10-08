package com.josephlawyer.app.office.viewmodel

import android.app.Application
import com.josephlawyer.app.core.data.Attachment
import com.josephlawyer.app.core.data.Repository

/**
 * عمليات المرفقات: الإضافة وإعادة الترتيب والحذف مع تحرير صلاحيات URI الدائمة.
 * منقولة حرفيًا من [AppViewModel] ضمن تجزئة الملف، والسلوك كما هو تمامًا.
 */
internal class AttachmentWriteOps(
    private val repo: Repository,
    private val app: Application,
    private val toast: (String) -> Unit,
    private val noteDataChanged: suspend () -> Unit,
) {
        fun attachmentsFor(caseId: Long) = repo.attachmentDao.byCase(caseId)
    fun attachmentsForSession(sessionId: Long) = repo.attachmentDao.bySession(sessionId)
    suspend fun saveAttachment(a: Attachment) {
        val order = if (a.sortOrder == 0L || a.id == 0L) repo.attachmentDao.maxSortOrder(a.caseId) + 1L else a.sortOrder
        repo.attachmentDao.insert(a.copy(sortOrder = order))
        noteDataChanged()
        toast("تمت إضافة المرفق")
    }

    suspend fun reorderAttachments(ordered: List<Attachment>) {
        val base = System.currentTimeMillis()
        ordered.forEachIndexed { index, attachment ->
            repo.attachmentDao.update(attachment.copy(sortOrder = base - index))
        }
        noteDataChanged()
    }

    /**
     * تحرير صلاحية الوصول الدائمة (Persistable URI Permission) لرابط مرفق
     * محذوف، لكن فقط إذا لم يعد أي مرفق آخر في قاعدة البيانات يستخدم نفس الرابط
     * (قد يُضاف الملف نفسه كمرفق في أكثر من قضية).
     *
     * === إصلاح تسرّب أذونات URI الدائمة ===
     * عند إضافة مرفق تُطلب صلاحية دائمة عبر takePersistableUriPermission، والنظام
     * يفرض حدًا أقصى لعدد المنح لكل تطبيق (~128 قبل أندرويد 11، و~512 بعده).
     * عدم تحرير الصلاحيات عند الحذف كان يراكمها حتى تجاوز الحد، وعندها تفشل
     * إضافة أي مرفق جديد. الآن تُحرّر الصلاحية مع كل حذف مرفق (مفرد، أو ضمن
     * حذف قضية، أو مسح جميع البيانات).
     */
    suspend fun releaseAttachmentUriIfUnused(a: Attachment) {
        if (!a.uri.startsWith("content://")) return // المسارات القديمة لا صلاحيات لها
        // لا تُحرّر الصلاحية إن كان مرفق آخر (في قضية أخرى) يستخدم نفس الملف
        if (repo.attachmentDao.countOthersByUri(a.uri, a.id) > 0) return
        com.josephlawyer.app.core.util.FileManager.releasePersistableAccess(app, a.uri)
    }

    suspend fun deleteAttachment(a: Attachment) {
        repo.attachmentDao.delete(a)
        // تحرير صلاحية الوصول الدائمة للرابط — منع تسرّب منح الأذونات
        releaseAttachmentUriIfUnused(a)
        toast("تم حذف المرفق")
    }

}
