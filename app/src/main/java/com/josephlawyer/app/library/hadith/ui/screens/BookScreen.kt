package com.josephlawyer.app.library.hadith.ui.screens

import com.josephlawyer.app.R
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.res.stringResource
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.josephlawyer.app.library.hadith.data.BookCatalog
import com.josephlawyer.app.library.hadith.data.DisplayMode
import com.josephlawyer.app.library.hadith.data.HadithRecord
import com.josephlawyer.app.library.hadith.data.matchesQuery
import com.josephlawyer.app.library.hadith.data.title
import com.josephlawyer.app.library.hadith.data.toArabicDigits
import com.josephlawyer.app.library.hadith.ui.components.CenterLoading
import com.josephlawyer.app.library.hadith.ui.components.ErrorContent
import com.josephlawyer.app.library.hadith.ui.components.HadithListCard
import com.josephlawyer.app.library.hadith.ui.components.formatBytes
import com.josephlawyer.app.library.hadith.viewmodel.BookLoadState
import com.josephlawyer.app.library.hadith.viewmodel.HadithViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun BookScreen(
    bookKey: String,
    viewModel: HadithViewModel,
    onBack: () -> Unit,
    onChapterClick: (Int) -> Unit,
    onHadithClick: (Int) -> Unit,
) {
    val info = BookCatalog.find(bookKey) ?: return
    val states by viewModel.bookStates.collectAsState()
    val favorites by viewModel.favorites.collectAsState()
    val displayMode by viewModel.displayMode.collectAsState()
    val searchEnglish by viewModel.searchEnglish.collectAsState()
    val arabicFontFamily by viewModel.arabicFontFamily.collectAsState()
    val viewMode by viewModel.viewMode.collectAsState()
    val state = states[bookKey] ?: BookLoadState.Idle

    LaunchedEffect(bookKey) { viewModel.openBook(bookKey) }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {}, // تم حذف شريط التسمية
    ) { padding ->
        when (state) {
            BookLoadState.Idle -> CenterLoading(stringResource(R.string.hadith_preparing_book), Modifier.padding(padding))
            BookLoadState.Parsing -> CenterLoading(stringResource(R.string.hadith_indexing_local), Modifier.padding(padding))
            is BookLoadState.Downloading -> DownloadingBook(
                bookTitle = info.title(displayMode),
                downloaded = state.downloaded,
                total = state.total,
                modifier = Modifier.padding(padding),
            )
            is BookLoadState.Error -> ErrorContent(
                message = state.message,
                onRetry = { viewModel.retry(bookKey) },
                onBack = onBack,
                modifier = Modifier.padding(padding),
            )
            is BookLoadState.Ready -> BookReadyContent(
                state = state,
                bookInfo = info,
                favoriteIds = favorites.filter { it.bookKey == bookKey }.map { it.hadithId }.toSet(),
                displayMode = displayMode,
                searchEnglish = searchEnglish,
                arabicFontFamily = arabicFontFamily,
                viewMode = viewMode,
                onBack = onBack,
                onChapterClick = onChapterClick,
                onHadithClick = onHadithClick,
                modifier = Modifier.padding(padding),
            )
        }
    }
}

@Composable
private fun DownloadingBook(
    bookTitle: String,
    downloaded: Long,
    total: Long,
    modifier: Modifier = Modifier,
) {
    val fraction = if (total > 0L) (downloaded.toFloat() / total).coerceIn(0f, 1f) else 0f
    Box(modifier.fillMaxSize().padding(28.dp), contentAlignment = Alignment.Center) {
        Card(
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(22.dp),
                ) {
                    Icon(
                        Icons.Default.Download,
                        contentDescription = null,
                        modifier = Modifier.padding(18.dp).size(36.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                Text(
                    text = stringResource(R.string.hadith_download_book, bookTitle),
                    modifier = Modifier.padding(top = 20.dp),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(R.string.hadith_download_book_hint),
                    modifier = Modifier.padding(top = 8.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (total > 0L) {
                    LinearProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier.fillMaxWidth().padding(top = 24.dp).height(8.dp),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(stringResource(R.string.hadith_percent, (fraction * 100).toInt()).toArabicDigits(), style = MaterialTheme.typography.labelMedium)
                        Text("${formatBytes(downloaded)} / ${formatBytes(total)}", style = MaterialTheme.typography.labelMedium)
                    }
                } else {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = 24.dp))
                    Text(formatBytes(downloaded), modifier = Modifier.padding(top = 8.dp))
                }
            }
        }
    }
}

@Composable
private fun BookReadyContent(
    state: BookLoadState.Ready,
    bookInfo: com.josephlawyer.app.library.hadith.data.BookInfo,
    favoriteIds: Set<Int>,
    displayMode: DisplayMode,
    searchEnglish: Boolean,
    arabicFontFamily: String,
    viewMode: String,
    onBack: () -> Unit,
    onChapterClick: (Int) -> Unit,
    onHadithClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val book = state.book
    var queryText by remember { mutableStateOf("") }
    var submittedQuery by remember { mutableStateOf("") }
    var filtered by remember(book) { mutableStateOf<List<HadithRecord>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }

    LaunchedEffect(submittedQuery, book) {
        if (submittedQuery.isBlank()) {
            filtered = emptyList()
            isSearching = false
        } else {
            isSearching = true
            filtered = withContext(Dispatchers.Default) {
                book.hadiths.asSequence().filter { it.matchesQuery(submittedQuery, searchEnglish) }.take(250).toList()
            }
            isSearching = false
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.hadith_cd_back))
            }
            Spacer(Modifier.size(4.dp))
            Text(
                bookInfo.title(displayMode),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        OutlinedTextField(
            value = queryText,
            onValueChange = { queryText = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            placeholder = { Text(stringResource(R.string.hadith_search_book_hint)) },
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

        if (submittedQuery.isBlank()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column(modifier = Modifier.padding(start = 10.dp)) {
                            Text(
                                stringResource(R.string.hadith_book_stats, book.hadiths.size.toString().toArabicDigits(), book.chapters.size.toString().toArabicDigits()),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(stringResource(R.string.hadith_choose_chapter), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                items(book.chapters, key = { it.id }) { chapter ->
                    val count = remember(book, chapter.id) { book.hadiths.count { it.chapterId == chapter.id } }
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { onChapterClick(chapter.id) },
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(13.dp)) {
                                Icon(
                                    Icons.Outlined.AutoStories,
                                    contentDescription = null,
                                    modifier = Modifier.padding(11.dp).size(22.dp),
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                            Column(modifier = Modifier.padding(start = 13.dp).weight(1f)) {
                                Text(
                                    chapter.title(displayMode),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    stringResource(R.string.hadith_count_label, count.toString()).toArabicDigits(),
                                    modifier = Modifier.padding(top = 4.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text("‹", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Column {
                        Text(
                            text = when {
                                isSearching -> stringResource(R.string.hadith_searching)
                                filtered.isEmpty() -> stringResource(R.string.hadith_no_results)
                                else -> stringResource(R.string.hadith_matching_count, filtered.size.toString().toArabicDigits())
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 5.dp),
                        )
                        if (isSearching) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
                items(filtered, key = { it.id }) { hadith ->
                    val chapter = book.chapters.firstOrNull { it.id == hadith.chapterId }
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