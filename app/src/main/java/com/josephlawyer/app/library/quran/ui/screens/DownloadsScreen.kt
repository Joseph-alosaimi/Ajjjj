package com.josephlawyer.app.library.quran.ui.screens

/**
 * ===================== تجزئة DownloadsScreen =====================
 * كان هذا الملف يتجاوز 2000 سطر. قُسّم إلى ملفات متخصصة داخل الحزمة نفسها،
 * بلا أي تغيير في المنطق أو التصميم أو السلوك:
 *   • DownloadsScreen.kt          — الشاشة الرئيسية وحالتها ونماذجها.
 *   • DownloadsStorageSection.kt  — بطاقة التخزين ونافذة اختيار مكان الحفظ.
 *   • DownloadsReciterSection.kt  — قسم القرّاء واختيارهم وأزرارهم السريعة.
 *   • DownloadsSurahSection.kt    — قسم السور وصفوف التنزيل.
 *   • DownloadsComponents.kt      — البحث المصغّر وشريط التنزيل النشط والحالة الفارغة.
 *   • DownloadsFormat.kt          — تنسيق الأرقام والأحجام والسرعات.
 */

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.josephlawyer.app.library.quran.data.ArabicText
import com.josephlawyer.app.library.quran.data.DownloadState
import com.josephlawyer.app.library.quran.data.ImlaaSource
import com.josephlawyer.app.library.quran.data.Reciter
import com.josephlawyer.app.library.quran.data.StorageOption
import com.josephlawyer.app.library.quran.viewmodel.PlayerViewModel
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/**
 * شاشة تنزيلات التلاوة الشاملة والاحترافية (RTL)
 * ────────────────────────────────────────────────────────────────────────────
 * - الصفحة بالكامل قابلة للتمرير بسلاسة وسرعة فائقة.
 * - شريط بحث مدمج للقراء والسور مع بقائه ظاهرًا حتى مع ظهور لوحة المفاتيح.
 * - فلترة متقدمة: القراء (الكل / المفضلة / المحملة) - السور (الكل / المحملة / غير المحملة).
 * - بطاقة ملخص فورية للتخزين مع إمكانية مسح الكل أو تنزيل الكل بنقرة واحدة.
 * - تنزيل متزامن دقيق، إيقاف، استئناف، إلغاء، وإعادة محاولة.
 * - تمييز بصري للقارئ والسورة المشغلة حالياً.
 */
@Composable
fun DownloadsScreen(
    playerVm: PlayerViewModel,
    reciters: List<Reciter>,
    initialReciterId: Int? = null,
    onBack: () -> Unit = {},
) {

    // ── مكان حفظ التلاوات ─────────────────────────────────────────────────────
    val storageInfo by playerVm.storageInfo.collectAsStateWithLifecycle()
    val isMigrating by playerVm.isMigrating.collectAsStateWithLifecycle()
    val migrationProgress by playerVm.migrationProgress.collectAsStateWithLifecycle()
    var showStoragePicker by remember { mutableStateOf(false) }
    var storageOptions by remember { mutableStateOf<List<StorageOption>>(emptyList()) }
    var loadingStorageOptions by remember { mutableStateOf(false) }
    var storageRefreshTick by remember { mutableIntStateOf(0) }
    var moveExistingOnChange by remember { mutableStateOf(true) }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            playerVm.setAudioStorageFolder(uri, moveExistingOnChange)
            storageRefreshTick++
        }
    }

    LaunchedEffect(showStoragePicker, storageInfo.id, storageRefreshTick) {
        if (!showStoragePicker) return@LaunchedEffect
        loadingStorageOptions = true
        storageOptions = playerVm.storageOptions()
        loadingStorageOptions = false
    }

    // القارئ والسورة والمفضلة المشغلة حالياً
    val currentReciter by playerVm.currentReciter.collectAsStateWithLifecycle()
    val playingSurah by playerVm.surahNumber.collectAsStateWithLifecycle()
    val isPlaying by playerVm.isPlaying.collectAsStateWithLifecycle()
    val favReciters by playerVm.favReciters.collectAsStateWithLifecycle(initialValue = emptySet())
    val dualVerificationResult by playerVm.dualVerificationState.collectAsStateWithLifecycle()
    val incompleteCount by playerVm.incompleteDownloadsCount.collectAsStateWithLifecycle()
    val pausedCount by playerVm.pausedDownloadsCount.collectAsStateWithLifecycle()
    val isVerifying by playerVm.isVerifying.collectAsStateWithLifecycle()
    val indexReady by playerVm.indexReady.collectAsStateWithLifecycle()
    val downloadStats by playerVm.downloadStats.collectAsStateWithLifecycle()

    // القارئ المختار في صفحة التنزيلات = القارئ النشط في المشغّل (مصدر بيانات واحد مشترك)
    val favRecitations by playerVm.favRecitations.collectAsStateWithLifecycle(initialValue = emptyList())
    val effectiveReciter = remember(currentReciter?.id, reciters) {
        currentReciter
            ?: reciters.firstOrNull { it.id == initialReciterId }
            ?: reciters.firstOrNull()
    }
    val selectedReciterId = effectiveReciter?.id

    // مراقبة حالة التنزيل الإجمالية للقارئ
    val downloadSummaryFlow = remember(effectiveReciter?.id) {
        effectiveReciter?.let { playerVm.observeDownload(it) }
    }
    val initialSummary = remember { DownloadState() }
    val downloadSummary = downloadSummaryFlow?.collectAsStateWithLifecycle(initialValue = initialSummary)?.value ?: initialSummary

    // كل الإحصاءات تأتي من فهرس الذاكرة (O(1)) بدل مسح القرص عند كل تغيّر
    val catalogVersion by playerVm.catalogVersion.collectAsStateWithLifecycle()

    val countsByReciter = downloadStats.countsByReciter
    val totalStorageBytes = downloadStats.totalBytes

    val downloadedSet = remember(effectiveReciter?.id, catalogVersion) {
        effectiveReciter?.let { playerVm.downloadedSurahSet(it.id) } ?: emptySet()
    }
    val currentReciterStorageBytes = remember(effectiveReciter?.id, catalogVersion) {
        effectiveReciter?.let { playerVm.sizeOf(it) } ?: 0L
    }

    // حالات البحث والتبويبات
    var reciterSearchQuery by remember { mutableStateOf("") }
    var reciterFilterTab by remember { mutableStateOf(ReciterFilterTab.ALL) }
    var surahSearchQuery by remember { mutableStateOf("") }
    var surahFilterTab by remember { mutableStateOf(SurahFilterTab.ALL) }

    // نوافذ الحوار للتأكيد
    var showDeleteAllDialog by remember { mutableStateOf(false) }
    var surahToDelete by remember { mutableStateOf<Int?>(null) }
    var showDownloadAllConfirm by remember { mutableStateOf(false) }

    // تحميل القراء فوراً عند الدخول إذا كانت القائمة فارغة
    LaunchedEffect(reciters.isEmpty()) {
        if (reciters.isEmpty()) {
            playerVm.loadReciters()
        }
    }

    // قائمة القراء بعد التصفية والبحث — ترتيب أبجدي ثابت بحسب الاسم:
    // لا يتغيّر موضع القارئ عند تفضيله أو اختياره أو تحميل تلاواته.
    val filteredReciters by remember(reciters, reciterSearchQuery, reciterFilterTab, favReciters, countsByReciter) {
        derivedStateOf {
            reciters
                .filter { r ->
                    val matchesQuery = reciterSearchQuery.isBlank() ||
                        r.nameAr.contains(reciterSearchQuery, ignoreCase = true) ||
                        r.nameEn.contains(reciterSearchQuery, ignoreCase = true) ||
                        r.rewayaAr.contains(reciterSearchQuery, ignoreCase = true)

                    val matchesTab = when (reciterFilterTab) {
                        ReciterFilterTab.ALL -> true
                        ReciterFilterTab.FAVORITES -> r.id in favReciters
                        ReciterFilterTab.DOWNLOADED -> (countsByReciter[r.id] ?: 0) > 0
                    }

                    matchesQuery && matchesTab
                }
                .sortedBy { it.nameAr }
        }
    }

    // جميع سور القرآن الـ 114 — من الفهرس المحمّل أو الفهرس الثابت المدمج (لا اتصال شبكي على الخيط الرئيسي)
    val allSurahNames = remember {
        ImlaaSource.surahs.map { s ->
            SurahItemData(
                number = s.number,
                nameAr = s.nameAr,
                typeAr = s.revelationAr,
                ayahCount = s.versesCount,
            )
        }
    }

    // قائمة السور بعد التصفية والبحث
    val filteredSurahs by remember(allSurahNames, surahSearchQuery, surahFilterTab, downloadedSet) {
        derivedStateOf {
            allSurahNames.filter { s ->
                val isDownloaded = s.number in downloadedSet
                val matchesQuery = surahSearchQuery.isBlank() ||
                    s.nameAr.contains(surahSearchQuery, ignoreCase = true) ||
                    s.number.toString().contains(surahSearchQuery) ||
                    ArabicText.toEastern(s.number).contains(surahSearchQuery)

                val matchesTab = when (surahFilterTab) {
                    SurahFilterTab.ALL -> true
                    SurahFilterTab.DOWNLOADED -> isDownloaded
                    SurahFilterTab.NOT_DOWNLOADED -> !isDownloaded
                }

                matchesQuery && matchesTab
            }
        }
    }

    val listState = rememberLazyListState()

    // عند مغادرة الشاشة تُحرَّر حالات الصفوف غير النشطة (لا تنزيل جارٍ) من الذاكرة
    DisposableEffect(Unit) {
        onDispose { playerVm.trimIdleDownloadStates() }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 240.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // ─────────────────────────────────────────────────────────────
                // 1. بطاقة إحصائيات التخزين ومسار الملفات
                // ─────────────────────────────────────────────────────────────
                item(key = "storage_header") {
                    StorageHeaderCard(
                        totalDownloadedSurahs = countsByReciter.values.sum(),
                        totalStorageBytes = totalStorageBytes,
                        currentReciter = effectiveReciter,
                        currentReciterDownloaded = downloadedSet.size,
                        currentReciterBytes = currentReciterStorageBytes,
                        storageInfo = storageInfo,
                        indexReady = indexReady,
                        onChangeStorage = { showStoragePicker = true },
                        isVerifying = isVerifying,
                        verificationResult = dualVerificationResult,
                        incompleteCount = maxOf(incompleteCount, pausedCount),
                        onRunVerification = { playerVm.runDualVerification() },
                        onResumeIncomplete = { playerVm.resumeIncompleteDownloads() },
                    )
                }

                // ─────────────────────────────────────────────────────────────
                // 2. قسم اختيار القارئ (بحث + تبويبات + قائمة أفقية/شبكية مدمجة)
                // ─────────────────────────────────────────────────────────────
                item(key = "reciter_section_header") {
                    ReciterSectionHeader(
                        reciterSearchQuery = reciterSearchQuery,
                        onSearchChange = { reciterSearchQuery = it },
                        currentFilterTab = reciterFilterTab,
                        onTabSelect = { reciterFilterTab = it },
                        totalMatching = filteredReciters.size,
                    )
                }

                item(key = "reciters_horizontal_list") {
                    RecitersSelector(
                        reciters = filteredReciters,
                        selectedId = selectedReciterId,
                        playingId = currentReciter?.id,
                        isPlaying = isPlaying,
                        favIds = favReciters,
                        countsByReciter = countsByReciter,
                        onSelect = { r ->
                            // يصبح فورًا القارئ النشط في المشغّل وجميع الصفحات —
                            // دون بدء أي صوت من تلقاء نفسه أثناء تصفّح إدارة التنزيلات
                            playerVm.setReciter(r, autoPlay = false)
                        },
                        onToggleFav = { id ->
                            playerVm.toggleFavReciter(id)
                        },
                    )
                }

                // ─────────────────────────────────────────────────────────────
                // 3. شريط الإجراءات السريعة للقارئ المختار (تنزيل الكل / مسح الكل / إيقاف)
                // ─────────────────────────────────────────────────────────────
                if (effectiveReciter != null) {
                    item(key = "reciter_quick_actions") {
                        ReciterQuickActionsBar(
                            reciter = effectiveReciter,
                            downloadedCount = downloadedSet.size,
                            isAnyActive = downloadSummary.isAnyActive,
                            onDownloadAll = {
                                if (downloadedSet.size == 114) {
                                    // تم التنزيل مسبقاً
                                } else if (!storageInfo.available) {
                                    showStoragePicker = true
                                } else {
                                    showDownloadAllConfirm = true
                                }
                            },
                            onPauseAll = {
                                playerVm.pauseAllDownloads(effectiveReciter)
                            },
                            onResumeAll = {
                                playerVm.resumeAllDownloads(effectiveReciter)
                            },
                            onDeleteAll = {
                                if (downloadedSet.isNotEmpty()) {
                                    showDeleteAllDialog = true
                                }
                            },
                        )
                    }
                }

                // ─────────────────────────────────────────────────────────────
                // 4. بانر تنزيل حيّ يظهر عند وجود عمليات نشطة في الخلفية
                // ─────────────────────────────────────────────────────────────
                if (effectiveReciter != null && downloadSummary.isAnyActive) {
                    item(key = "active_download_banner") {
                        ActiveDownloadBanner(
                            summary = downloadSummary,
                            reciterName = effectiveReciter.nameAr,
                            onPauseAll = { playerVm.pauseAllDownloads(effectiveReciter) },
                            onResumeAll = { playerVm.resumeAllDownloads(effectiveReciter) },
                            onCancelAll = { playerVm.cancelDownloads(effectiveReciter) },
                        )
                    }
                }

                // ─────────────────────────────────────────────────────────────
                // 5. قسم السور (بحث فوري + تبويبات + قائمة السور بحالاتها)
                // ─────────────────────────────────────────────────────────────
                item(key = "surah_section_header") {
                    SurahSectionHeader(
                        surahSearchQuery = surahSearchQuery,
                        onSearchChange = { surahSearchQuery = it },
                        currentFilterTab = surahFilterTab,
                        onTabSelect = { surahFilterTab = it },
                        totalCount = filteredSurahs.size,
                        downloadedCount = downloadedSet.size,
                    )
                }

                if (effectiveReciter == null) {
                    item(key = "empty_reciter") {
                        EmptyStateView(
                            icon = Icons.Outlined.Person,
                            title = "يرجى اختيار قارئ",
                            subtitle = "اختر قارئاً من القائمة لعرض وإدارة تنزيلاته",
                        )
                    }
                } else if (filteredSurahs.isEmpty()) {
                    item(key = "empty_surahs") {
                        EmptyStateView(
                            icon = Icons.Outlined.AudioFile,
                            title = "لا توجد سور مطابقة",
                            subtitle = if (surahSearchQuery.isNotBlank()) "لا توجد سورة باسم أو رقم «$surahSearchQuery»" else "لا توجد سور ضمن هذا التصنيف",
                        )
                    }
                } else {
                    items(
                        items = filteredSurahs,
                        key = { "surah_${effectiveReciter.id}_${it.number}" },
                    ) { surah ->
                        val isCurrentPlaying = currentReciter?.id == effectiveReciter.id && playingSurah == surah.number
                        // كل صف يراقب حالته الخاصة فقط ← لا إعادة تركيب للقائمة كاملة
                        val itemFlow = remember(effectiveReciter.id, surah.number) {
                            playerVm.getSurahDownloadState(effectiveReciter.id, surah.number)
                        }

                        val isFavRecitation = favRecitations.any { it.reciterId == effectiveReciter.id && it.surahNumber == surah.number }
                        SurahDownloadRowItem(
                            surah = surah,
                            stateFlow = itemFlow,
                            fallbackDownloaded = surah.number in downloadedSet,
                            isPlaying = isCurrentPlaying && isPlaying,
                            isCurrentSurah = isCurrentPlaying,
                            isFavorite = isFavRecitation,
                            onToggleFavorite = {
                                playerVm.toggleFavRecitation(effectiveReciter.id, surah.number)
                            },
                            onPlay = {
                                playerVm.play(surah.number, effectiveReciter)
                            },
                            onStop = {
                                if (isCurrentPlaying && isPlaying) playerVm.togglePlayPause()
                            },
                            onDownload = {
                                playerVm.startDownload(effectiveReciter, surah.number)
                            },
                            onPause = {
                                playerVm.pauseDownload(effectiveReciter, surah.number)
                            },
                            onResume = {
                                playerVm.resumeDownload(effectiveReciter, surah.number)
                            },
                            onRetry = {
                                playerVm.retryDownload(effectiveReciter, surah.number)
                            },
                            onCancel = {
                                playerVm.cancelDownload(effectiveReciter, surah.number)
                            },
                            onDelete = {
                                surahToDelete = surah.number
                            },
                        )
                    }
                }
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // حوارات التأكيد
    // ─────────────────────────────────────────────────────────────────────────

    // نافذة اختيار مكان حفظ التلاوات
    if (showStoragePicker) {
        StoragePickerDialog(
            options = storageOptions,
            currentId = storageInfo.id,
            loading = loadingStorageOptions,
            isMigrating = isMigrating,
            migrationDone = migrationProgress.first,
            migrationTotal = migrationProgress.second,
            hasDownloads = downloadStats.totalFiles > 0,
            moveExisting = moveExistingOnChange,
            onMoveExistingChange = { moveExistingOnChange = it },
            onPick = { option ->
                if (option.id != storageInfo.id) {
                    if (moveExistingOnChange && downloadStats.totalFiles > 0) playerVm.migrateStorage(option.id)
                    else playerVm.selectStorage(option.id)
                }
                showStoragePicker = false
            },
            onChooseCustomFolder = { folderPicker.launch(null) },
            onDismiss = { showStoragePicker = false },
        )
    }

    // حوار حذف سورة واحدة
    val sNum = surahToDelete
    if (sNum != null && effectiveReciter != null) {
        val sName = allSurahNames.firstOrNull { it.number == sNum }?.nameAr ?: "سورة $sNum"
        AlertDialog(
            onDismissRequest = { surahToDelete = null },
            icon = { Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("حذف الملف الصوتي", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "هل أنت متأكد من رغبتك في حذف ملف «$sName» للقارئ ${effectiveReciter.nameAr} من جهازك؟",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        playerVm.deleteDownload(effectiveReciter, sNum)
                        surahToDelete = null
                    },
                ) {
                    Text("حذف", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { surahToDelete = null }) {
                    Text("إلغاء")
                }
            },
        )
    }

    // حوار حذف جميع سور القارئ
    if (showDeleteAllDialog && effectiveReciter != null) {
        AlertDialog(
            onDismissRequest = { showDeleteAllDialog = false },
            icon = { Icon(Icons.Outlined.DeleteSweep, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("حذف جميع التنزيلات", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "سيتم حذف جميع السور المحملة (${ArabicText.toEastern(downloadedSet.size)} سورة) للقارئ ${effectiveReciter.nameAr} وتفريغ المساحة من الذاكرة.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        playerVm.deleteAllDownloads(effectiveReciter)
                        showDeleteAllDialog = false
                    },
                ) {
                    Text("حذف الكل", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAllDialog = false }) {
                    Text("إلغاء")
                }
            },
        )
    }

    // حوار تأكيد تنزيل المصحف كاملاً
    if (showDownloadAllConfirm && effectiveReciter != null) {
        val remaining = 114 - downloadedSet.size
        AlertDialog(
            onDismissRequest = { showDownloadAllConfirm = false },
            icon = { Icon(Icons.Filled.CloudDownload, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("تنزيل المصحف كاملاً", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "سيتم تنزيل $remaining سورة متبقية بصوت القارئ ${effectiveReciter.nameAr} تباعاً وحفظها في مجلد التطبيق المخصص للتشغيل دون إنترنت.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDownloadAllConfirm = false
                        playerVm.startDownloadAll(effectiveReciter)
                    },
                ) {
                    Text("بدء التنزيل", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDownloadAllConfirm = false }) {
                    Text("إلغاء")
                }
            },
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// المكونات الفرعية للشاشة
// ─────────────────────────────────────────────────────────────────────────────

internal data class SurahItemData(
    val number: Int,
    val nameAr: String,
    val typeAr: String,
    val ayahCount: Int,
)

internal enum class ReciterFilterTab(val label: String) {
    ALL("الكل"),
    FAVORITES("المفضلة"),
    DOWNLOADED("المحمّلة"),
}

internal enum class SurahFilterTab(val label: String) {
    ALL("الكل"),
    DOWNLOADED("المحمّلة"),
    NOT_DOWNLOADED("غير المحمّلة"),
}
