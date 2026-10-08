package com.josephlawyer.app.core.ui.components.shortcut

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** DataStore instance for law shortcuts */
private val Context.lawShortcutDataStore: DataStore<Preferences> by preferencesDataStore(name = "law_shortcuts")

/**
 * نموذج بيانات اختصار قانون واحد.
 * @param route مسار التنقل (مثل encyclopedia/civil-laws)
 * @param label الاسم المعروض (مثل القوانين المدنية)
 */
@Serializable
data class LawShortcut(
    val route: String,
    val label: String,
)

/**
 * نموذج بيانات الاختصارات العشرة — يُحفظ ويُقرأ كـ JSON واحد في DataStore.
 */
@Serializable
data class ShortcutsState(
    val slots: List<LawShortcut?> = List(10) { null },
)

private val SHORTCUTS_KEY = stringPreferencesKey("shortcuts_json")
private val json = Json { ignoreUnknownKeys = true }

/**
 * مستودع حفظ/قراءة اختصارات القوانين عبر DataStore Preferences.
 */
class LawShortcutRepository(private val context: Context) {

    val shortcutsFlow: Flow<ShortcutsState> = context.lawShortcutDataStore.data.map { prefs ->
        val raw = prefs[SHORTCUTS_KEY]
        if (raw != null) {
            try { json.decodeFromString<ShortcutsState>(raw) } catch (_: Exception) { ShortcutsState() }
        } else {
            ShortcutsState()
        }
    }

    suspend fun saveShortcut(index: Int, shortcut: LawShortcut) {
        context.lawShortcutDataStore.edit { prefs ->
            val current = prefs[SHORTCUTS_KEY]?.let {
                try { json.decodeFromString<ShortcutsState>(it) } catch (_: Exception) { ShortcutsState() }
            } ?: ShortcutsState()
            val newSlots = current.slots.toMutableList()
            // Ensure we have at least 10 slots
            while (newSlots.size < 10) newSlots.add(null)
            newSlots[index] = shortcut
            prefs[SHORTCUTS_KEY] = json.encodeToString(ShortcutsState(newSlots))
        }
    }

    /** قراءة الاختصارات الحالية مرة واحدة (للنسخ الاحتياطي). */
    suspend fun getOnce(): ShortcutsState = shortcutsFlow.first()

    /** استبدال جميع الاختصارات دفعة واحدة (للاستعادة من النسخة الاحتياطية). */
    suspend fun replaceAll(state: ShortcutsState) {
        val slots = state.slots.take(10).toMutableList()
        while (slots.size < 10) slots.add(null)
        context.lawShortcutDataStore.edit { prefs ->
            prefs[SHORTCUTS_KEY] = json.encodeToString(ShortcutsState(slots))
        }
    }

    suspend fun removeShortcut(index: Int) {
        context.lawShortcutDataStore.edit { prefs ->
            val current = prefs[SHORTCUTS_KEY]?.let {
                try { json.decodeFromString<ShortcutsState>(it) } catch (_: Exception) { ShortcutsState() }
            } ?: ShortcutsState()
            val newSlots = current.slots.toMutableList()
            while (newSlots.size < 10) newSlots.add(null)
            newSlots[index] = null
            prefs[SHORTCUTS_KEY] = json.encodeToString(ShortcutsState(newSlots))
        }
    }
}
