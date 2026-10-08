package com.josephlawyer.app.office.viewmodel

import com.josephlawyer.app.core.data.OfficeFile
import com.josephlawyer.app.core.data.Repository

/**
 * عمليات أرشيف ملفات المكتب: توليد الرقم المرجعي، كشف التكرار، الحفظ والحذف.
 * منقولة حرفيًا من [AppViewModel] ضمن تجزئة الملف، والسلوك كما هو تمامًا.
 */
internal class OfficeFileWriteOps(
    private val repo: Repository,
    private val drafts: FormDrafts,
    private val toast: (String) -> Unit,
    private val noteDataChanged: suspend () -> Unit,
) {
    suspend fun officeFilesForExport(): List<OfficeFile> = repo.officeFileDao.allOnce()

    /**
     * أقل رقم مرجعي غير مستخدم (وليس المواصلة بعد أكبر رقم).
     * يُعاد بأربع خانات على الأقل (0001، 0002…) للتوافق مع الترقيم السابق.
     */
    suspend fun generateNextOfficeFileNumber(): String {
        val used = repo.officeFileDao.allFileNumbers()
            .mapNotNull { raw ->
                raw.trim().filter { it.isDigit() }.toLongOrNull()
            }
            .toHashSet()
        var candidate = 1L
        while (candidate in used) candidate++
        return candidate.toString().padStart(4, '0')
    }

    suspend fun findDuplicateOfficeFile(fileNumber: String, excludeId: Long = 0L): OfficeFile? {
        val key = fileNumber.trim()
        if (key.isEmpty()) return null
        return repo.officeFileDao.findByFileNumber(key, excludeId)
    }

    suspend fun findDuplicateOfficeFileContent(
        clientName: String,
        title: String,
        excludeId: Long = 0L,
    ): OfficeFile? {
        val name = clientName.trim()
        val subject = title.trim()
        if (name.isEmpty() || subject.isEmpty()) return null
        return repo.officeFileDao.findByClientNameAndTitle(name, subject, excludeId)
    }

    suspend fun saveOfficeFile(f: OfficeFile) {
        try {
            repo.officeFileDao.upsert(f.copy(updatedAt = System.currentTimeMillis()))
            noteDataChanged()
            drafts.officeFileDraft.clear()
            toast("تم حفظ الملف")
        } catch (e: Exception) {
            toast("تعذر حفظ الملف: تحقق من عدم تكرار رقم الملف")
        }
    }

    suspend fun deleteOfficeFile(f: OfficeFile) {
        repo.officeFileDao.delete(f)
        noteDataChanged()
        toast("تم حذف الملف")
    }


}
