package com.josephlawyer.app.library.hadith.ui.screens

import com.josephlawyer.app.R
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.josephlawyer.app.library.hadith.data.DisplayMode
import com.josephlawyer.app.library.hadith.data.FavoriteRef
import com.josephlawyer.app.library.hadith.data.toArabicDigits
import com.josephlawyer.app.library.hadith.ui.components.EmptyContent
import com.josephlawyer.app.library.hadith.ui.theme.AmiriFont
import com.josephlawyer.app.library.hadith.viewmodel.HadithViewModel

@Composable
fun FavoritesScreen(
    viewModel: HadithViewModel,
    onFavoriteClick: (String, Int) -> Unit,
    onBack: () -> Unit = {},
) {
    val favorites by viewModel.favorites.collectAsState()
    val history by viewModel.history.collectAsState()
    val displayMode by viewModel.displayMode.collectAsState()
    val arabicFontFamily by viewModel.arabicFontFamily.collectAsState()
    var selectedTab by remember { mutableStateOf(0) }
    var showClearHistory by remember { mutableStateOf(false) }
    var showClearFavorites by remember { mutableStateOf(false) }
    var favoriteToDelete by remember { mutableStateOf<FavoriteRef?>(null) }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {}, // تم حذف شريط التسمية بناءً على التعليمات
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            // شريط علوي بسيط مدمج مع زر الرجوع وأزرار الإجراءات
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.hadith_cd_back))
                    }
                    Spacer(Modifier.width(4.dp))
                    Text(
                        if (selectedTab == 0) stringResource(R.string.hadith_saved_hadiths) else stringResource(R.string.hadith_recent_views),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (selectedTab == 0 && favorites.isNotEmpty()) {
                        IconButton(onClick = { showClearFavorites = true }) {
                            Icon(
                                Icons.Default.DeleteSweep,
                                contentDescription = stringResource(R.string.hadith_clear_saved_cd),
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                    if (selectedTab == 1 && history.isNotEmpty()) {
                        IconButton(onClick = { showClearHistory = true }) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = stringResource(R.string.hadith_clear_history_cd),
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }

            // تبويبات المحفوظة والسجل مع شارة عداد المحفوظات
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    label = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.hadith_saved_tab))
                            Spacer(Modifier.width(6.dp))
                            Badge(
                                containerColor = if (selectedTab == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = if (selectedTab == 0) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer,
                            ) {
                                Text(favorites.size.toString().toArabicDigits())
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
                FilterChip(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    label = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.hadith_history_tab))
                            Spacer(Modifier.width(6.dp))
                            Badge(
                                containerColor = if (selectedTab == 1) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = if (selectedTab == 1) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer,
                            ) {
                                Text(history.size.toString().toArabicDigits())
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
            }

            if (selectedTab == 0) {
                if (favorites.isEmpty()) {
                    EmptyContent(
                        title = stringResource(R.string.hadith_no_saved),
                        message = stringResource(R.string.hadith_no_saved_hint),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item {
                            Text(
                                stringResource(R.string.hadith_saved_count, favorites.size.toString().toArabicDigits()),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 4.dp),
                            )
                        }
                        items(favorites, key = { "${it.bookKey}_${it.hadithId}" }) { favorite ->
                            FavoriteCard(
                                favorite = favorite,
                                displayMode = displayMode,
                                arabicFontFamily = arabicFontFamily,
                                onClick = { onFavoriteClick(favorite.bookKey, favorite.hadithId) },
                                onDeleteClick = { favoriteToDelete = favorite },
                            )
                        }
                    }
                }
            } else {
                if (history.isEmpty()) {
                    EmptyContent(
                        title = stringResource(R.string.hadith_no_history),
                        message = stringResource(R.string.hadith_no_history_hint),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item {
                            Text(
                                stringResource(R.string.hadith_history_count, history.size.toString().toArabicDigits()),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 4.dp),
                            )
                        }
                        items(history, key = { "${it.bookKey}_${it.hadithId}" }) { item ->
                            HistoryCard(
                                historyRef = item,
                                displayMode = displayMode,
                                arabicFontFamily = arabicFontFamily,
                                onClick = { onFavoriteClick(item.bookKey, item.hadithId) },
                            )
                        }
                    }
                }
            }
        }
    }

    // حوار تأكيد حذف بطاقة حديث واحدة من المحفوظات
    favoriteToDelete?.let { fav ->
        AlertDialog(
            onDismissRequest = { favoriteToDelete = null },
            icon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text(stringResource(R.string.hadith_delete_from_saved_title)) },
            text = {
                Text(stringResource(R.string.hadith_delete_from_saved_msg, fav.idInBook.toString().toArabicDigits(), fav.bookTitle))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.removeFavorite(fav)
                        favoriteToDelete = null
                    },
                ) {
                    Text(stringResource(R.string.hadith_confirm_delete), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { favoriteToDelete = null }) {
                    Text(stringResource(R.string.hadith_cancel))
                }
            },
        )
    }

    if (showClearFavorites) {
        AlertDialog(
            onDismissRequest = { showClearFavorites = false },
            icon = { Icon(Icons.Default.DeleteSweep, null, tint = MaterialTheme.colorScheme.error) },
            title = { Text(stringResource(R.string.hadith_clear_all_saved_q)) },
            text = {
                Text(
                    stringResource(R.string.hadith_clear_all_saved_msg, favorites.size.toString().toArabicDigits()),
                )
            },
            confirmButton = {
                TextButton(onClick = { showClearFavorites = false; viewModel.clearFavorites() }) {
                    Text(stringResource(R.string.hadith_clear_all), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { showClearFavorites = false }) { Text(stringResource(R.string.hadith_cancel)) } },
        )
    }

    if (showClearHistory) {
        AlertDialog(
            onDismissRequest = { showClearHistory = false },
            icon = { Icon(Icons.Default.Delete, null) },
            title = { Text(stringResource(R.string.hadith_clear_history_q)) },
            text = { Text(stringResource(R.string.hadith_clear_history_msg)) },
            confirmButton = {
                TextButton(onClick = { showClearHistory = false; viewModel.clearHistory() }) {
                    Text(stringResource(R.string.hadith_clear_history), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { showClearHistory = false }) { Text(stringResource(R.string.hadith_cancel)) } },
        )
    }
}

@Composable
private fun FavoriteCard(
    favorite: FavoriteRef,
    displayMode: DisplayMode,
    arabicFontFamily: String,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    val fontFamily = if (arabicFontFamily == "amiri" && displayMode != DisplayMode.EnglishOnly) AmiriFont else FontFamily.Default
    val bookTitle = when (displayMode) {
        DisplayMode.EnglishOnly -> favorite.bookTitleEn.ifBlank { favorite.bookTitle }
        else -> favorite.bookTitle
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    ) {
        Column(modifier = Modifier.padding(17.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = RoundedCornerShape(10.dp)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.Bookmark, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                        Text(
                            stringResource(R.string.hadith_hadith_n, favorite.idInBook.toString().toArabicDigits()),
                            modifier = Modifier.padding(start = 6.dp),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    // اسم الكتاب بلا هامش فارغ قبل العبارة
                    Text(
                        bookTitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.width(4.dp))
                    IconButton(onClick = onDeleteClick, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = stringResource(R.string.hadith_delete_from_saved_cd),
                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            Text(
                when (displayMode) {
                    DisplayMode.EnglishOnly -> favorite.excerptEn.ifBlank { favorite.excerpt }
                    else -> favorite.excerpt
                },
                modifier = Modifier.padding(top = 13.dp),
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                fontFamily = fontFamily,
            )
            Row(modifier = Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.AccountCircle, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    when (displayMode) {
                        DisplayMode.EnglishOnly -> favorite.narratorEn.ifBlank { favorite.narrator }
                        else -> favorite.narrator
                    },
                    modifier = Modifier.padding(start = 7.dp).weight(1f),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun HistoryCard(
    historyRef: com.josephlawyer.app.library.hadith.data.HistoryRef,
    displayMode: DisplayMode,
    arabicFontFamily: String,
    onClick: () -> Unit,
) {
    val fontFamily = if (arabicFontFamily == "amiri" && displayMode != DisplayMode.EnglishOnly) AmiriFont else FontFamily.Default
    val bookTitle = when (displayMode) {
        DisplayMode.EnglishOnly -> historyRef.bookTitleEn.ifBlank { historyRef.bookTitle }
        else -> historyRef.bookTitle
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    ) {
        Column(modifier = Modifier.padding(17.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(10.dp)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.History, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Text(
                            stringResource(R.string.hadith_hadith_n, historyRef.idInBook.toString().toArabicDigits()),
                            modifier = Modifier.padding(start = 6.dp),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Text(
                    bookTitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                when (displayMode) {
                    DisplayMode.EnglishOnly -> historyRef.excerptEn.ifBlank { historyRef.excerpt }
                    else -> historyRef.excerpt
                },
                modifier = Modifier.padding(top = 13.dp),
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                fontFamily = fontFamily,
            )
        }
    }
}