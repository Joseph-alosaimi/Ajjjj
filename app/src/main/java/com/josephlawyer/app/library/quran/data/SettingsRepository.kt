package com.josephlawyer.app.library.quran.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.josephlawyer.app.library.data.AppPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.settingsStore by preferencesDataStore(name = "quran_settings")

class SettingsRepository(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }
    private val appPreferences = AppPreferences.get(context)

    // ── المظهر العام (مشترك مع الحديث عبر AppPreferences) ────────
    val themeMode: Flow<String> = appPreferences.themeMode

    // ── إعدادات المصحف ───────────────────────────────────────────
    val fontScale: Flow<Float> = context.settingsStore.data.map { it[FONT] ?: 0.80f }
    val fontFamily: Flow<String> = context.settingsStore.data.map { it[FONT_FAMILY] ?: "amiri" }
    val tashkeel: Flow<Boolean> = context.settingsStore.data.map { it[TASHKEEL] ?: true }
    val lineSpacing: Flow<Float> = context.settingsStore.data.map { it[LINE_SPACING] ?: 1.50f }
    val paragraphSpacing: Flow<Float> = context.settingsStore.data.map { it[PARAGRAPH_SPACING] ?: 1.0f }
    val justify: Flow<Boolean> = context.settingsStore.data.map { it[JUSTIFY] ?: true }
    val readerTheme: Flow<String> = context.settingsStore.data.map { it[READER_THEME] ?: "paper" }
    val showMarkers: Flow<Boolean> = context.settingsStore.data.map { it[SHOW_MARKERS] ?: true }
    val keepScreenOn: Flow<Boolean> = context.settingsStore.data.map { it[KEEP_SCREEN_ON] ?: false }
    val showTranslation: Flow<Boolean> = context.settingsStore.data.map { it[TRANS] ?: false }
    val readingMode: Flow<String> = context.settingsStore.data.map { it[MODE] ?: "mushaf" }

    /** رسم النص: "uthmani" (رسم المصحف) أو "imlaa" (رسم إملائي) */
    val quranScript: Flow<String> = context.settingsStore.data.map { it[SCRIPT] ?: "imlaa" }

    // ── التلاوة ──────────────────────────────────────────────────
    val playbackSpeed: Flow<Float> = context.settingsStore.data.map { it[SPEED] ?: 1.0f }

    // ── مواضع القراءة والتشغيل ────────────────────────────────────
    val lastSurah: Flow<Int> = context.settingsStore.data.map { it[LAST_S] ?: 1 }
    val lastAyah: Flow<Int> = context.settingsStore.data.map { it[LAST_A] ?: 1 }
    val lastPage: Flow<Int> = context.settingsStore.data.map { it[LAST_PAGE] ?: 1 }
    val defaultReciter: Flow<Int> = context.settingsStore.data.map { it[RECITER] ?: 0 }
    val lastPlayedSurah: Flow<Int> = context.settingsStore.data.map { it[PLAY_S] ?: 1 }
    val lastPlayedPosition: Flow<Int> = context.settingsStore.data.map { it[PLAY_P] ?: 0 }

    // ── القوائم المحفوظة ──────────────────────────────────────────
    val bookmarksJson: Flow<String> = context.settingsStore.data.map { it[BOOKMARKS] ?: "[]" }
    val favRecitersJson: Flow<String> = context.settingsStore.data.map { it[FAV_REC] ?: "[]" }
    val savedPositionsJson: Flow<String> = context.settingsStore.data.map { it[SAVED_POSITIONS] ?: "[]" }
    val favRecitationsJson: Flow<String> = context.settingsStore.data.map { it[FAV_RECITATIONS] ?: "[]" }

    val bookmarks: Flow<List<Bookmark>> = bookmarksJson.map { raw ->
        runCatching { json.decodeFromString<List<Bookmark>>(raw) }.getOrDefault(emptyList())
    }

    val savedReadingPositions: Flow<List<SavedReadingPosition>> = savedPositionsJson.map { raw ->
        runCatching { json.decodeFromString<List<SavedReadingPosition>>(raw) }.getOrDefault(emptyList())
    }

    val favReciters: Flow<Set<Int>> = favRecitersJson.map { raw ->
        runCatching { json.decodeFromString<List<Int>>(raw).toSet() }.getOrDefault(emptySet())
    }

    /** التلاوات المفضّلة (سورة لكل قارئ) */
    val favRecitations: Flow<List<FavoriteRecitation>> = favRecitationsJson.map { raw ->
        runCatching { json.decodeFromString<List<FavoriteRecitation>>(raw) }.getOrDefault(emptyList())
    }

    // ── سجل البحث في صفحة القرآن ─────────────────────────────────
    /** عبارات البحث السابقة (الأحدث أولًا) — بحد أقصى [SEARCH_HISTORY_MAX] كلمة/عبارة. */
    val searchHistory: Flow<List<String>> = context.settingsStore.data.map { prefs ->
        runCatching {
            json.decodeFromString<List<String>>(prefs[SEARCH_HISTORY] ?: "[]")
        }.getOrDefault(emptyList())
    }

    /** إضافة عبارة إلى سجل البحث: تُنقل إلى المقدمة إن كانت موجودة، ويُحتفظ بآخر ٥٠٠ عبارة. */
    suspend fun addSearchHistory(term: String) {
        val t = term.trim()
        if (t.isEmpty()) return
        context.settingsStore.edit { prefs ->
            val current = runCatching {
                json.decodeFromString<List<String>>(prefs[SEARCH_HISTORY] ?: "[]")
            }.getOrDefault(emptyList()).toMutableList()
            current.removeAll { it == t }
            current.add(0, t)
            prefs[SEARCH_HISTORY] = json.encodeToString(current.take(SEARCH_HISTORY_MAX))
        }
    }

    /** حذف عبارة واحدة من سجل البحث. */
    suspend fun removeSearchHistory(term: String) {
        context.settingsStore.edit { prefs ->
            val current = runCatching {
                json.decodeFromString<List<String>>(prefs[SEARCH_HISTORY] ?: "[]")
            }.getOrDefault(emptyList())
            prefs[SEARCH_HISTORY] = json.encodeToString(current.filterNot { it == term })
        }
    }

    /** مسح سجل البحث بالكامل. */
    suspend fun clearSearchHistory() {
        context.settingsStore.edit { it[SEARCH_HISTORY] = "[]" }
    }

    // ── أدوات الضبط ──────────────────────────────────────────────
    suspend fun setThemeMode(value: String) = appPreferences.setThemeMode(value)
    suspend fun setFontScale(value: Float) {
        context.settingsStore.edit { it[FONT] = value.coerceIn(0.7f, 2.4f) }
    }
    suspend fun setFontFamily(value: String) = context.settingsStore.edit { it[FONT_FAMILY] = value }
    suspend fun setTashkeel(value: Boolean) = context.settingsStore.edit { it[TASHKEEL] = value }
    suspend fun setLineSpacing(value: Float) {
        context.settingsStore.edit { it[LINE_SPACING] = value.coerceIn(0.7f, 2.2f) }
    }
    suspend fun setParagraphSpacing(value: Float) {
        context.settingsStore.edit { it[PARAGRAPH_SPACING] = value.coerceIn(0.5f, 2.5f) }
    }
    suspend fun setJustify(value: Boolean) = context.settingsStore.edit { it[JUSTIFY] = value }
    suspend fun setReaderTheme(value: String) = context.settingsStore.edit { it[READER_THEME] = value }
    suspend fun setShowMarkers(value: Boolean) = context.settingsStore.edit { it[SHOW_MARKERS] = value }
    suspend fun setKeepScreenOn(value: Boolean) = context.settingsStore.edit { it[KEEP_SCREEN_ON] = value }
    suspend fun setShowTranslation(value: Boolean) = context.settingsStore.edit { it[TRANS] = value }
    suspend fun setReadingMode(value: String) = context.settingsStore.edit { it[MODE] = value }
    suspend fun setQuranScript(value: String) = context.settingsStore.edit { it[SCRIPT] = value }
    suspend fun setPlaybackSpeed(value: Float) {
        context.settingsStore.edit { it[SPEED] = value.coerceIn(0.5f, 2.0f) }
    }

    suspend fun saveLastPosition(surah: Int, ayah: Int) {
        context.settingsStore.edit {
            it[LAST_S] = surah
            it[LAST_A] = ayah
            it[LAST_PAGE] = QuranStructure.pageIndexAt(surah, ayah)
        }
    }

    suspend fun setDefaultReciter(id: Int) = context.settingsStore.edit { it[RECITER] = id }
    suspend fun savePlayback(surah: Int, positionMs: Int) {
        context.settingsStore.edit {
            it[PLAY_S] = surah
            it[PLAY_P] = positionMs
        }
    }

    suspend fun toggleBookmark(item: Bookmark) {
        context.settingsStore.edit { prefs ->
            val current = runCatching {
                json.decodeFromString<List<Bookmark>>(prefs[BOOKMARKS] ?: "[]")
            }.getOrDefault(emptyList()).toMutableList()
            val idx = current.indexOfFirst {
                it.surahNumber == item.surahNumber && it.ayah == item.ayah
            }
            if (idx >= 0) current.removeAt(idx) else current.add(0, item)
            prefs[BOOKMARKS] = json.encodeToString(current)
        }
    }

    suspend fun updateBookmarkNote(item: Bookmark, note: String) {
        context.settingsStore.edit { prefs ->
            val current = runCatching { json.decodeFromString<List<Bookmark>>(prefs[BOOKMARKS] ?: "[]") }.getOrDefault(emptyList())
            prefs[BOOKMARKS] = json.encodeToString(current.map {
                if (it.surahNumber == item.surahNumber && it.ayah == item.ayah && it.addedAt == item.addedAt) it.copy(note = note) else it
            })
        }
    }

    suspend fun saveReadingPosition(position: SavedReadingPosition) {
        context.settingsStore.edit { prefs ->
            val current = runCatching {
                json.decodeFromString<List<SavedReadingPosition>>(prefs[SAVED_POSITIONS] ?: "[]")
            }.getOrDefault(emptyList()).toMutableList()
            val existingIdx = current.indexOfFirst { it.page == position.page }
            if (existingIdx >= 0) {
                current[existingIdx] = position
            } else {
                current.add(0, position)
            }
            prefs[SAVED_POSITIONS] = json.encodeToString(current)
        }
    }

    suspend fun removeSavedReadingPosition(idOrPage: String) {
        context.settingsStore.edit { prefs ->
            val current = runCatching {
                json.decodeFromString<List<SavedReadingPosition>>(prefs[SAVED_POSITIONS] ?: "[]")
            }.getOrDefault(emptyList()).toMutableList()
            current.removeAll { it.id == idOrPage || it.page.toString() == idOrPage }
            prefs[SAVED_POSITIONS] = json.encodeToString(current)
        }
    }

    suspend fun removeSavedReadingPositionByPage(page: Int) {
        context.settingsStore.edit { prefs ->
            val current = runCatching {
                json.decodeFromString<List<SavedReadingPosition>>(prefs[SAVED_POSITIONS] ?: "[]")
            }.getOrDefault(emptyList()).toMutableList()
            current.removeAll { it.page == page }
            prefs[SAVED_POSITIONS] = json.encodeToString(current)
        }
    }

    suspend fun clearSavedReadingPositions() {
        context.settingsStore.edit { it[SAVED_POSITIONS] = "[]" }
    }

    suspend fun getSavedPositionsOnce(): List<SavedReadingPosition> {
        val raw = context.settingsStore.data.map { it[SAVED_POSITIONS] ?: "[]" }.first()
        return runCatching { json.decodeFromString<List<SavedReadingPosition>>(raw) }.getOrDefault(emptyList())
    }

    suspend fun replaceSavedReadingPositions(items: List<SavedReadingPosition>) {
        context.settingsStore.edit { it[SAVED_POSITIONS] = json.encodeToString(items) }
    }

    suspend fun getFavRecitationsOnce(): List<FavoriteRecitation> {
        val raw = context.settingsStore.data.map { it[FAV_RECITATIONS] ?: "[]" }.first()
        return runCatching { json.decodeFromString<List<FavoriteRecitation>>(raw) }.getOrDefault(emptyList())
    }

    suspend fun replaceFavRecitations(items: List<FavoriteRecitation>) {
        context.settingsStore.edit { it[FAV_RECITATIONS] = json.encodeToString(items) }
    }

    /** مسح التلاوات المفضّلة وحدها — لا يمسّ الآيات ولا الصفحات ولا القراء. */
    suspend fun clearFavRecitations() {
        context.settingsStore.edit { it[FAV_RECITATIONS] = "[]" }
    }

    /** مسح القراء المفضّلين وحدهم — لا يمسّ أي قائمة محفوظات أخرى. */
    suspend fun clearFavReciters() {
        context.settingsStore.edit { it[FAV_REC] = "[]" }
    }

    suspend fun getBookmarksOnce(): List<Bookmark> {
        val raw = context.settingsStore.data.map { it[BOOKMARKS] ?: "[]" }.first()
        return runCatching { json.decodeFromString<List<Bookmark>>(raw) }.getOrDefault(emptyList())
    }

    suspend fun replaceBookmarks(items: List<Bookmark>) {
        context.settingsStore.edit { it[BOOKMARKS] = json.encodeToString(items) }
    }

    suspend fun clearBookmarks() {
        context.settingsStore.edit { it[BOOKMARKS] = "[]" }
    }

    suspend fun getFavRecitersOnce(): List<Int> {
        val raw = context.settingsStore.data.map { it[FAV_REC] ?: "[]" }.first()
        return runCatching { json.decodeFromString<List<Int>>(raw) }.getOrDefault(emptyList())
    }

    suspend fun replaceFavReciters(reciters: List<Int>) {
        context.settingsStore.edit { it[FAV_REC] = json.encodeToString(reciters) }
    }

    suspend fun getLastPositionOnce(): Triple<Int, Int, Int> {
        val prefs = context.settingsStore.data.first()
        return Triple(prefs[LAST_S] ?: 1, prefs[LAST_A] ?: 1, prefs[LAST_PAGE] ?: 1)
    }

    suspend fun resetAllUserData() {
        context.settingsStore.edit { prefs ->
            prefs[BOOKMARKS] = "[]"
            prefs[FAV_REC] = "[]"
            prefs[LAST_S] = 1
            prefs[LAST_A] = 1
            prefs[LAST_PAGE] = 1
            prefs[PLAY_S] = 1
            prefs[PLAY_P] = 0
        }
    }

    suspend fun toggleFavReciter(id: Int) {
        context.settingsStore.edit { prefs ->
            val current = runCatching {
                json.decodeFromString<List<Int>>(prefs[FAV_REC] ?: "[]")
            }.getOrDefault(emptyList()).toMutableList()
            if (current.contains(id)) current.remove(id) else current.add(id)
            prefs[FAV_REC] = json.encodeToString(current)
        }
    }

    /** تبديل حالة تفضيل تلاوة (سورة بصوت قارئ محدّد). يُعيد true إذا أصبحت مفضّلة. */
    suspend fun toggleFavRecitation(reciterId: Int, surahNumber: Int): Boolean {
        var nowFav = false
        context.settingsStore.edit { prefs ->
            val current = runCatching {
                json.decodeFromString<List<FavoriteRecitation>>(prefs[FAV_RECITATIONS] ?: "[]")
            }.getOrDefault(emptyList()).toMutableList()
            val idx = current.indexOfFirst { it.reciterId == reciterId && it.surahNumber == surahNumber }
            if (idx >= 0) {
                current.removeAt(idx)
                nowFav = false
            } else {
                current.add(0, FavoriteRecitation(reciterId, surahNumber))
                nowFav = true
            }
            prefs[FAV_RECITATIONS] = json.encodeToString(current)
        }
        return nowFav
    }

    suspend fun removeFavRecitation(reciterId: Int, surahNumber: Int) {
        context.settingsStore.edit { prefs ->
            val current = runCatching {
                json.decodeFromString<List<FavoriteRecitation>>(prefs[FAV_RECITATIONS] ?: "[]")
            }.getOrDefault(emptyList())
            prefs[FAV_RECITATIONS] = json.encodeToString(
                current.filterNot { it.reciterId == reciterId && it.surahNumber == surahNumber },
            )
        }
    }

    /**
     * مسح جميع المحفوظات (الصفحات والآيات والقراء والتلاوات) —
     * لا يمسّ ملفات الصوت المنزّلة ولا موضع القراءة ولا القارئ النشط.
     */
    suspend fun clearAllFavorites() {
        context.settingsStore.edit { prefs ->
            prefs[BOOKMARKS] = "[]"
            prefs[SAVED_POSITIONS] = "[]"
            prefs[FAV_REC] = "[]"
            prefs[FAV_RECITATIONS] = "[]"
        }
    }

    companion object {
        private val FONT = floatPreferencesKey("font_scale")
        private val FONT_FAMILY = stringPreferencesKey("font_family")
        private val TASHKEEL = booleanPreferencesKey("tashkeel")
        private val LINE_SPACING = floatPreferencesKey("line_spacing")
        private val PARAGRAPH_SPACING = floatPreferencesKey("paragraph_spacing")
        private val JUSTIFY = booleanPreferencesKey("justify_text")
        private val READER_THEME = stringPreferencesKey("reader_theme")
        private val SHOW_MARKERS = booleanPreferencesKey("show_markers")
        private val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        private val TRANS = booleanPreferencesKey("show_translation")
        private val MODE = stringPreferencesKey("reading_mode")
        private val SCRIPT = stringPreferencesKey("quran_script")
        private val SPEED = floatPreferencesKey("playback_speed")
        private val LAST_S = intPreferencesKey("last_surah")
        private val LAST_A = intPreferencesKey("last_ayah")
        private val LAST_PAGE = intPreferencesKey("last_page")
        private val RECITER = intPreferencesKey("default_reciter")
        private val PLAY_S = intPreferencesKey("last_played_surah")
        private val PLAY_P = intPreferencesKey("last_played_pos")
        private val BOOKMARKS = stringPreferencesKey("bookmarks")
        private val FAV_REC = stringPreferencesKey("fav_reciters")
        private val SAVED_POSITIONS = stringPreferencesKey("saved_reading_positions")
        private val FAV_RECITATIONS = stringPreferencesKey("fav_recitations")
        private val SEARCH_HISTORY = stringPreferencesKey("search_history")

        /** الحد الأقصى لعدد عناصر سجل البحث المحفوظة. */
        const val SEARCH_HISTORY_MAX = 500
    }
}
