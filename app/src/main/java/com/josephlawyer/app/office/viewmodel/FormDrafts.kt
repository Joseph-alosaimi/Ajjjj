package com.josephlawyer.app.office.viewmodel

/**
 * ===================== تجزئة AppViewModel: كائنات حالة النماذج =====================
 *
 * كل نموذج يغلّف حقوله في كائن منفصل بدلاً من 40+ حقلًا منفصلًا في الـ ViewModel.
 * جُمعت هنا في حاوية واحدة حتى تتمكّن فئات العمليات (‎*WriteOps‎) من مسح المسودة
 * بعد الحفظ بنفس الطريقة السابقة تمامًا، دون أن تعتمد على [AppViewModel] نفسه.
 *
 * [AppViewModel] لا يزال يكشف نفس الخصائص (clientDraft/caseDraft/…) ونفس دوال
 * clearDraft* السابقة، فلا تتأثر أي شاشة.
 */
internal class FormDrafts {
    val clientDraft = ClientFormState()
    val caseDraft = CaseFormState()
    val sessionDraft = SessionFormState()
    val judgmentDraft = JudgmentFormState()
    val executionDraft = ExecutionFormState()
    val alertDraft = AlertFormState()
    val adminTaskDraft = AdminTaskFormState()
    val officeFileDraft = OfficeFileFormState()
}
