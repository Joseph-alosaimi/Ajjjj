package com.josephlawyer.app.library.quran.ui.components

import android.graphics.Bitmap
import android.graphics.Rect
import android.graphics.RectF
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josephlawyer.app.R
import androidx.compose.ui.res.stringResource
import com.josephlawyer.app.library.quran.data.ArabicText
import com.josephlawyer.app.library.quran.data.MushafLayout
import com.josephlawyer.app.library.quran.data.MushafLineImages
import com.josephlawyer.app.library.quran.data.MushafPageLayout
import com.josephlawyer.app.library.quran.data.MushafVerseLayout
import com.josephlawyer.app.library.quran.data.QuranStructure
import com.josephlawyer.app.library.quran.data.Verse
import com.josephlawyer.app.library.quran.ui.theme.ReaderPalettes
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** خط الأرقام في علامات الآيات وأرقام الصفحات — خط مجمع الملك فهد (عثمان طه) كما في المصحف المطبوع */
val UthmanTahaFont = FontFamily(
    Font(R.font.uthman_tn1b_ver20, FontWeight.Normal),
    Font(R.font.uthman_tn1b_ver20, FontWeight.Bold),
)

/** خط أسماء السور المزخرف في رأس الصفحة */
val SurahNameFont = FontFamily(Font(R.font.surah_name, FontWeight.Normal))

private const val LINES = MushafLayout.LINES_PER_PAGE
private const val IMAGE_ASPECT = MushafLayout.IMAGE_ASPECT

/**
 * لون تظليل الآية المحدّدة: أخضر فاتح تحت الحبر الداكن (كما في مصحف عماد)، وذهبي شفاف على الخلفيات الداكنة.
 * عام ليُستخدم نفس اللون في أوضاع «مصحف متواصل» و«السورة كاملة» و«آيات في أسطر».
 */
fun selectionColorOf(palette: ReaderPalettes.Palette): Color =
    if (palette.isDark) palette.marker.copy(alpha = 0.34f) else Color(0xFFB8F077)

/** لون تمييز الآية المستهدفة مؤقتًا (فتح من البحث/المفضلة) */
private fun targetColorOf(palette: ReaderPalettes.Palette): Color =
    if (palette.isDark) palette.marker.copy(alpha = 0.26f) else palette.marker.copy(alpha = 0.22f)

/** لون خفيف لتمييز الآيات المحفوظة داخل الصفحة */
private fun bookmarkColorOf(palette: ReaderPalettes.Palette): Color =
    palette.marker.copy(alpha = if (palette.isDark) 0.16f else 0.12f)

// ───────────────────────────── المقلّب (Pager) ─────────────────────────────

/**
 * مقلّب صفحات المصحف بالصور: كل صفحة تملأ الشاشة دون تمرير عمودي، والتقليب من اليمين إلى اليسار
 * كما في الكتاب العربي (السحب يمينًا يفتح الصفحة التالية).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MushafImagePager(
    pagerState: PagerState,
    palette: ReaderPalettes.Palette,
    pageCache: SnapshotStateMap<Int, List<Verse>>,
    pageVerses: suspend (Int) -> List<Verse>,
    selectedKey: Int?,
    highlightedKeys: Set<Int>,
    bookmarkedKeys: Set<Int>,
    surahNameOf: (Int) -> String,
    onTapVerse: (Verse) -> Unit,
    onLongPressVerse: (Verse) -> Unit = onTapVerse,
    onPageTap: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    // تحميل تخطيط الصفحات (مرة واحدة) — مصفوفة مواضع الآيات وشارات السور
    val layouts by produceState<Map<Int, MushafPageLayout>?>(initialValue = null) {
        value = runCatching { MushafLayout.load(context) }.getOrNull() ?: emptyMap()
    }

    // تحضير ملفات الصفحتين المجاورتين مسبقًا (تنزيل فقط دون فكّ) ليكون التقليب فوريًا
    LaunchedEffect(pagerState.settledPage) {
        val current = pagerState.settledPage + 1
        listOf(current + 1, current - 1, current + 2).forEach { p ->
            if (p in 1..MushafLayout.PAGE_COUNT) launch { MushafLineImages.prefetchPage(context, p) }
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            key = { it },
            modifier = modifier
                .fillMaxSize()
                .background(palette.background),
        ) { index ->
            val page = index + 1
            // نص الصفحة من ذاكرة مشتركة لكل رسم نص: عند تبديل الرسم تُصفَّر الذاكرة،
            // فيتغيّر المفتاح الثاني ويُعاد تحميل النص فورًا بالرسم الجديد حتى
            // تتطابق نصوص الإجراءات (النسخ/المشاركة) مع المعروض دون تمرير أو إعادة فتح.
            val cachedVerses = pageCache[page]
            val verses by produceState<List<Verse>?>(initialValue = cachedVerses, page, cachedVerses == null) {
                if (value == null || cachedVerses == null) {
                    val loaded = runCatching { pageVerses(page) }.getOrNull()
                    if (loaded != null) {
                        value = loaded
                        pageCache[page] = loaded
                    }
                }
            }
            MushafImagePage(
                page = page,
                layout = layouts?.get(page),
                layoutReady = layouts != null,
                verses = verses,
                palette = palette,
                selectedKey = selectedKey,
                highlightedKeys = highlightedKeys,
                bookmarkedKeys = bookmarkedKeys,
                surahNameOf = surahNameOf,
                onTapVerse = onTapVerse,
                onLongPressVerse = onLongPressVerse,
                onPageTap = onPageTap,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

// ───────────────────────────── الصفحة ─────────────────────────────

/**
 * صفحة مصحف واحدة بطريقة «رسم وتنسيق القرآن الكريم»:
 * رأس الصفحة (الجزء | اسم السورة)، ثم ١٥ سطرًا من صور المصحف الأصلية ملوّنة بحبر القراءة،
 * مع شارات أسماء السور خلف عناوينها، وعلامات نهايات الآيات (الفواصل المزخرفة) بأرقامها،
 * وتظليل الآية عند اللمس/التحديد، ثم زخرفة رقم الصفحة في أسفلها.
 */
@Composable
fun MushafImagePage(
    page: Int,
    layout: MushafPageLayout?,
    layoutReady: Boolean,
    verses: List<Verse>?,
    palette: ReaderPalettes.Palette,
    selectedKey: Int?,
    highlightedKeys: Set<Int>,
    bookmarkedKeys: Set<Int>,
    surahNameOf: (Int) -> String,
    onTapVerse: (Verse) -> Unit,
    onLongPressVerse: (Verse) -> Unit,
    onPageTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    // صور الأسطر (١..١٥) — تظهر تدريجيًا فور فكّ كل صورة
    val lineBitmaps = remember(page) { mutableStateMapOf<Int, Bitmap>() }
    var retryToken by remember(page) { mutableIntStateOf(0) }
    var loading by remember(page) { mutableStateOf(true) }
    var failedLines by remember(page) { mutableIntStateOf(0) }

    LaunchedEffect(page, retryToken) {
        loading = true
        failedLines = 0
        val results = coroutineScope {
            (1..LINES).map { line ->
                async {
                    val bmp = MushafLineImages.loadLine(context, page, line)
                    if (bmp != null) lineBitmaps[line] = bmp
                    bmp != null
                }
            }.awaitAll()
        }
        failedLines = results.count { !it }
        loading = false
    }

    // الآية المضغوطة حاليًا (تظليل فوري أثناء اللمس لكل مقاطع الآية معًا)
    var pressedKey by remember(page) { mutableStateOf<Int?>(null) }

    val surahNames = remember(layout, page) {
        val chapters = layout?.ch?.takeIf { it.isNotEmpty() }
            ?: listOf(QuranStructure.pageStarts.getOrNull(page - 1)?.first ?: 1)
        chapters.map { surahNameOf(it) }
    }
    val juzLabel = remember(layout, page, context) {
        layout?.juzLabel ?: run {
            val (s, a) = QuranStructure.pageStarts.getOrNull(page - 1) ?: (1 to 1)
            context.getString(
                R.string.quran_juz_n,
                ArabicText.toEastern(QuranStructure.juzOfQuarter(QuranStructure.quarterIndexAt(s, a))),
            )
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(
            modifier = modifier
                .fillMaxSize()
                .background(palette.background),
        ) {
            val landscape = maxWidth > maxHeight
            val lineStack: @Composable (Dp) -> Unit = { lineHeight ->
                MushafLineStack(
                    page = page,
                    layout = layout,
                    verses = verses,
                    lineBitmaps = lineBitmaps,
                    lineHeight = lineHeight,
                    palette = palette,
                    selectedKey = selectedKey,
                    highlightedKeys = highlightedKeys,
                    bookmarkedKeys = bookmarkedKeys,
                    pressedKey = pressedKey,
                    onPressedKey = { pressedKey = it },
                    onTapVerse = onTapVerse,
                    onLongPressVerse = onLongPressVerse,
                    onPageTap = onPageTap,
                )
            }

            if (landscape) {
                // عرضي: الصفحة تصبح قائمة تمرير عمودية بارتفاع سطر مشتق من العرض
                val lineHeight = maxWidth / IMAGE_ASPECT * 0.7f
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                ) {
                    MushafPageHeader(juzLabel, layout?.hizbLabel, surahNames, palette)
                    lineStack(lineHeight)
                    MushafPageFooter(
                        page = page,
                        isRight = layout?.isRight ?: (page % 2 == 1),
                        scale = 2.2f,
                        modifier = Modifier.padding(vertical = 32.dp),
                    )
                }
            } else {
                // طولي: الصفحة تُلائم الشاشة دون تمرير — الرأس والذيل ثابتان
                Column(modifier = Modifier.fillMaxSize()) {
                    MushafPageHeader(juzLabel, layout?.hizbLabel, surahNames, palette)
                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    ) {
                        // الصفحتان الأولى والثانية فقط قليلتا الأسطر (٨ أسطر فعلية) فلا نمدّهما
                        val sparse = page <= 2
                        val scaledImageHeight = maxWidth / IMAGE_ASPECT
                        val lineHeight = if (sparse) {
                            minOf(scaledImageHeight * 0.73f, maxHeight / LINES)
                        } else {
                            minOf(scaledImageHeight, maxHeight / LINES)
                        }
                        val stackHeight = lineHeight * LINES
                        // توسيط عمودي للكتلة إن بقي فراغ (على الشاشات الطويلة)
                        val topPad = ((maxHeight - stackHeight) / 2f).coerceAtLeast(0.dp)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = if (sparse) 0.dp else topPad * 0.6f),
                        ) {
                            lineStack(lineHeight)
                        }
                    }
                    MushafPageFooter(page = page, isRight = layout?.isRight ?: (page % 2 == 1))
                }
            }

            // ── حالات التحميل والخطأ ──
            val missing = LINES - lineBitmaps.size
            if (loading && missing > 0 && lineBitmaps.isEmpty()) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CircularProgressIndicator(color = palette.marker, strokeWidth = 2.5.dp, modifier = Modifier.size(34.dp))
                    Spacer(Modifier.height(10.dp))
                    Text(
                        stringResource(R.string.quran_loading_page, ArabicText.toEastern(page)),
                        color = palette.header,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            } else if (loading && missing > 0) {
                CircularProgressIndicator(
                    color = palette.marker.copy(alpha = 0.7f),
                    strokeWidth = 2.dp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 40.dp)
                        .size(22.dp),
                )
            }
            if (!loading && failedLines > 0) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    tonalElevation = 3.dp,
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        Column(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                Icons.Outlined.CloudOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(28.dp),
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                stringResource(R.string.quran_page_lines_failed, ArabicText.toEastern(failedLines)),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                stringResource(R.string.quran_images_error_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(onClick = { retryToken++ }) {
                                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.quran_retry))
                            }
                        }
                    }
                }
            }
            if (!layoutReady && !loading && lineBitmaps.isNotEmpty()) {
                // بيانات التخطيط ما زالت تُقرأ (لحظات) — لا نمنع عرض الصور
                CircularProgressIndicator(
                    color = palette.marker.copy(alpha = 0.5f),
                    strokeWidth = 2.dp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 40.dp)
                        .size(18.dp),
                )
            }
        }
    }
}

// ───────────────────────────── كتلة الأسطر ─────────────────────────────

@Composable
private fun MushafLineStack(
    page: Int,
    layout: MushafPageLayout?,
    verses: List<Verse>?,
    lineBitmaps: SnapshotStateMap<Int, Bitmap>,
    lineHeight: Dp,
    palette: ReaderPalettes.Palette,
    selectedKey: Int?,
    highlightedKeys: Set<Int>,
    bookmarkedKeys: Set<Int>,
    pressedKey: Int?,
    onPressedKey: (Int?) -> Unit,
    onTapVerse: (Verse) -> Unit,
    onLongPressVerse: (Verse) -> Unit,
    onPageTap: () -> Unit,
) {
    val density = LocalDensity.current
    val lineHeightPx = with(density) { lineHeight.toPx() }
    val barPainter = painterResource(R.drawable.mushaf_suranamebar)
    val selectionColor = remember(palette) { selectionColorOf(palette) }
    val targetColor = remember(palette) { targetColorOf(palette) }
    val bookmarkColor = remember(palette) { bookmarkColorOf(palette) }
    val inkPaint = remember(palette.ink) {
        android.graphics.Paint().apply {
            isAntiAlias = true
            isFilterBitmap = true
            isDither = true
            color = palette.ink.toArgb()
        }
    }
    val srcRect = remember { Rect() }
    val dstRect = remember { RectF() }
    val cornerPx = with(density) { 8.dp.toPx() }

    fun verseObject(v: MushafVerseLayout): Verse =
        verses?.firstOrNull { it.surahNumber == v.s && it.number == v.a }
            ?: Verse(v.s, v.a, "", "", layout?.juz ?: 1, page, false)

    fun hitVerse(pos: Offset, widthPx: Float): MushafVerseLayout? {
        val l = layout ?: return null
        if (widthPx <= 0f || lineHeightPx <= 0f) return null
        val line = (pos.y / lineHeightPx).toInt()
        if (line < 0 || line >= LINES) return null
        val xFrac = (pos.x / widthPx).coerceIn(0f, 1f)
        return l.verseAt(line, xFrac)
    }

    var widthPx by remember { mutableStateOf(0f) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(lineHeight * LINES)
            .onSizeChanged { widthPx = it.width.toFloat() }
            .pointerInput(layout, verses, lineHeightPx) {
                detectTapGestures(
                    onPress = { pos ->
                        val hit = hitVerse(pos, size.width.toFloat())
                        onPressedKey(hit?.key)
                        tryAwaitRelease()
                        onPressedKey(null)
                    },
                    onTap = { pos ->
                        val hit = hitVerse(pos, size.width.toFloat())
                        if (hit != null) onTapVerse(verseObject(hit)) else onPageTap()
                    },
                    onLongPress = { pos ->
                        hitVerse(pos, size.width.toFloat())?.let { onLongPressVerse(verseObject(it)) }
                    },
                )
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val lh = size.height / LINES
            val scaledImageHeight = w / IMAGE_ASPECT
            val cropOffset = (scaledImageHeight - lh) / 2f

            // ١) شارات أسماء السور — خلف صورة السطر (اسم السورة مرسوم داخل الصورة نفسها)
            layout?.sh?.forEach { h ->
                val barW = w * 0.9f
                val barH = scaledImageHeight * 0.8f
                val cx = w * h.x
                val cy = h.l * lh + scaledImageHeight * h.y - cropOffset
                translate(left = cx - barW / 2f, top = cy - barH / 2f) {
                    with(barPainter) { draw(size = Size(barW, barH)) }
                }
            }

            // ٢) تظليل الآيات: المحفوظة (خفيف)، المستهدفة، المحدّدة/المضغوطة (بارز)
            layout?.v?.forEach { v ->
                val key = v.key
                val color = when {
                    key == selectedKey || key == pressedKey -> selectionColor
                    highlightedKeys.contains(key) -> targetColor
                    bookmarkedKeys.contains(key) -> bookmarkColor
                    else -> null
                } ?: return@forEach
                v.h.forEach { rect ->
                    if (rect.size < 3) return@forEach
                    val line = rect[0].toInt()
                    val left = w * rect[1]
                    val right = w * rect[2]
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(left, line * lh + lh * 0.03f),
                        size = Size((right - left).coerceAtLeast(0f), lh * 0.94f),
                        cornerRadius = CornerRadius(cornerPx, cornerPx),
                    )
                }
            }

            // ٣) صور الأسطر — قناع الحبر يُرسم بلون حبر القراءة، مع قصّ الهوامش العلوية/السفلية
            drawIntoCanvas { canvas ->
                val native = canvas.nativeCanvas
                for (line in 1..LINES) {
                    val bmp = lineBitmaps[line] ?: continue
                    if (bmp.isRecycled) continue
                    val top = (line - 1) * lh
                    val scale = w / bmp.width.toFloat()
                    val visibleImgH = (lh / scale).coerceAtMost(bmp.height.toFloat())
                    val srcTop = ((bmp.height - visibleImgH) / 2f).coerceAtLeast(0f)
                    srcRect.set(0, srcTop.roundToInt(), bmp.width, (srcTop + visibleImgH).roundToInt().coerceAtMost(bmp.height))
                    dstRect.set(0f, top, w, top + lh)
                    native.drawBitmap(bmp, srcRect, dstRect, inkPaint)
                }
            }
        }

        // ٤) علامات نهايات الآيات (الفواصل المزخرفة بأرقام الآيات)
        if (widthPx > 0f) {
            val scaledImageHeight = widthPx / IMAGE_ASPECT
            val cropOffset = (scaledImageHeight - lineHeightPx) / 2f
            val markerWidth = 0.054f * widthPx
            val markerHeight = markerWidth / (92f / 117f)
            layout?.v?.forEach { v ->
                val m = v.m ?: return@forEach
                val cx = widthPx * m.x
                val cy = m.l * lineHeightPx + scaledImageHeight * m.y - cropOffset
                val x = (cx - markerWidth / 2f).roundToInt()
                val y = (cy - markerHeight / 2f).roundToInt()
                MushafVerseFasel(
                    number = v.a,
                    widthPx = markerWidth,
                    modifier = Modifier.offset { IntOffset(x, y) },
                )
            }
        }
    }
}

// ───────────────────────────── الفاصلة (رقم الآية) ─────────────────────────────

/** فاصلة نهاية الآية المزخرفة برقم الآية — بنسبة الزخرفة الأصلية (٩٢×١١٧) */
@Composable
fun MushafVerseFasel(
    number: Int,
    widthPx: Float,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val widthDp = with(density) { widthPx.toDp() }
    val heightDp = widthDp / (92f / 117f)
    val fontSize = with(density) { (heightDp.toPx() * (14f / 27f)).toSp() }
    Box(
        modifier = modifier.size(widthDp, heightDp),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.mushaf_fasel),
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = Modifier.fillMaxSize(),
        )
        Text(
            text = ArabicText.toEastern(number),
            fontSize = fontSize,
            fontFamily = UthmanTahaFont,
            fontWeight = FontWeight.Bold,
            color = Color.Black,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.wrapContentSize(unbounded = true),
        )
    }
}

// ───────────────────────────── رأس الصفحة وذيلها ─────────────────────────────

@Composable
private fun MushafPageHeader(
    juzLabel: String,
    hizbLabel: String?,
    surahNames: List<String>,
    palette: ReaderPalettes.Palette,
) {
    val accent = palette.header
    val ornament = palette.marker
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = juzLabel,
                    fontFamily = UthmanTahaFont,
                    fontSize = 15.sp,
                    color = accent,
                    maxLines = 1,
                )
                if (hizbLabel != null) {
                    Text(
                        text = hizbLabel,
                        fontFamily = UthmanTahaFont,
                        fontSize = 14.sp,
                        color = accent,
                        maxLines = 1,
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val nameSize = when {
                    surahNames.size >= 3 -> 17.sp
                    surahNames.size == 2 -> 21.sp
                    else -> 25.sp
                }
                surahNames.forEach { name ->
                    Text(
                        text = stringResource(R.string.quran_surah_name, name),
                        fontFamily = SurahNameFont,
                        fontSize = nameSize,
                        color = ornament,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * زخرفة رقم الصفحة في ذيل الصفحة — الإطار العريض المخصّص لرقم الصفحة (غير فاصلة الآية)،
 * يقع على الجهة اليمنى للصفحات الفردية واليسرى للزوجية كما في المصحف ذي الصفحتين.
 */
@Composable
private fun MushafPageFooter(
    page: Int,
    isRight: Boolean,
    scale: Float = 1f,
    modifier: Modifier = Modifier,
) {
    val ornament: @Composable () -> Unit = {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(width = 42.dp * scale, height = 26.dp * scale),
        ) {
            Image(
                painter = painterResource(R.drawable.mushaf_pagenumb),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
            )
            val text = ArabicText.toEastern(page)
            val measurer = rememberTextMeasurer()
            val density = LocalDensity.current
            val numberStyle = TextStyle(
                fontFamily = UthmanTahaFont,
                fontWeight = FontWeight.Bold,
                fontSize = 32.sp * scale,
            )
            val fontSize = remember(text, density, scale) {
                val budgetW = with(density) { (42.dp * scale).toPx() }
                val budgetH = with(density) { (26.dp * scale).toPx() }
                val measured = measurer.measure(text, numberStyle, maxLines = 1, softWrap = false).size
                val factor = minOf(1f, budgetW / measured.width, budgetH / measured.height)
                32.sp * scale * factor
            }
            Text(
                text = text,
                style = numberStyle,
                fontSize = fontSize,
                maxLines = 1,
                softWrap = false,
                color = Color.Black,
                modifier = Modifier
                    .wrapContentSize(unbounded = true)
                    .offset(y = (-2).dp * scale),
            )
        }
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 30.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isRight) {
            Spacer(Modifier.weight(1f))
            ornament()
        } else {
            ornament()
            Spacer(Modifier.weight(1f))
        }
    }
}

