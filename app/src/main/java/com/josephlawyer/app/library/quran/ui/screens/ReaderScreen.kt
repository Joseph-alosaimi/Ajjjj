@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
package com.josephlawyer.app.library.quran.ui.screens

/**
 * ===================== تجزئة ReaderScreen =====================
 * كان هذا الملف يتجاوز 2200 سطر ويجمع الشاشة وكل مكوناتها. قُسّم إلى ملفات
 * متخصصة داخل الحزمة نفسها بلا أي تغيير في المنطق أو التصميم:
 *   • ReaderScreen.kt       — الشاشة الرئيسية وحالتها.
 *   • ReaderScrollbar.kt    — شريط التمرير الجانبي.
 *   • ReaderPageContent.kt  — أوضاع العرض (مصحف/سورة متصلة/قائمة آيات).
 *   • ReaderBottomBar.kt    — الشريط السفلي والأزرار العائمة.
 *   • ReaderDialogs.kt      — حوار الانتقال وورقة الفهرس.
 *   • ReaderPageMetrics.kt  — تقدير موضع الآية داخل الصفحة.
 */

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Close
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.rememberPagerState
import com.josephlawyer.app.library.quran.ui.components.MushafImagePager
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josephlawyer.app.library.quran.data.ArabicText
import com.josephlawyer.app.library.quran.data.Bookmark
import com.josephlawyer.app.library.quran.data.JuzInfo
import com.josephlawyer.app.library.quran.data.QuranStructure
import com.josephlawyer.app.library.quran.data.SavedReadingPosition
import com.josephlawyer.app.library.quran.data.Surah
import com.josephlawyer.app.library.quran.data.Verse
import com.josephlawyer.app.library.quran.ui.components.MushafStyle
import com.josephlawyer.app.library.quran.ui.components.ReaderSettingsSheet
import com.josephlawyer.app.library.quran.ui.components.ReaderSettingsState
import com.josephlawyer.app.library.quran.ui.components.VerseActionsSheet
import com.josephlawyer.app.library.quran.ui.components.selectionColorOf
import com.josephlawyer.app.library.quran.ui.theme.QuranFonts
import com.josephlawyer.app.library.quran.ui.theme.ReaderPalettes
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

internal const val PAGE_COUNT = 604

/** مدة عدم التفاعل قبل أن يصبح الزران شديدي الشفافية (٤ ثوانٍ). */
private const val CONTROLS_IDLE_MS = 4_000L

/** مفتاح وضع «رسم وتنسيق القرآن الكريم» (صفحات المصحف بالصور الأصلية) */
const val READING_MODE_IMAD = "imad"

/**
 * شاشة القراءة — أربعة أوضاع:
 * ١) «مصحف بالصفحات»: القرآن كامل متصلًا صفحةً صفحة كما في المصحف.
 * ٢) «السورة متصلة»: سورة كاملة بنص متصل غير مقطع.
 * ٣) «قائمة آيات»: كل آية في سطر مستقل مع الترجمة.
 * ٤) «رسم وتنسيق القرآن الكريم»: صفحات مصحف المدينة بصور الأسطر الأصلية (١٥ سطرًا، صفحة تملأ الشاشة،
 *    تقليب من اليمين إلى اليسار) مع فواصل الآيات وشارات السور المزخرفة.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ReaderScreen(
    surah: Surah?,
    verses: List<Verse>,
    loading: Boolean,
    settings: ReaderSettingsState,
    script: String,
    bookmarks: List<Bookmark>,
    savedReadingPositions: List<SavedReadingPosition> = emptyList(),
    juzList: List<JuzInfo> = emptyList(),
    initialSurah: Int,
    initialAyah: Int,
    surahNameOf: (Int) -> String,
    pageVerses: suspend (Int) -> List<Verse>,
    positionLabelOf: (Int, Int) -> String,
    pageOf: (Int, Int) -> Int,
    onBack: () -> Unit,
    onSearch: () -> Unit,
    onOpenSurah: (surah: Int, ayah: Int) -> Unit,
    onScript: (String) -> Unit,
    onSettingsChange: (ReaderSettingsState.() -> ReaderSettingsState) -> Unit,
    fullscreen: Boolean = false,
    onToggleFullscreen: () -> Unit = {},
    onToggleBookmark: (Verse, String) -> Unit,
    onSaveReadingPosition: (page: Int, surahNumber: Int, surahName: String, ayah: Int) -> Unit = { _, _, _, _ -> },
    onUnsaveReadingPosition: (page: Int) -> Unit = {},
    savedScrollOf: (key: String) -> Pair<Int, Int>? = { null },
    onRememberScroll: (key: String, index: Int, offset: Int) -> Unit = { _, _, _ -> },
    lastReadPositionOf: () -> Pair<Int, Int> = { 1 to 1 },
    onPlay: (Int) -> Unit,
    onPlayVerse: (Verse) -> Unit = { onPlay(it.surahNumber) },
    onRemember: (Int, Int) -> Unit,
    onCopied: (String) -> Unit,
) {
    val palette = ReaderPalettes.of(settings.readerTheme)
    val fontSize = 21f * settings.fontScale
    val lineHeight = fontSize * 1.72f * settings.lineSpacing
    val style = remember(palette, settings.fontScale, settings.lineSpacing, settings.paragraphSpacing, settings.fontFamily, settings.justify, settings.showMarkers, settings.tashkeel) {
        MushafStyle(
            fontSize = fontSize.sp,
            lineHeight = lineHeight.sp,
            paragraphSpacing = settings.paragraphSpacing,
            fontFamily = QuranFonts.familyOf(settings.fontFamily),
            ink = palette.ink,
            marker = palette.marker,
            header = palette.header,
            justify = settings.justify,
            showMarkers = settings.showMarkers,
            tashkeel = settings.tashkeel,
            // لون تمييز الآية المحدّدة بالنقر — نفس لون التحديد المستخدم في «صفحات المصحف»
            selection = selectionColorOf(palette),
        )
    }
    val bookmarkedKeys = remember(bookmarks) {
        bookmarks.map { it.surahNumber * 1000 + it.ayah }.toSet()
    }

    var selectedVerse by remember { mutableStateOf<Verse?>(null) }
    // مفتاح الآية المحدّدة (سورة×١٠٠٠+آية) — يُمرَّر لكل أوضاع العرض لتمييزها بنفس أسلوب «صفحات المصحف»
    val selectedVerseKey = selectedVerse?.let { it.surahNumber * 1000 + it.number }
    var showQuickSettings by remember { mutableStateOf(false) }
    var showJumpDialog by remember { mutableStateOf(false) }
    var showIndexSheet by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // ── قائمة الأزرار العائمة (حفظ الصفحة / الفهرس / تلاوة) — مخفية افتراضيًا ──
    var fabExpanded by remember { mutableStateOf(false) }

    // ── خمول الأزرار العائمة: بعد ٤ ثوانٍ بلا أي لمس للشاشة يصبح زرا القائمة والتكبير
    // شديدَي الشفافية، ويبقيان كذلك حتى أول تفاعل جديد فيعودان لشفافيتهما الطبيعية ──
    var lastInteractMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val controlsIdle by produceState(initialValue = false) {
        while (true) {
            val since = System.currentTimeMillis() - lastInteractMs
            if (since >= CONTROLS_IDLE_MS) {
                value = true
                val seen = lastInteractMs
                // يبقى الخمول حتى أي تفاعل جديد مع الشاشة
                snapshotFlow { lastInteractMs }.first { it != seen }
            } else {
                value = false
                delay(CONTROLS_IDLE_MS - since)
            }
        }
    }

    // إبقاء الشاشة مضاءة أثناء القراءة
    val view = LocalView.current
    DisposableEffect(settings.keepScreenOn) {
        view.keepScreenOn = settings.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }

    // وضع ملء الشاشة: إخفاء شريط الإشعارات وشرائط النظام أثناء القراءة الغامرة
    DisposableEffect(fullscreen) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        if (fullscreen) {
            controller?.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller?.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
        onDispose { controller?.show(WindowInsetsCompat.Type.systemBars()) }
    }

    // ── تحديد الصفحة الابتدائية ──
    val initialPage = remember(initialSurah, initialAyah) { pageOf(initialSurah, initialAyah) }
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = if (settings.readingMode == "mushaf") (initialPage - 1).coerceIn(0, PAGE_COUNT - 1) else 0,
    )
    // مقلّب صفحات وضع «رسم وتنسيق القرآن الكريم» (صفحة واحدة لكل شاشة)
    val pagerState = rememberPagerState(
        initialPage = (initialPage - 1).coerceIn(0, PAGE_COUNT - 1),
    ) { PAGE_COUNT }
    val isImad = settings.readingMode == READING_MODE_IMAD

    // صفحات السورة الحالية بالترتيب — تقابل مقاطع وضع «سور مفردة»
    val surahPages = remember(verses) { verses.map { it.page }.distinct() }

    // ── تمييز الآية المستهدفة مؤقتًا عند الفتح من البحث/المفضلة/الفهرس ──
    val targetKey = initialSurah * 1000 + initialAyah
    var highlightedAyahs by remember(targetKey) {
        mutableStateOf(if (initialAyah > 1) setOf(targetKey) else emptySet())
    }
    LaunchedEffect(highlightedAyahs) {
        if (highlightedAyahs.isNotEmpty()) {
            delay(6_000)
            highlightedAyahs = emptySet()
        }
    }

    // ذاكرة صفحات المصحف المحمّلة (مرفوعة إلى مستوى الشاشة): تُستخدم للعرض الفوري في MushafPager
    // ولتقدير الآية المقروءة فعليًا داخل الصفحة بحسب موضع التمرير (لا بداية الصفحة فقط).
    val mushafPages = remember(script) { mutableStateMapOf<Int, List<Verse>>() }

    // ── تتبع الموضع الحالي (الصفحة أو الآية) ──
    val currentVerse: Verse? by remember(settings.readingMode, verses, surahPages, mushafPages) {
        derivedStateOf {
            when (settings.readingMode) {
                READING_MODE_IMAD -> {
                    val idx = pagerState.currentPage.coerceIn(0, PAGE_COUNT - 1)
                    mushafPages[idx + 1]?.firstOrNull()
                        ?: QuranStructure.pageStarts.getOrNull(idx)?.let { (s, a) -> Verse(s, a, "", "", 0, idx + 1, false) }
                }
                "mushaf" -> {
                    val idx = listState.firstVisibleItemIndex.coerceIn(0, PAGE_COUNT - 1)
                    val pageVerses = mushafPages[idx + 1]
                    val itemSize = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == idx }?.size ?: 0
                    if (pageVerses != null && pageVerses.isNotEmpty() && itemSize > 0) {
                        // الآية عند أعلى الشاشة تقديرًا من نسبة التمرير داخل الصفحة (موزونة بطول الآيات)
                        val fraction = (listState.firstVisibleItemScrollOffset.toFloat() / itemSize).coerceIn(0f, 1f)
                        estimateVerseAtFraction(pageVerses, fraction)
                    } else {
                        QuranStructure.pageStarts.getOrNull(idx)?.let { (s, a) -> Verse(s, a, "", "", 0, 0, false) }
                    }
                }
                "surah" -> {
                    val chunkIdx = (listState.firstVisibleItemIndex - 1).coerceAtLeast(0)
                    val page = surahPages.getOrNull(chunkIdx)
                    if (page == null) verses.firstOrNull()
                    else verses.firstOrNull { it.page == page } ?: verses.firstOrNull()
                }
                else -> {
                    val idx = (listState.firstVisibleItemIndex - 1).coerceAtLeast(0)
                    verses.getOrNull(idx) ?: verses.firstOrNull()
                }
            }
        }
    }

    // مفتاح ذاكرة موضع التمرير لكل وضع عرض (يُحفظ في الـ ViewModel ليبقى بعد التنقل بين الشاشات)
    val scrollMemoryKey = when (settings.readingMode) {
        READING_MODE_IMAD -> "imad"
        "mushaf" -> "mushaf"
        "surah" -> "surah:${verses.firstOrNull()?.surahNumber ?: initialSurah}"
        else -> "list:${verses.firstOrNull()?.surahNumber ?: initialSurah}"
    }

    // ── التمرير الابتدائي وحفظ الموضع عند تبديل الأوضاع ──
    // rememberSaveable: عند العودة من شاشة أخرى (الإعدادات/المحفوظات/البحث…) لا نُعيد التمرير
    // إلى الموضع الابتدائي، بل يبقى المستخدم في نفس النقطة التي كان يقرأ فيها.
    var appliedScrollKey by rememberSaveable { mutableStateOf("") }
    // لقطة الموضع المقروء لحظة تبديل وضع العرض داخل القارئ — تُمنع
    // قراءة الموضع بتفسير الوضع الجديد قبل الاستقرار (منع القفز عند التبديل)
    var preSwitchPosition by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    // آخر فهرس استقررنا عليه برمجيًا — لتمييز الفتح الأول (لم يمرّر المستخدم بعد)
    var settledTarget by remember { mutableIntStateOf(-1) }
    LaunchedEffect(settings.readingMode, initialSurah, initialAyah, verses, surahPages) {
        // في وضع المصحف لا يعتمد الموضع على تحميل آيات السورة، فلا نربط المفتاح بها
        // (كان ذلك يسبّب قفزة مفاجئة إلى الصفحة الابتدائية بعد اكتمال تحميل السورة).
        val key = if (settings.readingMode == "mushaf" || settings.readingMode == READING_MODE_IMAD) "${settings.readingMode}:$initialSurah:$initialAyah"
        else "${settings.readingMode}:$initialSurah:$initialAyah:${verses.firstOrNull()?.surahNumber}"
        if (appliedScrollKey == key) return@LaunchedEffect
        // عند تبديل وضع العرض داخل القارئ نحافظ على الموضع الحالي بدل العودة للبداية
        val modeSwitched = appliedScrollKey.isNotEmpty()
        // الموضع الموثوق قبل التبديل: لقطة لحظة الضغط أولاً؛ ثم إن لم يمرّر المستخدم منذ التثبيت
        // البرمجي نثق بالفتح الابتدائي؛ وإلا آخر موضع محفوظ (عند التبديل من شاشة الإعدادات)
        val untouchedSinceSettle = settledTarget >= 0 && (
            if (appliedScrollKey.startsWith(READING_MODE_IMAD)) pagerState.currentPage == settledTarget && !pagerState.isScrollInProgress
            else listState.firstVisibleItemIndex == settledTarget && !listState.isScrollInProgress
            )
        val switchSnap = if (modeSwitched) {
            preSwitchPosition?.also { preSwitchPosition = null }
                ?: (if (untouchedSinceSettle) initialSurah to initialAyah else lastReadPositionOf())
        } else null
        val tSurah = if (modeSwitched) switchSnap?.first ?: currentVerse?.surahNumber ?: initialSurah else initialSurah
        val tAyah = if (modeSwitched) switchSnap?.second ?: currentVerse?.number ?: initialAyah else initialAyah

        // إعادة تطبيق الموضع بلطف بعد اكتمال قياس العناصر — مع التوقف فورًا إن بدأ المستخدم بالتمرير
        suspend fun settle(target: Int, offset: Int) {
            listState.scrollToItem(target, offset)
            settledTarget = target
            repeat(3) {
                delay(120)
                if (listState.isScrollInProgress) return
                if (listState.firstVisibleItemIndex != target ||
                    (offset > 0 && listState.firstVisibleItemScrollOffset == 0)
                ) {
                    listState.scrollToItem(target, offset)
                    settledTarget = target
                }
            }
        }

        when (settings.readingMode) {
            READING_MODE_IMAD -> {
                appliedScrollKey = key
                val page = pageOf(tSurah, tAyah)
                val target = (page - 1).coerceIn(0, PAGE_COUNT - 1)
                if (pagerState.currentPage != target) pagerState.scrollToPage(target)
                settledTarget = target
            }
            "mushaf" -> {
                appliedScrollKey = key
                val page = pageOf(tSurah, tAyah)
                val target = (page - 1).coerceIn(0, PAGE_COUNT - 1)
                val remembered = if (!modeSwitched) savedScrollOf("mushaf") else null
                val offset = if (remembered != null && remembered.first == target) remembered.second else 0
                settle(target, offset)
                // دقة الاستئناف: إن كانت الآية المستهدفة في وسط الصفحة (وليست بدايتها) ولا توجد إزاحة
                // محفوظة، نُحمّل آيات الصفحة ونُزيح التمرير إلى موضع الآية تقديرًا بدل أعلى الصفحة.
                if (offset == 0 && !QuranStructure.isPageStart(tSurah, tAyah)) {
                    val pv = mushafPages[page]
                        ?: runCatching { pageVerses(page) }.getOrNull()?.also { mushafPages[page] = it }
                    if (pv != null && pv.any { it.surahNumber == tSurah && it.number == tAyah }) {
                        val fraction = fractionOfVerseInPage(pv, tSurah, tAyah)
                        // ننتظر اكتمال قياس الصفحة بمحتواها الحقيقي (وليس العنصر النائب)
                        var size = 0
                        var stable = 0
                        var tries = 0
                        while (tries < 25 && stable < 2) {
                            delay(40)
                            tries++
                            if (listState.isScrollInProgress) return@LaunchedEffect
                            val info = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == target }
                            val cur = info?.size ?: 0
                            if (cur > 0 && cur == size) stable++ else stable = 0
                            size = cur
                        }
                        if (size > 0 && !listState.isScrollInProgress && listState.firstVisibleItemIndex == target) {
                            val targetOffset = (size * fraction).toInt().coerceIn(0, (size - 1).coerceAtLeast(0))
                            listState.scrollToItem(target, targetOffset)
                            settledTarget = target
                        }
                    }
                }
            }
            "surah" -> {
                if (verses.isEmpty() || verses.first().surahNumber != tSurah) {
                    if (modeSwitched && tSurah > 0 && surah?.number != tSurah) {
                        onOpenSurah(tSurah, tAyah)
                    }
                    return@LaunchedEffect
                }
                appliedScrollKey = key
                val ayah = if (verses.first().surahNumber == tSurah) tAyah else 1
                val page = verses.firstOrNull { it.number == ayah }?.page ?: verses.first().page
                val chunkIdx = surahPages.indexOf(page).coerceAtLeast(0)
                val target = if (ayah == 1 && chunkIdx == 0) 0 else chunkIdx + 1
                val remembered = if (!modeSwitched) savedScrollOf("surah:$tSurah") else null
                val offset = if (remembered != null && remembered.first == target) remembered.second else 0
                settle(target, offset)
            }
            else -> {
                if (verses.isEmpty() || verses.first().surahNumber != tSurah) {
                    if (modeSwitched && tSurah > 0 && surah?.number != tSurah) {
                        onOpenSurah(tSurah, tAyah)
                    }
                    return@LaunchedEffect
                }
                appliedScrollKey = key
                val ayah = if (verses.first().surahNumber == tSurah) tAyah else 1
                val idx = verses.indexOfFirst { it.number == ayah }.coerceAtLeast(0)
                val target = if (ayah == 1 && idx == 0) 0 else idx + 1
                val remembered = if (!modeSwitched) savedScrollOf("list:$tSurah") else null
                val offset = if (remembered != null && remembered.first == target) remembered.second else 0
                settle(target, offset)
            }
        }
    }

    // حفظ موضع التمرير بدقة (الفهرس + الإزاحة) عند توقف التمرير وعند مغادرة الشاشة
    LaunchedEffect(listState, scrollMemoryKey) {
        if (isImad) {
            snapshotFlow { pagerState.settledPage }.collect { onRememberScroll(scrollMemoryKey, it, 0) }
        } else {
            snapshotFlow { listState.isScrollInProgress }
                .collect { scrolling ->
                    if (!scrolling) {
                        onRememberScroll(scrollMemoryKey, listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
                    }
                }
        }
    }
    DisposableEffect(scrollMemoryKey) {
        onDispose {
            if (isImad) onRememberScroll(scrollMemoryKey, pagerState.currentPage, 0)
            else onRememberScroll(scrollMemoryKey, listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
        }
    }

    // حفظ آخر موضع قراءة تلقائيًا أثناء التصفح (مع تأخير بسيط لتجنّب الكتابة المتكررة أثناء التمرير السريع)
    LaunchedEffect(listState, verses, settings.readingMode) {
        snapshotFlow { currentVerse }
            .distinctUntilChanged()
            .filterNotNull()
            .collectLatest { v ->
                delay(350)
                if (v.surahNumber > 0 && v.number > 0) onRemember(v.surahNumber, v.number)
            }
    }

    // ── إخفاء قائمة الأزرار العائمة تلقائيًا ──
    // عند التمرير/النزول أو الانتقال للصفحة التالية/السابقة (تمرير برمجي أيضًا)
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }.collect { if (it) fabExpanded = false }
    }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.isScrollInProgress }.collect { if (it) fabExpanded = false }
    }
    // عند الانتقال لسورة أخرى أو موضع آخر
    LaunchedEffect(initialSurah, initialAyah, surah?.number) { fabExpanded = false }
    // حفظ موضع القراءة الحالي بدقة وفورًا عند مغادرة الصفحة (رجوع/تبويب/شاشة أخرى)
    // وعند توقّف دورة حياة الشاشة — حتى يستأنف زر «متابعة القراءة» من الموضع نفسه تمامًا.
    val latestReadVerse = rememberUpdatedState(currentVerse)
    DisposableEffect(Unit) {
        onDispose {
            latestReadVerse.value?.let { v ->
                if (v.surahNumber > 0 && v.number > 0) onRemember(v.surahNumber, v.number)
            }
        }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                latestReadVerse.value?.let { v ->
                    if (v.surahNumber > 0 && v.number > 0) onRemember(v.surahNumber, v.number)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // عند الرجوع للخلف: تُخفى الأزرار أولًا ويبقى الزر العائم وحده
    BackHandler(enabled = fabExpanded) { fabExpanded = false }
    // في وضع ملء الشاشة: أول رجوع يخرج من ملء الشاشة ويعيد إظهار الشرائط
    BackHandler(enabled = fullscreen && !fabExpanded) { onToggleFullscreen() }

    // حدود قائمة الأزرار العائمة (لتمييز النقر عليها عن النقر في أي مكان آخر)
    var rootCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var fabCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    // حدود زر القائمة أينما وُجد (داخل الشريط السفلي أو عائمًا في ملء الشاشة)
    var menuToggleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    // قيم إجراءات القائمة العائمة — تُحسب هنا حتى تتشاركها نسختا القائمة
    // (فوق الشريط السفلي في الوضع العادي، وبجوار زر القائمة العائم في ملء الشاشة)
    val curPage = if (isImad) pagerState.currentPage + 1
    else currentVerse?.let { pageOf(it.surahNumber, it.number) } ?: initialPage
    val curSurahNum = currentVerse?.surahNumber ?: initialSurah
    val curSurahName = surahNameOf(curSurahNum)
    val curAyah = currentVerse?.number ?: initialAyah
    val isPageSaved = savedReadingPositions.any { it.page == curPage }
    val fabMenuItems: @Composable () -> Unit = {
        FabMenuItems(
            isPageSaved = isPageSaved,
            onToggleSavePage = {
                if (isPageSaved) onUnsaveReadingPosition(curPage)
                else onSaveReadingPosition(curPage, curSurahNum, curSurahName, curAyah)
            },
            onOpenIndex = {
                fabExpanded = false
                showIndexSheet = true
            },
            onPlayCurrent = {
                fabExpanded = false
                val s = when (settings.readingMode) {
                    "mushaf", READING_MODE_IMAD -> currentVerse?.surahNumber ?: initialSurah
                    else -> surah?.number ?: initialSurah
                }
                onPlay(s)
            },
        )
    }

    // العنوان العلوي محذوف: يُعرض الشريط الموحد من المضيف (QuranMainApp).

    Box(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned { rootCoords = it }
            // أي لمسة في أي مكان من الشاشة تُحيي الأزرار من حالة الخمول (شفافية عالية).
            // لا تُستهلك اللمسة فلا تتأثر إيماءات القراءة ولا أزرار أخرى.
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    lastInteractMs = System.currentTimeMillis()
                }
            }
            // أي لمسة في أي مكان (صفحة القرآن، الشريط السفلي…) خارج زر القائمة ومحتواه
            // تُخفي الأزرار الثلاثة. لا تُستهلك اللمسة فلا تتأثر إيماءات القراءة.
            .pointerInput(fabExpanded) {
                if (!fabExpanded) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val root = rootCoords
                    val fab = fabCoords
                    val toggle = menuToggleCoords
                    val insideFab = if (root != null && fab != null && fab.isAttached) {
                        root.localBoundingBoxOf(fab, clipBounds = false).contains(down.position)
                    } else false
                    val insideToggle = if (root != null && toggle != null && toggle.isAttached) {
                        root.localBoundingBoxOf(toggle, clipBounds = false).contains(down.position)
                    } else false
                    if (!insideFab && !insideToggle) fabExpanded = false
                }
            },
    ) {
    Scaffold(
        // المضيف يحجز شريط الحالة؛ لا نضيف حافة علوية ثانية أسفل «قراءة القرآن».
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = palette.background,
        floatingActionButton = {
            // في الوضع العادي تظهر عناصر القائمة الثلاثة فوق الطرف الأيسر من الشريط السفلي
            // حيث يقبع زر القائمة الصغير؛ وفي ملء الشاشة تُعرض بجوار الزر العائم في المنتصف.
            if (!fullscreen) {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.onGloballyPositioned { fabCoords = it },
                ) {
                    // الأزرار الثلاثة — تظهر عموديًا عند فتح القائمة من زرها في الشريط السفلي
                    AnimatedVisibility(
                        visible = fabExpanded,
                        enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom),
                        exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom),
                    ) {
                        fabMenuItems()
                    }
                }
            }
        },
        bottomBar = {
            // في وضع ملء الشاشة يُخفى الشريط السفلي وينزل الزران العائمان إلى الأسفل
            androidx.compose.animation.AnimatedVisibility(visible = !fullscreen) {
            // ── حدود التنقل من الشريط السفلي ────────────────────────────────
            // «مصحف بالصفحات»: العناصر هي صفحات المصحف (٦٠٤ صفحة).
            // «السورة متصلة»: العنصر ٠ بطاقة رأس السورة، ثم مقاطع صفحات السورة.
            // «قائمة آيات»: العنصر ٠ بطاقة رأس السورة، ثم الآيات واحدة تلو الأخرى.
            // في وضعي السورة/الآيات، رقم مسار القارئ هو المرجع الموثوق للتنقل بين السور؛
            // قد تبقى بيانات السورة السابقة لحظات أثناء تحميل السورة الجديدة.
            val currentSurahNumber = if (settings.readingMode != "mushaf" && !isImad) {
                initialSurah.coerceIn(1, 114)
            } else {
                surah?.number ?: verses.firstOrNull()?.surahNumber ?: initialSurah
            }
            val navItemCount = when (settings.readingMode) {
                "mushaf", READING_MODE_IMAD -> PAGE_COUNT
                "surah" -> surahPages.size
                else -> verses.size
            }
            val firstVisible = if (isImad) pagerState.currentPage else listState.firstVisibleItemIndex
            // في «السورة كاملة» و«آيات في أسطر» ينتقل زرا السابق/التالي بين السور فقط (لا تمرير)
            val surahNavMode = settings.readingMode != "mushaf" && !isImad
            val canGoPrev = when (settings.readingMode) {
                "mushaf", READING_MODE_IMAD -> firstVisible > 0
                else -> currentSurahNumber > 1
            }
            val canGoNext = when (settings.readingMode) {
                "mushaf", READING_MODE_IMAD -> firstVisible < PAGE_COUNT - 1
                else -> currentSurahNumber < 114
            }
            val navPositionLabel = when {
                settings.readingMode == "mushaf" || isImad || navItemCount <= 0 -> null
                settings.readingMode == "surah" ->
                    "مقطع ${ArabicText.toEastern(firstVisible.coerceIn(1, navItemCount))} من ${ArabicText.toEastern(navItemCount)}"
                else ->
                    "آية ${ArabicText.toEastern(firstVisible.coerceIn(1, navItemCount))} من ${ArabicText.toEastern(navItemCount)}"
            }
            ReaderBottomBar(
                mode = settings.readingMode,
                page = if (isImad) pagerState.currentPage + 1
                else currentVerse?.let { pageOf(it.surahNumber, it.number) } ?: initialPage,
                surah = surah,
                fontScale = settings.fontScale,
                onFontScale = { delta ->
                    onSettingsChange { copy(fontScale = (fontScale + delta).coerceIn(0.7f, 2.4f)) }
                },
                isFullscreen = fullscreen,
                // زر التكبير/التصغير: إن كانت القائمة مفتوحة فالنقرة تُغلقها فقط دون تبديل ملء الشاشة
                onToggleFullscreen = { if (fabExpanded) fabExpanded = false else onToggleFullscreen() },
                menuExpanded = fabExpanded,
                onToggleMenu = { fabExpanded = !fabExpanded },
                controlsDim = controlsIdle,
                onMenuTogglePositioned = { menuToggleCoords = it },
                positionLabel = navPositionLabel,
                surahNavigation = surahNavMode,
                canPrev = canGoPrev,
                canNext = canGoNext,
                onPrev = {
                    fabExpanded = false
                    when (settings.readingMode) {
                        READING_MODE_IMAD -> scope.launch {
                            val target = pagerState.currentPage - 1
                            if (target >= 0) pagerState.animateScrollToPage(target)
                        }
                        // المرجع الموثوق للصفحة المعروضة هو فهرس العنصر المرئي نفسه
                        // (الآية المقدّرة قد تنتمي لصفحة مجاورة أو تكون ممتدة بين صفحتين،
                        // فيعلق الزر أو يقفز لموضع خاطئ)
                        "mushaf" -> scope.launch {
                            val target = (listState.firstVisibleItemIndex - 1)
                            if (target >= 0) listState.animateScrollToItem(target)
                        }
                        // «السورة كاملة» و«آيات في أسطر»: زر «السابق» ينتقل إلى السورة السابقة
                        // مباشرة (لا يتولّى التمرير داخل السورة).
                        else -> {
                            if (currentSurahNumber > 1) onOpenSurah(currentSurahNumber - 1, 1)
                        }
                    }
                },
                onNext = {
                    fabExpanded = false
                    when (settings.readingMode) {
                        READING_MODE_IMAD -> scope.launch {
                            val target = pagerState.currentPage + 1
                            if (target <= PAGE_COUNT - 1) pagerState.animateScrollToPage(target)
                        }
                        "mushaf" -> scope.launch {
                            val target = (listState.firstVisibleItemIndex + 1)
                            if (target <= PAGE_COUNT - 1) listState.animateScrollToItem(target)
                        }
                        // «السورة كاملة» و«آيات في أسطر»: زر «التالي» ينتقل إلى السورة التالية مباشرة
                        else -> {
                            if (currentSurahNumber < 114) onOpenSurah(currentSurahNumber + 1, 1)
                        }
                    }
                },
                onJump = { showJumpDialog = true },
                onOpenSettings = { showQuickSettings = true },
                showFontControls = !isImad,
                ink = palette.ink,
                header = palette.header,
                background = palette.background,
            )
            }
        },
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .background(palette.background),
        ) {
            when (settings.readingMode) {
                READING_MODE_IMAD -> MushafImagePager(
                    pagerState = pagerState,
                    palette = palette,
                    pageCache = mushafPages,
                    pageVerses = pageVerses,
                    selectedKey = selectedVerse?.let { it.surahNumber * 1000 + it.number },
                    highlightedKeys = highlightedAyahs,
                    bookmarkedKeys = bookmarkedKeys,
                    surahNameOf = surahNameOf,
                    onTapVerse = { selectedVerse = it },
                    onPageTap = { if (fabExpanded) fabExpanded = false },
                )
                "mushaf" -> MushafPager(
                    listState = listState,
                    style = style,
                    script = script,
                    bookmarked = bookmarkedKeys,
                    highlightedAyahs = highlightedAyahs,
                    selectedKey = selectedVerseKey,
                    pageCache = mushafPages,
                    pageVerses = pageVerses,
                    surahNameOf = surahNameOf,
                    onTapVerse = { selectedVerse = it },
                )
                "surah" -> SurahFlow(
                    listState = listState,
                    surah = surah,
                    verses = verses,
                    loading = loading,
                    style = style,
                    bookmarked = bookmarkedKeys,
                    highlightedAyahs = highlightedAyahs,
                    selectedKey = selectedVerseKey,
                    showTranslation = settings.showTranslation,
                    onTapVerse = { selectedVerse = it },
                )
                else -> VerseList(
                    listState = listState,
                    surah = surah,
                    verses = verses,
                    loading = loading,
                    style = style,
                    bookmarked = bookmarkedKeys,
                    highlightedAyahs = highlightedAyahs,
                    selectedKey = selectedVerseKey,
                    showTranslation = settings.showTranslation,
                    onTapVerse = { selectedVerse = it },
                )
            }

            // شريط تمرير رأسي شفاف على الجهة اليسرى — يعمل بالسحب فقط (لا يستجيب للنقر العادي)
            // (في وضع الصور يُستبدل بالتقليب الأفقي فلا يُعرض)
            val totalItems = if (settings.readingMode == "mushaf") PAGE_COUNT
            else listState.layoutInfo.totalItemsCount
            if (!isImad) ReaderScrollbar(
                listState = listState,
                totalItems = totalItems,
                thumbColor = palette.marker,
                labelColor = palette.ink,
                labelBackground = palette.background,
                labelOf = { idx ->
                    // بطاقة شريط التمرير تعرض رقم الصفحة فقط في كل أوضاع العرض
                    val page = when (settings.readingMode) {
                        "mushaf" -> idx + 1
                        "surah" -> surahPages.getOrNull((idx - 1).coerceAtLeast(0))
                            ?: verses.firstOrNull()?.page ?: initialPage
                        else -> (verses.getOrNull((idx - 1).coerceAtLeast(0)) ?: verses.firstOrNull())?.page
                            ?: initialPage
                    }
                    ArabicText.toEastern(page)
                },
                onDragStateChanged = { if (it) fabExpanded = false },
                modifier = Modifier
                    .align(AbsoluteAlignment.CenterLeft)
                    .fillMaxHeight()
                    .width(22.dp),
            )

            // عند تكبير الصفحة (ملء الشاشة) يختفي الشريط السفلي، فيظهر الزران عائمين
            // صغيرين في أقصى أسفل الشاشة حول المنتصف: الخروج من ملء الشاشة على اليمين
            // والقائمة على الشمال — بنفس الحجم ولون الخلفية والخمول التلقائي.
            // تُستخدم محاذاة مطلقة حتى لا ينعكس الترتيب مع اتجاه الواجهة (RTL).
            if (fullscreen) {
                // زر الخروج من ملء الشاشة — أسفل الشاشة، يمين المنتصف
                GhostControlButton(
                    onClick = {
                        // إن كانت القائمة مفتوحة فالنقرة الأولى تُغلقها فقط، ولا تبديل لملء الشاشة
                        if (fabExpanded) fabExpanded = false else onToggleFullscreen()
                    },
                    icon = Icons.Outlined.FullscreenExit,
                    contentDescription = "الخروج من ملء الشاشة",
                    dimmed = controlsIdle,
                    active = fabExpanded,
                    modifier = Modifier
                        .align(BiasAbsoluteAlignment(0.30f, 1f))
                        .padding(bottom = 12.dp),
                )

                // زر القائمة — أسفل الشاشة، شمال المنتصف، وتتوسع أزراره فوقه
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .align(BiasAbsoluteAlignment(-0.30f, 1f))
                        .padding(bottom = 12.dp)
                        .onGloballyPositioned { fabCoords = it },
                ) {
                    AnimatedVisibility(
                        visible = fabExpanded,
                        enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom),
                        exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom),
                    ) {
                        fabMenuItems()
                    }
                    GhostControlButton(
                        onClick = { fabExpanded = !fabExpanded },
                        icon = if (fabExpanded) Icons.Outlined.Close else Icons.Outlined.Apps,
                        contentDescription = if (fabExpanded) "إخفاء الأزرار" else "إظهار الأزرار",
                        dimmed = controlsIdle,
                        active = fabExpanded,
                        modifier = Modifier.onGloballyPositioned { menuToggleCoords = it },
                    )
                }
            }
        }
    }
    }

    selectedVerse?.let { v ->
        VerseActionsSheet(
            verse = v,
            surahName = surahNameOf(v.surahNumber),
            bookmarked = bookmarkedKeys.contains(v.surahNumber * 1000 + v.number),
            onDismiss = { selectedVerse = null },
            onToggleBookmark = { onToggleBookmark(v, surahNameOf(v.surahNumber)) },
            onPlay = { onPlay(v.surahNumber) },
            onPlayVerse = { onPlayVerse(v) },
            onCopied = onCopied,
        )
    }

    if (showQuickSettings) {
        ReaderSettingsSheet(
            state = settings,
            script = script,
            onDismiss = { showQuickSettings = false },
            onScript = onScript,
            onFontScale = { onSettingsChange { copy(fontScale = it) } },
            onLineSpacing = { onSettingsChange { copy(lineSpacing = it) } },
            onParagraphSpacing = { onSettingsChange { copy(paragraphSpacing = it) } },
            onFontFamily = { onSettingsChange { copy(fontFamily = it) } },
            onTashkeel = { onSettingsChange { copy(tashkeel = it) } },
            onJustify = { onSettingsChange { copy(justify = it) } },
            onReaderTheme = { onSettingsChange { copy(readerTheme = it) } },
            onShowMarkers = { onSettingsChange { copy(showMarkers = it) } },
            onKeepScreenOn = { onSettingsChange { copy(keepScreenOn = it) } },
            onShowTranslation = { onSettingsChange { copy(showTranslation = it) } },
            onReadingMode = { newMode ->
                if (newMode != settings.readingMode) {
                    // نلتقط موضع القراءة الحالي قبل تبديل الوضع ونحفظه فورًا
                    currentVerse?.let { v ->
                        if (v.surahNumber > 0 && v.number > 0) {
                            preSwitchPosition = v.surahNumber to v.number
                            onRemember(v.surahNumber, v.number)
                        }
                    }
                }
                onSettingsChange { copy(readingMode = newMode) }
            },
        )
    }

    if (showIndexSheet) {
        ReaderIndexSheet(
            juzList = juzList,
            surahNameOf = surahNameOf,
            onOpen = { targetSurah, targetAyah ->
                showIndexSheet = false
                if (isImad) {
                    val targetPage = pageOf(targetSurah, targetAyah)
                    scope.launch { pagerState.scrollToPage((targetPage - 1).coerceIn(0, PAGE_COUNT - 1)) }
                    if (targetAyah > 1) highlightedAyahs = setOf(targetSurah * 1000 + targetAyah)
                } else if (settings.readingMode == "mushaf") {
                    val targetPage = pageOf(targetSurah, targetAyah)
                    scope.launch { listState.scrollToItem((targetPage - 1).coerceIn(0, PAGE_COUNT - 1)) }
                } else {
                    if (surah?.number == targetSurah) {
                        if (settings.readingMode == "surah") {
                            val page = verses.firstOrNull { it.number == targetAyah }?.page ?: verses.firstOrNull()?.page ?: 1
                            val chunkIdx = surahPages.indexOf(page).coerceAtLeast(0)
                            scope.launch { listState.scrollToItem(chunkIdx + 1) }
                        } else {
                            val idx = verses.indexOfFirst { it.number == targetAyah }.coerceAtLeast(0)
                            scope.launch { listState.scrollToItem(idx + 1) }
                        }
                    } else {
                        onOpenSurah(targetSurah, targetAyah)
                    }
                }
            },
            onDismiss = { showIndexSheet = false },
        )
    }

    if (showJumpDialog) {
        JumpDialog(
            mode = settings.readingMode,
            currentPage = if (isImad) pagerState.currentPage + 1
            else currentVerse?.let { pageOf(it.surahNumber, it.number) } ?: initialPage,
            currentAyah = currentVerse?.number ?: initialAyah,
            maxAyah = surah?.versesCount ?: verses.size.coerceAtLeast(1),
            onDismiss = { showJumpDialog = false },
            onJumpPage = { page ->
                showJumpDialog = false
                scope.launch {
                    if (isImad) pagerState.scrollToPage((page - 1).coerceIn(0, PAGE_COUNT - 1))
                    else listState.scrollToItem((page - 1).coerceIn(0, PAGE_COUNT - 1))
                }
            },
            onJumpAyah = { ayah ->
                showJumpDialog = false
                scope.launch {
                    if (verses.isEmpty()) return@launch
                    val target = ayah.coerceIn(1, verses.size)
                    if (settings.readingMode == "surah") {
                        val page = verses.firstOrNull { it.number == target }?.page ?: verses.first().page
                        val chunkIdx = surahPages.indexOf(page).coerceAtLeast(0)
                        listState.scrollToItem(chunkIdx + 1)
                    } else {
                        val idx = verses.indexOfFirst { it.number == target }.coerceAtLeast(0)
                        listState.scrollToItem(idx + 1)
                    }
                    highlightedAyahs = setOf((verses.first().surahNumber) * 1000 + target)
                }
            },
        )
    }
}
