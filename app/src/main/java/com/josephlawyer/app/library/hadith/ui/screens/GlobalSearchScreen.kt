package com.josephlawyer.app.library.hadith.ui.screens

import com.josephlawyer.app.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.josephlawyer.app.library.hadith.data.BookCatalog
import com.josephlawyer.app.library.hadith.data.HadithRecord
import com.josephlawyer.app.library.hadith.data.matchesQuery
import com.josephlawyer.app.library.hadith.data.title
import com.josephlawyer.app.library.hadith.data.toArabicDigits
import com.josephlawyer.app.library.hadith.ui.components.EmptyContent
import com.josephlawyer.app.library.hadith.ui.components.HadithListCard
import com.josephlawyer.app.library.hadith.viewmodel.BookLoadState
import com.josephlawyer.app.library.hadith.viewmodel.HadithViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun GlobalSearchScreen(
    viewModel: HadithViewModel,
    onHadithClick: (String, Int) -> Unit,
    onBack: () -> Unit = {},
) {
    val localBooks by viewModel.localBooks.collectAsState()
    val states by viewModel.bookStates.collectAsState()
    val favorites by viewModel.favorites.collectAsState()
    val displayMode by viewModel.displayMode.collectAsState()
    val searchEnglish by viewModel.searchEnglish.collectAsState()
    val arabicFontFamily by viewModel.arabicFontFamily.collectAsState()
    val viewMode by viewModel.viewMode.collectAsState()

    var queryText by remember { mutableStateOf("") }
    var submittedQuery by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<Pair<String, HadithRecord>>>(emptyList()) }

    // Ensure all local books are loaded into memory for search
    LaunchedEffect(localBooks) {
        localBooks.keys.forEach { bookKey ->
            if (states[bookKey] !is BookLoadState.Ready && states[bookKey] !is BookLoadState.Downloading) {
                viewModel.openBook(bookKey)
            }
        }
    }

    LaunchedEffect(submittedQuery, states, searchEnglish) {
        if (submittedQuery.isBlank()) {
            results = emptyList()
            isSearching = false
            return@LaunchedEffect
        }
        isSearching = true
        results = withContext(Dispatchers.Default) {
            val allResults = mutableListOf<Pair<String, HadithRecord>>()
            states.forEach { (bookKey, state) ->
                if (state is BookLoadState.Ready) {
                    val matches = state.book.hadiths.asSequence()
                        .filter { it.matchesQuery(submittedQuery, searchEnglish) }
                        .take(100) // Limit per book to avoid huge lists
                        .map { bookKey to it }
                        .toList()
                    allResults.addAll(matches)
                }
            }
            allResults
        }
        isSearching = false
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {}, // تم حذف شريط التسمية
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            OutlinedTextField(
                value = queryText,
                onValueChange = { queryText = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                placeholder = { Text(stringResource(R.string.hadith_global_search_hint)) },
                leadingIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.hadith_cd_back))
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

            if (isSearching) {
                CircularProgressIndicator(modifier = Modifier.padding(16.dp))
            } else if (submittedQuery.isNotBlank()) {
                Text(
                    stringResource(R.string.hadith_results_count, results.size.toString().toArabicDigits()),
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (results.isEmpty()) {
                    EmptyContent(stringResource(R.string.hadith_no_results), stringResource(R.string.hadith_no_results_load_hint))
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(results, key = { it.first + it.second.id }) { (bookKey, hadith) ->
                            val state = states[bookKey] as? BookLoadState.Ready
                            val chapter = state?.book?.chapters?.firstOrNull { it.id == hadith.chapterId }
                            val bookInfo = BookCatalog.find(bookKey)
                            val isSaved = favorites.any { it.bookKey == bookKey && it.hadithId == hadith.id }
                            
                            HadithListCard(
                                hadith = hadith,
                                chapterTitle = "${bookInfo?.title(displayMode).orEmpty()} - ${chapter?.title(displayMode).orEmpty()}",
                                isSaved = isSaved,
                                displayMode = displayMode,
                                arabicFontFamily = arabicFontFamily,
                                viewMode = viewMode,
                                onClick = { onHadithClick(bookKey, hadith.id) },
                            )
                        }
                    }
                }
            } else {
                EmptyContent(stringResource(R.string.hadith_global_search), stringResource(R.string.hadith_global_search_empty))
            }
        }
    }
}
