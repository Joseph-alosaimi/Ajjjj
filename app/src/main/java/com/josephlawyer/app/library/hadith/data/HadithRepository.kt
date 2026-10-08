package com.josephlawyer.app.library.hadith.data

import android.content.Context
import android.content.SharedPreferences
import com.josephlawyer.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

class HadithRepository(context: Context) {
    private val appContext = context.applicationContext
    private fun str(id: Int, vararg args: Any): String = appContext.getString(id, *args)
    private val booksDirectory = File(appContext.filesDir, "hadith_books").apply { mkdirs() }
    private val preferences: SharedPreferences = appContext.getSharedPreferences("nine_books_store", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val loadedBooks = mutableMapOf<String, HadithBook>()

    private val _localBooks = MutableStateFlow(scanLocalBooks())
    val localBooks: StateFlow<Map<String, LocalBookInfo>> = _localBooks.asStateFlow()

    private val _favorites = MutableStateFlow(readFavorites())
    val favorites: StateFlow<List<FavoriteRef>> = _favorites.asStateFlow()

    private val _history = MutableStateFlow(readHistory())
    val history: StateFlow<List<HistoryRef>> = _history.asStateFlow()

    fun isDownloaded(bookKey: String): Boolean = bookFile(bookKey).let { it.exists() && it.length() > 0L }

    fun unloadBook(bookKey: String) {
        synchronized(loadedBooks) { loadedBooks.remove(bookKey) }
    }

    fun keepOnlyLoaded(bookKey: String) {
        synchronized(loadedBooks) {
            loadedBooks.keys.filter { it != bookKey }.forEach { loadedBooks.remove(it) }
        }
    }

    suspend fun loadBook(book: BookInfo): HadithBook = withContext(Dispatchers.IO) {
        loadedBooks[book.key] ?: run {
            val file = bookFile(book.key)
            require(file.exists()) { str(R.string.hadith_book_not_downloaded) }
            val parsed = json.decodeFromString<HadithBook>(file.readText(Charsets.UTF_8))
            synchronized(loadedBooks) { loadedBooks[book.key] = parsed }
            parsed
        }
    }

    suspend fun downloadBook(
        book: BookInfo,
        onProgress: (downloaded: Long, total: Long) -> Unit,
    ): HadithBook = withContext(Dispatchers.IO) {
        val destination = bookFile(book.key)
        val temporary = File(booksDirectory, "${book.key}.download")
        temporary.delete()

        val connection = openConnection(book, "GET")
        try {
            val code = connection.responseCode
            if (code !in 200..299) error(str(R.string.hadith_download_code, code))
            val total = connection.contentLengthLong
            var downloaded = 0L
            var lastUpdate = 0L
            BufferedInputStream(connection.inputStream, BUFFER_SIZE).use { input ->
                BufferedOutputStream(temporary.outputStream(), BUFFER_SIZE).use { output ->
                    val buffer = ByteArray(BUFFER_SIZE)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        downloaded += count
                        val now = System.currentTimeMillis()
                        if (now - lastUpdate > 80 || downloaded == total) {
                            onProgress(downloaded, total)
                            lastUpdate = now
                        }
                    }
                }
            }
            if (temporary.length() == 0L) error(str(R.string.hadith_empty_file))

            val parsed = json.decodeFromString<HadithBook>(temporary.readText(Charsets.UTF_8))
            if (parsed.hadiths.isEmpty()) error(str(R.string.hadith_invalid_book))

            if (destination.exists() && !destination.delete()) error(str(R.string.hadith_replace_fail))
            if (!temporary.renameTo(destination)) {
                temporary.copyTo(destination, overwrite = true)
                temporary.delete()
            }
            synchronized(loadedBooks) { loadedBooks[book.key] = parsed }
            preferences.edit()
                .putLong("downloaded_${book.key}", System.currentTimeMillis())
                .putLong("length_${book.key}", destination.length())
                .putLong("modified_${book.key}", connection.lastModified)
                .putString("etag_${book.key}", connection.getHeaderField("ETag").orEmpty())
                .putString("version_${book.key}", parsed.metadata.english.title)
                .apply()
            refreshLocalBooks()
            parsed
        } finally {
            connection.disconnect()
            if (temporary.exists()) temporary.delete()
        }
    }

    suspend fun remoteFileInfo(book: BookInfo): RemoteFileInfo = withContext(Dispatchers.IO) {
        val connection = openConnection(book, "HEAD")
        try {
            val code = connection.responseCode
            if (code !in 200..399) error(str(R.string.hadith_connect_fail))
            RemoteFileInfo(
                etag = connection.getHeaderField("ETag").orEmpty(),
                lastModified = connection.lastModified,
                length = connection.contentLengthLong,
            )
        } finally {
            connection.disconnect()
        }
    }

    suspend fun hasUpdate(book: BookInfo): Boolean {
        if (!isDownloaded(book.key)) return false
        val remote = remoteFileInfo(book)
        val file = bookFile(book.key)
        val savedEtag = preferences.getString("etag_${book.key}", "").orEmpty()
        val savedModified = preferences.getLong("modified_${book.key}", 0L)
        return when {
            remote.length > 0L && remote.length != file.length() -> true
            remote.etag.isNotBlank() && savedEtag.isNotBlank() && remote.etag != savedEtag -> true
            remote.lastModified > 0L && savedModified > 0L && remote.lastModified > savedModified -> true
            else -> false
        }
    }

    suspend fun deleteBook(bookKey: String) = withContext(Dispatchers.IO) {
        synchronized(loadedBooks) { loadedBooks.remove(bookKey) }
        bookFile(bookKey).delete()
        File(booksDirectory, "$bookKey.download").delete()
        preferences.edit()
            .remove("downloaded_$bookKey")
            .remove("length_$bookKey")
            .remove("modified_$bookKey")
            .remove("etag_$bookKey")
            .remove("version_$bookKey")
            .apply()
        refreshLocalBooks()
    }

    suspend fun deleteAllBooks() = withContext(Dispatchers.IO) {
        synchronized(loadedBooks) { loadedBooks.clear() }
        booksDirectory.listFiles()?.forEach { it.delete() }
        BookCatalog.books.forEach { book ->
            preferences.edit()
                .remove("downloaded_${book.key}")
                .remove("length_${book.key}")
                .remove("modified_${book.key}")
                .remove("etag_${book.key}")
                .remove("version_${book.key}")
                .apply()
        }
        refreshLocalBooks()
    }

    fun removeFavoriteRef(ref: FavoriteRef) {
        val current = _favorites.value.toMutableList()
        current.removeAll { it.bookKey == ref.bookKey && it.hadithId == ref.hadithId }
        _favorites.value = current
        preferences.edit().putString(
            FAVORITES_KEY,
            json.encodeToString(ListSerializer(FavoriteRef.serializer()), current),
        ).apply()
    }

    fun toggleFavorite(book: BookInfo, chapter: HadithChapter?, hadith: HadithRecord) {
        val current = _favorites.value.toMutableList()
        val index = current.indexOfFirst { it.bookKey == book.key && it.hadithId == hadith.id }
        if (index >= 0) {
            current.removeAt(index)
        } else {
            current.add(
                0,
                FavoriteRef(
                    bookKey = book.key,
                    hadithId = hadith.id,
                    idInBook = hadith.idInBook,
                    chapterId = hadith.chapterId,
                    bookTitle = book.title,
                    bookTitleEn = book.titleEn,
                    chapterTitle = chapter?.arabic.orEmpty(),
                    chapterTitleEn = chapter?.english.orEmpty(),
                    excerpt = hadith.arabic.take(240),
                    excerptEn = hadith.english.text.take(240),
                    narrator = hadith.narratorName(),
                    narratorEn = hadith.english.narrator,
                    savedAt = System.currentTimeMillis(),
                ),
            )
        }
        _favorites.value = current
        preferences.edit().putString(
            FAVORITES_KEY,
            json.encodeToString(ListSerializer(FavoriteRef.serializer()), current),
        ).apply()
    }

    fun addToHistory(book: BookInfo, chapter: HadithChapter?, hadith: HadithRecord) {
        val current = _history.value.toMutableList()
        current.removeAll { it.bookKey == book.key && it.hadithId == hadith.id }
        current.add(
            0,
            HistoryRef(
                bookKey = book.key,
                hadithId = hadith.id,
                idInBook = hadith.idInBook,
                chapterId = hadith.chapterId,
                bookTitle = book.title,
                bookTitleEn = book.titleEn,
                chapterTitle = chapter?.arabic.orEmpty(),
                chapterTitleEn = chapter?.english.orEmpty(),
                excerpt = hadith.arabic.take(240),
                excerptEn = hadith.english.text.take(240),
                narrator = hadith.narratorName(),
                narratorEn = hadith.english.narrator,
                viewedAt = System.currentTimeMillis(),
            ),
        )
        if (current.size > MAX_HISTORY) {
            _history.value = current.take(MAX_HISTORY)
        } else {
            _history.value = current
        }
        preferences.edit().putString(
            HISTORY_KEY,
            json.encodeToString(ListSerializer(HistoryRef.serializer()), _history.value),
        ).apply()
    }

    fun getFavoritesOnce(): List<FavoriteRef> = _favorites.value

    fun replaceFavorites(items: List<FavoriteRef>) {
        _favorites.value = items
        preferences.edit().putString(
            FAVORITES_KEY,
            json.encodeToString(ListSerializer(FavoriteRef.serializer()), items),
        ).apply()
    }

    fun getHistoryOnce(): List<HistoryRef> = _history.value

    fun replaceHistory(items: List<HistoryRef>) {
        _history.value = items
        preferences.edit().putString(
            HISTORY_KEY,
            json.encodeToString(ListSerializer(HistoryRef.serializer()), items),
        ).apply()
    }

    fun clearHistory() {
        _history.value = emptyList()
        preferences.edit().remove(HISTORY_KEY).apply()
    }

    /** مسح الأحاديث المحفوظة وحدها — لا يمسّ سجل المشاهدات ولا ملفات الكتب. */
    fun clearFavorites() {
        _favorites.value = emptyList()
        preferences.edit().remove(FAVORITES_KEY).apply()
    }

    fun clearAllFavoritesAndHistory() {
        _favorites.value = emptyList()
        _history.value = emptyList()
        preferences.edit()
            .remove(FAVORITES_KEY)
            .remove(HISTORY_KEY)
            .apply()
    }

    fun getBookFileId(bookKey: String): String {
        val customId = preferences.getString("custom_fileId_$bookKey", null)
        return customId ?: BookCatalog.find(bookKey)?.fileId ?: ""
    }

    fun setBookFileId(bookKey: String, fileId: String) {
        preferences.edit().putString("custom_fileId_$bookKey", fileId).apply()
    }

    private fun readFavorites(): List<FavoriteRef> {
        val raw = preferences.getString(FAVORITES_KEY, null) ?: return emptyList()
        return runCatching { json.decodeFromString(ListSerializer(FavoriteRef.serializer()), raw) }.getOrDefault(emptyList())
    }

    private fun readHistory(): List<HistoryRef> {
        val raw = preferences.getString(HISTORY_KEY, null) ?: return emptyList()
        return runCatching { json.decodeFromString(ListSerializer(HistoryRef.serializer()), raw) }.getOrDefault(emptyList())
    }

    private fun refreshLocalBooks() {
        _localBooks.value = scanLocalBooks()
    }

    private fun scanLocalBooks(): Map<String, LocalBookInfo> = BookCatalog.books.mapNotNull { book ->
        val file = bookFile(book.key)
        if (file.exists() && file.length() > 0L) {
            book.key to LocalBookInfo(
                bookKey = book.key,
                bytes = file.length(),
                downloadedAt = preferences.getLong("downloaded_${book.key}", file.lastModified()),
            )
        } else null
    }.toMap()

    private fun bookFile(bookKey: String): File = File(booksDirectory, "$bookKey.json")

    private fun openConnection(book: BookInfo, method: String): HttpURLConnection {
        val fileId = getBookFileId(book.key)
        val url = URL("https://drive.usercontent.google.com/download?id=$fileId&export=download&confirm=t")
        return (url.openConnection() as HttpURLConnection).apply {
            requestMethod = method
            instanceFollowRedirects = true
            connectTimeout = 20_000
            readTimeout = 45_000
            useCaches = false
            setRequestProperty("Accept", "application/json, application/octet-stream")
            setRequestProperty("User-Agent", "JameAlKutub/2.0 Android")
        }
    }

    companion object {
        private const val BUFFER_SIZE = 64 * 1024
        private const val FAVORITES_KEY = "favorite_hadiths"
        private const val HISTORY_KEY = "viewing_history"
        private const val MAX_HISTORY = 100
        const val DRIVE_FOLDER_URL = "https://drive.google.com/drive/folders/1hf_tD6XZjF-7xNFPRFc3TAQCcohVIcMQ"
    }
}