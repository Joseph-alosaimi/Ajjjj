package com.josephlawyer.app.office.viewmodel

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * حالة مشتركة بين كل الـ ViewModels المتخصصة (Clients/Cases/Hearings/...).
 * تحلّ مشكلة الـ snackbar الموحّد وإبطال ذاكرة التخزين المؤقت للاقتراحات.
 *
 * سابقًا كان هذا المنطق يعيش داخل [AppViewModel] حصرًا، مما أجبر كل شاشة على
 * استخدام الـ God-Object. الآن تعيش هذه الحالة في كائن singleton مشترك،
 * يقرأ منها أي ViewModel متخصص.
 */
object SharedState {
    val snackbar: MutableStateFlow<String?> = MutableStateFlow(null)
    fun consumeSnackbar() { snackbar.value = null }
    fun toast(m: String) { snackbar.value = m }

    @Volatile var suggestionCache: AppViewModel.SuggestionData? = null

    fun invalidateSuggestionCache() {
        suggestionCache = null
    }

    val snackbarState: StateFlow<String?> get() = snackbar
}