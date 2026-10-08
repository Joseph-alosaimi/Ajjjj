package com.josephlawyer.app.tools.zakat.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.zakatDataStore: DataStore<Preferences> by preferencesDataStore(name = "zakat_prefs")

object ZakatPreferences {
    private val GOLD_KEY = doublePreferencesKey("gold_24_price")
    private val SILVER_KEY = doublePreferencesKey("silver_price")
    private val FITR_KEY = doublePreferencesKey("fitr_price")
    private val HISTORY_KEY = stringPreferencesKey("history_json")
    private val json = Json { ignoreUnknownKeys = true }

    fun pricesFlow(context: Context): Flow<ZakatPrices> =
        context.zakatDataStore.data.map { prefs ->
            ZakatPrices(
                gold24PerGram = prefs[GOLD_KEY] ?: ZakatDefaults.GOLD_24,
                silverPerGram = prefs[SILVER_KEY] ?: ZakatDefaults.SILVER,
                fitrAmount = prefs[FITR_KEY] ?: ZakatDefaults.FITR,
            )
        }

    suspend fun savePrices(context: Context, gold: Double, silver: Double, fitr: Double) {
        context.zakatDataStore.edit { prefs ->
            prefs[GOLD_KEY] = gold
            prefs[SILVER_KEY] = silver
            prefs[FITR_KEY] = fitr
        }
    }

    suspend fun resetPrices(context: Context) {
        savePrices(context, ZakatDefaults.GOLD_24, ZakatDefaults.SILVER, ZakatDefaults.FITR)
    }

    fun historyFlow(context: Context): Flow<List<ZakatHistoryEntry>> =
        context.zakatDataStore.data.map { prefs ->
            val raw = prefs[HISTORY_KEY]
            if (raw != null) {
                runCatching { json.decodeFromString<List<ZakatHistoryEntry>>(raw) }.getOrDefault(emptyList())
            } else {
                emptyList()
            }
        }

    suspend fun addEntry(context: Context, entry: ZakatHistoryEntry) {
        context.zakatDataStore.edit { prefs ->
            val current = try {
                val raw = prefs[HISTORY_KEY]
                if (raw != null) json.decodeFromString<List<ZakatHistoryEntry>>(raw) else emptyList()
            } catch (_: Exception) {
                emptyList()
            }
            // منع تكرار نفس العملية (عنوان + تفاصيل + نص الزكاة)
            val exists = current.any {
                it.title == entry.title &&
                    it.details == entry.details &&
                    it.zakatText == entry.zakatText
            }
            if (exists) return@edit
            prefs[HISTORY_KEY] = json.encodeToString(listOf(entry) + current)
        }
    }

    suspend fun deleteEntry(context: Context, id: String) {
        context.zakatDataStore.edit { prefs ->
            val current = try {
                val raw = prefs[HISTORY_KEY]
                if (raw != null) json.decodeFromString<List<ZakatHistoryEntry>>(raw) else emptyList()
            } catch (_: Exception) {
                emptyList()
            }
            prefs[HISTORY_KEY] = json.encodeToString(current.filter { it.id != id })
        }
    }

    suspend fun clearHistory(context: Context) {
        context.zakatDataStore.edit { prefs ->
            prefs[HISTORY_KEY] = json.encodeToString(emptyList<ZakatHistoryEntry>())
        }
    }

    suspend fun getHistoryOnce(context: Context): List<ZakatHistoryEntry> =
        historyFlow(context).first()

    suspend fun replaceHistory(context: Context, items: List<ZakatHistoryEntry>) {
        context.zakatDataStore.edit { prefs ->
            prefs[HISTORY_KEY] = json.encodeToString(items)
        }
    }

    suspend fun getPricesOnce(context: Context): ZakatPrices =
        pricesFlow(context).first()

    suspend fun replacePrices(context: Context, prices: ZakatPrices) {
        savePrices(context, prices.gold24PerGram, prices.silverPerGram, prices.fitrAmount)
    }
}
