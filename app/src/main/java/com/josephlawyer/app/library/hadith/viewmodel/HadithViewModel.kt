package com.josephlawyer.app.library.hadith.viewmodel

import android.app.Application
import android.net.Uri
import com.josephlawyer.app.R
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.josephlawyer.app.library.data.AppPreferences
import com.josephlawyer.app.library.hadith.data.BookCatalog
import com.josephlawyer.app.library.hadith.data.BookInfo
import com.josephlawyer.app.library.hadith.data.DisplayMode
import com.josephlawyer.app.library.hadith.data.FavoriteRef
import com.josephlawyer.app.library.hadith.data.HadithBackupFile
import com.josephlawyer.app.library.hadith.data.HadithBook
import com.josephlawyer.app.library.hadith.data.HadithBookmarksMerge
import com.josephlawyer.app.library.hadith.data.HadithBookmarksPayload
import com.josephlawyer.app.library.hadith.data.HadithChapter
import com.josephlawyer.app.library.hadith.data.HadithRecord
import com.josephlawyer.app.library.hadith.data.HadithRepository
import com.josephlawyer.app.library.hadith.data.HistoryRef
import com.josephlawyer.app.library.hadith.data.LocalBookInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface BookLoadState {
    data object Idle : BookLoadState
    data class Downloading(val downloaded: Long, val total: Long) : BookLoadState
    data object Parsing : BookLoadState
    data class Ready(val book: HadithBook) : BookLoadState
    data class Error(val message: String, val cachedFileExists: Boolean) : BookLoadState
}

class HadithViewModel(application: Application) : AndroidViewModel(application) {
    private fun str(id: Int, vararg args: Any): String = getApplication<Application>().getString(id, *args)
    private val repository = HadithRepository(application)
    val catalog: List<BookInfo> = BookCatalog.books
    val localBooks: StateFlow<Map<String, LocalBookInfo>> = repository.localBooks
    val favorites: StateFlow<List<FavoriteRef>> = repository.favorites
    val history: StateFlow<List<HistoryRef>> = repository.history

    private val _bookStates = MutableStateFlow<Map<String, BookLoadState>>(emptyMap())
    val bookStates: StateFlow<Map<String, BookLoadState>> = _bookStates.asStateFlow()

    private val _checkingUpdates = MutableStateFlow(false)
    val checkingUpdates: StateFlow<Boolean> = _checkingUpdates.asStateFlow()

    private val _availableUpdates = MutableStateFlow<Set<String>>(emptySet())
    val availableUpdates: StateFlow<Set<String>> = _availableUpdates.asStateFlow()

    private val preferences = application.getSharedPreferences("reader_preferences", 0)
    private val appPreferences = AppPreferences.get(application)

    /** مظهر موحّد مع القرآن عبر DataStore */
    val themeMode: StateFlow<String> = appPreferences.themeMode
        .stateIn(viewModelScope, SharingStarted.Eagerly, "system")

    private val _arabicFontScale = MutableStateFlow(preferences.getFloat("arabic_font_scale", 1.0f))
    val arabicFontScale: StateFlow<Float> = _arabicFontScale.asStateFlow()

    private val _englishFontScale = MutableStateFlow(preferences.getFloat("english_font_scale", 1.0f))
    val englishFontScale: StateFlow<Float> = _englishFontScale.asStateFlow()
    
    private val _arabicFontFamily = MutableStateFlow(preferences.getString("arabic_font_family", "default") ?: "default")
    val arabicFontFamily: StateFlow<String> = _arabicFontFamily.asStateFlow()

    private val _displayMode = MutableStateFlow(
        try { DisplayMode.valueOf(preferences.getString("display_mode", "Both") ?: "Both") }
        catch (_: Exception) { DisplayMode.Both }
    )
    val displayMode: StateFlow<DisplayMode> = _displayMode.asStateFlow()

    private val _viewMode = MutableStateFlow(preferences.getString("view_mode", "cards") ?: "cards")
    val viewMode: StateFlow<String> = _viewMode.asStateFlow()

    private val _appLanguage = MutableStateFlow(preferences.getString("app_language", "ar") ?: "ar")
    val appLanguage: StateFlow<String> = _appLanguage.asStateFlow()

    private val _searchEnglish = MutableStateFlow(preferences.getBoolean("search_english", true))
    val searchEnglish: StateFlow<Boolean> = _searchEnglish.asStateFlow()

    private val _showDiacritics = MutableStateFlow(preferences.getBoolean("show_diacritics", true))
    val showDiacritics: StateFlow<Boolean> = _showDiacritics.asStateFlow()

    /** تباعد الأسطر داخل نص الحديث — مقتبس من تجربة قراءة القرآن. */
    private val _lineSpacing = MutableStateFlow(preferences.getFloat("hadith_line_spacing", 1.0f))
    val lineSpacing: StateFlow<Float> = _lineSpacing.asStateFlow()

    /** إبقاء الشاشة مضاءة أثناء قراءة الحديث — مقتبس من قارئ القرآن. */
    private val _keepScreenOn = MutableStateFlow(preferences.getBoolean("hadith_keep_screen_on", false))
    val keepScreenOn: StateFlow<Boolean> = _keepScreenOn.asStateFlow()

    private val eventChannel = Channel<String>(Channel.BUFFERED)
    val events = eventChannel.receiveAsFlow()

    private val loadingJobs = mutableMapOf<String, Job>()
    private val checkedThisSession = mutableSetOf<String>()

    fun openBook(bookKey: String) {
        val book = BookCatalog.find(bookKey) ?: return
        val current = _bookStates.value[bookKey]
        if (current is BookLoadState.Downloading || current is BookLoadState.Parsing) return
        if (current is BookLoadState.Ready) return
        if (loadingJobs[bookKey]?.isActive == true) return

        loadingJobs[bookKey] = viewModelScope.launch {
            if (repository.isDownloaded(bookKey)) {
                loadCached(book)
                if (checkedThisSession.add(bookKey)) refreshIfChanged(book)
            } else {
                downloadAndOpen(book)
            }
        }
    }

    fun retry(bookKey: String) {
        val book = BookCatalog.find(bookKey) ?: return
        loadingJobs[bookKey]?.cancel()
        loadingJobs[bookKey] = viewModelScope.launch { downloadAndOpen(book) }
    }

    fun refreshBook(bookKey: String) {
        val book = BookCatalog.find(bookKey) ?: return
        loadingJobs[bookKey]?.cancel()
        loadingJobs[bookKey] = viewModelScope.launch {
            downloadAndOpen(book)
            _availableUpdates.value = _availableUpdates.value - bookKey
        }
    }

    fun deleteBook(bookKey: String) {
        viewModelScope.launch {
            loadingJobs[bookKey]?.cancel()
            repository.deleteBook(bookKey)
            setBookState(bookKey, BookLoadState.Idle)
            _availableUpdates.value = _availableUpdates.value - bookKey
            eventChannel.send(str(R.string.hadith_book_deleted))
        }
    }

    fun deleteAllBooks() {
        viewModelScope.launch {
            repository.deleteAllBooks()
            _bookStates.value = emptyMap()
            _availableUpdates.value = emptySet()
            eventChannel.send(str(R.string.hadith_all_books_deleted))
        }
    }

    fun checkAllUpdates() {
        if (_checkingUpdates.value) return
        viewModelScope.launch {
            _checkingUpdates.value = true
            val updates = mutableSetOf<String>()
            var failures = 0
            localBooks.value.keys.forEach { key ->
                val book = BookCatalog.find(key) ?: return@forEach
                runCatching { repository.hasUpdate(book) }
                    .onSuccess { if (it) updates += key }
                    .onFailure { failures++ }
            }
            _availableUpdates.value = updates
            _checkingUpdates.value = false
            when {
                localBooks.value.isEmpty() -> eventChannel.send(str(R.string.hadith_no_books_to_check))
                failures == localBooks.value.size -> eventChannel.send(str(R.string.hadith_check_offline))
                updates.isEmpty() -> eventChannel.send(str(R.string.hadith_all_up_to_date))
                else -> eventChannel.send(str(R.string.hadith_updates_available, updates.size))
            }
        }
    }

    fun removeFavorite(ref: FavoriteRef) {
        repository.removeFavoriteRef(ref)
        viewModelScope.launch { eventChannel.send(str(R.string.hadith_removed_from_saved)) }
    }

    fun toggleFavorite(book: BookInfo, chapter: HadithChapter?, hadith: HadithRecord) {
        val wasSaved = isFavorite(book.key, hadith.id)
        repository.toggleFavorite(book, chapter, hadith)
        viewModelScope.launch { eventChannel.send(if (wasSaved) str(R.string.hadith_removed_from_saved) else str(R.string.hadith_saved_for_later)) }
    }

    fun isFavorite(bookKey: String, hadithId: Int): Boolean =
        favorites.value.any { it.bookKey == bookKey && it.hadithId == hadithId }

    fun addToHistory(book: BookInfo, chapter: HadithChapter?, hadith: HadithRecord) {
        repository.addToHistory(book, chapter, hadith)
    }

    fun clearHistory() {
        repository.clearHistory()
        viewModelScope.launch { eventChannel.send(str(R.string.hadith_history_cleared)) }
    }

    /** مسح الأحاديث المحفوظة وحدها — لا يتأثر السجل ولا ملفات الكتب. */
    fun clearFavorites() {
        repository.clearFavorites()
        viewModelScope.launch { eventChannel.send(str(R.string.hadith_saved_cleared)) }
    }

    // ── النسخ الاحتياطي لمحفوظات الحديث (تصدير/استيراد JSON) ────────────────

    private val backupJson = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    fun suggestedBackupFileName(): String {
        val stamp = java.text.SimpleDateFormat("yyyy-MM-dd_HHmm", java.util.Locale.US)
            .format(java.util.Date())
        return "hadith-bookmarks-$stamp.json"
    }

    fun exportBookmarksTo(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val payload = HadithBookmarksPayload(
                    favorites = repository.getFavoritesOnce(),
                    history = repository.getHistoryOnce(),
                )
                val content = backupJson.encodeToString(
                    HadithBackupFile.serializer(),
                    HadithBackupFile(exportedAt = System.currentTimeMillis(), hadith = payload),
                )
                withContext(Dispatchers.IO) {
                    val resolver = getApplication<Application>().contentResolver
                    val stream = resolver.openOutputStream(uri, "wt")
                        ?: resolver.openOutputStream(uri)
                        ?: throw IllegalStateException(str(R.string.hadith_open_fail))
                    stream.use { out ->
                        out.write(content.toByteArray(Charsets.UTF_8))
                        out.flush()
                    }
                }
                payload.totalCount
            }.onSuccess { count ->
                eventChannel.send(str(R.string.hadith_export_ok, count))
            }.onFailure {
                eventChannel.send(str(R.string.hadith_export_fail))
            }
        }
    }

    fun importBookmarksFrom(uri: Uri) {
        viewModelScope.launch {
            val raw = runCatching {
                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openInputStream(uri)?.use { input ->
                        input.readBytes().toString(Charsets.UTF_8)
                    } ?: throw IllegalStateException(str(R.string.hadith_read_fail))
                }
            }.getOrNull()

            if (raw.isNullOrBlank()) {
                eventChannel.send(str(R.string.hadith_read_fail))
                return@launch
            }
            val parsed = runCatching {
                backupJson.decodeFromString(HadithBackupFile.serializer(), raw)
            }.getOrNull()
            if (parsed == null) {
                eventChannel.send(str(R.string.hadith_invalid_json))
                return@launch
            }
            if (parsed.hadith.isEmpty) {
                eventChannel.send(str(R.string.hadith_import_empty))
                return@launch
            }
            runCatching {
                val (favs, favOutcome) = HadithBookmarksMerge.mergeFavorites(
                    repository.getFavoritesOnce(), parsed.hadith.favorites,
                )
                val (hist, histOutcome) = HadithBookmarksMerge.mergeHistory(
                    repository.getHistoryOnce(), parsed.hadith.history, 100,
                )
                repository.replaceFavorites(favs)
                repository.replaceHistory(hist)
                (favOutcome.added + histOutcome.added) to (favOutcome.duplicates + histOutcome.duplicates)
            }.onSuccess { (added, dup) ->
                eventChannel.send(
                    when {
                        added == 0 -> str(R.string.hadith_import_all_dup, dup)
                        dup == 0 -> str(R.string.hadith_import_added, added)
                        else -> str(R.string.hadith_import_mixed, added, dup)
                    },
                )
            }.onFailure {
                eventChannel.send(str(R.string.hadith_import_fail))
            }
        }
    }

    // ── إعدادات قراءة إضافية (مطابقة لتجربة القرآن) ─────────────────────────

    fun setLineSpacing(value: Float) {
        val v = value.coerceIn(0.8f, 2.2f)
        _lineSpacing.value = v
        preferences.edit().putFloat("hadith_line_spacing", v).apply()
    }

    fun setKeepScreenOn(value: Boolean) {
        _keepScreenOn.value = value
        preferences.edit().putBoolean("hadith_keep_screen_on", value).apply()
    }

    fun setThemeMode(mode: String) {
        viewModelScope.launch { appPreferences.setThemeMode(mode) }
    }

    fun setArabicFontScale(scale: Float) {
        _arabicFontScale.value = scale
        preferences.edit().putFloat("arabic_font_scale", scale).apply()
    }

    fun setEnglishFontScale(scale: Float) {
        _englishFontScale.value = scale
        preferences.edit().putFloat("english_font_scale", scale).apply()
    }
    
    fun setArabicFontFamily(family: String) {
        _arabicFontFamily.value = family
        preferences.edit().putString("arabic_font_family", family).apply()
    }

    fun setDisplayMode(mode: DisplayMode) {
        _displayMode.value = mode
        preferences.edit().putString("display_mode", mode.name).apply()
    }

    fun setViewMode(mode: String) {
        _viewMode.value = mode
        preferences.edit().putString("view_mode", mode).apply()
    }

    fun setAppLanguage(lang: String) {
        _appLanguage.value = lang
        preferences.edit().putString("app_language", lang).apply()
    }

    fun setSearchEnglish(enabled: Boolean) {
        _searchEnglish.value = enabled
        preferences.edit().putBoolean("search_english", enabled).apply()
    }

    fun setShowDiacritics(show: Boolean) {
        _showDiacritics.value = show
        preferences.edit().putBoolean("show_diacritics", show).apply()
    }

    fun setBookFileId(bookKey: String, fileId: String) {
        repository.setBookFileId(bookKey, fileId)
    }

    private suspend fun loadCached(book: BookInfo) {
        setBookState(book.key, BookLoadState.Parsing)
        runCatching { repository.loadBook(book) }
            .onSuccess { setBookState(book.key, BookLoadState.Ready(it)) }
            .onFailure {
                setBookState(
                    book.key,
                    BookLoadState.Error(str(R.string.hadith_local_read_fail), true),
                )
            }
    }

    private suspend fun refreshIfChanged(book: BookInfo) {
        val changed = runCatching { repository.hasUpdate(book) }.getOrDefault(false)
        if (changed) {
            eventChannel.send(str(R.string.hadith_book_update_downloading, book.shortTitle))
            downloadAndOpen(book)
        }
    }

    private suspend fun downloadAndOpen(book: BookInfo) {
        val hadCachedCopy = repository.isDownloaded(book.key)
        runCatching {
            repository.downloadBook(book) { downloaded, total ->
                setBookState(book.key, BookLoadState.Downloading(downloaded, total))
            }
        }.onSuccess { parsed ->
            setBookState(book.key, BookLoadState.Ready(parsed))
            eventChannel.send(str(R.string.hadith_book_offline_ready, book.shortTitle))
        }.onFailure { throwable ->
            if (hadCachedCopy && repository.isDownloaded(book.key)) {
                runCatching { repository.loadBook(book) }
                    .onSuccess { setBookState(book.key, BookLoadState.Ready(it)) }
                    .onFailure { setBookState(book.key, BookLoadState.Error(readableError(throwable), true)) }
                eventChannel.send(str(R.string.hadith_update_kept_local))
            } else {
                setBookState(book.key, BookLoadState.Error(readableError(throwable), false))
            }
        }
    }

    private fun readableError(throwable: Throwable): String {
        val raw = throwable.message.orEmpty()
        return when {
            raw.contains("Unable to resolve host", true) || raw.contains("connect", true) ->
                str(R.string.hadith_no_internet)
            raw.contains("timeout", true) || raw.contains("timed out", true) ->
                str(R.string.hadith_timeout)
            raw.isNotBlank() && raw.any { it in '\u0600'..'\u06FF' } -> raw
            else -> str(R.string.hadith_download_error)
        }
    }

    private fun setBookState(bookKey: String, state: BookLoadState) {
        _bookStates.value = _bookStates.value.toMutableMap().apply { put(bookKey, state) }
    }
}
