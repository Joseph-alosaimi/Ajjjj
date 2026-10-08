@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.josephlawyer.app.library.hadith.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josephlawyer.app.library.hadith.data.BookCatalog
import com.josephlawyer.app.library.hadith.data.DisplayMode
import com.josephlawyer.app.library.hadith.data.narratorName
import com.josephlawyer.app.library.hadith.data.title
import com.josephlawyer.app.library.hadith.data.toArabicDigits
import com.josephlawyer.app.library.hadith.ui.components.CenterLoading
import com.josephlawyer.app.library.hadith.ui.components.EmptyContent
import com.josephlawyer.app.library.hadith.ui.components.ErrorContent
import com.josephlawyer.app.library.hadith.ui.components.HadithActionsSheet
import com.josephlawyer.app.library.hadith.ui.components.HadithJumpDialog
import com.josephlawyer.app.library.hadith.ui.components.HadithReaderBottomBar
import com.josephlawyer.app.library.hadith.ui.components.shareText
import com.josephlawyer.app.library.hadith.ui.components.stripHadithDiacritics
import com.josephlawyer.app.library.hadith.ui.theme.AmiriFont
import com.josephlawyer.app.library.hadith.viewmodel.BookLoadState
import com.josephlawyer.app.library.hadith.viewmodel.HadithViewModel
import kotlinx.coroutines.launch

/**
 * صفحة نص الحديث — مبنية على تجربة قارئ القرآن نفسها:
 * شريط سفلي للتنقل بين الأحاديث مع ضبط الخط، وأزرار عائمة للحفظ والفهرس والإجراءات،
 * وورقة إجراءات موحّدة للنسخ والمشاركة والحفظ، مع الحفاظ على بنية محتوى الحديث.
 */
@Composable
fun HadithDetailScreen(
    bookKey: String,
    hadithId: Int,
    viewModel: HadithViewModel,
    onBack: () -> Unit,
    onOpenHadith: (Int) -> Unit = {},
    onOpenChapters: () -> Unit = {},
) {
    val info = BookCatalog.find(bookKey) ?: return
    val states by viewModel.bookStates.collectAsState()
    val favorites by viewModel.favorites.collectAsState()
    val displayMode by viewModel.displayMode.collectAsState()
    val arabicFontScale by viewModel.arabicFontScale.collectAsState()
    val englishFontScale by viewModel.englishFontScale.collectAsState()
    val showDiacritics by viewModel.showDiacritics.collectAsState()
    val viewMode by viewModel.viewMode.collectAsState()
    val lineSpacing by viewModel.lineSpacing.collectAsState()
    val keepScreenOn by viewModel.keepScreenOn.collectAsState()
    val state = states[bookKey] ?: BookLoadState.Idle
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val arabicFontFamily by viewModel.arabicFontFamily.collectAsState()
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showActionsSheet by remember { mutableStateOf(false) }
    var showJumpDialog by remember { mutableStateOf(false) }
    var fabExpanded by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()

    LaunchedEffect(bookKey) { viewModel.openBook(bookKey) }
    LaunchedEffect(hadithId) { fabExpanded = false }

    // إبقاء الشاشة مضاءة أثناء القراءة — مقتبس من قارئ القرآن
    val view = LocalView.current
    DisposableEffect(keepScreenOn) {
        view.keepScreenOn = keepScreenOn
        onDispose { view.keepScreenOn = false }
    }

    if (showSettingsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSettingsSheet = false },
            sheetState = sheetState,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text("إعدادات القراءة", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

                Column {
                    Text("لغة العرض", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DisplayMode.entries.forEach { mode ->
                            FilterChip(
                                selected = displayMode == mode,
                                onClick = { viewModel.setDisplayMode(mode) },
                                label = { Text(mode.labelAr, maxLines = 1) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    Text(
                        "شكل القائمة",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("cards" to "قائمة بطائق", "continuous" to "صفحات متصلة").forEach { (mode, label) ->
                            FilterChip(
                                selected = viewMode == mode,
                                onClick = { viewModel.setViewMode(mode) },
                                label = { Text(label) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                Column {
                    Text("نوع الخط العربي", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("default" to "الافتراضي", "amiri" to "أميري").forEach { (family, label) ->
                            FilterChip(
                                selected = arabicFontFamily == family,
                                onClick = { viewModel.setArabicFontFamily(family) },
                                label = { Text(label) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                Column {
                    Text("حجم الخط العربي", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Slider(arabicFontScale, viewModel::setArabicFontScale, valueRange = 0.7f..1.6f, steps = 7)

                    Text(
                        "حجم الخط الإنجليزي",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    Slider(englishFontScale, viewModel::setEnglishFontScale, valueRange = 0.7f..1.6f, steps = 7)

                    Text(
                        "تباعد الأسطر",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    Slider(lineSpacing, viewModel::setLineSpacing, valueRange = 0.8f..1.8f, steps = 9)
                }

                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("إظهار التشكيل", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Switch(checked = showDiacritics, onCheckedChange = viewModel::setShowDiacritics)
                }
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("إبقاء الشاشة مضاءة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Switch(checked = keepScreenOn, onCheckedChange = viewModel::setKeepScreenOn)
                }
                Spacer(Modifier.height(32.dp))
            }
        }
    }

    val ready = state as? BookLoadState.Ready
    val hadiths = ready?.book?.hadiths.orEmpty()
    val currentIndex = hadiths.indexOfFirst { it.id == hadithId }
    val hadith = hadiths.getOrNull(currentIndex)
    val chapter = hadith?.let { item -> ready?.book?.chapters?.firstOrNull { it.id == item.chapterId } }
    val isFavorite = favorites.any { it.bookKey == bookKey && it.hadithId == hadithId }
    val canPrev = currentIndex > 0
    val canNext = currentIndex >= 0 && currentIndex < hadiths.lastIndex

    val arabicText = if (hadith == null) "" else {
        if (showDiacritics) hadith.arabic else stripHadithDiacritics(hadith.arabic)
    }
    val englishText = hadith?.english?.text.orEmpty()
    val englishNarrator = hadith?.english?.narrator.orEmpty()
    val arabicNarrator = hadith?.narratorName().orEmpty()
    val fontFamily: FontFamily? = if (arabicFontFamily == "amiri") AmiriFont else null
    val sourceLine = "${info.title}، ${chapter?.arabic.orEmpty()}، حديث رقم ${hadith?.idInBook ?: 0}"
    val sourceLineEn = "${info.titleEn} • ${chapter?.english.orEmpty()} • Hadith No. ${hadith?.idInBook ?: 0}"

    if (showActionsSheet && hadith != null) {
        HadithActionsSheet(
            headerLine = "${info.title(displayMode)}  •  حديث ${hadith.idInBook.toString().toArabicDigits()}",
            arabicText = arabicText,
            englishText = englishText,
            englishNarrator = englishNarrator,
            arabicNarrator = arabicNarrator,
            sourceLine = sourceLine,
            sourceLineEn = sourceLineEn,
            isSaved = isFavorite,
            arabicFontFamily = fontFamily,
            onDismiss = { showActionsSheet = false },
            onToggleSave = { viewModel.toggleFavorite(info, chapter, hadith) },
            onCopied = { message -> scope.launch { snackbar.showSnackbar(message) } },
        )
    }

    if (showJumpDialog && hadiths.isNotEmpty()) {
        val minNumber = hadiths.first().idInBook
        val maxNumber = hadiths.last().idInBook
        HadithJumpDialog(
            title = "الانتقال إلى حديث",
            hint = "اكتب رقم الحديث داخل ${info.title} للانتقال إليه مباشرة.",
            minValue = minNumber,
            maxValue = maxNumber,
            onDismiss = { showJumpDialog = false },
            onJump = { number ->
                showJumpDialog = false
                hadiths.firstOrNull { it.idInBook == number }?.let { onOpenHadith(it.id) }
            },
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {}, // تم حذف شريط التسمية بناءً على طلب المستخدم
        floatingActionButton = {
            if (hadith != null) {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AnimatedVisibility(
                        visible = fabExpanded,
                        enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom),
                        exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ExtendedFloatingActionButton(
                                onClick = { viewModel.toggleFavorite(info, chapter, hadith) },
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                icon = {
                                    Icon(
                                        if (isFavorite) Icons.Filled.BookmarkAdded else Icons.Outlined.BookmarkAdd,
                                        contentDescription = null,
                                    )
                                },
                                text = {
                                    Text(
                                        if (isFavorite) "إلغاء الحفظ" else "حفظ الحديث",
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                },
                                modifier = Modifier.width(140.dp),
                            )
                            ExtendedFloatingActionButton(
                                onClick = {
                                    fabExpanded = false
                                    onOpenChapters()
                                },
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                icon = { Icon(Icons.AutoMirrored.Outlined.MenuBook, contentDescription = null) },
                                text = { Text("الفهرس", maxLines = 1, softWrap = false) },
                                modifier = Modifier.width(140.dp),
                            )
                            ExtendedFloatingActionButton(
                                onClick = {
                                    fabExpanded = false
                                    showActionsSheet = true
                                },
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                icon = { Icon(Icons.Outlined.MoreHoriz, contentDescription = null) },
                                text = { Text("إجراءات", maxLines = 1, softWrap = false) },
                                modifier = Modifier.width(140.dp),
                            )
                        }
                    }
                    SmallFloatingActionButton(
                        onClick = { fabExpanded = !fabExpanded },
                        containerColor = MaterialTheme.colorScheme.primary.copy(alpha = if (fabExpanded) 0.85f else 0.30f),
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp),
                    ) {
                        Icon(
                            if (fabExpanded) Icons.Outlined.Close else Icons.Outlined.Apps,
                            contentDescription = if (fabExpanded) "إخفاء الأزرار" else "إظهار الأزرار",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        },
        bottomBar = {
            if (hadith != null && hadiths.isNotEmpty()) {
                HadithReaderBottomBar(
                    title = "حديث ${hadith.idInBook.toString().toArabicDigits()}",
                    subtitle = "${(currentIndex + 1).toString().toArabicDigits()} من ${hadiths.size.toString().toArabicDigits()}  •  اضغط للانتقال",
                    fontScale = arabicFontScale,
                    onFontScale = { delta ->
                        viewModel.setArabicFontScale((arabicFontScale + delta).coerceIn(0.7f, 1.6f))
                    },
                    canPrev = canPrev,
                    canNext = canNext,
                    onPrev = {
                        fabExpanded = false
                        hadiths.getOrNull(currentIndex - 1)?.let { onOpenHadith(it.id) }
                    },
                    onNext = {
                        fabExpanded = false
                        hadiths.getOrNull(currentIndex + 1)?.let { onOpenHadith(it.id) }
                    },
                    onJump = { showJumpDialog = true },
                    onOpenSettings = { showSettingsSheet = true },
                    prevLabel = "الحديث السابق",
                    nextLabel = "الحديث التالي",
                )
            }
        },
    ) { padding ->
        when (state) {
            BookLoadState.Idle, BookLoadState.Parsing -> CenterLoading("جارِ فتح الحديث…", Modifier.padding(padding))
            is BookLoadState.Downloading -> CenterLoading("جارِ تنزيل الكتاب المطلوب…", Modifier.padding(padding))
            is BookLoadState.Error -> ErrorContent(state.message, { viewModel.retry(bookKey) }, onBack, Modifier.padding(padding))
            is BookLoadState.Ready -> {
                if (hadith == null) {
                    EmptyContent("الحديث غير موجود", "قد يكون الملف قد تغير. ارجع إلى فهرس الكتاب.", Modifier.padding(padding))
                } else {
                    LaunchedEffect(hadith.id) { viewModel.addToHistory(info, chapter, hadith) }

                    LazyColumn(
                        state = listState,
                        modifier = Modifier.padding(padding).fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 110.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(18.dp),
                            ) {
                                Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(onClick = onBack, modifier = Modifier.size(32.dp)) {
                                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                                            }
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                info.title(displayMode),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                        Text(
                                            "رقم ${hadith.idInBook.toString().toArabicDigits()}",
                                            style = MaterialTheme.typography.labelLarge,
                                        )
                                    }
                                    Text(
                                        chapter?.title(displayMode).orEmpty(),
                                        modifier = Modifier.padding(top = 6.dp),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                                    )
                                }
                            }
                        }
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showActionsSheet = true },
                                shape = RoundedCornerShape(22.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Column(modifier = Modifier.padding(20.dp)) {
                                    Row {
                                        Icon(
                                            Icons.Outlined.AccountCircle,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                        Column(modifier = Modifier.padding(start = 10.dp)) {
                                            Text(
                                                "الراوي",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Text(
                                                when (displayMode) {
                                                    DisplayMode.EnglishOnly ->
                                                        englishNarrator.ifBlank { arabicNarrator }
                                                    else -> arabicNarrator
                                                },
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                    }
                                    HorizontalDivider(
                                        modifier = Modifier.padding(vertical = 18.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant,
                                    )

                                    if (displayMode != DisplayMode.EnglishOnly) {
                                        Text(
                                            text = arabicText,
                                            modifier = Modifier.fillMaxWidth(),
                                            fontSize = (21f * arabicFontScale).sp,
                                            lineHeight = (38f * arabicFontScale * lineSpacing).sp,
                                            textAlign = TextAlign.Start,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontFamily = fontFamily,
                                        )
                                    }

                                    if (displayMode != DisplayMode.ArabicOnly && englishText.isNotBlank()) {
                                        if (displayMode == DisplayMode.Both) {
                                            Spacer(Modifier.height(16.dp))
                                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                            Spacer(Modifier.height(16.dp))
                                        }
                                        if (englishNarrator.isNotBlank()) {
                                            Text(
                                                text = englishNarrator,
                                                fontSize = (15f * englishFontScale).sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                textAlign = TextAlign.Start,
                                            )
                                            Spacer(Modifier.height(8.dp))
                                        }
                                        Text(
                                            text = englishText,
                                            modifier = Modifier.fillMaxWidth(),
                                            fontSize = (16f * englishFontScale).sp,
                                            lineHeight = (28f * englishFontScale * lineSpacing).sp,
                                            textAlign = TextAlign.Start,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                    Spacer(Modifier.height(12.dp))
                                    Text(
                                        "اضغط على نص الحديث لفتح خيارات النسخ والمشاركة والحفظ.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.Outlined.MenuBook,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    "المصدر: ${info.title(displayMode)}، ${chapter?.title(displayMode).orEmpty()}، الحديث ${hadith.idInBook.toString().toArabicDigits()}",
                                    modifier = Modifier
                                        .padding(start = 9.dp)
                                        .weight(1f),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        shareText(
                                            context,
                                            buildString {
                                                append(arabicText)
                                                append("\n\nالراوي: $arabicNarrator\n")
                                                append(sourceLine)
                                            },
                                        )
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    "مشاركة سريعة للحديث",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
