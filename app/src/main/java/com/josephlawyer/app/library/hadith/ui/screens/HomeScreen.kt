package com.josephlawyer.app.library.hadith.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.Brush
import com.josephlawyer.app.R
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.josephlawyer.app.library.hadith.data.BookInfo
import com.josephlawyer.app.library.hadith.data.DisplayMode
import com.josephlawyer.app.library.hadith.data.title
import com.josephlawyer.app.library.hadith.data.authorName
import com.josephlawyer.app.library.hadith.data.toArabicDigits
import com.josephlawyer.app.library.hadith.ui.components.formatBytes
import com.josephlawyer.app.library.hadith.viewmodel.BookLoadState
import com.josephlawyer.app.library.hadith.viewmodel.HadithViewModel
import com.josephlawyer.app.core.ui.components.statusColor
import androidx.compose.runtime.setValue

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HadithViewModel,
    onBookClick: (String) -> Unit,
    onSearchClick: () -> Unit = {},
    onFavoritesClick: () -> Unit = {},
    onSettingsClick: () -> Unit = {},
    onBack: () -> Unit = {},
) {
    val localBooks by viewModel.localBooks.collectAsState()
    val bookStates by viewModel.bookStates.collectAsState()
    val availableUpdates by viewModel.availableUpdates.collectAsState()
    val displayMode by viewModel.displayMode.collectAsState()
    val favorites by viewModel.favorites.collectAsState()

    // الشريط العلوي يُعرض من HadithMainApp (موحَّد مع القرآن وبقية صفحات التطبيق).
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            HeroCard(
                favoritesCount = favorites.size,
                onSearchClick = onSearchClick,
                onFavoritesClick = onFavoritesClick,
                onSettingsClick = onSettingsClick,
            )
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column {
                    Text(stringResource(R.string.hadith_books_heading), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.hadith_download_on_open), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = CircleShape) {
                    Text(stringResource(R.string.hadith_nine_books), modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        items(viewModel.catalog, key = { it.key }) { book ->
            val bookState = bookStates[book.key]
            val hasUpdate = book.key in availableUpdates
            BookCard(
                book = book,
                downloaded = localBooks[book.key]?.bytes,
                bookState = bookState,
                hasUpdate = hasUpdate,
                displayMode = displayMode,
                colorIndex = viewModel.catalog.indexOf(book),
                onClick = { onBookClick(book.key) },
            )
        }
    }
}

@Composable
private fun HeroCard(
    favoritesCount: Int,
    onSearchClick: () -> Unit,
    onFavoritesClick: () -> Unit,
    onSettingsClick: () -> Unit,
) {
    val gradient = Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary))
    Card(shape = RoundedCornerShape(28.dp)) {
        Box(modifier = Modifier.fillMaxWidth().background(gradient).padding(22.dp)) {
            Box(
                modifier = Modifier.align(Alignment.TopStart).size(92.dp).clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f)),
            )
            Column {
                Surface(color = Color.White.copy(alpha = 0.16f), shape = RoundedCornerShape(16.dp)) {
                    Icon(Icons.Default.MenuBook, null, Modifier.padding(12.dp).size(29.dp), tint = Color.White)
                }
                Text(
                    stringResource(R.string.hadith_hero_title),
                    modifier = Modifier.padding(top = 18.dp),
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    stringResource(R.string.hadith_hero_subtitle),
                    modifier = Modifier.padding(top = 7.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.82f),
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HeroNavButton(Icons.Default.Search, stringResource(R.string.hadith_search), onSearchClick, Modifier.weight(1f))
                    HeroNavButton(
                        Icons.Default.Bookmark,
                        if (favoritesCount > 0) stringResource(R.string.hadith_favorites_count, favoritesCount.toString().toArabicDigits()) else stringResource(R.string.hadith_favorites),
                        onFavoritesClick,
                        Modifier.weight(1f),
                    )
                    HeroNavButton(Icons.Default.Settings, stringResource(R.string.hadith_settings), onSettingsClick, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun HeroNavButton(icon: ImageVector, text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        color = Color.White.copy(alpha = 0.18f),
        shape = RoundedCornerShape(14.dp),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(icon, contentDescription = text, tint = Color.White, modifier = Modifier.size(22.dp))
            Text(
                text,
                modifier = Modifier.padding(top = 6.dp),
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun BookCard(
    book: BookInfo,
    downloaded: Long?,
    bookState: BookLoadState?,
    hasUpdate: Boolean,
    displayMode: DisplayMode,
    colorIndex: Int,
    onClick: () -> Unit,
) {
    val accents = listOf(
        MaterialTheme.colorScheme.primaryContainer,
        MaterialTheme.colorScheme.secondaryContainer,
        MaterialTheme.colorScheme.tertiaryContainer,
    )
    val statusColor = when {
        bookState is BookLoadState.Downloading -> MaterialTheme.colorScheme.tertiary
        hasUpdate -> MaterialTheme.colorScheme.tertiary
        downloaded != null -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Card(
        modifier = Modifier.fillMaxWidth().height(205.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(15.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Surface(color = accents[colorIndex % accents.size], shape = RoundedCornerShape(14.dp)) {
                    Icon(Icons.Outlined.AutoStories, null, Modifier.padding(11.dp).size(25.dp), tint = MaterialTheme.colorScheme.onSurface)
                }
                Icon(
                    when {
                        bookState is BookLoadState.Downloading -> Icons.Default.Download
                        hasUpdate -> Icons.Default.Download
                        downloaded != null -> Icons.Default.CloudDone
                        else -> Icons.Outlined.CloudDownload
                    },
                    null,
                    tint = statusColor,
                    modifier = Modifier.size(21.dp),
                )
            }
            Spacer(Modifier.height(13.dp))
            Text(
                book.title(displayMode),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                book.authorName(displayMode),
                modifier = Modifier.padding(top = 5.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.weight(1f))
            if (bookState is BookLoadState.Downloading) {
                Text(stringResource(R.string.hadith_downloading), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.Bold)
            } else if (hasUpdate) {
                Text(stringResource(R.string.hadith_update_available), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.Bold)
            } else if (downloaded != null) {
                Text(stringResource(R.string.hadith_available_size, formatBytes(downloaded)), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
            Text(
                stringResource(R.string.hadith_expected_count, book.expectedHadiths.toString().toArabicDigits()),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}
