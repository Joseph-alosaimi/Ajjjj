package com.josephlawyer.app.library.quran

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.josephlawyer.app.R
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.josephlawyer.app.library.quran.data.ArabicText
import com.josephlawyer.app.library.quran.data.DownloadProgress
import com.josephlawyer.app.library.quran.data.DownloadState
import com.josephlawyer.app.library.quran.data.FavoriteRecitation
import com.josephlawyer.app.library.quran.data.Reciter
import com.josephlawyer.app.library.quran.data.Verse
import com.josephlawyer.app.library.quran.ui.components.MiniPlayer
import com.josephlawyer.app.library.quran.ui.components.PlayerSheet
import com.josephlawyer.app.library.quran.ui.components.ReaderSettingsState
import com.josephlawyer.app.library.quran.ui.components.ReciterPickerSheet
import com.josephlawyer.app.library.quran.ui.screens.BookmarksScreen
import com.josephlawyer.app.library.quran.ui.screens.BootstrapScreen
import com.josephlawyer.app.library.quran.ui.screens.DownloadsScreen
import com.josephlawyer.app.library.quran.ui.screens.HomeScreen
import com.josephlawyer.app.library.quran.ui.screens.IndexScreen
import com.josephlawyer.app.library.quran.ui.screens.ReaderScreen
import com.josephlawyer.app.library.quran.ui.screens.SearchScreen
import com.josephlawyer.app.library.quran.ui.screens.SettingsScreen
import com.josephlawyer.app.library.quran.ui.screens.SurahListScreen
import com.josephlawyer.app.library.quran.viewmodel.PlayerViewModel
import com.josephlawyer.app.library.quran.viewmodel.QuranViewModel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** مدة ظهور رسائل التنبيه (Toast/Snackbar) داخل قسم القرآن: ثانية واحدة فقط. */
private const val SNACKBAR_MS = 1_000L

/** نمط وجهة صفحة القراءة (سورة/آية). */
private const val READER_ROUTE = "reader/{surah}/{ayah}"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuranMainApp(
    quranVm: QuranViewModel,
    playerVm: PlayerViewModel,
    onClose: () -> Unit,
) {
    val navController = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val bootstrap by quranVm.bootstrap.collectAsStateWithLifecycle()
    val surahs by quranVm.surahs.collectAsStateWithLifecycle()
    val juzList by quranVm.juzList.collectAsStateWithLifecycle()
    val verses by quranVm.verses.collectAsStateWithLifecycle()
    val currentSurah by quranVm.currentSurah.collectAsStateWithLifecycle()
    val loading by quranVm.isLoading.collectAsStateWithLifecycle()
    val query by quranVm.searchQuery.collectAsStateWithLifecycle()
    val results by quranVm.searchResults.collectAsStateWithLifecycle()
    val searching by quranVm.searching.collectAsStateWithLifecycle()
    val verseOfDay by quranVm.verseOfDay.collectAsStateWithLifecycle()
    val verseOfDaySurah by quranVm.verseOfDaySurah.collectAsStateWithLifecycle()
    val bookmarks by quranVm.bookmarks.collectAsStateWithLifecycle(initialValue = emptyList())
    val savedReadingPositions by quranVm.savedReadingPositions.collectAsStateWithLifecycle(initialValue = emptyList())
    val dbSize by quranVm.dbSize.collectAsStateWithLifecycle(initialValue = 0L)

    // إعدادات القراءة
    val themeMode by quranVm.themeMode.collectAsStateWithLifecycle(initialValue = "system")
    val fontScale by quranVm.fontScale.collectAsStateWithLifecycle(initialValue = 0.80f)
    val fontFamily by quranVm.fontFamily.collectAsStateWithLifecycle(initialValue = "amiri")
    val tashkeel by quranVm.tashkeel.collectAsStateWithLifecycle(initialValue = true)
    val lineSpacing by quranVm.lineSpacing.collectAsStateWithLifecycle(initialValue = 1.50f)
    val paragraphSpacing by quranVm.paragraphSpacing.collectAsStateWithLifecycle(initialValue = 1.0f)
    val justify by quranVm.justify.collectAsStateWithLifecycle(initialValue = true)
    val readerTheme by quranVm.readerTheme.collectAsStateWithLifecycle(initialValue = "paper")
    val showMarkers by quranVm.showMarkers.collectAsStateWithLifecycle(initialValue = true)
    val keepScreenOn by quranVm.keepScreenOn.collectAsStateWithLifecycle(initialValue = false)
    val showTranslation by quranVm.showTranslation.collectAsStateWithLifecycle(initialValue = false)
    val readingMode by quranVm.readingMode.collectAsStateWithLifecycle(initialValue = "mushaf")
    val quranScript by quranVm.quranScript.collectAsStateWithLifecycle(initialValue = "imlaa")
    val lastSurah by quranVm.lastSurah.collectAsStateWithLifecycle(initialValue = 1)
    val lastAyah by quranVm.lastAyah.collectAsStateWithLifecycle(initialValue = 1)

    // تثبيت كائن الإعدادات بـ remember لتجنب إعادة التركيب بلا داعٍ
    val readerSettings = remember(
        fontScale, lineSpacing, paragraphSpacing, fontFamily, tashkeel, justify, readerTheme, showMarkers, keepScreenOn, showTranslation, readingMode,
    ) {
        ReaderSettingsState(
            fontScale = fontScale,
            lineSpacing = lineSpacing,
            paragraphSpacing = paragraphSpacing,
            fontFamily = fontFamily,
            tashkeel = tashkeel,
            justify = justify,
            readerTheme = readerTheme,
            showMarkers = showMarkers,
            keepScreenOn = keepScreenOn,
            showTranslation = showTranslation,
            readingMode = readingMode,
        )
    }

    fun applyReaderSettings(mutator: ReaderSettingsState.() -> ReaderSettingsState) {
        val base = quranVm.currentReaderSettings()
        val new = base.mutator()
        if (new.fontScale != base.fontScale) quranVm.setFontScale(new.fontScale)
        if (new.lineSpacing != base.lineSpacing) quranVm.setLineSpacing(new.lineSpacing)
        if (new.paragraphSpacing != base.paragraphSpacing) quranVm.setParagraphSpacing(new.paragraphSpacing)
        if (new.fontFamily != base.fontFamily) quranVm.setFontFamily(new.fontFamily)
        if (new.tashkeel != base.tashkeel) quranVm.setTashkeel(new.tashkeel)
        if (new.justify != base.justify) quranVm.setJustify(new.justify)
        if (new.readerTheme != base.readerTheme) quranVm.setReaderTheme(new.readerTheme)
        if (new.showMarkers != base.showMarkers) quranVm.setShowMarkers(new.showMarkers)
        if (new.keepScreenOn != base.keepScreenOn) quranVm.setKeepScreenOn(new.keepScreenOn)
        if (new.showTranslation != base.showTranslation) quranVm.setShowTranslation(new.showTranslation)
        if (new.readingMode != base.readingMode) quranVm.setReadingMode(new.readingMode)
    }

    // التلاوة — نجمع هنا فقط الحالات بطيئة التغيّر.
    // الحالات سريعة التغيّر (الموضع/المدة/التقدّم) تُجمع داخل المكوّنات الصغيرة
    // أدناه حتى لا تُعاد تركيب الشاشة كاملة عدة مرات في الثانية.
    val reciters by playerVm.reciters.collectAsStateWithLifecycle()
    val reciter by playerVm.currentReciter.collectAsStateWithLifecycle()
    val favReciters by playerVm.favReciters.collectAsStateWithLifecycle(initialValue = emptySet())
    val favRecitations by playerVm.favRecitations.collectAsStateWithLifecycle(initialValue = emptyList())
    val speed by playerVm.speed.collectAsStateWithLifecycle()

    var showPlayerSheet by remember { mutableStateOf(false) }
    var showReciterSheet by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        quranVm.startBootstrap()
        playerVm.loadReciters()
    }
    LaunchedEffect(quranVm) {
        quranVm.events.collect { withTimeoutOrNull(SNACKBAR_MS) { snackbar.showSnackbar(it) } }
    }
    LaunchedEffect(playerVm) {
        playerVm.error.collect { withTimeoutOrNull(SNACKBAR_MS) { snackbar.showSnackbar(it) } }
    }
    LaunchedEffect(playerVm, "messages") {
        playerVm.message.collect { withTimeoutOrNull(SNACKBAR_MS) { snackbar.showSnackbar(it) } }
    }

    if (bootstrap.stage != DownloadProgress.Stage.Ready) {
        BackHandler(onBack = onClose)
        BootstrapScreen(
            progress = bootstrap,
            onStart = { quranVm.startBootstrap() },
            onRetry = { quranVm.startBootstrap() },
            onOffline = { quranVm.useOfflineImlaa() },
            onBack = onClose,
            imlaaCached = remember(bootstrap.stage) { quranVm.imlaaCached() },
        )
        return
    }

    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route.orEmpty()

    // وضع ملء الشاشة في صفحة القراءة: يُخفي شريط العنوان وشريط الإشعارات والشريط السفلي
    var readerFullscreen by rememberSaveable { mutableStateOf(false) }
    val isReaderRoute = currentRoute.startsWith("reader/")
    val readerImmersive = readerFullscreen && isReaderRoute
    LaunchedEffect(isReaderRoute) { if (!isReaderRoute) readerFullscreen = false }

    // عداد المحفوظات في شريط العنوان يشمل جميع المحفوظات: الصفحات والآيات والتلاوات والقراء
    val totalSavedCount = bookmarks.size + savedReadingPositions.size + favRecitations.size + favReciters.size

    /** هل توجد نسخة من الوجهة [route] داخل Back Stack حاليًا؟ */
    fun isInBackStack(route: String): Boolean =
        runCatching { navController.getBackStackEntry(route) }.isSuccess

    /**
     * فتح صفحة القراءة مع الحفاظ على مسار الرجوع الطبيعي:
     * - من الرئيسية/البحث/المحفوظات/الفهرس: تُضاف فوق الوجهة الحالية، فيعود الرجوع إليها
     *   (البحث ← القرآن ← رجوع = البحث).
     * - من داخل القارئ نفسه (سورة سابقة/تالية، الفهرس الداخلي…): تُستبدل نسخة القارئ الحالية
     *   بدل تراكم نسخ متكررة من صفحة القراءة.
     */
    fun openReader(surah: Int, ayah: Int = 1) {
        quranVm.loadSurah(surah)
        val onReader = navController.currentDestination?.route?.startsWith("reader/") == true
        navController.navigate("reader/$surah/$ayah") {
            if (onReader) popUpTo(READER_ROUTE) { inclusive = true }
            launchSingleTop = true
        }
    }

    /**
     * تنقّل بين الواجهات العلوية (المحفوظات/البحث/التنزيلات/الإعدادات…) بلا تراكم:
     * - إن كانت الوجهة مفتوحة بالفعل فلا شيء.
     * - إن كانت موجودة أسفل المكدس نعود إليها (بحالتها وموضعها المحفوظين) بدل فتح نسخة جديدة —
     *   فلا يتكوّن مكدس دائري (القرآن ← التلاوات ← القرآن ← التلاوات …).
     * - وإلا تُفتح فوق الوجهة الحالية، فيعود الرجوع إلى الوجهة السابقة الفعلية
     *   (القرآن ← التلاوات ← رجوع = القرآن) بدل القفز دائمًا إلى الرئيسية.
     */
    fun navTopLevel(route: String) {
        if (navController.currentDestination?.route == route) return
        if (isInBackStack(route)) {
            navController.popBackStack(route, inclusive = false)
        } else {
            navController.navigate(route) { launchSingleTop = true }
        }
    }

    val topTitle = when {
        currentRoute.startsWith("reader/") -> stringResource(R.string.quran_read_title)
        currentRoute == "search" -> stringResource(R.string.quran_search_title)
        currentRoute == "bookmarks" -> stringResource(R.string.quran_bookmarks_title)
        currentRoute == "settings" -> stringResource(R.string.quran_settings_title)
        currentRoute == "downloads" -> stringResource(R.string.quran_downloads_title)
        currentRoute == "surahs" -> stringResource(R.string.quran_surahs_title)
        currentRoute == "index" -> stringResource(R.string.quran_index_title)
        else -> stringResource(R.string.quran_title)
    }

    // الرجوع يتبع الوجهة السابقة الفعلية في Back Stack (لا قفز إجباري إلى الرئيسية)،
    // ومن الرئيسية يُغلق قسم القرآن.
    val handleBack: () -> Unit = {
        if (navController.previousBackStackEntry != null) {
            navController.popBackStack()
        } else {
            onClose()
        }
    }

    BackHandler(onBack = handleBack)

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        // ضبط رسائل التوست ضمن حدود الشاشة: لا تظهر خلف شريط التنقل السفلي للهاتف.
        snackbarHost = { SnackbarHost(snackbar, modifier = Modifier.navigationBarsPadding()) },
        // في وضع ملء الشاشة نؤلغي حواف النظام الآمنة حتى يمتد نص المصحف لكامل الشاشة
        contentWindowInsets = if (readerImmersive) WindowInsets(0, 0, 0, 0) else WindowInsets.safeDrawing,
        topBar = {
            if (!readerImmersive) TopAppBar(
                title = {
                    Text(
                        topTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = handleBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.quran_cd_back),
                        )
                    }
                },
                actions = {
                    IconButton(onClick = {
                        navTopLevel("bookmarks")
                    }) {
                        BadgedBox(badge = {
                            if (totalSavedCount > 0) Badge { Text(ArabicText.toEastern(totalSavedCount.coerceAtMost(99))) }
                        }) { Icon(Icons.Outlined.Bookmark, contentDescription = stringResource(R.string.quran_cd_bookmarks, totalSavedCount)) }
                    }
                    IconButton(onClick = {
                        navTopLevel("search")
                    }) {
                        Icon(Icons.Outlined.Search, contentDescription = stringResource(R.string.quran_cd_search))
                    }
                    IconButton(onClick = {
                        navTopLevel("downloads")
                    }) {
                        Icon(
                            Icons.Filled.CloudDownload,
                            contentDescription = stringResource(R.string.quran_cd_downloads),
                        )
                    }
                    IconButton(onClick = {
                        navTopLevel("settings")
                    }) {
                        Icon(Icons.Outlined.Settings, contentDescription = stringResource(R.string.quran_cd_settings))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        },
        bottomBar = {
            if (!readerImmersive) {
                QuranMiniPlayerBar(
                    playerVm = playerVm,
                    reciter = reciter,
                    surahNameOf = { quranVm.surahName(it) },
                    onOpen = { showPlayerSheet = true },
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "home",
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            composable("home") {
                HomeScreen(
                    surahs = surahs,
                    juzList = juzList,
                    lastSurah = lastSurah,
                    lastAyah = lastAyah,
                    lastPositionLabel = quranVm.positionLabel(lastSurah, lastAyah),
                    verseOfDay = verseOfDay,
                    verseOfDaySurah = verseOfDaySurah,
                    bookmarks = bookmarks,
                    savedCount = totalSavedCount,
                    onContinue = { openReader(lastSurah, lastAyah) },
                    onOpenSurah = { openReader(it) },
                    onOpenAyah = { s, a -> openReader(s, a) },
                    onOpenJuz = { openReader(it.startSurah, it.startAyah) },
                    onSearch = { navTopLevel("search") },
                    onBookmarks = { navTopLevel("bookmarks") },
                    onSurahs = { navTopLevel("surahs") },
                    onIndex = { navTopLevel("index") },
                    onRefreshVerse = { quranVm.refreshVerseOfDay() },
                )
            }
            composable("surahs") {
                SurahListScreen(
                    surahs = surahs,
                    onOpen = { openReader(it) },
                    onPlay = { playerVm.play(it) },
                )
            }
            composable("index") {
                IndexScreen(
                    juzList = juzList,
                    surahNameOf = { quranVm.surahName(it) },
                    onOpen = { s, a -> openReader(s, a) },
                )
            }
            composable("bookmarks") {
                BookmarksScreen(
                    bookmarks = bookmarks,
                    savedReadingPositions = savedReadingPositions,
                    favRecitations = favRecitations,
                    favReciterIds = favReciters,
                    reciters = reciters,
                    surahNameOf = { quranVm.surahName(it) },
                    onPlayRecitation = { rid, s ->
                        val r = playerVm.reciterById(rid)
                        if (r != null) playerVm.play(s, r)
                    },
                    onRemoveRecitation = { rid, s -> playerVm.removeFavRecitation(rid, s) },
                    onSelectReciter = { rid -> playerVm.reciterById(rid)?.let { playerVm.setReciter(it) } },
                    onRemoveFavReciter = { rid -> playerVm.toggleFavReciter(rid) },
                    onOpen = { s, a -> openReader(s, a) },
                    onOpenPage = { page, s, a -> openReader(s, a) },
                    onRemove = { b ->
                        quranVm.toggleBookmark(Verse(b.surahNumber, b.ayah, b.textAr, "", 0, 0, false), b.surahNameAr)
                    },
                    onRemoveSavedPosition = { id ->
                        quranVm.removeSavedReadingPosition(id)
                    },
                    onClearSavedPositions = { quranVm.clearSavedReadingPositions() },
                    onClearBookmarks = { quranVm.clearBookmarks() },
                    onClearRecitations = { quranVm.clearFavRecitations() },
                    onClearFavReciters = { quranVm.clearFavReciters() },
                    onUpdateNote = { bookmark, note -> quranVm.updateBookmarkNote(bookmark, note) },
                )
            }
            composable("search") {
                val searchHistory by quranVm.searchHistory.collectAsStateWithLifecycle(initialValue = emptyList())
                SearchScreen(
                    query = query,
                    results = results,
                    searching = searching,
                    history = searchHistory,
                    onQuery = { quranVm.onSearchQuery(it) },
                    onOpen = { s, a -> openReader(s, a) },
                    onRemoveHistory = { quranVm.removeSearchHistoryItem(it) },
                    onClearHistory = { quranVm.clearSearchHistory() },
                )
            }
            composable("settings") {
                val audioStorage by playerVm.storageInfo.collectAsStateWithLifecycle()
                val audioStats by playerVm.downloadStats.collectAsStateWithLifecycle()
                val mushafImages by quranVm.mushafImages.collectAsStateWithLifecycle()
                LaunchedEffect(Unit) { quranVm.refreshMushafImagesInfo() }
                SettingsScreen(
                    themeMode = themeMode,
                    settings = readerSettings,
                    script = quranScript,
                    mushafImagesCachedPages = mushafImages.cachedPages,
                    mushafImagesBytes = mushafImages.bytes,
                    mushafImagesDownloading = mushafImages.downloading,
                    mushafImagesProgress = mushafImages.fraction,
                    mushafImagesProgressDone = mushafImages.progressDone,
                    onDownloadMushafImages = { quranVm.downloadAllMushafImages() },
                    onCancelMushafImagesDownload = { quranVm.cancelMushafImagesDownload() },
                    onClearMushafImages = { quranVm.clearMushafImages() },
                    reciterName = reciter?.nameAr,
                    reciterRewaya = reciter?.rewayaAr,
                    reciterCount = reciters.size,
                    dbSizeBytes = dbSize,
                    playbackSpeed = speed,
                    bookmarksCount = bookmarks.size,
                    savedPagesCount = savedReadingPositions.size,
                    recitationsCount = favRecitations.size,
                    favRecitersCount = favReciters.size,
                    audioStorageTitle = audioStorage.title,
                    audioStoragePath = audioStorage.path,
                    audioDownloadedCount = audioStats.totalFiles,
                    audioTotalBytes = audioStats.totalBytes,
                    onOpenDownloads = {
                        navTopLevel("downloads")
                    },
                    onTheme = { quranVm.setThemeMode(it) },
                    onScript = { quranVm.setQuranScript(it) },
                    onSettingsChange = ::applyReaderSettings,
                    onPickReciter = { showReciterSheet = true },
                    onSpeed = { playerVm.setSpeed(it) },
                    onReDownload = { quranVm.reDownloadDatabase() },
                    onClearSavedPages = { quranVm.clearSavedReadingPositions() },
                    onClearBookmarks = { quranVm.clearBookmarks() },
                    onClearRecitations = { quranVm.clearFavRecitations() },
                    onClearFavReciters = { quranVm.clearFavReciters() },
                    backupFileName = { quranVm.suggestedBackupFileName() },
                    onExportBookmarks = { uri -> quranVm.exportBookmarksTo(uri) },
                    onImportBookmarks = { uri -> quranVm.importBookmarksFrom(uri) },
                )
            }
            composable("downloads") {
                DownloadsScreen(
                    playerVm = playerVm,
                    reciters = reciters,
                    initialReciterId = reciter?.id,
                    onBack = { navController.popBackStack() },
                )
            }
            composable(
                route = READER_ROUTE,
                arguments = listOf(
                    navArgument("surah") { type = NavType.IntType },
                    navArgument("ayah") { type = NavType.IntType },
                ),
            ) { entry ->
                val s = entry.arguments?.getInt("surah") ?: 1
                val a = entry.arguments?.getInt("ayah") ?: 1
                LaunchedEffect(s) {
                    if (currentSurah?.number != s) quranVm.loadSurah(s)
                }
                ReaderScreen(
                    surah = currentSurah,
                    verses = verses,
                    loading = loading,
                    settings = readerSettings,
                    script = quranScript,
                    bookmarks = bookmarks,
                    savedReadingPositions = savedReadingPositions,
                    juzList = juzList,
                    initialSurah = s,
                    initialAyah = a,
                    surahNameOf = { quranVm.surahName(it) },
                    pageVerses = { quranVm.versesOfPage(it) },
                    positionLabelOf = { sur, ay -> quranVm.positionLabel(sur, ay) },
                    pageOf = { sur, ay -> quranVm.pageOf(sur, ay) },
                    onBack = { navController.popBackStack() },
                    onSearch = { navTopLevel("search") },
                    onOpenSurah = { sr, ay -> openReader(sr, ay) },
                    fullscreen = readerImmersive,
                    onToggleFullscreen = { readerFullscreen = !readerFullscreen },
                    onScript = { quranVm.setQuranScript(it) },
                    onSettingsChange = ::applyReaderSettings,
                    onToggleBookmark = { v, name -> quranVm.toggleBookmark(v, name) },
                    onSaveReadingPosition = { page, surahNum, surahName, ayah ->
                        quranVm.saveReadingPosition(page, surahNum, surahName, ayah)
                    },
                    onUnsaveReadingPosition = { page -> quranVm.removeSavedReadingPositionByPage(page) },
                    savedScrollOf = { key -> quranVm.savedReaderScroll(key) },
                    onRememberScroll = { key, index, offset -> quranVm.rememberReaderScroll(key, index, offset) },
                    lastReadPositionOf = { quranVm.currentReadingPosition() },
                    onPlay = { playerVm.play(it) },
                    onPlayVerse = { v -> playerVm.playVerse(v.surahNumber, v.number) },
                    onRemember = { sur, ay -> quranVm.rememberPosition(sur, ay) },
                    onCopied = { msg -> scope.launch { withTimeoutOrNull(SNACKBAR_MS) { snackbar.showSnackbar(msg) } } },
                )
            }
        }
    }

    if (showPlayerSheet) {
        QuranPlayerSheetHost(
            playerVm = playerVm,
            reciter = reciter,
            favRecitations = favRecitations,
            surahNameOf = { quranVm.surahName(it) },
            onDismiss = { showPlayerSheet = false },
            onPickReciter = {
                showPlayerSheet = false
                showReciterSheet = true
            },
        )
    }
    if (showReciterSheet) {
        val stats by playerVm.downloadStats.collectAsStateWithLifecycle()
        ReciterPickerSheet(
            reciters = reciters,
            selectedId = reciter?.id,
            favIds = favReciters,
            onDismiss = { showReciterSheet = false },
            onSelect = {
                playerVm.setReciter(it)
                showReciterSheet = false
            },
            onToggleFav = { playerVm.toggleFavReciter(it) },
            downloadedCounts = stats.countsByReciter,
        )
    }
}

/**
 * شريط المشغّل المصغّر — يجمع حالات التشغيل السريعة داخلياً حتى تنحصر
 * إعادة التركيب عند تحديث الموضع في هذا المكوّن فقط.
 */
@Composable
private fun QuranMiniPlayerBar(
    playerVm: PlayerViewModel,
    reciter: Reciter?,
    surahNameOf: (Int) -> String,
    onOpen: () -> Unit,
) {
    val visible by playerVm.miniVisible.collectAsStateWithLifecycle()
    val playSurah by playerVm.surahNumber.collectAsStateWithLifecycle()
    val isPlaying by playerVm.isPlaying.collectAsStateWithLifecycle()
    val isPreparing by playerVm.isPreparing.collectAsStateWithLifecycle()
    val position by playerVm.position.collectAsStateWithLifecycle()
    val duration by playerVm.duration.collectAsStateWithLifecycle()
    val catalogVersion by playerVm.catalogVersion.collectAsStateWithLifecycle()

    val isDownloaded = remember(reciter?.id, playSurah, catalogVersion) {
        reciter?.let { playerVm.hasLocal(it, playSurah) } ?: false
    }

    MiniPlayer(
        visible = visible,
        reciter = reciter,
        surahName = surahNameOf(playSurah),
        surahNumber = playSurah,
        isPlaying = isPlaying,
        isPreparing = isPreparing,
        isDownloaded = isDownloaded,
        position = position,
        duration = duration,
        onToggle = { playerVm.togglePlayPause() },
        onNext = { playerVm.playNext() },
        onPrev = { playerVm.playPrev() },
        onOpen = onOpen,
        onClose = { playerVm.hideMini() },
    )
}

/** ورقة المشغّل الكاملة — تجمع حالتها بنفسها ولا تُعيد تركيب الشاشة الأم. */
@Composable
private fun QuranPlayerSheetHost(
    playerVm: PlayerViewModel,
    reciter: Reciter?,
    favRecitations: List<FavoriteRecitation>,
    surahNameOf: (Int) -> String,
    onDismiss: () -> Unit,
    onPickReciter: () -> Unit,
) {
    val playSurah by playerVm.surahNumber.collectAsStateWithLifecycle()
    val isPlaying by playerVm.isPlaying.collectAsStateWithLifecycle()
    val isPreparing by playerVm.isPreparing.collectAsStateWithLifecycle()
    val position by playerVm.position.collectAsStateWithLifecycle()
    val duration by playerVm.duration.collectAsStateWithLifecycle()
    val isRepeatSurah by playerVm.isRepeatSurah.collectAsStateWithLifecycle()
    val isShuffle by playerVm.isShuffle.collectAsStateWithLifecycle()
    val catalogVersion by playerVm.catalogVersion.collectAsStateWithLifecycle()

    val summaryFlow = remember(reciter?.id) { reciter?.let { playerVm.observeDownload(it) } }
    val initialSummary = remember { DownloadState() }
    val summary = summaryFlow?.collectAsStateWithLifecycle(initialValue = initialSummary)?.value ?: initialSummary

    val isDownloaded = remember(reciter?.id, playSurah, catalogVersion) {
        reciter?.let { playerVm.hasLocal(it, playSurah) } ?: false
    }
    val downloading = summary.isAnyActive && summary.currentDownloadingSurah == playSurah

    PlayerSheet(
        reciter = reciter,
        surahName = surahNameOf(playSurah),
        surahNumber = playSurah,
        isPlaying = isPlaying,
        isPreparing = isPreparing,
        position = position,
        duration = duration,
        isFav = reciter != null && favRecitations.any { it.reciterId == reciter.id && it.surahNumber == playSurah },
        onDismiss = onDismiss,
        onToggle = { playerVm.togglePlayPause() },
        onNext = { playerVm.playNext() },
        onPrev = { playerVm.playPrev() },
        onSeek = { playerVm.seekTo(it) },
        onPickReciter = onPickReciter,
        onToggleFav = { reciter?.let { playerVm.toggleFavRecitation(it.id, playSurah) } },
        onDownload = { reciter?.let { playerVm.startDownload(it, playSurah) } },
        isRepeat = isRepeatSurah,
        onToggleRepeat = { playerVm.toggleRepeatSurah() },
        isShuffle = isShuffle,
        onToggleShuffle = { playerVm.toggleShuffle() },
        isDownloaded = isDownloaded,
        downloadInProgress = downloading,
        downloadPercent = if (downloading) summary.currentProgressPercent else 0,
    )
}
