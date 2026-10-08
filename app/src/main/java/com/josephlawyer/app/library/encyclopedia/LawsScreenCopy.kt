package com.josephlawyer.app.library.encyclopedia
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.josephlawyer.app.R

/**
 * كل النصوص الظاهرة للمستخدم في شاشة الموسوعة (قوانين/عقود).
 * الافتراضي = صيغ القوانين؛ ولصفحة العقود نمرّر [Companion.contracts].
 *
 * القيم الافتراضية لكل حقل هنا فارغة عمدًا (بدل نصوص عربية ثابتة) لأن التركيبتين
 * الفعليتين (laws()/contracts() أدناه) تبنيان القيم دائمًا عبر stringResource()
 * داخل سياق @Composable — تمهيدًا لدعم اللغتين العربية والإنجليزية.
 */
data class LawsScreenCopy(
    val screenTitle: String = "",
    val headerTitle: String = "",
    val headerSubtitle: String = "",
    val loadingText: String = "",
    val loadingOnceHint: String = "",
    val errorTitle: String = "",
    val retryLabel: String = "",
    val unitLabel: String = "",
    val documentsCountCaption: String = "",
    val documentSearchLabel: String = "",
    val emptySearchTitle: String = "",
    val emptySearchSubtitle: String = "",
    val openedDocumentSubtitle: String = "",
    val articlesTab: String = "",
    val infoTab: String = "",
    val savedTab: String = "",
    val articleSearchLabel: String = "",
    val emptyArticlesTitle: String = "",
    val emptyArticlesSubtitle: String = "",
    val laterAmendmentsTitle: String = "",
    val laterAmendmentsCountSuffix: String = "",
    val expandHint: String = "",
    val collapseHint: String = "",
    val savedHeaderPrefix: String = "",
    val emptySavedTitle: String = "",
    val emptySavedSubtitle: String = "",
    val deleteSavedTitle: String = "",
    val deleteConfirm: String = "",
    val cancelLabel: String = "",
    val infoDialogTitle: String = "",
    val infoNameLabel: String = "",
    val infoNumberLabel: String = "",
    val infoYearLabel: String = "",
    val infoHijriDateLabel: String = "",
    val infoGregorianDateLabel: String = "",
    val infoGazetteNumberLabel: String = "",
    val infoGazetteYearLabel: String = "",
    val infoSourceLabel: String = "",
    val infoCountLabel: String = "",
    val infoUnavailable: String = "",
    val closeLabel: String = "",
    val noteDialogTitle: String = "",
    val noteFieldLabel: String = "",
    val saveLabel: String = "",
    val exportPdfFileName: String = "",
    val exportPdfTitlePrefix: String = "",
    val exportPathLabel: String = "",
    val exportBodyLabel: String = "",
    val copyToast: String = "",
    val pdfError: String = "",
    val savedToast: String = "",
    val unsavedToast: String = "",
    val deletedSavedToast: String = "",
    val noteSavedToast: String = "",
    // فهرس
    val indexAllLabel: String = "",
    val indexButtonPrefix: String = "",
    val indexDialogTitle: String = "",
    val indexDialogSubtitle: String = "",
    val indexSearchPlaceholder: String = "",
    val indexClearSearchCd: String = "",
    val indexNoMatch: String = "",
    // بطاقة الوثيقة
    val documentFallbackMeta: String = "",
    val useLawIssueReference: Boolean = true,
    val documentMetaTemplate: String = "{count}",
    // تفاصيل المادة/العقد
    val pathSectionTitle: String = "",
    val bodySectionTitle: String = "",
    val closeDetailsLabel: String = "",
    val savedChipLabel: String = "",
    val saveChipLabel: String = "",
    val noteChipLabel: String = "",
    val copyChipLabel: String = "",
    // وضع معلومات مخصّص للعقود (يخفي حقول القانون)
    val isContractsMode: Boolean = false,
) {
    companion object {
        /**
         * إصلاح 6: بانٍ واحد لكلا النسختين بدل تكرار ~75 حقلًا مرتين (صيانة مزدوجة).
         * الحقول الخاصة بكل وضع تُقرأ من مورد laws_copy_* أو contracts_copy_* المقابل،
         * والحقول المشتركة من lawscopy_shared_* مرة واحدة فقط.
         */
        @Composable
        private fun build(contracts: Boolean): LawsScreenCopy = LawsScreenCopy(
            screenTitle = stringResource(if (contracts) R.string.contracts_copy_screen_title else R.string.laws_copy_screen_title),
            headerTitle = stringResource(if (contracts) R.string.contracts_copy_header_title else R.string.laws_copy_header_title),
            headerSubtitle = stringResource(if (contracts) R.string.contracts_copy_header_subtitle else R.string.laws_copy_header_subtitle),
            loadingText = stringResource(if (contracts) R.string.contracts_copy_loading_text else R.string.laws_copy_loading_text),
            loadingOnceHint = stringResource(if (contracts) R.string.contracts_copy_loading_once_hint else R.string.laws_copy_loading_once_hint),
            errorTitle = stringResource(if (contracts) R.string.contracts_copy_error_title else R.string.laws_copy_error_title),
            retryLabel = stringResource(R.string.lawscopy_shared_retry),
            unitLabel = stringResource(if (contracts) R.string.contracts_copy_unit_label else R.string.laws_copy_unit_label),
            documentsCountCaption = "",
            documentSearchLabel = stringResource(if (contracts) R.string.contracts_copy_document_search_label else R.string.laws_copy_document_search_label),
            emptySearchTitle = stringResource(if (contracts) R.string.contracts_copy_empty_search_title else R.string.laws_copy_empty_search_title),
            emptySearchSubtitle = stringResource(if (contracts) R.string.contracts_copy_empty_search_subtitle else R.string.laws_copy_empty_search_subtitle),
            openedDocumentSubtitle = stringResource(if (contracts) R.string.contracts_copy_opened_document_subtitle else R.string.laws_copy_opened_document_subtitle),
            articlesTab = stringResource(if (contracts) R.string.contracts_copy_articles_tab else R.string.laws_copy_articles_tab),
            infoTab = stringResource(if (contracts) R.string.contracts_copy_info_tab else R.string.laws_copy_info_tab),
            savedTab = stringResource(R.string.lawscopy_shared_saved_tab),
            articleSearchLabel = stringResource(if (contracts) R.string.contracts_copy_article_search_label else R.string.laws_copy_article_search_label),
            emptyArticlesTitle = stringResource(if (contracts) R.string.contracts_copy_empty_articles_title else R.string.laws_copy_empty_articles_title),
            emptyArticlesSubtitle = stringResource(if (contracts) R.string.contracts_copy_empty_articles_subtitle else R.string.laws_copy_empty_articles_subtitle),
            laterAmendmentsTitle = stringResource(if (contracts) R.string.contracts_copy_later_amendments_title else R.string.laws_copy_later_amendments_title),
            laterAmendmentsCountSuffix = stringResource(if (contracts) R.string.contracts_copy_later_amendments_count_suffix else R.string.laws_copy_later_amendments_count_suffix),
            expandHint = stringResource(R.string.lawscopy_shared_expand_hint),
            collapseHint = stringResource(R.string.lawscopy_shared_collapse_hint),
            savedHeaderPrefix = stringResource(if (contracts) R.string.contracts_copy_saved_header_prefix else R.string.laws_copy_saved_header_prefix),
            emptySavedTitle = stringResource(R.string.lawscopy_shared_empty_saved_title),
            emptySavedSubtitle = stringResource(if (contracts) R.string.contracts_copy_empty_saved_subtitle else R.string.laws_copy_empty_saved_subtitle),
            deleteSavedTitle = stringResource(if (contracts) R.string.contracts_copy_delete_saved_title else R.string.laws_copy_delete_saved_title),
            deleteConfirm = stringResource(R.string.lawscopy_shared_delete_confirm),
            cancelLabel = stringResource(R.string.lawscopy_shared_cancel),
            infoDialogTitle = stringResource(if (contracts) R.string.contracts_copy_info_dialog_title else R.string.laws_copy_info_dialog_title),
            infoNameLabel = stringResource(if (contracts) R.string.contracts_copy_info_name_label else R.string.laws_copy_info_name_label),
            infoNumberLabel = stringResource(if (contracts) R.string.contracts_copy_info_number_label else R.string.laws_copy_info_number_label),
            infoYearLabel = stringResource(if (contracts) R.string.contracts_copy_info_year_label else R.string.laws_copy_info_year_label),
            infoHijriDateLabel = stringResource(if (contracts) R.string.contracts_copy_info_hijri_date_label else R.string.laws_copy_info_hijri_date_label),
            infoGregorianDateLabel = stringResource(if (contracts) R.string.contracts_copy_info_gregorian_date_label else R.string.laws_copy_info_gregorian_date_label),
            infoGazetteNumberLabel = stringResource(if (contracts) R.string.contracts_copy_info_gazette_number_label else R.string.laws_copy_info_gazette_number_label),
            infoGazetteYearLabel = stringResource(if (contracts) R.string.contracts_copy_info_gazette_year_label else R.string.laws_copy_info_gazette_year_label),
            infoSourceLabel = stringResource(if (contracts) R.string.contracts_copy_info_source_label else R.string.laws_copy_info_source_label),
            infoCountLabel = stringResource(if (contracts) R.string.contracts_copy_info_count_label else R.string.laws_copy_info_count_label),
            infoUnavailable = stringResource(if (contracts) R.string.contracts_copy_info_unavailable else R.string.laws_copy_info_unavailable),
            closeLabel = stringResource(R.string.lawscopy_shared_close),
            noteDialogTitle = stringResource(R.string.lawscopy_shared_note_dialog_title),
            noteFieldLabel = stringResource(R.string.lawscopy_shared_note_field_label),
            saveLabel = stringResource(R.string.lawscopy_shared_save),
            exportPdfFileName = stringResource(if (contracts) R.string.contracts_copy_export_pdf_file_name else R.string.laws_copy_export_pdf_file_name),
            exportPdfTitlePrefix = stringResource(if (contracts) R.string.contracts_copy_export_pdf_title_prefix else R.string.laws_copy_export_pdf_title_prefix),
            exportPathLabel = stringResource(if (contracts) R.string.contracts_copy_export_path_label else R.string.laws_copy_export_path_label),
            exportBodyLabel = stringResource(if (contracts) R.string.contracts_copy_export_body_label else R.string.laws_copy_export_body_label),
            copyToast = stringResource(if (contracts) R.string.contracts_copy_copy_toast else R.string.laws_copy_copy_toast),
            pdfError = stringResource(R.string.lawscopy_shared_pdf_error),
            savedToast = stringResource(if (contracts) R.string.contracts_copy_saved_toast else R.string.laws_copy_saved_toast),
            unsavedToast = stringResource(if (contracts) R.string.contracts_copy_unsaved_toast else R.string.laws_copy_unsaved_toast),
            deletedSavedToast = stringResource(if (contracts) R.string.contracts_copy_deleted_saved_toast else R.string.laws_copy_deleted_saved_toast),
            noteSavedToast = stringResource(R.string.lawscopy_shared_note_saved_toast),
            indexAllLabel = stringResource(if (contracts) R.string.contracts_copy_index_all_label else R.string.laws_copy_index_all_label),
            indexButtonPrefix = stringResource(if (contracts) R.string.contracts_copy_index_button_prefix else R.string.laws_copy_index_button_prefix),
            indexDialogTitle = stringResource(if (contracts) R.string.contracts_copy_index_dialog_title else R.string.laws_copy_index_dialog_title),
            indexDialogSubtitle = stringResource(if (contracts) R.string.contracts_copy_index_dialog_subtitle else R.string.laws_copy_index_dialog_subtitle),
            indexSearchPlaceholder = stringResource(if (contracts) R.string.contracts_copy_index_search_placeholder else R.string.laws_copy_index_search_placeholder),
            indexClearSearchCd = stringResource(R.string.lawscopy_shared_index_clear_search_cd),
            indexNoMatch = stringResource(R.string.lawscopy_shared_index_no_match),
            documentFallbackMeta = stringResource(if (contracts) R.string.contracts_copy_document_fallback_meta else R.string.laws_copy_document_fallback_meta),
            useLawIssueReference = !contracts,
            documentMetaTemplate = stringResource(R.string.lawscopy_shared_document_meta_template),
            pathSectionTitle = stringResource(if (contracts) R.string.contracts_copy_path_section_title else R.string.laws_copy_path_section_title),
            bodySectionTitle = stringResource(if (contracts) R.string.contracts_copy_body_section_title else R.string.laws_copy_body_section_title),
            closeDetailsLabel = stringResource(if (contracts) R.string.contracts_copy_close_details_label else R.string.laws_copy_close_details_label),
            savedChipLabel = stringResource(R.string.lawscopy_shared_saved_chip_label),
            saveChipLabel = stringResource(R.string.lawscopy_shared_save_chip_label),
            noteChipLabel = stringResource(R.string.lawscopy_shared_note_chip_label),
            copyChipLabel = stringResource(R.string.lawscopy_shared_copy_chip_label),
            isContractsMode = contracts,
        )

        /** بناء نسخة "القوانين" (الافتراضية) بكل نصوصها من strings.xml. */
        @Composable
        fun laws(): LawsScreenCopy = build(contracts = false)

        /** بناء نسخة "العقود القانونية" بكل نصوصها من strings.xml. */
        @Composable
        fun contracts(): LawsScreenCopy = build(contracts = true)
    }
}
