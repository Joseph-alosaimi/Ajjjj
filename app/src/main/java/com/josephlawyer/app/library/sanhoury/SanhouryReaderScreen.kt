package com.josephlawyer.app.library.sanhoury
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.UnfoldLess
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.josephlawyer.app.R
import com.josephlawyer.app.library.sanhoury.data.SanhouryBlock
import com.josephlawyer.app.library.encyclopedia.AlternativeViewPositionStore
import com.josephlawyer.app.core.ui.components.EmptyState
import com.josephlawyer.app.library.sanhoury.SanhouryReaderSettings
import com.josephlawyer.app.library.encyclopedia.GenericFastScrollbar
import com.josephlawyer.app.library.sanhoury.SanhouryViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// لون رقم الحاشية كما هو محدد في المستند الأصلي
private val FootnoteMarkerColor = Color(0xFF0070C0)

// لون تمييز خافت (أصفر) للعنوان الحالي داخل فهرس المحتويات
private val TocCurrentHighlight = Color(0x33FFEB3B)

/**
 * صف عرض واحد في قائمة القارئ (نموذج مسطّح). مجموعة الفهرس المطوية تُمثَّل بصف
 * رأس واحد فقط بدل صف لكل مدخل، فلا تتكدّس آلاف العناصر الفارغة (سبب البطء).
 * kind: 0 = كتلة عادية (blockIndex)، 1 = رأس مجموعة فهرس (runStart/count).
 */
private class SanhouryRenderRow(
    val kind: Int,
    val blockIndex: Int = -1,
    val runStart: Int = -1,
    val count: Int = 0,
)

/** عائلة الخط المختارة في إعدادات القراءة (الافتراضي = خط النظام؛ أميري متاح). */
private fun readerFontFamily(choice: SanhouryFontChoice): FontFamily = when (choice) {
    SanhouryFontChoice.TIMES -> FontFamily(Font(com.josephlawyer.app.R.font.times))
    SanhouryFontChoice.DTNASKH -> FontFamily(Font(com.josephlawyer.app.R.font.dtnaskh0))
    SanhouryFontChoice.DEFAULT -> FontFamily.Default
}

// خطوط العناوين الثابتة في نصوص السنهوري — لا تتأثر باختيار المستخدم للخط.
// العناوين الكبرى (المستوى 1–2): PTBLDHAD. بقية العناوين: MANALBLACK.
private val PtBoldHeadFamily = FontFamily(Font(com.josephlawyer.app.R.font.ptbldhad))
private val ManalBlackFamily = FontFamily(Font(com.josephlawyer.app.R.font.manalblack))

/**
 * عائلة خط العنوان بحسب مستواه: العناوين حتى [bigHeadingMaxLevel] بخط PTBLDHAD،
 * وما بعدها بخط MANALBLACK. الحدّ يختلف بحسب المصدر: السنهوري = 4 (1–4 بـ PTBLDHAD)،
 * والتعاليق = 2 (فتصبح العناوين 3–9 بخط MANALBLACK).
 */
private fun headingFontFamily(level: Int, bigHeadingMaxLevel: Int): FontFamily =
    if (level <= bigHeadingMaxLevel) PtBoldHeadFamily else ManalBlackFamily

private fun headingFontSize(level: Int): Int = when (level) {
    1 -> 22
    2 -> 20
    3 -> 19
    4 -> 18
    5 -> 17
    6 -> 16
    7 -> 15
    8 -> 14
    else -> 13
}

private fun headingIndent(level: Int): androidx.compose.ui.unit.Dp = when (level) {
    1, 2 -> 0.dp
    3 -> 8.dp
    4 -> 16.dp
    5 -> 24.dp
    6 -> 30.dp
    7 -> 36.dp
    8 -> 42.dp
    else -> 48.dp
}

/**
 * يستخرج نص فقرة نظيف من رموز الحاشية المضمّنة {{fn:ID}} مع قائمة أرقام
 * الحواشي الموجودة فيها، بدون أي تعبير نمطي (Regex) — تحليل يدوي بسيط
 * ومضمون الاستقرار (split/indexOf فقط) لتفادي أي حافة نادرة قد يسبّبها
 * محرك Regex مع نصوص عربية طويلة جدًا.
 */
private data class ParsedParagraph(val display: String, val footnoteIds: List<String>)

private fun parseParagraph(raw: String): ParsedParagraph {
    if (!raw.contains("{{fn:")) return ParsedParagraph(raw, emptyList())
    val ids = mutableListOf<String>()
    val builder = StringBuilder(raw.length)
    var i = 0
    val marker = "{{fn:"
    while (i < raw.length) {
        val start = raw.indexOf(marker, i)
        if (start < 0) {
            builder.append(raw, i, raw.length)
            break
        }
        builder.append(raw, i, start)
        val end = raw.indexOf("}}", start + marker.length)
        if (end < 0) {
            // بلا نهاية صحيحة — نعتبر الباقي نصًا عاديًا ونتوقف عن البحث عن حواشٍ إضافية
            builder.append(raw, start, raw.length)
            break
        }
        val id = raw.substring(start + marker.length, end)
        if (id.isNotBlank() && id.all(Char::isDigit)) {
            ids.add(id)
        }
        i = end + 2
    }
    return ParsedParagraph(builder.toString().trim(), ids)
}

/**
 * شاشة قراءة مجلد من موسوعة السنهوري بتنسيق احترافي يحاكي مستند Word الأصلي:
 * تسلسل هرمي للعناوين بمقاسات متدرجة، فهرس تفاعلي بلون الروابط الأزرق القابل
 * للنقر للانتقال المباشر، متن مسطّر، وحواشٍ سفلية تُعرض في نافذة سفلية عند
 * النقر على شارة رقمية صغيرة أسفل الفقرة (بدل تضمينها داخل تدفق النص نفسه)
 * لضمان استقرار كامل مع جميع الأجهزة والنصوص العربية الطويلة جدًا.
 *
 * ملاحظة استقرار: يتعمّد هذا الملف تفادي أي مزيج من (AnnotatedString مع
 * addStringAnnotation + كشف نقرة بالإحداثيات عبر TextLayoutResult) أو
 * (InlineTextContent/Placeholder مع SelectionContainer/combinedClickable)
 * داخل نفس مكوّن Text لأن هذه التركيبات معروفة بتسببها في تعطّل فوري على
 * بعض الأجهزة عند تطبيقها على آلاف الفقرات العربية RTL دفعة واحدة. بدلاً
 * من ذلك تُستخدم فقط عناصر Compose الأساسية المُختبرة (Text عادي + Row +
 * Modifier.clickable البسيط) في كل مكان.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SanhouryReaderScreen(
    volume: Int,
    onBack: () -> Unit,
    // مصدر البيانات: مجلد الأصول واسم ملفاته ومفتاح ذاكرة الـViewModel وموضع القراءة.
    // الافتراضي مصدر السنهوري؛ ويُمرَّر مصدر «التعاليق» لإعادة استخدام نفس القارئ.
    assetDir: String = "sanhoury",
    filePrefix: String = "sanhoury_vol",
    sourceKey: String = "sanhoury",
    // أعلى مستوى عنوان يُعرض بخط PTBLDHAD؛ ما بعده بخط MANALBLACK.
    // السنهوري = 4، والتعاليق = 2 (فتصبح العناوين 3–9 بخط MANALBLACK).
    bigHeadingMaxLevel: Int = 4,
    // نصوص خاصة بالمصدر (السنهوري افتراضيًا) لتفادي ظهور عبارات «السنهوري» في التعاليق:
    // العنوان البديل أثناء التحميل، ونص التحميل، وعنوان حالة الخطأ.
    titleFallbackRes: Int = R.string.sanhoury_reader_title_fallback,
    loadingTextRes: Int = R.string.sanhoury_loading_text,
    errorTitleRes: Int = R.string.sanhoury_error_title,
) {
    val context = LocalContext.current
    val vm: SanhouryViewModel = viewModel(key = "$sourceKey-$volume")
    LaunchedEffect(assetDir, filePrefix) { vm.configureSource(assetDir, filePrefix) }
    val state by vm.state.collectAsStateWithLifecycle()
    val scrollRequest by vm.scrollRequest.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current

    // إعدادات القراءة (حجم/نوع/لون الخط ولون الخلفية) — محفوظة في الذاكرة طوال عمل
    // التطبيق، وتعود للافتراضي عند إغلاقه. قراءتها هنا تجعل الواجهة تتحدّث فورًا.
    val fontSize = SanhouryReaderSettings.fontSize
    val fontChoice = SanhouryReaderSettings.fontChoice
    val readerTextColor = SanhouryReaderSettings.textColor
    val readerBgColor = SanhouryReaderSettings.backgroundColor
    val readerFontFamily = remember(fontChoice) { readerFontFamily(fontChoice) }
    var showToc by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var activeFootnoteId by remember { mutableStateOf<String?>(null) }
    var pendingRestore by remember { mutableStateOf(true) }
    // حالات طيّ مجموعات الفهرس المدرجة داخل النص (مطوية افتراضيًا). tocVersion يزيد
    // عند كل طيّ/توسيع ليُعاد بناء نموذج العرض المسطّح بكفاءة (بلا إعادة بنائه كل تمرير).
    val tocGroupExpanded = remember { mutableStateMapOf<Int, Boolean>() }
    var tocVersion by remember { mutableIntStateOf(0) }

    // ===== نموذج العرض المسطّح وخرائط الفهرسة (تُبنى مرة عند تغيّر المجلد/الطيّ) =====
    // صف لكل كتلة عادية، وصف رأس واحد لكل مجموعة فهرس متتالية (مطويّة افتراضيًا)،
    // وعند التوسيع تُضاف صفوف مداخلها. يمنع تكدّس آلاف العناصر الفارغة (سبب البطء).
    val docForRows = state.document
    val renderRows = remember(docForRows, tocVersion) {
        val blocks = docForRows?.blocks ?: emptyList()
        buildList {
            var i = 0
            while (i < blocks.size) {
                if (blocks[i].type == "toc") {
                    var j = i
                    while (j < blocks.size && blocks[j].type == "toc") j++
                    add(SanhouryRenderRow(kind = 1, runStart = i, count = j - i))
                    if (tocGroupExpanded[i] == true) {
                        for (k in i until j) add(SanhouryRenderRow(kind = 0, blockIndex = k))
                    }
                    i = j
                } else {
                    add(SanhouryRenderRow(kind = 0, blockIndex = i)); i++
                }
            }
        }
    }
    // فهرس الكتلة → فهرس عنصر القائمة (‎+1‎ لصف العدّاد). المطويّة تُوجَّه لرأس مجموعتها.
    val blockToItem = remember(renderRows, docForRows) {
        val size = docForRows?.blocks?.size ?: 0
        IntArray(size).also { arr ->
            renderRows.forEachIndexed { pos, row ->
                val itemIndex = pos + 1
                if (row.kind == 1) {
                    for (bi in row.runStart until row.runStart + row.count) if (bi in arr.indices) arr[bi] = itemIndex
                } else if (row.blockIndex in arr.indices) arr[row.blockIndex] = itemIndex
            }
        }
    }
    // فهرس عنصر القائمة (بعد طرح 1) → فهرس الكتلة الممثّلة.
    val itemToBlock = remember(renderRows) {
        IntArray(renderRows.size).also { arr ->
            renderRows.forEachIndexed { pos, row -> arr[pos] = if (row.kind == 1) row.runStart else row.blockIndex }
        }
    }
    fun blockItemIndex(blockIndex: Int): Int =
        blockToItem.getOrElse(blockIndex) { 0 }.coerceAtLeast(0)
    fun currentBlockOf(itemIndex: Int): Int =
        itemToBlock.getOrElse((itemIndex - 1).coerceAtLeast(0)) { 0 }

    val positionKey = "$sourceKey:$volume"
    // Preserve expanded in-text TOC runs, so the stored visible item maps to the same row.
    LaunchedEffect(positionKey, state.document) {
        if (state.document != null && pendingRestore) {
            // For long documents the individual expanded runs are persisted below as a comma list.
            val stored = context.getSharedPreferences("sanhoury_reader_layout", android.content.Context.MODE_PRIVATE).getString(positionKey, "").orEmpty()
            stored.split(",").mapNotNull { it.toIntOrNull() }.forEach { tocGroupExpanded[it] = true }
            if (stored.isNotEmpty()) tocVersion++
        }
    }

    LaunchedEffect(volume) { vm.loadVolume(volume) }

    // لا نقفز تلقائياً إلى القراءة السابقة؛ زر «انقر هنا للعودة» ينفّذ الانتقال عند الطلب فقط.
    LaunchedEffect(state.document) {
        if (state.document != null) pendingRestore = false
    }

    // حفظ موضع القراءة الحالي باستمرار عند التمرير الفعلي
    LaunchedEffect(state.document) {
        if (state.document != null) {
            runCatching {
                snapshotFlow {
                    val idx = listState.firstVisibleItemIndex
                    val offset = listState.firstVisibleItemScrollOffset
                    val isScrolling = listState.isScrollInProgress
                    Triple(idx, offset, isScrolling)
                }.collect { (idx, offset, isScrolling) ->
                    // عدم حفظ الصفر في بداية التحميل قبل أن يتصفح المستخدم
                    if (!pendingRestore && (isScrolling || idx > 0 || offset > 0)) {
                        AlternativeViewPositionStore.put(
                            positionKey,
                            AlternativeViewPositionStore.Position(currentBlockOf(idx), offset)
                        )
                        context.getSharedPreferences("sanhoury_reader_layout", android.content.Context.MODE_PRIVATE).edit()
                            .putInt("$positionKey:item", idx)
                            .putString(positionKey, tocGroupExpanded.filterValues { it }.keys.joinToString(","))
                            .apply()
                    }
                }
            }
        }
    }

    // تنفيذ طلبات الانتقال (من الفهرس أو نتائج البحث) — الفهرس 0 محجوز لعنصر
    // أدوات التحكم العلوي، لذا نزيح كل هدف بمقدار عنصر واحد لمطابقة العنصر
    // الفعلي المقابل له في القائمة.
    LaunchedEffect(scrollRequest) {
        val doc = state.document
        val target = scrollRequest
        if (target != null) {
            if (doc != null && doc.blocks.isNotEmpty()) {
                // إن كان الهدف داخل مجموعة فهرس مطويّة، وسّعها أولًا ليظهر مدخله.
                if (doc.blocks.getOrNull(target)?.type == "toc") {
                    val runStart = run {
                        var s = target
                        while (s > 0 && doc.blocks[s - 1].type == "toc") s--
                        s
                    }
                    if (tocGroupExpanded[runStart] != true) { tocGroupExpanded[runStart] = true; tocVersion++; delay(16) }
                }
                runCatching { listState.scrollToItem(blockItemIndex(target.coerceIn(0, doc.blocks.size - 1))) }
            }
            vm.consumeScrollRequest()
        }
    }

    val doc = state.document
    val readProgress = remember(listState, doc) {
        derivedStateOf {
            val total = doc?.blocks?.size ?: 0
            if (total <= 1) 0f else (listState.firstVisibleItemIndex.toFloat() / total).coerceIn(0f, 1f)
        }
    }

    fun copyBlockText(text: String) {
        val clean = parseParagraph(text).display
        runCatching {
            clipboard.setText(AnnotatedString(clean))
            // رسالة «تم نسخ النص» لمدة ثانية واحدة فقط: نعرض Toast ثم نُلغيه بعد 1000ms
            // (Toast.LENGTH_SHORT وحده يدوم نحو ثانيتين).
            val toast = Toast.makeText(context, context.getString(R.string.sanhoury_copy_toast), Toast.LENGTH_SHORT)
            toast.show()
            scope.launch { delay(1000); runCatching { toast.cancel() } }
        }
    }

    Scaffold(
        modifier = Modifier.navigationBarsPadding(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            doc?.title ?: stringResource(titleFallbackRes),
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.sanhoury_back_cd))
                        }
                    },
                    actions = {
                        IconButton(onClick = { showSearch = !showSearch }) {
                            Icon(Icons.Default.Search, contentDescription = stringResource(R.string.sanhoury_search_cd))
                        }
                        // أيقونة «ضبط» بين البحث والفهرس
                        IconButton(onClick = { showSettings = true }) {
                            Icon(Icons.Default.Tune, contentDescription = stringResource(R.string.sanhoury_settings_cd))
                        }
                        if (doc != null) {
                            IconButton(onClick = { showToc = true }) {
                                Icon(Icons.Default.FormatListBulleted, contentDescription = stringResource(R.string.sanhoury_toc_cd))
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        titleContentColor = MaterialTheme.colorScheme.onPrimary,
                        navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                        actionIconContentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                )
                if (doc != null) {
                    LinearProgressIndicator(
                        progress = { readProgress.value },
                        modifier = Modifier.fillMaxWidth().height(2.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        trackColor = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when {
                state.loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        com.josephlawyer.app.core.ui.components.DownloadStatusBlock(
                            title = stringResource(loadingTextRes),
                            modifier = Modifier.padding(32.dp),
                        )
                    }
                }
                state.error != null -> {
                    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            EmptyState(Icons.Default.Info, stringResource(errorTitleRes), state.error.orEmpty())
                        }
                        TextButton(onClick = { vm.retry(volume) }, modifier = Modifier.padding(bottom = 24.dp)) {
                            Text(stringResource(R.string.sanhoury_retry))
                        }
                    }
                }
                doc != null && doc.blocks.isEmpty() -> {
                    Box(Modifier.fillMaxSize()) {
                        EmptyState(Icons.Default.Info, stringResource(R.string.sanhoury_error_title), stringResource(R.string.sanhoury_empty_document))
                    }
                }
                doc != null -> {
                    val contentBgModifier = if (readerBgColor != null) Modifier.background(readerBgColor) else Modifier
                    Column(Modifier.fillMaxSize().then(contentBgModifier)) {
                        if (showSearch) {
                            SanhourySearchBar(
                                query = state.searchQuery,
                                matchCount = state.searchMatches.size,
                                activePosition = state.activeMatchPosition,
                                onSearch = vm::search,
                                onNext = vm::nextMatch,
                                onPrevious = vm::previousMatch,
                                onClose = { showSearch = false; vm.clearSearch() },
                            )
                        }
                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            com.josephlawyer.app.library.ResumeReadingBanner(
                    positionKey = positionKey,
                    onResume = { pos ->
                        scope.launch {
                            runCatching {
                                val storedIndex = context.getSharedPreferences("sanhoury_reader_layout", android.content.Context.MODE_PRIVATE).getInt("$positionKey:item", -1)
                                val targetItem = if (storedIndex >= 0) storedIndex.coerceIn(0, renderRows.size) else blockItemIndex(pos.firstVisibleItemIndex)
                                listState.scrollToItem(targetItem, pos.firstVisibleItemOffset)
                            }
                        }
                    },
                )
                LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(bottom = 32.dp),
                            ) {
                                item(key = "font-controls") {
                                    Text(
                                        stringResource(R.string.sanhoury_blocks_total, doc.blocks.size),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                                    )
                                }
                                items(
                                    renderRows.size,
                                    key = { pos ->
                                        val r = renderRows[pos]
                                        if (r.kind == 1) "toc-h-$volume-${r.runStart}" else "sh-$volume-${r.blockIndex}"
                                    },
                                ) { pos ->
                                    val row = renderRows[pos]
                                    if (row.kind == 1) {
                                        val expanded = tocGroupExpanded[row.runStart] == true
                                        SanhouryTocGroupHeader(
                                            count = row.count,
                                            expanded = expanded,
                                            onToggle = { tocGroupExpanded[row.runStart] = !expanded; tocVersion++ },
                                        )
                                    } else {
                                        val block = doc.blocks.getOrNull(row.blockIndex)
                                        if (block != null) {
                                            val highlighted = state.searchMatches.isNotEmpty() && row.blockIndex == state.searchMatches.getOrNull(state.activeMatchPosition)
                                            SanhouryBlockRow(
                                                block = block,
                                                fontSize = fontSize,
                                                fontFamily = readerFontFamily,
                                                textColor = readerTextColor,
                                                highlighted = highlighted,
                                                searchQuery = state.searchQuery,
                                                bigHeadingMaxLevel = bigHeadingMaxLevel,
                                                onFootnoteClick = { activeFootnoteId = it },
                                                onCopy = { copyBlockText(block.text) },
                                                onTocClick = { target -> vm.jumpTo(target) },
                                            )
                                        }
                                    }
                                }
                            }
                            if (renderRows.size >= 2) {
                                GenericFastScrollbar(
                                    listState = listState,
                                    itemCount = renderRows.size,
                                    itemStartIndex = 1,
                                    labelAt = { i -> sanhouryScrollLabel(doc.blocks.getOrNull(itemToBlock.getOrElse(i) { -1 })) },
                                    modifier = Modifier.align(Alignment.CenterEnd),
                                    onJump = { index -> scope.launch { runCatching { listState.scrollToItem((1 + index).coerceIn(0, renderRows.size)) } } },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showToc && doc != null) {
        // العنوان المعتمد للفهرس: إن ظهر عنوان جديد في أي مكان من الصفحة المعروضة
        // فيُعتمد أول عنوان ظاهر (الأصغر فهرسًا)، حتى وإن كانت الصفحة لا تزال تعرض
        // نصوص عنوان سابق. وإن لم يظهر أي عنوان، نعود لآخر عنوان قبل بداية الصفحة.
        val currentHeadingBlock = remember(showToc) {
            val blocks = doc.blocks
            val visibleBlocks = listState.layoutInfo.visibleItemsInfo
                .map { currentBlockOf(it.index) }
                .filter { it in blocks.indices }
            val firstVisible = visibleBlocks.minOrNull() ?: 0
            val visibleHeadings = visibleBlocks.filter { blocks[it].type == "heading" }
            if (visibleHeadings.isNotEmpty()) {
                visibleHeadings.min()
            } else {
                (firstVisible downTo 0).firstOrNull { blocks[it].type == "heading" } ?: firstVisible
            }
        }
        SanhouryTocSheet(
            blocks = doc.blocks,
            currentBlockIndex = currentHeadingBlock,
            keepVisibleMaxLevel = bigHeadingMaxLevel,
            startExpanded = sourceKey != "taaliq",
            onDismiss = { showToc = false },
            onSelect = { index ->
                showToc = false
                vm.jumpTo(index)
            },
        )
    }

    if (showSettings) {
        SanhourySettingsSheet(onDismiss = { showSettings = false })
    }

    activeFootnoteId?.let { fid ->
        val text = doc?.footnotes?.get(fid).orEmpty()
        SanhouryFootnoteSheet(
            number = fid,
            text = text.ifBlank { stringResource(R.string.sanhoury_footnote_empty) },
            onDismiss = { activeFootnoteId = null },
        )
    }
}

private fun sanhouryScrollLabel(block: SanhouryBlock?): String {
    if (block == null) return ""
    return when (block.type) {
        "heading" -> block.text.take(18)
        "toc" -> block.text.take(18)
        else -> ""
    }
}

@Composable
private fun SanhourySearchBar(
    query: String,
    matchCount: Int,
    activePosition: Int,
    onSearch: (String) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onClose: () -> Unit,
) {
    var draft by rememberSaveable(query) { mutableStateOf(query) }
    Surface(color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text(stringResource(R.string.sanhoury_search_placeholder)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearch(draft) }),
                    trailingIcon = {
                        if (draft.isNotBlank()) {
                            IconButton(onClick = { draft = ""; onSearch("") }) {
                                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.sanhoury_search_clear_cd))
                            }
                        }
                    },
                )
                Spacer(Modifier.width(2.dp))
                IconButton(onClick = { onSearch(draft) }) {
                    Icon(Icons.Default.Search, contentDescription = stringResource(R.string.sanhoury_search_cd), tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = onClose) { Icon(Icons.Default.Close, contentDescription = stringResource(R.string.sanhoury_search_close_cd)) }
            }
            if (query.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                    Text(
                        if (matchCount > 0) {
                            stringResource(R.string.sanhoury_search_match_position, activePosition + 1, matchCount)
                        } else {
                            stringResource(R.string.sanhoury_search_no_results)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onPrevious, enabled = matchCount > 0, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.KeyboardArrowUp, contentDescription = stringResource(R.string.sanhoury_search_previous_cd))
                    }
                    IconButton(onClick = onNext, enabled = matchCount > 0, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = stringResource(R.string.sanhoury_search_next_cd))
                    }
                }
            }
        }
    }
}

@Composable
private fun SanhouryBlockRow(
    block: SanhouryBlock,
    fontSize: Int,
    fontFamily: FontFamily,
    textColor: Color?,
    highlighted: Boolean,
    searchQuery: String = "",
    bigHeadingMaxLevel: Int,
    onFootnoteClick: (String) -> Unit,
    onCopy: () -> Unit,
    onTocClick: (Int) -> Unit,
) {
    val highlightModifier = if (highlighted) {
        Modifier.background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f))
    } else {
        Modifier
    }
    // لون النص المختار (أو لون السمة الافتراضي عند عدم التحديد)
    val bodyColor = textColor ?: MaterialTheme.colorScheme.onSurface
    when (block.type) {
        "heading" -> {
            val level = block.level ?: 4
            val centered = level <= 2
            Column(
                modifier = Modifier.fillMaxWidth()
                    .then(highlightModifier)
                    .padding(
                        start = if (centered) 16.dp else 16.dp + headingIndent(level),
                        end = 16.dp,
                        top = if (level == 1) 20.dp else 14.dp,
                        bottom = 6.dp,
                    ),
            ) {
                if (level == 1) {
                    androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(bottom = 12.dp))
                }
                Row(verticalAlignment = Alignment.Top) {
                    HighlightedPlainText(
                        text = block.text,
                        query = searchQuery,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = headingFontSize(level).sp,
                            lineHeight = (headingFontSize(level) + 8).sp,
                            fontFamily = headingFontFamily(level, bigHeadingMaxLevel),
                            fontWeight = FontWeight.Bold,
                            color = bodyColor,
                            textAlign = if (centered) TextAlign.Center else TextAlign.Start,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    if (!centered) {
                        IconButton(onClick = onCopy, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(26.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                if (level == 1) {
                    androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(top = 12.dp))
                }
            }
        }
        "toc" -> {
            val level = block.level ?: 1
            val target = block.targetIndex
            Row(
                modifier = Modifier.fillMaxWidth()
                    .then(highlightModifier)
                    .let { m -> if (target != null) m.clickable { onTocClick(target) } else m }
                    .padding(start = 16.dp + headingIndent(level.coerceAtMost(9)), end = 16.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                HighlightedPlainText(
                    text = block.text,
                    query = searchQuery,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = (fontSize - 1).sp,
                        fontFamily = fontFamily,
                        color = if (target != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        textDecoration = if (target != null) TextDecoration.Underline else null,
                    ),
                    modifier = Modifier.weight(1f),
                )
                if (!block.page.isNullOrBlank()) {
                    Spacer(Modifier.width(8.dp))
                    Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                        Text(
                            block.page,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                        )
                    }
                }
            }
        }
        "edition" -> {
            Text(
                block.text,
                modifier = Modifier.fillMaxWidth().then(highlightModifier).padding(horizontal = 24.dp, vertical = 4.dp),
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = (fontSize - 2).sp, fontFamily = fontFamily),
                fontStyle = FontStyle.Italic,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        "preface" -> {
            Row(
                modifier = Modifier.fillMaxWidth().then(highlightModifier).padding(start = 32.dp, end = 16.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    "•",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(end = 8.dp),
                )
                Text(
                    block.text,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = fontSize.sp, lineHeight = (fontSize + 8).sp, fontFamily = fontFamily),
                    color = bodyColor,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        else -> {
            // body
            if (block.text == "***." || block.text == "***") {
                Text(
                    "* * *",
                    modifier = Modifier.fillMaxWidth().then(highlightModifier).padding(vertical = 10.dp),
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = fontFamily),
                )
            } else {
                SanhouryBodyParagraph(
                    rawText = block.text,
                    fontSize = fontSize,
                    fontFamily = fontFamily,
                    bodyColor = bodyColor,
                    searchQuery = searchQuery,
                    highlightModifier = highlightModifier,
                    onFootnoteClick = onFootnoteClick,
                    onCopy = onCopy,
                )
            }
        }
    }
}

/**
 * فقرة متن — النص المرئي نص عادي (Text بسيط) بلا أي تحليل مواضع أو محتوى
 * مضمّن. أرقام الحواشي المتعلقة بالفقرة (إن وُجدت) تُعرض كشارات صغيرة أسفل
 * الفقرة، بلون رقم الحاشية الأصلي من المستند، قابلة للنقر لفتح نصها.
 */
@Composable
private fun highlightQuery(text: String, query: String): AnnotatedString {
    val terms = query.trim().split(' ').filter { it.isNotBlank() }
    if (terms.isEmpty() || text.isEmpty()) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text)
        val hay = text
        terms.forEach { term ->
            var start = 0
            while (start < hay.length) {
                val i = hay.indexOf(term, start, ignoreCase = true)
                if (i < 0) break
                addStyle(SpanStyle(background = Color(0x66FFEB3B)), i, i + term.length)
                start = i + term.length
            }
        }
    }
}

@Composable
private fun HighlightedPlainText(text: String, query: String, style: TextStyle, modifier: Modifier = Modifier) {
    Text(text = highlightQuery(text, query), style = style, modifier = modifier)
}

@Composable
private fun SanhouryBodyParagraph(
    rawText: String,
    fontSize: Int,
    fontFamily: FontFamily,
    bodyColor: Color,
    searchQuery: String = "",
    highlightModifier: Modifier,
    onFootnoteClick: (String) -> Unit,
    onCopy: () -> Unit,
) {
    val parsed = remember(rawText) { runCatching { parseParagraph(rawText) }.getOrDefault(ParsedParagraph(rawText, emptyList())) }
    Column(
        modifier = Modifier.fillMaxWidth().then(highlightModifier)
            .clickable(onClick = onCopy)
            .padding(horizontal = 16.dp, vertical = 5.dp),
    ) {
        Text(
            text = highlightQuery(parsed.display, searchQuery),
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = fontSize.sp, lineHeight = (fontSize + 9).sp, fontFamily = fontFamily, color = bodyColor, textAlign = TextAlign.Justify),
        )
        if (parsed.footnoteIds.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                parsed.footnoteIds.forEach { fid ->
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = FootnoteMarkerColor.copy(alpha = 0.12f),
                        modifier = Modifier.clickable { onFootnoteClick(fid) },
                    ) {
                        Text(
                            fid,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = FootnoteMarkerColor,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

/** رأس مجموعة فهرس مدرجة داخل النص — زر طيّ/توسيع (مطويّ افتراضيًا). */
@Composable
private fun SanhouryTocGroupHeader(count: Int, expanded: Boolean, onToggle: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.sanhoury_toc_inline_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    stringResource(R.string.sanhoury_toc_inline_count, count),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                contentDescription = stringResource(if (expanded) R.string.sanhoury_toc_collapse_cd else R.string.sanhoury_toc_expand_cd),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

private data class TocHeading(
    val blockIndex: Int,
    val block: SanhouryBlock,
    val level: Int,
    val hasChildren: Boolean,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SanhouryTocSheet(
    blocks: List<SanhouryBlock>,
    currentBlockIndex: Int,
    keepVisibleMaxLevel: Int,
    startExpanded: Boolean,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val headings = remember(blocks) {
        val raw = blocks.mapIndexedNotNull { idx, b ->
            if (b.type == "heading") idx to b else null
        }
        raw.mapIndexed { i, (idx, block) ->
            val level = block.level ?: 4
            val hasChildren = raw.drop(i + 1).takeWhile { (it.second.level ?: 4) > level }.isNotEmpty()
            TocHeading(idx, block, level, hasChildren)
        }
    }
    val expandableIds = remember(headings) { headings.filter { it.hasChildren }.map { it.blockIndex } }
    var tocQuery by remember { mutableStateOf("") }
    var fullyExpanded by remember(startExpanded) { mutableStateOf(startExpanded) }
    val expandedParents = remember(headings, startExpanded) {
        mutableStateMapOf<Int, Boolean>().apply {
            if (startExpanded) expandableIds.forEach { this[it] = true }
        }
    }
    fun isHeadingVisible(pos: Int): Boolean {
        val item = headings[pos]
        if (item.level <= keepVisibleMaxLevel) return true
        var parent = pos - 1
        while (parent >= 0) {
            if (headings[parent].level < item.level) {
                return isHeadingVisible(parent) && expandedParents[headings[parent].blockIndex] == true
            }
            parent--
        }
        return false
    }
    val visibleHeadings = remember(headings, fullyExpanded, expandedParents.toMap(), tocQuery) {
        val base = if (fullyExpanded) headings else headings.filterIndexed { pos, _ -> isHeadingVisible(pos) }
        val q = tocQuery.trim()
        if (q.isBlank()) base else headings.filter { it.block.text.contains(q, ignoreCase = true) }
    }
    val currentHeadingPos = remember(headings, currentBlockIndex) {
        val exact = headings.indexOfFirst { it.blockIndex == currentBlockIndex }
        val pos = if (exact >= 0) exact else headings.indexOfLast { it.blockIndex <= currentBlockIndex }
        pos.coerceAtLeast(0)
    }
    val tocListState = rememberLazyListState()
    LaunchedEffect(visibleHeadings, currentHeadingPos) {
        if (visibleHeadings.isEmpty()) return@LaunchedEffect
        val currentId = headings.getOrNull(currentHeadingPos)?.blockIndex ?: return@LaunchedEffect
        val visiblePos = visibleHeadings.indexOfFirst { it.blockIndex == currentId }.takeIf { it >= 0 }
            ?: visibleHeadings.indexOfLast { it.blockIndex <= currentId }.coerceAtLeast(0)
        runCatching { tocListState.scrollToItem(visiblePos.coerceIn(0, visibleHeadings.lastIndex)) }
    }
    fun expandAll() {
        expandableIds.forEach { expandedParents[it] = true }
        fullyExpanded = true
    }
    fun collapseToKeptLevels() {
        expandedParents.clear()
        fullyExpanded = false
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(Modifier.fillMaxWidth().heightIn(max = 560.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Text(
                    stringResource(R.string.sanhoury_toc_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.width(8.dp))
                OutlinedTextField(
                    value = tocQuery,
                    onValueChange = { tocQuery = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.sanhoury_toc_search_placeholder), style = MaterialTheme.typography.bodySmall) },
                    trailingIcon = {
                        if (tocQuery.isNotBlank()) {
                            IconButton(onClick = { tocQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.sanhoury_search_clear_cd))
                            }
                        }
                    },
                )
                IconButton(onClick = { if (fullyExpanded) collapseToKeptLevels() else expandAll() }) {
                    Icon(
                        if (fullyExpanded) Icons.Default.UnfoldLess else Icons.Default.UnfoldMore,
                        contentDescription = stringResource(
                            if (fullyExpanded) R.string.sanhoury_toc_collapse_kept_cd else R.string.sanhoury_toc_expand_all_cd,
                        ),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            androidx.compose.material3.HorizontalDivider()
            if (headings.isEmpty()) {
                Box(Modifier.fillMaxWidth().padding(24.dp)) {
                    Text(
                        stringResource(R.string.sanhoury_toc_empty),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            } else {
                LazyColumn(state = tocListState, modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(vertical = 8.dp, horizontal = 8.dp)) {
                    items(visibleHeadings, key = { it.blockIndex }) { item ->
                        val isCurrent = item.blockIndex == headings.getOrNull(currentHeadingPos)?.blockIndex
                        val rowModifier = if (isCurrent) Modifier.background(TocCurrentHighlight, RoundedCornerShape(8.dp)) else Modifier
                        val expanded = expandedParents[item.blockIndex] == true
                        Row(
                            modifier = Modifier.fillMaxWidth().then(rowModifier),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                item.block.text,
                                modifier = Modifier.weight(1f)
                                    .clickable { onSelect(item.blockIndex) }
                                    .padding(start = 8.dp + headingIndent(item.level), end = 4.dp, top = 8.dp, bottom = 8.dp),
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = headingFontSize(item.level).coerceAtMost(16).sp),
                                fontWeight = if (isCurrent || item.level <= 3) FontWeight.Bold else FontWeight.Normal,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            if (item.hasChildren) {
                                IconButton(
                                    onClick = {
                                        val next = !expanded
                                        expandedParents[item.blockIndex] = next
                                        fullyExpanded = expandableIds.isNotEmpty() && expandableIds.all { expandedParents[it] == true }
                                    },
                                ) {
                                    Icon(
                                        if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                        contentDescription = stringResource(
                                            if (expanded) R.string.sanhoury_toc_collapse_cd else R.string.sanhoury_toc_expand_cd,
                                        ),
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * لوحة «ضبط القراءة»: حجم الخط ونوعه ولونه ولون الخلفية. تُحفظ الخيارات في
 * SanhouryReaderSettings (بالذاكرة طوال عمل التطبيق، وتعود للافتراضي عند إغلاقه).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SanhourySettingsSheet(onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = 620.dp).padding(horizontal = 20.dp).navigationBarsPadding(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 6.dp)) {
                Icon(Icons.Default.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Text(
                    stringResource(R.string.sanhoury_settings_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { SanhouryReaderSettings.reset() }) {
                    Text(stringResource(R.string.sanhoury_settings_reset))
                }
            }
            androidx.compose.material3.HorizontalDivider(Modifier.padding(bottom = 8.dp))

            LazyColumn(Modifier.fillMaxWidth()) {
                // === حجم الخط ===
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(R.string.sanhoury_settings_font_size), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceVariant, tonalElevation = 1.dp) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
                                IconButton(onClick = { SanhouryReaderSettings.fontSize = (SanhouryReaderSettings.fontSize - 1).coerceAtLeast(13) }, modifier = Modifier.size(36.dp)) {
                                    Icon(Icons.Default.Remove, contentDescription = stringResource(R.string.sanhoury_smaller_text), tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                }
                                Text("${SanhouryReaderSettings.fontSize}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(horizontal = 6.dp))
                                IconButton(onClick = { SanhouryReaderSettings.fontSize = (SanhouryReaderSettings.fontSize + 1).coerceAtMost(22) }, modifier = Modifier.size(36.dp)) {
                                    Icon(Icons.Default.Add, contentDescription = stringResource(R.string.sanhoury_larger_text), tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
                // === نوع الخط ===
                item {
                    Text(stringResource(R.string.sanhoury_settings_font_family), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp, bottom = 6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        val families = listOf(
                            SanhouryFontChoice.TIMES to stringResource(R.string.sanhoury_font_times),
                            SanhouryFontChoice.DTNASKH to stringResource(R.string.sanhoury_font_dtnaskh),
                            SanhouryFontChoice.DEFAULT to stringResource(R.string.sanhoury_settings_default),
                        )
                        families.forEach { (choice, label) ->
                            val selected = SanhouryReaderSettings.fontChoice == choice
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.weight(1f).clickable { SanhouryReaderSettings.fontChoice = choice },
                            ) {
                                Text(
                                    label,
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontFamily = readerFontFamily(choice),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
                // === لون الخط ===
                item {
                    Text(stringResource(R.string.sanhoury_settings_text_color), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
                    ColorSwatchRow(
                        palette = SanhouryReaderSettings.textColorPalette,
                        selected = SanhouryReaderSettings.textColor,
                        onSelect = { SanhouryReaderSettings.textColor = it },
                    )
                }
                // === لون الخلفية ===
                item {
                    Text(stringResource(R.string.sanhoury_settings_bg_color), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
                    ColorSwatchRow(
                        palette = SanhouryReaderSettings.backgroundColorPalette,
                        selected = SanhouryReaderSettings.backgroundColor,
                        onSelect = { SanhouryReaderSettings.backgroundColor = it },
                    )
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

/** صف عيّنات ألوان قابلة للاختيار؛ العنصر الأول (null) = «الافتراضي». */
@Composable
private fun ColorSwatchRow(palette: List<Color?>, selected: Color?, onSelect: (Color?) -> Unit) {
    val defaultLabel = stringResource(R.string.sanhoury_settings_default)
    val selectedCd = stringResource(R.string.sanhoury_color_selected_cd)
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        palette.forEach { color ->
            val isSelected = color == selected
            val ring = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(color ?: MaterialTheme.colorScheme.surfaceVariant, CircleShape)
                    .border(BorderStroke(if (isSelected) 3.dp else 1.dp, ring), CircleShape)
                    .clickable { onSelect(color) },
                contentAlignment = Alignment.Center,
            ) {
                when {
                    color == null -> Text("د", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    isSelected -> Icon(Icons.Default.Check, contentDescription = selectedCd, tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
    // وصف تعذّر عرضه بصريًا للعنصر الافتراضي
    Text(defaultLabel + " = د", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SanhouryFootnoteSheet(number: String, text: String, onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp).navigationBarsPadding()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                    Text(
                        number,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    stringResource(R.string.sanhoury_footnote_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Justify,
                modifier = Modifier.padding(bottom = 24.dp),
            )
        }
    }
}
