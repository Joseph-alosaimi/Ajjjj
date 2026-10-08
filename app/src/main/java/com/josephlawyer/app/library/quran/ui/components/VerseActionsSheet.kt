package com.josephlawyer.app.library.quran.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.josephlawyer.app.R
import com.josephlawyer.app.library.quran.data.ArabicText
import com.josephlawyer.app.library.quran.data.Verse
import com.josephlawyer.app.library.quran.ui.theme.AmiriFont
import com.josephlawyer.app.library.quran.ui.theme.Gold

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VerseActionsSheet(
    verse: Verse,
    surahName: String,
    bookmarked: Boolean,
    onDismiss: () -> Unit,
    onToggleBookmark: () -> Unit,
    onPlay: () -> Unit,
    onPlayVerse: (() -> Unit)? = null,
    onCopied: (String) -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.quran_surah_ayah, surahName, ArabicText.toEastern(verse.number)),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = verse.textAr,
                fontFamily = AmiriFont,
                fontSize = 22.sp,
                lineHeight = 38.sp,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = Gold.copy(alpha = 0.35f))
            Spacer(Modifier.height(8.dp))
            ActionRow(
                icon = Icons.Outlined.ContentCopy,
                title = stringResource(R.string.quran_copy_tashkeel),
                subtitle = stringResource(R.string.quran_copy_tashkeel_desc),
            ) {
                copy(context, formatAyahForCopy(context, verse.textAr, surahName, verse.number))
                onCopied(context.getString(R.string.quran_copied_tashkeel))
                onDismiss()
            }
            ActionRow(
                icon = Icons.Outlined.TextFields,
                title = stringResource(R.string.quran_copy_plain),
                subtitle = stringResource(R.string.quran_copy_plain_desc),
            ) {
                copy(context, formatAyahForCopy(context, ArabicText.stripTashkeel(verse.textAr), surahName, verse.number))
                onCopied(context.getString(R.string.quran_copied_plain))
                onDismiss()
            }
            ActionRow(
                icon = Icons.Outlined.Share,
                title = stringResource(R.string.quran_share_ayah_title),
                subtitle = stringResource(R.string.quran_share_ayah),
            ) {
                share(
                    context,
                    context.getString(
                        R.string.quran_share_verse_format,
                        verse.textAr,
                        surahName,
                        ArabicText.toEastern(verse.number),
                    ),
                )
            }
            ActionRow(
                icon = if (bookmarked) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                title = stringResource(if (bookmarked) R.string.quran_remove_favorite else R.string.quran_save_favorite),
                subtitle = stringResource(R.string.quran_favorite_desc),
            ) {
                onToggleBookmark()
                onDismiss()
            }
            if (onPlayVerse != null) {
                ActionRow(
                    icon = Icons.Outlined.PlayCircle,
                    title = stringResource(R.string.quran_play_this_ayah),
                    subtitle = stringResource(R.string.quran_play_this_ayah_desc),
                ) {
                    onPlayVerse()
                    onDismiss()
                }
            }
            ActionRow(
                icon = Icons.Outlined.PlayArrow,
                title = stringResource(R.string.quran_play_surah_recitation),
                subtitle = stringResource(R.string.quran_play_surah_desc),
            ) {
                onPlay()
                onDismiss()
            }
        }
    }
}

@Composable
private fun ActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * تنسيق الآية عند النسخ: «﴿نص الآية﴾ سورة الفاتحة - آية[4]»
 * — النص بين قوسي القرآن الكريم، ثم اسم السورة، ثم رقم الآية بين قوسين مربعين.
 */
fun formatAyahForCopy(context: Context, text: String, surahName: String, ayah: Int): String =
    context.getString(
        R.string.quran_copy_verse_format,
        text.trim(),
        surahName,
        ArabicText.toEastern(ayah),
    )

private fun copy(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("ayah", text))
}

private fun share(context: Context, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(
        Intent.createChooser(intent, context.getString(R.string.quran_share_ayah_title)),
    )
}
