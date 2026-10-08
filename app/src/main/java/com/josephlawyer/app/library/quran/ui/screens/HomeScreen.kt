package com.josephlawyer.app.library.quran.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.BookmarkAdded
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ViewModule
import androidx.compose.material3.Badge
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josephlawyer.app.R
import com.josephlawyer.app.library.quran.data.ArabicText
import com.josephlawyer.app.library.quran.data.Bookmark
import com.josephlawyer.app.library.quran.data.JuzInfo
import com.josephlawyer.app.library.quran.data.Surah
import com.josephlawyer.app.library.quran.data.Verse
import com.josephlawyer.app.library.quran.ui.theme.AmiriFont
import com.josephlawyer.app.library.quran.ui.theme.Gold

@Composable
fun HomeScreen(
    surahs: List<Surah>,
    juzList: List<JuzInfo>,
    lastSurah: Int,
    lastAyah: Int,
    lastPositionLabel: String,
    verseOfDay: Verse?,
    verseOfDaySurah: Surah?,
    bookmarks: List<Bookmark>,
    savedCount: Int = 0,
    onContinue: () -> Unit,
    onOpenSurah: (Int) -> Unit,
    onOpenAyah: (Int, Int) -> Unit,
    onOpenJuz: (JuzInfo) -> Unit,
    onSearch: () -> Unit,
    onBookmarks: () -> Unit,
    onSurahs: () -> Unit,
    onIndex: () -> Unit,
    onRefreshVerse: () -> Unit,
) {
    val lastName = surahs.firstOrNull { it.number == lastSurah }?.nameAr ?: ""
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp),
            ) {
                Image(
                    painter = painterResource(R.drawable.mosque_arch),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, MaterialTheme.colorScheme.background),
                            ),
                        ),
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(20.dp),
                ) {
                    Text(stringResource(R.string.quran_basmala), fontFamily = AmiriFont, color = Gold, fontSize = 20.sp)
                    Text(stringResource(R.string.quran_title), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
                    Text(stringResource(R.string.quran_tagline), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            Surface(
                onClick = onContinue,
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.quran_continue_reading), color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.labelLarge)
                        Text(
                            text = if (lastName.isNotBlank()) stringResource(R.string.quran_continue_surah, lastName, ArabicText.toEastern(lastAyah))
                            else stringResource(R.string.quran_start_fatiha),
                            color = MaterialTheme.colorScheme.onPrimary,
                            style = MaterialTheme.typography.titleLarge,
                        )
                        if (lastPositionLabel.isNotBlank()) {
                            Text(
                                lastPositionLabel,
                                color = Gold,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                    Icon(
                        Icons.AutoMirrored.Outlined.MenuBook,
                        contentDescription = null,
                        tint = Gold,
                        modifier = Modifier.size(36.dp),
                    )
                }
            }
        }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                QuickAction(stringResource(R.string.quran_surahs), Icons.AutoMirrored.Outlined.MenuBook, Modifier.weight(1f), onSurahs)
                QuickAction(stringResource(R.string.quran_index), Icons.Outlined.ViewModule, Modifier.weight(1f), onIndex)
                QuickAction(stringResource(R.string.quran_search), Icons.Outlined.Search, Modifier.weight(1f), onSearch)
                QuickAction(stringResource(R.string.quran_favorites), Icons.Outlined.BookmarkAdded, Modifier.weight(1f), onBookmarks, badge = savedCount)
            }
        }

        // قسم «الصفحات المحفوظة» محذوف من الرئيسية؛ الوصول إليها عبر زر «المفضلة» أعلاه وأيقونة المحفوظات في شريط العنوان.

        item {
            Spacer(Modifier.height(10.dp))
            Text(
                stringResource(R.string.quran_verse_of_day),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            )
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .fillMaxWidth()
                    .clickable { verseOfDay?.let { onOpenAyah(it.surahNumber, it.number) } },
            ) {
                Column(Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = verseOfDaySurah?.let {
                                stringResource(
                                    R.string.quran_verse_of_day_meta,
                                    it.nameAr,
                                    ArabicText.toEastern(verseOfDay?.number ?: 1),
                                )
                            } ?: stringResource(R.string.quran_verse_of_day_placeholder),
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = onRefreshVerse) {
                            Icon(Icons.Outlined.Refresh, contentDescription = stringResource(R.string.quran_another_ayah))
                        }
                    }
                    Text(
                        text = verseOfDay?.textAr ?: stringResource(R.string.quran_loading),
                        fontFamily = AmiriFont,
                        fontSize = 22.sp,
                        lineHeight = 40.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        // الأجزاء والسور المختارة متاحة في الفهرس؛ لا نكررها في الصفحة الرئيسية.
        if (bookmarks.isNotEmpty()) {
            item {
                Text(stringResource(R.string.quran_latest_favorites), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            }
            items(bookmarks.take(3), key = { "${it.surahNumber}:${it.ayah}" }) { b ->
                Text(
                    text = stringResource(R.string.quran_bookmark_row, b.surahNameAr, ArabicText.ayahOrnament(b.ayah)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenAyah(b.surahNumber, b.ayah) }
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
    }
}

@Composable
private fun QuickAction(
    title: String,
    icon: ImageVector,
    modifier: Modifier,
    onClick: () -> Unit,
    badge: Int = 0,
) {
    Box(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable(onClick = onClick)
                .padding(vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(icon, contentDescription = title, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(6.dp))
            Text(title, style = MaterialTheme.typography.labelMedium)
        }
        // عداد ترقيم لجميع المحفوظات — كعدّاد أيقونة المحفوظات في شريط العنوان
        if (badge > 0) {
            Badge(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp, end = 6.dp),
            ) {
                Text(ArabicText.toEastern(badge.coerceAtMost(99)))
            }
        }
    }
}
