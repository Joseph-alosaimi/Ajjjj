package com.josephlawyer.app.library.hadith.ui.components

/**
 * === مكونات قوائم الأحاديث وحالاتها ===
 *
 * بطاقة الحديث في القائمة، وحالات التحميل/الفراغ/الخطأ، وتمييز نص البحث.
 * أُعيدت تسمية الملف من ReaderComponents.kt إلى HadithListComponents.kt لأن محتواه
 * ليس مكونات القارئ (تلك في HadithReaderComponents.kt المجاور) بل مكونات القوائم
 * والحالات المشتركة — الاسم السابق كان مضلِّلًا ومتداخلًا مع الملف المجاور.
 */

import com.josephlawyer.app.R
import android.text.SpannableString
import android.text.SpannableStringBuilder
import android.text.style.BackgroundColorSpan
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.josephlawyer.app.library.hadith.data.DisplayMode
import com.josephlawyer.app.library.hadith.data.HadithRecord
import com.josephlawyer.app.library.hadith.data.narratorName
import com.josephlawyer.app.library.hadith.data.toArabicDigits

import androidx.compose.ui.text.font.FontFamily
import com.josephlawyer.app.library.hadith.ui.theme.AmiriFont

@Composable
fun HadithListCard(
    hadith: HadithRecord,
    chapterTitle: String,
    isSaved: Boolean,
    displayMode: DisplayMode,
    arabicFontFamily: String = "default",
    viewMode: String = "cards",
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fontFamily = if (arabicFontFamily == "amiri") AmiriFont else FontFamily.Default
    
    if (viewMode == "continuous") {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 8.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "رقم ${hadith.idInBook.toString().toArabicDigits()}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
                if (isSaved) {
                    Icon(
                        imageVector = Icons.Outlined.BookmarkBorder,
                        contentDescription = stringResource(R.string.hadith_saved_cd),
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            when (displayMode) {
                DisplayMode.ArabicOnly -> {
                    Text(
                        text = hadith.arabic,
                        style = MaterialTheme.typography.bodyLarge,
                        lineHeight = MaterialTheme.typography.bodyLarge.lineHeight * 1.18f,
                        textAlign = TextAlign.Start,
                        fontFamily = fontFamily,
                    )
                }
                DisplayMode.EnglishOnly -> {
                    Text(
                        text = hadith.english.text.ifBlank { hadith.arabic },
                        style = MaterialTheme.typography.bodyLarge,
                        lineHeight = MaterialTheme.typography.bodyLarge.lineHeight * 1.18f,
                        textAlign = TextAlign.Start,
                        fontFamily = if (hadith.english.text.isBlank()) fontFamily else FontFamily.Default,
                    )
                }
                DisplayMode.Both -> {
                    Text(
                        text = hadith.arabic,
                        style = MaterialTheme.typography.bodyLarge,
                        lineHeight = MaterialTheme.typography.bodyLarge.lineHeight * 1.18f,
                        textAlign = TextAlign.Start,
                        fontFamily = fontFamily,
                    )
                    if (hadith.english.text.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = hadith.english.text,
                            style = MaterialTheme.typography.bodyMedium,
                            lineHeight = MaterialTheme.typography.bodyMedium.lineHeight * 1.15f,
                            textAlign = TextAlign.Start,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Outlined.AccountCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = when (displayMode) {
                        DisplayMode.EnglishOnly -> hadith.english.narrator.ifBlank { hadith.narratorName() }
                        else -> hadith.narratorName()
                    },
                    modifier = Modifier.padding(start = 6.dp).weight(1f),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (chapterTitle.isNotBlank()) {
                Text(
                    text = chapterTitle,
                    modifier = Modifier.padding(top = 4.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        }
    } else {
        Card(
            modifier = modifier
                .fillMaxWidth()
                .clickable(onClick = onClick),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text(
                            text = "الحديث ${hadith.idInBook.toString().toArabicDigits()}",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    if (isSaved) {
                        Icon(
                            imageVector = Icons.Outlined.BookmarkBorder,
                            contentDescription = stringResource(R.string.hadith_saved_cd),
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                when (displayMode) {
                    DisplayMode.ArabicOnly -> {
                        Text(
                            text = hadith.arabic,
                            style = MaterialTheme.typography.bodyLarge,
                            lineHeight = MaterialTheme.typography.bodyLarge.lineHeight * 1.18f,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Start,
                            fontFamily = fontFamily,
                        )
                    }
                    DisplayMode.EnglishOnly -> {
                        Text(
                            text = hadith.english.text.ifBlank { hadith.arabic },
                            style = MaterialTheme.typography.bodyLarge,
                            lineHeight = MaterialTheme.typography.bodyLarge.lineHeight * 1.18f,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Start,
                            fontFamily = if (hadith.english.text.isBlank()) fontFamily else FontFamily.Default,
                        )
                    }
                    DisplayMode.Both -> {
                        Text(
                            text = hadith.arabic,
                            style = MaterialTheme.typography.bodyLarge,
                            lineHeight = MaterialTheme.typography.bodyLarge.lineHeight * 1.18f,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Start,
                            fontFamily = fontFamily,
                        )
                        if (hadith.english.text.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = hadith.english.text,
                                style = MaterialTheme.typography.bodyMedium,
                                lineHeight = MaterialTheme.typography.bodyMedium.lineHeight * 1.15f,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Start,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Outlined.AccountCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = when (displayMode) {
                            DisplayMode.EnglishOnly -> hadith.english.narrator.ifBlank { hadith.narratorName() }
                            else -> hadith.narratorName()
                        },
                        modifier = Modifier.padding(start = 7.dp).weight(1f),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (chapterTitle.isNotBlank()) {
                    Text(
                        text = chapterTitle,
                        modifier = Modifier.padding(top = 5.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun CenterLoading(message: String, modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator()
            Text(
                text = message,
                modifier = Modifier.padding(top = 16.dp),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun EmptyContent(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(24.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.MenuBook,
                    contentDescription = null,
                    modifier = Modifier.padding(20.dp).size(36.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            Text(
                text = title,
                modifier = Modifier.padding(top = 20.dp),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Text(
                text = message,
                modifier = Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun ErrorContent(
    message: String,
    onRetry: () -> Unit,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize().padding(28.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Default.CloudOff,
                contentDescription = null,
                modifier = Modifier.size(54.dp),
                tint = MaterialTheme.colorScheme.error,
            )
            Text(
                text = stringResource(R.string.hadith_fetch_failed),
                modifier = Modifier.padding(top = 18.dp),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = message,
                modifier = Modifier.padding(top = 10.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Button(onClick = onRetry, modifier = Modifier.padding(top = 24.dp)) {
                Icon(Icons.Default.Refresh, contentDescription = null)
                Text(stringResource(R.string.hadith_retry), modifier = Modifier.padding(start = 8.dp))
            }
            if (onBack != null) {
                OutlinedButton(onClick = onBack, modifier = Modifier.padding(top = 8.dp)) {
                    Text(stringResource(R.string.hadith_back_to_books))
                }
            }
        }
    }
}

fun highlightText(text: String, query: String, highlightColor: Color): AnnotatedString {
    if (query.isBlank()) return AnnotatedString(text)
    val annotated = buildAnnotatedString {
        var startIndex = 0
        var searchFrom = 0
        val queryLower = query.lowercase()
        val textLower = text.lowercase()
        while (true) {
            val index = textLower.indexOf(queryLower, searchFrom)
            if (index < 0) break
            append(text.substring(startIndex, index))
            withStyle(SpanStyle(background = highlightColor)) {
                append(text.substring(index, index + query.length))
            }
            startIndex = index + query.length
            searchFrom = startIndex
        }
        if (startIndex < text.length) {
            append(text.substring(startIndex))
        }
    }
    return annotated
}

fun formatBytes(bytes: Long): String = when {
    bytes < 1024L -> "$bytes بايت"
    bytes < 1024L * 1024L -> String.format("%.1f ك.ب", bytes / 1024f)
    else -> String.format("%.1f م.ب", bytes / (1024f * 1024f))
}
