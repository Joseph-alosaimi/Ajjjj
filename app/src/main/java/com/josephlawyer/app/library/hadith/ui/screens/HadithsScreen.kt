package com.josephlawyer.app.library.hadith.ui.screens
import com.josephlawyer.app.R

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.josephlawyer.app.library.hadith.data.BookCatalog
import com.josephlawyer.app.library.hadith.data.DisplayMode
import com.josephlawyer.app.library.hadith.data.matchesQuery
import com.josephlawyer.app.library.hadith.data.title
import com.josephlawyer.app.library.hadith.data.toArabicDigits
import com.josephlawyer.app.library.hadith.ui.components.CenterLoading
import com.josephlawyer.app.library.hadith.ui.components.EmptyContent
import com.josephlawyer.app.library.hadith.ui.components.ErrorContent
import com.josephlawyer.app.library.hadith.ui.components.HadithJumpDialog
import com.josephlawyer.app.library.hadith.ui.components.HadithListCard
import com.josephlawyer.app.library.hadith.ui.components.HadithReaderBottomBar
import com.josephlawyer.app.library.hadith.viewmodel.BookLoadState
import com.josephlawyer.app.library.hadith.viewmodel.HadithViewModel
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun HadithsScreen(
    bookKey: String,
    chapterId: Int,
    viewModel: HadithViewModel,
    onBack: () -> Unit,
    onHadithClick: (Int) -> Unit,
) {
    val info = BookCatalog.find(bookKey) ?: return
    val states by viewModel.bookStates.collectAsState()
    val favorites by viewModel.favorites.collectAsState()
    val displayMode by viewModel.displayMode.collectAsState()
    val searchEnglish by viewModel.searchEnglish.collectAsState()
    val arabicFontFamily by viewModel.arabicFontFamily.collectAsState()
    val viewMode by viewModel.viewMode.collectAsState()
    val arabicFontScale by viewModel.arabicFontScale.collectAsState()
    val state = states[bookKey] ?: BookLoadState.Idle
    LaunchedEffect(bookKey) { viewModel.openBook(bookKey) }

    val ready = state as? BookLoadState.Ready
    val chapter = ready?.book?.chapters?.firstOrNull { it.id == chapterId }

    // حالة التمرير والبحث مرفوعة لمستوى الشاشة حتى يستخدمها الشريط السفلي
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var queryText by remember(bookKey, chapterId) { mutableStateOf("") }
    var submittedQuery by remember(bookKey, chapterId) { mutableStateOf("") }
    var showJumpDialog by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    val settingsSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val showDiacritics by viewModel.showDiacritics.collectAsState()

    val source = remember(ready?.book, chapterId) {
        ready?.book?.hadiths?.filter { it.chapterId == chapterId }.orEmpty()
    }
    val results = remember(source, submittedQuery, searchEnglish) {
        if (submittedQuery.isBlank()) source else source.filter { it.matchesQuery(submittedQuery, searchEnglish) }
    }
    val firstVisible = listState.firstVisibleItemIndex

    if (showJumpDialog && results.isNotEmpty()) {
        HadithJumpDialog(
            title = stringResource(R.string.hadith_jump_in_chapter),
            hint = stringResource(R.string.hadith_jump_hint),
            minValue = 1,
            maxValue = results.size,
            onDismiss = { showJumpDialog = false },
            onJump = { number ->
                showJumpDialog = false
                scope.launch { listState.animateScrollToItem((number - 1).coerceIn(0, results.lastIndex)) }
            },
        )
    }

    if (showSettingsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSettingsSheet = false },
            sheetState = settingsSheetState,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(stringResource(R.string.hadith_adjust_reading), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.hadith_display_language), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DisplayMode.entries.forEach { mode ->
                        FilterChip(
                            selected = displayMode == mode,
                            onClick = { viewModel.setDisplayMode(mode) },
                            label = { Text(mode.labelAr, maxLines = 1) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Text(stringResource(R.string.hadith_list_shape), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("cards" to stringResource(R.string.hadith_list_cards), "continuous" to stringResource(R.string.hadith_list_continuous)).forEach { (mode, label) ->
                        FilterChip(
                            selected = viewMode == mode,
                            onClick = { viewModel.setViewMode(mode) },
                            label = { Text(label) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Text(stringResource(R.string.hadith_arabic_font), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("default" to stringResource(R.string.hadith_font_default), "amiri" to stringResource(R.string.hadith_font_amiri)).forEach { (family, label) ->
                        FilterChip(
                            selected = arabicFontFamily == family,
                            onClick = { viewModel.setArabicFontFamily(family) },
                            label = { Text(label) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Text(stringResource(R.string.hadith_arabic_size), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Slider(arabicFontScale, viewModel::setArabicFontScale, valueRange = 0.7f..1.6f, steps = 7)
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(stringResource(R.string.hadith_show_tashkeel), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Switch(checked = showDiacritics, onCheckedChange = viewModel::setShowDiacritics)
                }
                Spacer(Modifier.height(28.dp))
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (results.isNotEmpty()) {
                HadithReaderBottomBar(
                    title = chapter?.title(displayMode)?.take(28) ?: info.title(displayMode),
                    subtitle = stringResource(R.string.hadith_of_tap, (firstVisible + 1).coerceAtMost(results.size).toString().toArabicDigits(), results.size.toString().toArabicDigits()),
                    fontScale = arabicFontScale,
                    onFontScale = { delta ->
                        viewModel.setArabicFontScale((arabicFontScale + delta).coerceIn(0.7f, 1.6f))
                    },
                    canPrev = firstVisible > 0,
                    canNext = firstVisible < results.lastIndex,
                    onPrev = {
                        scope.launch {
                            val target = firstVisible - 1
                            if (target >= 0) listState.animateScrollToItem(target)
                        }
                    },
                    onNext = {
                        scope.launch {
                            val target = firstVisible + 1
                            if (target <= results.lastIndex) listState.animateScrollToItem(target)
                        }
                    },
                    onJump = { showJumpDialog = true },
                    onOpenSettings = { showSettingsSheet = true },
                    prevLabel = stringResource(R.string.hadith_prev_item),
                    nextLabel = stringResource(R.string.hadith_next_item),
                )
            }
        },
        topBar = {}, // تم حذف شريط التسمية بناءً على طلب المستخدم
    ) { padding ->
        when (state) {
            BookLoadState.Idle, BookLoadState.Parsing -> CenterLoading(stringResource(R.string.hadith_opening_book), Modifier.padding(padding))
            is BookLoadState.Downloading -> CenterLoading(stringResource(R.string.hadith_restoring_book), Modifier.padding(padding))
            is BookLoadState.Error -> ErrorContent(state.message, { viewModel.retry(bookKey) }, onBack, Modifier.padding(padding))
            is BookLoadState.Ready -> {
                val favoriteIds = favorites.filter { it.bookKey == bookKey }.map { it.hadithId }.toSet()
                Column(modifier = Modifier.padding(padding).fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.hadith_cd_back))
                        }
                        Spacer(Modifier.height(4.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                chapter?.title(displayMode) ?: info.title(displayMode),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (chapter != null) {
                                Text(
                                    info.title(displayMode),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = queryText,
                        onValueChange = { queryText = it },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                        placeholder = { Text(stringResource(R.string.hadith_search_start_hint)) },
                        leadingIcon = {
                            if (queryText.isNotBlank()) {
                                IconButton(onClick = { queryText = ""; submittedQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.hadith_clear_search_cd))
                                }
                            }
                        },
                        trailingIcon = {
                            IconButton(onClick = { submittedQuery = queryText }) {
                                Icon(Icons.Default.Search, contentDescription = stringResource(R.string.hadith_search_cd))
                            }
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { submittedQuery = queryText }),
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                    )
                    Text(
                        stringResource(R.string.hadith_hadiths_count, results.size.toString().toArabicDigits()),
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (results.isEmpty()) {
                        EmptyContent(stringResource(R.string.hadith_no_results), stringResource(R.string.hadith_empty_try_shorter))
                    } else {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(results, key = { it.id }) { hadith ->
                                HadithListCard(
                                    hadith = hadith,
                                    chapterTitle = chapter?.title(displayMode).orEmpty(),
                                    isSaved = hadith.id in favoriteIds,
                                    displayMode = displayMode,
                                    arabicFontFamily = arabicFontFamily,
                                    viewMode = viewMode,
                                    onClick = { onHadithClick(hadith.id) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
