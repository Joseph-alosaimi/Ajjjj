package com.josephlawyer.app.tools.zakat

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.josephlawyer.app.tools.zakat.data.ZakatHistoryEntry
import com.josephlawyer.app.tools.zakat.data.ZakatPreferences
import com.josephlawyer.app.tools.zakat.data.ZakatPrices
import com.josephlawyer.app.tools.zakat.data.ZakatResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ZakatViewModel(application: Application) : AndroidViewModel(application) {
    private val ctx = application.applicationContext

    val prices: StateFlow<ZakatPrices> = ZakatPreferences.pricesFlow(ctx)
        .stateIn(viewModelScope, SharingStarted.Eagerly, ZakatPrices())

    val history: StateFlow<List<ZakatHistoryEntry>> = ZakatPreferences.historyFlow(ctx)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _saveMessage = MutableStateFlow<String?>(null)
    val saveMessage: StateFlow<String?> = _saveMessage.asStateFlow()

    fun consumeSaveMessage() {
        _saveMessage.value = null
    }

    fun savePrices(gold: Double, silver: Double, fitr: Double) {
        viewModelScope.launch {
            ZakatPreferences.savePrices(ctx, gold, silver, fitr)
            _saveMessage.value = "تم حفظ الأسعار بنجاح"
        }
    }

    fun resetPrices() {
        viewModelScope.launch {
            ZakatPreferences.resetPrices(ctx)
            _saveMessage.value = "تم استعادة القيم الافتراضية"
        }
    }

    /**
     * يحفظ النتيجة في السجل إن لم تكن مكررة لنفس العنوان والتفاصيل ونص الزكاة.
     * @return true إذا أُضيفت، false إذا كانت موجودة مسبقًا.
     */
    fun record(result: ZakatResult, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val current = history.value
            val duplicate = current.any {
                it.title == result.title &&
                    it.details == result.details &&
                    it.zakatText == result.zakatText
            }
            if (duplicate) {
                onResult(false)
                return@launch
            }
            ZakatPreferences.addEntry(
                ctx,
                ZakatHistoryEntry(
                    title = result.title,
                    details = result.details,
                    zakatText = result.zakatText,
                ),
            )
            onResult(true)
        }
    }

    fun deleteEntry(id: String) {
        viewModelScope.launch { ZakatPreferences.deleteEntry(ctx, id) }
    }

    fun clearHistory() {
        viewModelScope.launch { ZakatPreferences.clearHistory(ctx) }
    }
}
