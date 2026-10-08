package com.josephlawyer.app.office.viewmodel

import android.app.Application
import com.josephlawyer.app.core.data.CaseEntity
import com.josephlawyer.app.core.data.Client
import com.josephlawyer.app.core.data.Repository
import com.josephlawyer.app.core.util.NotificationHelper
import com.josephlawyer.app.core.util.toArabicNumerals

/**
 * عمليات كتابة القضايا: الحفظ، المزامنة مع ملفات المكتب، والحذف الكامل المتسلسل.
 * منقولة حرفيًا من [AppViewModel] ضمن تجزئة الملف، والسلوك كما هو تمامًا.
 */
internal class CaseWriteOps(
    private val repo: Repository,
    private val app: Application,
    private val drafts: FormDrafts,
    private val attachments: AttachmentWriteOps,
    private val toast: (String) -> Unit,
    private val noteDataChanged: suspend () -> Unit,
    private val invalidateSuggestions: () -> Unit,
) {
        // ملاحظة: تُستخدم upsert بدل insert(REPLACE) — REPLACE عند التعديل كان يحذف القضية
    // القديمة فيُشغّل CASCADE ويحذف جميع جلساتها وأحكامها وتنفيذاتها ومرفقاتها
    // ويفصل تنبيهاتها (SET_NULL) — فقدان بيانات متسلسل عند كل تعديل.
    suspend fun saveCase(c: CaseEntity) {
        // لا يُحدّث هذا الحقل عند تعديل الجلسات/الأحكام/التنفيذ/المرفقات؛ فقط هنا
        // عند حفظ نموذج البيانات الأساسية للقضية.
        repo.caseDao.upsert(c.copy(updatedAt = System.currentTimeMillis()))
        noteDataChanged()
        drafts.caseDraft.clear()
        invalidateSuggestions()
        toast("تم حفظ القضية")
    }

    /**
     * حفظ القضية مع تحديث ملفات المكتب المرتبطة بها (إن وُجدت).
     * يُستدعى عند اختيار المستخدم "نعم" في حوار تعديل ملف المكتب.
     */
    suspend fun saveCaseAndUpdateOfficeFiles(c: CaseEntity, client: Client?) {
        repo.caseDao.upsert(c.copy(updatedAt = System.currentTimeMillis()))
        // تحديث كل ملفات المكتب المرتبطة بهذه القضية
        val relatedFiles = repo.officeFileDao.byCaseId(c.id)
        for (f in relatedFiles) {
            repo.officeFileDao.upsert(
                f.copy(
                    caseNumber = c.caseNumber,
                    caseYear = c.caseYear,
                    title = c.title,
                    caseType = c.caseType,
                    court = c.court,
                    capacity = c.capacity,
                    opponent = c.opponent,
                    clientName = client?.name ?: f.clientName,
                    clientPhone = client?.phone ?: f.clientPhone,
                    clientId = c.clientId ?: f.clientId,
                    updatedAt = System.currentTimeMillis(),
                )
            )
        }
        noteDataChanged()
        drafts.caseDraft.clear()
        invalidateSuggestions()
        toast("تم حفظ القضية وتحديث ملفات المكتب")
    }

    /**
     * حفظ الموكل مع تحديث ملفات المكتب المرتبطة به (إن وُجدت).
     */
    suspend fun saveClientAndUpdateOfficeFiles(c: Client) {
        repo.clientDao.upsert(c.copy(updatedAt = System.currentTimeMillis()))
        // تحديث كل ملفات المكتب المرتبطة بهذا الموكل
        val relatedFiles = repo.officeFileDao.byClientId(c.id)
        for (f in relatedFiles) {
            repo.officeFileDao.upsert(
                f.copy(
                    clientName = c.name,
                    clientPhone = c.phone,
                    updatedAt = System.currentTimeMillis(),
                )
            )
        }
        noteDataChanged()
        invalidateSuggestions()
        toast("تم حفظ الموكل وتحديث ملفات المكتب")
    }

    /** التحقق مما إذا كان هناك ملفات مكتب مرتبطة بقضية معينة */
    suspend fun hasOfficeFilesForCase(caseId: Long): Boolean =
        repo.officeFileDao.byCaseId(caseId).isNotEmpty()

    /** التحقق مما إذا كان هناك ملفات مكتب مرتبطة بموكل معين */
    suspend fun hasOfficeFilesForClient(clientId: Long): Boolean =
        repo.officeFileDao.byClientId(clientId).isNotEmpty()
    suspend fun deleteCaseFully(c: CaseEntity) {
        repo.sessionDao.byCaseOnce(c.id).forEach { repo.sessionDao.delete(it) }
        repo.judgmentDao.byCaseOnce(c.id).forEach { repo.judgmentDao.delete(it) }
        repo.executionDao.byCaseOnce(c.id).forEach { repo.executionDao.delete(it) }
        // حذف المرفقات مع تحرير صلاحيات الوصول الدائمة لروابطها — منع تسرّب
        // منح الأذونات (للنظام حد أقصى ~128/512 منحة، وبعد تجاوزه تفشل المرفقات الجديدة)
        repo.attachmentDao.byCaseOnce(c.id).forEach { attachment ->
            repo.attachmentDao.delete(attachment)
            attachments.releaseAttachmentUriIfUnused(attachment)
        }
        repo.alertDao.byCaseOnce(c.id).forEach {
            NotificationHelper.cancelAlertNotification(app, it.id)
            repo.alertDao.delete(it)
        }
        repo.caseDao.delete(c)
        noteDataChanged()
    }

    suspend fun deleteCase(c: CaseEntity) {
        deleteCaseFully(c)
        invalidateSuggestions()
        toast("تم حذف القضية وجميع بياناتها")
    }

    suspend fun deleteCases(selectedCases: List<CaseEntity>) {
        selectedCases.forEach { deleteCaseFully(it) }
        invalidateSuggestions()
        toast("تم حذف ${selectedCases.size.toString().toArabicNumerals()} قضية")
    }

}
