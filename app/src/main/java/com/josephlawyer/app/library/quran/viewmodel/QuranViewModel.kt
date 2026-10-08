package com.josephlawyer.app.library.quran.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.josephlawyer.app.library.quran.QuranServices
import com.josephlawyer.app.library.quran.data.ArabicText
import com.josephlawyer.app.library.quran.data.Bookmark
import com.josephlawyer.app.library.quran.data.BookmarksBackupFile
import com.josephlawyer.app.library.quran.data.BookmarksMerge
import com.josephlawyer.app.library.quran.data.QuranBookmarksPayload
import com.josephlawyer.app.library.quran.data.DownloadProgress
import com.josephlawyer.app.library.quran.data.ImlaaSource
import com.josephlawyer.app.library.quran.data.JuzInfo
import com.josephlawyer.app.library.quran.data.MushafLineImages
import com.josephlawyer.app.library.quran.data.QuranDatabase
import com.josephlawyer.app.library.quran.data.QuranStructure
import com.josephlawyer.app.library.quran.data.SavedReadingPosition
import com.josephlawyer.app.library.quran.data.SearchHit
import com.josephlawyer.app.library.quran.data.Surah
import com.josephlawyer.app.library.quran.data.Verse
import com.josephlawyer.app.library.quran.ui.components.ReaderSettingsState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class QuranViewModel(application: Application) : AndroidViewModel(application) {

    private val app = QuranServices.get(application)
    private val repo = app.quranRepository
    private val settings = app.settingsRepository

    private val _bootstrap = MutableStateFlow(DownloadProgress())
    val bootstrap: StateFlow<DownloadProgress> = _bootstrap.asStateFlow()

    private val _surahs = MutableStateFlow<List<Surah>>(emptyList())
    val surahs: StateFlow<List<Surah>> = _surahs.asStateFlow()

    private val _juzList = MutableStateFlow<List<JuzInfo>>(emptyList())
    val juzList: StateFlow<List<JuzInfo>> = _juzList.asStateFlow()

    private val _verses = MutableStateFlow<List<Verse>>(emptyList())
    val verses: StateFlow<List<Verse>> = _verses.asStateFlow()

    private val _currentSurah = MutableStateFlow<Surah?>(null)
    val currentSurah: StateFlow<Surah?> = _currentSurah.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchResults = MutableStateFlow<List<SearchHit>>(emptyList())
    val searchResults: StateFlow<List<SearchHit>> = _searchResults.asStateFlow()

    private val _searching = MutableStateFlow(false)
    val searching: StateFlow<Boolean> = _searching.asStateFlow()

    private val _verseOfDay = MutableStateFlow<Verse?>(null)
    val verseOfDay: StateFlow<Verse?> = _verseOfDay.asStateFlow()

    private val _verseOfDaySurah = MutableStateFlow<Surah?>(null)
    val verseOfDaySurah: StateFlow<Surah?> = _verseOfDaySurah.asStateFlow()

    private val _dbSize = MutableStateFlow(0L)
    val dbSize: StateFlow<Long> = _dbSize.asStateFlow()

    private val _offlineImlaa = MutableStateFlow(false)

    /** هل يعمل التطبيق بالنسخة الإملائية المنزّلة وحدها لعدم توفر قاعدة البيانات؟ */
    val offlineImlaa: StateFlow<Boolean> = _offlineImlaa.asStateFlow()

    private val _imlaaAvailable = MutableStateFlow(ImlaaSource.isLoaded)

    /** هل النص الإملائي محمّل وجاهز للعرض؟ (يُنزّل مرة واحدة عند أول فتح للقرآن) */
    val imlaaAvailable: StateFlow<Boolean> = _imlaaAvailable.asStateFlow()

    /** هل ملف الإملاء منزّل على الجهاز (يمكن استخدامه دون إنترنت)؟ */
    fun imlaaCached(): Boolean = ImlaaSource.isCached()

    // ── صور صفحات وضع «رسم وتنسيق القرآن الكريم» ──
    data class MushafImagesInfo(
        val cachedPages: Int = 0,
        val bytes: Long = 0L,
        val downloading: Boolean = false,
        val progressDone: Int = 0,
        val progressTotal: Int = MushafLineImages.PAGES,
    ) {
        val fraction: Float get() = if (progressTotal > 0) progressDone.toFloat() / progressTotal else 0f
    }

    private val _mushafImages = MutableStateFlow(MushafImagesInfo())
    val mushafImages: StateFlow<MushafImagesInfo> = _mushafImages.asStateFlow()
    private var mushafImagesJob: Job? = null

    /** تحديث إحصاء الصور المحفوظة (عدد الصفحات والحجم) — يُستدعى عند فتح الإعدادات. */
    fun refreshMushafImagesInfo() {
        viewModelScope.launch(Dispatchers.IO) {
            val ctx = getApplication<Application>()
            val pages = MushafLineImages.cachedPageCount(ctx)
            val bytes = MushafLineImages.cacheSizeBytes(ctx)
            _mushafImages.value = _mushafImages.value.copy(cachedPages = pages, bytes = bytes)
        }
    }

    /** تنزيل جميع صفحات المصحف بالصور (٦٠٤ صفحة) للعمل دون إنترنت. */
    fun downloadAllMushafImages() {
        if (mushafImagesJob?.isActive == true) return
        mushafImagesJob = viewModelScope.launch(Dispatchers.IO) {
            val ctx = getApplication<Application>()
            _mushafImages.value = _mushafImages.value.copy(downloading = true, progressDone = 0)
            val failed = runCatching {
                MushafLineImages.downloadAll(ctx) { done, total ->
                    _mushafImages.value = _mushafImages.value.copy(progressDone = done, progressTotal = total)
                }
            }.getOrElse { -1 }
            val pages = MushafLineImages.cachedPageCount(ctx)
            val bytes = MushafLineImages.cacheSizeBytes(ctx)
            _mushafImages.value = _mushafImages.value.copy(downloading = false, cachedPages = pages, bytes = bytes)
            when {
                failed == 0 -> _events.emit("تم تنزيل جميع صفحات المصحف بالصور — يعمل الآن دون إنترنت")
                failed > 0 -> _events.emit("تعذّر تنزيل ${ArabicText.toEastern(failed)} صفحة — أعد المحاولة لاحقًا")
                else -> if (pages < MushafLineImages.PAGES) _events.emit("توقّف التنزيل عند ${ArabicText.toEastern(pages)} صفحة")
            }
        }
    }

    fun cancelMushafImagesDownload() {
        mushafImagesJob?.cancel()
        mushafImagesJob = null
        _mushafImages.value = _mushafImages.value.copy(downloading = false)
        refreshMushafImagesInfo()
    }

    /** حذف صور الصفحات المحفوظة (تُنزَّل مرة أخرى عند الحاجة). */
    fun clearMushafImages() {
        cancelMushafImagesDownload()
        viewModelScope.launch(Dispatchers.IO) {
            MushafLineImages.clear(getApplication<Application>())
            _mushafImages.value = MushafImagesInfo()
            _events.emit("تم حذف صور صفحات المصحف المحفوظة")
        }
    }

    /** رسالة السقوط للرسم العثماني تُعرض مرة واحدة فقط لكل جلسة. */
    @Volatile private var imlaaFallbackNotified = false

    @Volatile
    private var script: String = "imlaa"

    // ── نسخة حيّة (متزامنة) من إعدادات القراءة تُقرأ لحظة النقر ──────────
    // تُحدَّث فور تغيّر المخزن، فتقرأ الأزرار القيمة الحالية من الـ ViewModel
    // بدل النسخة القديمة الملتقطة في التركيب — ما يصلح عدم استجابة النقر المتكرر.
    @Volatile private var curFontScale: Float = 0.80f
    @Volatile private var curLineSpacing: Float = 1.50f
    @Volatile private var curParagraphSpacing: Float = 1.0f
    @Volatile private var curFontFamily: String = "amiri"
    @Volatile private var curTashkeel: Boolean = true
    @Volatile private var curJustify: Boolean = true
    @Volatile private var curReaderTheme: String = "paper"
    @Volatile private var curShowMarkers: Boolean = true
    @Volatile private var curKeepScreenOn: Boolean = false
    @Volatile private var curShowTranslation: Boolean = false
    @Volatile private var curReadingMode: String = "mushaf"

    // مرآة فورية لآخر موضع قراءة محفوظ — تُقرأ لحظيًا (بلا تدفق) عند تبديل وضع العرض
    @Volatile private var curLastSurah: Int = 1
    @Volatile private var curLastAyah: Int = 1

    /** آخر موضع قراءة مؤكَّد كما هو محفوظ الآن (سورة، آية). */
    fun currentReadingPosition(): Pair<Int, Int> = curLastSurah to curLastAyah

    /** لقطة فورية لإعدادات القراءة كما هي مخزّنة الآن (بلا انتظار انتشار التدفق). */
    fun currentReaderSettings(): ReaderSettingsState = ReaderSettingsState(
        fontScale = curFontScale,
        lineSpacing = curLineSpacing,
        paragraphSpacing = curParagraphSpacing,
        fontFamily = curFontFamily,
        tashkeel = curTashkeel,
        justify = curJustify,
        readerTheme = curReaderTheme,
        showMarkers = curShowMarkers,
        keepScreenOn = curKeepScreenOn,
        showTranslation = curShowTranslation,
        readingMode = curReadingMode,
    )

    init {
        viewModelScope.launch { settings.quranScript.collect { script = it } }
        viewModelScope.launch { settings.fontScale.collect { curFontScale = it } }
        viewModelScope.launch { settings.lineSpacing.collect { curLineSpacing = it } }
        viewModelScope.launch { settings.paragraphSpacing.collect { curParagraphSpacing = it } }
        viewModelScope.launch { settings.fontFamily.collect { curFontFamily = it } }
        viewModelScope.launch { settings.tashkeel.collect { curTashkeel = it } }
        viewModelScope.launch { settings.justify.collect { curJustify = it } }
        viewModelScope.launch { settings.readerTheme.collect { curReaderTheme = it } }
        viewModelScope.launch { settings.showMarkers.collect { curShowMarkers = it } }
        viewModelScope.launch { settings.keepScreenOn.collect { curKeepScreenOn = it } }
        viewModelScope.launch { settings.showTranslation.collect { curShowTranslation = it } }
        viewModelScope.launch { settings.readingMode.collect { curReadingMode = it } }
        viewModelScope.launch { settings.lastSurah.collect { curLastSurah = it } }
        viewModelScope.launch { settings.lastAyah.collect { curLastAyah = it } }
    }

    // ── إعدادات ──────────────────────────────────────────────────
    val themeMode = settings.themeMode
    val fontScale = settings.fontScale
    val fontFamily = settings.fontFamily
    val tashkeel = settings.tashkeel
    val lineSpacing = settings.lineSpacing
    val paragraphSpacing = settings.paragraphSpacing
    val justify = settings.justify
    val readerTheme = settings.readerTheme
    val showMarkers = settings.showMarkers
    val keepScreenOn = settings.keepScreenOn
    val showTranslation = settings.showTranslation
    val readingMode = settings.readingMode
    val quranScript = settings.quranScript
    val lastSurah = settings.lastSurah
    val lastAyah = settings.lastAyah
    val lastPage = settings.lastPage
    val bookmarks = settings.bookmarks
    val savedReadingPositions = settings.savedReadingPositions

    private val _events = MutableSharedFlow<String>()
    val events: SharedFlow<String> = _events.asSharedFlow()

    private var searchJob: Job? = null
    private var historyJob: Job? = null
    private var bootJob: Job? = null
    private var surahJob: Job? = null

    /** سجل البحث في صفحة القرآن (الأحدث أولًا، بحد أقصى ٥٠٠ عبارة). */
    val searchHistory = settings.searchHistory

    /**
     * التجهيز عند فتح القرآن (تُنفّذ التنزيلات مرة واحدة فقط في أول فتح):
     *  ١) قاعدة البيانات (الرسم العثماني + الترجمة + القراء) من Google Drive.
     *  ٢) ملف القرآن بالرسم الإملائي (quran_imlaa.json) من Google Drive — يُحفظ على الجهاز.
     *  ٣) فهرس البحث المبني من النص الإملائي داخل القاعدة.
     *
     * فشل تنزيل الإملاء لا يوقف التطبيق: يُعرض رسم المصحف من القاعدة مع رسالة توضيحية،
     * وتُعاد المحاولة في التشغيل التالي أو عند اختيار «رسم إملائي» من الإعدادات.
     */
    fun startBootstrap() {
        if (bootJob?.isActive == true) return
        if (_bootstrap.value.stage == DownloadProgress.Stage.Ready && _surahs.value.isNotEmpty()) return
        bootJob = viewModelScope.launch {
            val onProgress: (DownloadProgress) -> Unit = { p ->
                _bootstrap.value = p
                _dbSize.value = app.database.sizeBytes()
            }
            // ١) قاعدة البيانات
            val dbOk = runCatching { app.database.ensureDownloaded(onProgress) }.getOrDefault(false)
            if (!dbOk) {
                if (_bootstrap.value.stage != DownloadProgress.Stage.Error) {
                    _bootstrap.value = DownloadProgress(
                        stage = DownloadProgress.Stage.Error,
                        error = "تعذر تجهيز قاعدة البيانات. تحقق من الاتصال وأعد المحاولة.",
                        message = "فشل التجهيز",
                    )
                }
                return@launch
            }
            // ٢) النسخة الإملائية (تُنزّل مرة واحدة ثم تُقرأ من الجهاز)
            val imlaaOk = ensureImlaa(onProgress)
            // ٣) فهرس البحث من النص الإملائي
            runCatching {
                app.database.ensureSearchIndex(
                    onProgress = onProgress,
                    imlaaTextOf = if (imlaaOk) { s, a -> ImlaaSource.textOf(s, a) } else null,
                )
            }
            _bootstrap.value = DownloadProgress(
                stage = DownloadProgress.Stage.Ready,
                message = "تم تجهيز المصحف بنجاح",
                bytesRead = app.database.sizeBytes(),
                totalBytes = app.database.sizeBytes(),
            )
            _dbSize.value = app.database.sizeBytes()
            loadCatalog()
            if (!imlaaOk && script == "imlaa") notifyImlaaFallback()
        }
    }

    /**
     * تحميل النص الإملائي (من الجهاز إن وُجد، وإلا تنزيله من Google Drive) مع عرض التقدم.
     * آمن تمامًا: لا يرمي استثناءات، ويُرجع `true` عند الجاهزية.
     */
    private suspend fun ensureImlaa(onProgress: ((DownloadProgress) -> Unit)?): Boolean {
        if (ImlaaSource.isLoaded) {
            _imlaaAvailable.value = true
            return true
        }
        val cached = ImlaaSource.isCached()
        onProgress?.invoke(
            DownloadProgress(
                stage = if (cached) DownloadProgress.Stage.Copying else DownloadProgress.Stage.Downloading,
                message = if (cached) "تحميل النسخة الإملائية من الجهاز…" else "تنزيل النسخة الإملائية (مرة واحدة)…",
                totalBytes = if (cached) 0L else ImlaaSource.EXPECTED_BYTES,
            ),
        )
        val result = withContext(Dispatchers.IO) {
            ImlaaSource.ensureLoaded { read, total ->
                onProgress?.invoke(
                    DownloadProgress(
                        // مرحلة مستقلة عن تنزيل قاعدة المصحف حتى تميّز الشاشة بين المرحلتين بوضوح
                        stage = DownloadProgress.Stage.Copying,
                        bytesRead = read,
                        totalBytes = total,
                        message = "تنزيل النسخة الإملائية… ${QuranDatabase.formatSize(read)}",
                    ),
                )
            }
        }
        val ok = result.isSuccess && ImlaaSource.isLoaded
        _imlaaAvailable.value = ok
        return ok
    }

    private suspend fun notifyImlaaFallback() {
        if (imlaaFallbackNotified) return
        imlaaFallbackNotified = true
        _events.emit("تعذر تنزيل النسخة الإملائية — يُعرض رسم المصحف مؤقتًا حتى يتوفر الاتصال")
    }

    /**
     * المتابعة بالنسخة الإملائية وحدها دون قاعدة البيانات (مسار الطوارئ عند فشل تنزيل القاعدة).
     * تعمل دون إنترنت إن كان ملف الإملاء منزّلًا سابقًا، وإلا تُنزّله (~١٫٣ م.ب) مرة واحدة.
     * لا ترمي استثناءات: الفشل يُعرض كحالة خطأ في شاشة التجهيز مع إمكان إعادة المحاولة.
     */
    fun useOfflineImlaa() {
        bootJob?.cancel()
        bootJob = viewModelScope.launch {
            _bootstrap.value = DownloadProgress(
                stage = DownloadProgress.Stage.Checking,
                message = "تجهيز النسخة الإملائية…",
            )
            val ok = ensureImlaa { p -> _bootstrap.value = p }
            if (!ok) {
                _bootstrap.value = DownloadProgress(
                    stage = DownloadProgress.Stage.Error,
                    error = "النسخة الإملائية غير منزّلة بعد على هذا الجهاز وتعذر تنزيلها (~١٫٣ م.ب). تُنزّل مرة واحدة ثم تعمل دون إنترنت — تحقق من الاتصال وأعد المحاولة.",
                    message = "لا توجد نسخة محلية بعد",
                )
                return@launch
            }
            _offlineImlaa.value = true
            _bootstrap.value = DownloadProgress(
                stage = DownloadProgress.Stage.Ready,
                message = "القراءة بالنسخة الإملائية المنزّلة",
            )
            loadCatalog()
            _events.emit("يعمل التطبيق الآن بالنسخة الإملائية المنزّلة دون قاعدة البيانات")
        }
    }

    /** إعادة تنزيل قاعدة البيانات من الصفر */
    fun reDownloadDatabase() {
        bootJob?.cancel()
        app.database.deleteLocal()
        _surahs.value = emptyList()
        _juzList.value = emptyList()
        _bootstrap.value = DownloadProgress(stage = DownloadProgress.Stage.Checking, message = "جاري إعادة التنزيل…")
        viewModelScope.launch { _events.emit("سيتم تنزيل المصحف من جديد") }
        startBootstrap()
    }

    private suspend fun loadCatalog() {
        _isLoading.value = true
        runCatching {
            _surahs.value = repo.getSurahs()
            _juzList.value = repo.getJuzList()
            _dbSize.value = app.database.sizeBytes()
            _offlineImlaa.value = !app.database.isReady()
            if (_verseOfDay.value == null) {
                // آية اليوم تحترم إعداد رسم النص (عثماني/إملائي)
                val v = repo.randomVerse()?.let { verse -> withScript(listOf(verse)).first() }
                _verseOfDay.value = v
                if (v != null) _verseOfDaySurah.value = repo.getSurah(v.surahNumber)
            }
        }
        _isLoading.value = false
    }

    suspend fun surahOf(number: Int): Surah? = repo.getSurah(number)

    suspend fun versesOfSurah(number: Int): List<Verse> = withScript(repo.getVerses(number))

    suspend fun versesOfPage(page: Int): List<Verse> = withScript(repo.getVersesByPage(page))

    fun loadSurah(number: Int, persist: Boolean = false) {
        if (_currentSurah.value?.number == number && _verses.value.isNotEmpty()) return
        surahJob?.cancel()
        // تصفير فوري للحالة: لا تُعرض آيات/رأس السورة السابقة ولو للحظة داخل شاشة السورة الجديدة
        _verses.value = emptyList()
        _currentSurah.value = repo.cachedSurah(number)
        _isLoading.value = true
        surahJob = viewModelScope.launch {
            val surah = repo.getSurah(number)
            val list = withScript(repo.getVerses(number))
            ensureActive()
            _currentSurah.value = surah
            _verses.value = list
            if (persist) settings.saveLastPosition(number, 1)
            _isLoading.value = false
        }
    }

    fun surahName(number: Int): String = repo.surahNameOf(number)

    fun rememberPosition(surah: Int, ayah: Int) {
        curLastSurah = surah
        curLastAyah = ayah
        viewModelScope.launch { settings.saveLastPosition(surah, ayah) }
    }

    fun setThemeMode(value: String) {
        viewModelScope.launch { settings.setThemeMode(value) }
    }

    fun setFontScale(value: Float) {
        val v = value.coerceIn(0.7f, 2.4f)
        curFontScale = v
        viewModelScope.launch { settings.setFontScale(v) }
    }

    fun setFontFamily(value: String) {
        curFontFamily = value
        viewModelScope.launch { settings.setFontFamily(value) }
    }

    fun setTashkeel(value: Boolean) {
        curTashkeel = value
        viewModelScope.launch { settings.setTashkeel(value) }
    }

    fun setLineSpacing(value: Float) {
        val v = value.coerceIn(0.7f, 2.2f)
        curLineSpacing = v
        viewModelScope.launch { settings.setLineSpacing(v) }
    }

    fun setParagraphSpacing(value: Float) {
        val v = value.coerceIn(0.5f, 2.5f)
        curParagraphSpacing = v
        viewModelScope.launch { settings.setParagraphSpacing(v) }
    }

    fun setJustify(value: Boolean) {
        curJustify = value
        viewModelScope.launch { settings.setJustify(value) }
    }

    fun setReaderTheme(value: String) {
        curReaderTheme = value
        viewModelScope.launch { settings.setReaderTheme(value) }
    }

    fun setShowMarkers(value: Boolean) {
        curShowMarkers = value
        viewModelScope.launch { settings.setShowMarkers(value) }
    }

    fun setKeepScreenOn(value: Boolean) {
        curKeepScreenOn = value
        viewModelScope.launch { settings.setKeepScreenOn(value) }
    }

    fun setShowTranslation(value: Boolean) {
        curShowTranslation = value
        viewModelScope.launch { settings.setShowTranslation(value) }
    }

    fun setReadingMode(value: String) {
        curReadingMode = value
        viewModelScope.launch { settings.setReadingMode(value) }
    }

    /** تبديل رسم النص: عثماني (رسم المصحف) أو إملائي */
    fun setQuranScript(value: String) {
        viewModelScope.launch {
            if (value == "imlaa" && !ImlaaSource.isLoaded) {
                // النسخة الإملائية غير محمّلة (فشل تنزيلها سابقًا): نحاول تنزيلها الآن مرة واحدة
                _events.emit(if (ImlaaSource.isCached()) "تحميل النسخة الإملائية…" else "تنزيل النسخة الإملائية (~١٫٣ م.ب) مرة واحدة…")
                val ok = ensureImlaa(null)
                if (!ok) {
                    _events.emit("تعذر تنزيل النسخة الإملائية — تحقق من الاتصال بالإنترنت. سيبقى رسم المصحف.")
                    return@launch
                }
                // أصبح الإملاء متاحًا: نبني فهرس البحث منه في الخلفية إن كان مبنيًا من العثماني
                launch {
                    runCatching {
                        app.database.ensureSearchIndex(onProgress = {}, imlaaTextOf = { s, a -> ImlaaSource.textOf(s, a) })
                    }
                }
            }
            settings.setQuranScript(value)
            script = value
            // إعادة عرض السورة الحالية بالرسم الجديد فورًا
            _currentSurah.value?.let { s ->
                _verses.value = withScript(repo.getVerses(s.number))
            }
            _verseOfDay.value = _verseOfDay.value?.let { old ->
                repo.getVerse(old.surahNumber, old.number)
                    ?.let { fresh -> withScript(listOf(fresh)).first() } ?: old
            }
            _events.emit(
                if (value == "imlaa") "تم تحويل النص إلى الرسم الإملائي" else "تم الرجوع إلى رسم المصحف",
            )
        }
    }

    /**
     * يستبدل نص الآيات بالرسم الإملائي إذا فعّله المستخدم.
     *
     * آمن تمامًا: إن لم يكن الإملاء محمّلًا يُحاول قراءته من الجهاز (دون شبكة)، وإن تعذر
     * يُعرض النص العثماني من القاعدة كما هو مع رسالة توضيحية واحدة — لا انهيار ولا تعلّق.
     */
    private suspend fun withScript(verses: List<Verse>): List<Verse> {
        if (script != "imlaa" || verses.isEmpty()) return verses
        if (!ImlaaSource.isLoaded) {
            val loaded = withContext(Dispatchers.IO) { runCatching { ImlaaSource.loadFromCache() }.getOrDefault(false) }
            _imlaaAvailable.value = loaded
            if (!loaded) {
                notifyImlaaFallback()
                return verses
            }
        }
        return verses.map { v ->
            ImlaaSource.textOf(v.surahNumber, v.number)?.let { v.copy(textAr = it) } ?: v
        }
    }

    fun saveReadingPosition(page: Int, surahNumber: Int, surahName: String, ayah: Int = 1, note: String = "") {
        viewModelScope.launch {
            val quarter = QuranStructure.quarterIndexAt(surahNumber, ayah)
            val juz = QuranStructure.juzOfQuarter(quarter)
            val pos = SavedReadingPosition(
                id = java.util.UUID.randomUUID().toString(),
                page = page,
                surahNumber = surahNumber,
                surahNameAr = surahName,
                ayah = ayah,
                juz = juz,
                note = note,
                savedAt = System.currentTimeMillis(),
            )
            settings.saveReadingPosition(pos)
            _events.emit("تم حفظ موضع القراءة (صفحة ${ArabicText.toEastern(page)})")
        }
    }

    fun removeSavedReadingPosition(idOrPage: String) {
        viewModelScope.launch {
            settings.removeSavedReadingPosition(idOrPage)
            _events.emit("تم حذف الموضع المحفوظ")
        }
    }

    fun removeSavedReadingPositionByPage(page: Int) {
        viewModelScope.launch {
            settings.removeSavedReadingPositionByPage(page)
            _events.emit("تم إزالة حفظ الصفحة")
        }
    }

    fun clearSavedReadingPositions() {
        viewModelScope.launch {
            settings.clearSavedReadingPositions()
            _events.emit("تم مسح كافة الصفحات المحفوظة")
        }
    }

    fun toggleBookmark(verse: Verse, surahName: String) {
        viewModelScope.launch {
            settings.toggleBookmark(
                Bookmark(
                    surahNumber = verse.surahNumber,
                    ayah = verse.number,
                    textAr = verse.textAr,
                    surahNameAr = surahName,
                ),
            )
            _events.emit("تم تحديث المفضلة")
        }
    }

    fun updateBookmarkNote(bookmark: Bookmark, note: String) {
        viewModelScope.launch {
            settings.updateBookmarkNote(bookmark, note)
            _events.emit(if (note.isBlank()) "تم حذف الملاحظة" else "تم حفظ الملاحظة")
        }
    }

    /** مسح الآيات المحفوظة وحدها — لا تتأثر الصفحات ولا التلاوات ولا القراء. */
    fun clearBookmarks(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            settings.clearBookmarks()
            _events.emit("تم مسح الآيات المحفوظة")
            onDone()
        }
    }

    /** مسح التلاوات المفضّلة وحدها — لا تتأثر بقية المحفوظات ولا الملفات المنزّلة. */
    fun clearFavRecitations(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            settings.clearFavRecitations()
            _events.emit("تم مسح التلاوات المفضّلة")
            onDone()
        }
    }

    /** مسح القراء المفضّلين وحدهم — لا تتأثر بقية المحفوظات ولا الملفات المنزّلة. */
    fun clearFavReciters(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            settings.clearFavReciters()
            _events.emit("تم مسح القراء المفضّلين")
            onDone()
        }
    }

    // ── النسخ الاحتياطي للمحفوظات (تصدير/استيراد JSON) ─────────────────────

    private val backupJson = kotlinx.serialization.json.Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    /** بناء محتوى ملف النسخة الاحتياطية من جميع قوائم المحفوظات الحالية. */
    private suspend fun buildBackupFile(): Pair<String, Int> {
        val payload = QuranBookmarksPayload(
            savedPages = settings.getSavedPositionsOnce(),
            verses = settings.getBookmarksOnce(),
            recitations = settings.getFavRecitationsOnce(),
            reciters = settings.getFavRecitersOnce(),
        )
        val file = BookmarksBackupFile(
            exportedAt = System.currentTimeMillis(),
            quran = payload,
        )
        return backupJson.encodeToString(BookmarksBackupFile.serializer(), file) to payload.totalCount
    }

    /** اسم افتراضي مقترح لملف التصدير. */
    fun suggestedBackupFileName(): String {
        val stamp = java.text.SimpleDateFormat("yyyy-MM-dd_HHmm", java.util.Locale.US)
            .format(java.util.Date())
        return "quran-bookmarks-$stamp.json"
    }

    /** تصدير جميع المحفوظات إلى ملف JSON اختاره المستخدم. */
    fun exportBookmarksTo(uri: android.net.Uri) {
        viewModelScope.launch {
            runCatching {
                val (content, count) = buildBackupFile()
                withContext(Dispatchers.IO) {
                    val resolver = getApplication<Application>().contentResolver
                    val stream = resolver.openOutputStream(uri, "wt")
                        ?: resolver.openOutputStream(uri)
                        ?: throw IllegalStateException("تعذر فتح الملف للكتابة")
                    stream.use { out ->
                        out.write(content.toByteArray(Charsets.UTF_8))
                        out.flush()
                    }
                }
                count
            }.onSuccess { count ->
                _events.emit("تم تصدير المحفوظات (${ArabicText.toEastern(count)} عنصرًا) بصيغة JSON")
            }.onFailure {
                _events.emit("تعذر تصدير المحفوظات — تأكد من مكان الحفظ ثم أعد المحاولة")
            }
        }
    }

    /**
     * استيراد المحفوظات من ملف JSON مع التحقق من صحة الملف،
     * ودمج العناصر الجديدة فقط دون حذف الموجود ولا تكراره.
     */
    fun importBookmarksFrom(uri: android.net.Uri) {
        viewModelScope.launch {
            val raw = runCatching {
                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openInputStream(uri)?.use { input ->
                        input.readBytes().toString(Charsets.UTF_8)
                    } ?: throw IllegalStateException("تعذر فتح الملف")
                }
            }.getOrNull()

            if (raw.isNullOrBlank()) {
                _events.emit("تعذر قراءة الملف المحدَّد")
                return@launch
            }

            val parsed = runCatching {
                backupJson.decodeFromString(BookmarksBackupFile.serializer(), raw)
            }.getOrNull()

            if (parsed == null) {
                _events.emit("الملف غير صالح — يُتوقع ملف JSON صادر من «تصدير المحفوظات»")
                return@launch
            }
            val payload = parsed.quran
            if (payload.isEmpty) {
                _events.emit("لا توجد محفوظات داخل الملف — لم يتغيّر شيء")
                return@launch
            }

            runCatching {
                val (pages, pagesOutcome) = BookmarksMerge.mergePages(
                    settings.getSavedPositionsOnce(), payload.savedPages,
                )
                val (verses, versesOutcome) = BookmarksMerge.mergeVerses(
                    settings.getBookmarksOnce(), payload.verses,
                )
                val (recitations, recitationsOutcome) = BookmarksMerge.mergeRecitations(
                    settings.getFavRecitationsOnce(), payload.recitations,
                )
                val (reciters, recitersOutcome) = BookmarksMerge.mergeReciters(
                    settings.getFavRecitersOnce(), payload.reciters,
                )
                settings.replaceSavedReadingPositions(pages)
                settings.replaceBookmarks(verses)
                settings.replaceFavRecitations(recitations)
                settings.replaceFavReciters(reciters)
                val added = pagesOutcome.added + versesOutcome.added +
                    recitationsOutcome.added + recitersOutcome.added
                val dup = pagesOutcome.skippedDuplicates + versesOutcome.skippedDuplicates +
                    recitationsOutcome.skippedDuplicates + recitersOutcome.skippedDuplicates
                added to dup
            }.onSuccess { (added, dup) ->
                _events.emit(
                    when {
                        added == 0 -> "جميع محفوظات الملف موجودة مسبقًا (${ArabicText.toEastern(dup)} عنصرًا)"
                        dup == 0 -> "تم استيراد ${ArabicText.toEastern(added)} عنصرًا إلى المحفوظات"
                        else -> "تم استيراد ${ArabicText.toEastern(added)} عنصرًا وتجاهل ${ArabicText.toEastern(dup)} مكرّرًا"
                    },
                )
            }.onFailure {
                _events.emit("تعذر استيراد المحفوظات — الملف قد يكون تالفًا")
            }
        }
    }

    // ── ذاكرة موضع التمرير في القارئ (تبقى ما دام التطبيق حيًا) ─────────────
    // تُحفظ لكل وضع عرض (مصحف/سورة/قائمة) آخر فهرس عنصر ظاهر مع إزاحته
    // حتى يعود المستخدم إلى نفس النقطة بدقة بعد التنقل بين الشاشات.
    private val readerScroll = java.util.concurrent.ConcurrentHashMap<String, Pair<Int, Int>>()

    fun rememberReaderScroll(key: String, index: Int, offset: Int) {
        if (index < 0) return
        readerScroll[key] = index to offset.coerceAtLeast(0)
    }

    fun savedReaderScroll(key: String): Pair<Int, Int>? = readerScroll[key]

    fun onSearchQuery(q: String) {
        _searchQuery.value = q
        searchJob?.cancel()
        // سجل البحث مستقل عن البحث الفوري: تُحفظ العبارة فقط بعد توقف المستخدم
        // عن الكتابة ٥ ثوانٍ كاملة، حتى لا يُحفظ كل حرف أثناء الكتابة.
        historyJob?.cancel()
        val term = q.trim()
        if (ArabicText.normalize(term).length >= 2) {
            historyJob = viewModelScope.launch {
                delay(SEARCH_HISTORY_DELAY_MS)
                settings.addSearchHistory(term)
            }
        }
        if (ArabicText.normalize(q).length < 2) {
            _searchResults.value = emptyList()
            _searching.value = false
            return
        }
        searchJob = viewModelScope.launch {
            delay(200)
            _searching.value = true
            // البحث من فهرس القاعدة (المبني من النص الإملائي) والنتائج بالرسم الذي يقرأ به المستخدم
            val effectiveScript = if (script == "imlaa" && (ImlaaSource.isLoaded || !app.database.isReady())) "imlaa" else "uthmani"
            _searchResults.value = runCatching { repo.search(q, script = effectiveScript) }.getOrDefault(emptyList())
            _searching.value = false
        }
    }

    /** حذف عبارة واحدة من سجل البحث. */
    fun removeSearchHistoryItem(term: String) {
        viewModelScope.launch { settings.removeSearchHistory(term) }
    }

    /** مسح سجل البحث بالكامل. */
    fun clearSearchHistory() {
        historyJob?.cancel()
        viewModelScope.launch {
            settings.clearSearchHistory()
            _events.emit("تم مسح سجل البحث")
        }
    }

    fun refreshVerseOfDay() {
        viewModelScope.launch {
            // آية اليوم تحترم إعداد رسم النص (عثماني/إملائي)
            val v = repo.randomVerse()?.let { verse -> withScript(listOf(verse)).first() }
            _verseOfDay.value = v
            if (v != null) _verseOfDaySurah.value = repo.getSurah(v.surahNumber)
        }
    }

    /** وصف موضع الآية: الجزء والحزب والربع والصفحة */
    fun positionLabel(surah: Int, ayah: Int): String {
        val q = QuranStructure.quarterIndexAt(surah, ayah)
        val juz = QuranStructure.juzOfQuarter(q)
        val hizb = QuranStructure.hizbOfQuarter(q)
        val page = QuranStructure.pageIndexAt(surah, ayah)
        return "الجزء ${ArabicText.toEastern(juz)} • الحزب ${ArabicText.toEastern(hizb)} • الربع ${ArabicText.toEastern(q)} • صفحة ${ArabicText.toEastern(page)}"
    }

    fun pageOf(surah: Int, ayah: Int): Int = QuranStructure.pageIndexAt(surah, ayah)

    private companion object {
        /** مدة توقف المستخدم عن الكتابة قبل حفظ العبارة في سجل البحث (٥ ثوانٍ). */
        const val SEARCH_HISTORY_DELAY_MS = 5_000L
    }
}
