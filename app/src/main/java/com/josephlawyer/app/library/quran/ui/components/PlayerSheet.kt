package com.josephlawyer.app.library.quran.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josephlawyer.app.library.quran.data.ArabicText
import com.josephlawyer.app.library.quran.data.Reciter
import com.josephlawyer.app.library.quran.ui.theme.AmiriFont
import com.josephlawyer.app.library.quran.ui.theme.Gold

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerSheet(
    reciter: Reciter?,
    surahName: String,
    surahNumber: Int,
    isPlaying: Boolean,
    isPreparing: Boolean,
    position: Int,
    duration: Int,
    isFav: Boolean,
    onDismiss: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onSeek: (Int) -> Unit,
    onPickReciter: () -> Unit,
    onToggleFav: () -> Unit,
    onDownload: () -> Unit,
    isRepeat: Boolean = false,
    onToggleRepeat: () -> Unit = {},
    isShuffle: Boolean = false,
    onToggleShuffle: () -> Unit = {},
    isDownloaded: Boolean = false,
    downloadInProgress: Boolean = false,
    downloadPercent: Int = 0,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 20.dp)
                    .navigationBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // شارة رقم السورة المزخرفة
                Box(
                    modifier = Modifier
                        .size(130.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    StarBurst(modifier = Modifier.size(105.dp), color = Gold.copy(alpha = 0.45f))
                    Text(
                        text = ArabicText.toEastern(surahNumber),
                        fontSize = 36.sp,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Spacer(Modifier.height(14.dp))

                // اسم السورة والقارئ
                Text(
                    text = "سورة $surahName",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = reciter?.nameAr ?: "لم يُحدَّد قارئ",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium,
                )
                if (reciter?.rewayaAr?.isNotBlank() == true) {
                    Text(
                        text = reciter.rewayaAr,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(Modifier.height(10.dp))

                // شريط التقديم والترجيع
                val dur = duration.coerceAtLeast(0)
                val pos = position.coerceIn(0, if (dur > 0) dur else position)
                Slider(
                    value = if (dur > 0) pos.toFloat() else 0f,
                    onValueChange = { onSeek(it.toInt()) },
                    valueRange = 0f..(dur.toFloat().coerceAtLeast(1f)),
                    colors = SliderDefaults.colors(
                        thumbColor = Gold,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                    ),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(formatMs(pos), style = MaterialTheme.typography.labelSmall)
                    Text(if (isPreparing) "جارٍ التحميل…" else formatMs(dur), style = MaterialTheme.typography.labelSmall)
                }

                Spacer(Modifier.height(12.dp))

                // أزرار التحكم بالصوت: عشوائي • التالي • تشغيل/إيقاف • السابق • إعادة السورة
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    // اليمين (RTL): تشغيل عشوائي
                    IconButton(
                        onClick = onToggleShuffle,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(
                                if (isShuffle) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                                else androidx.compose.ui.graphics.Color.Transparent
                            ),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shuffle,
                            contentDescription = if (isShuffle) "إلغاء التشغيل العشوائي" else "تشغيل عشوائي",
                            modifier = Modifier.size(24.dp),
                            tint = if (isShuffle) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    // التالي
                    IconButton(onClick = onNext) {
                        Icon(
                            Icons.Filled.SkipNext,
                            contentDescription = "السورة التالية",
                            modifier = Modifier.size(34.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }

                    // الوسط: تشغيل / إيقاف
                    FilledIconButton(
                        onClick = onToggle,
                        modifier = Modifier.size(68.dp),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                        ),
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "إيقاف" else "تشغيل",
                            modifier = Modifier.size(36.dp),
                        )
                    }

                    // السابق
                    IconButton(onClick = onPrev) {
                        Icon(
                            Icons.Filled.SkipPrevious,
                            contentDescription = "السورة السابقة",
                            modifier = Modifier.size(34.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }

                    // اليسار (RTL): إعادة السورة
                    IconButton(
                        onClick = onToggleRepeat,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(
                                if (isRepeat) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                                else androidx.compose.ui.graphics.Color.Transparent
                            ),
                    ) {
                        Icon(
                            imageVector = if (isRepeat) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                            contentDescription = if (isRepeat) "إلغاء تكرار السورة" else "إعادة السورة",
                            modifier = Modifier.size(24.dp),
                            tint = if (isRepeat) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // مؤشرات الحالة النشطة للتكرار والتشغيل العشوائي
                if (isRepeat || isShuffle) {
                    Spacer(Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (isRepeat) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            ) {
                                Text(
                                    text = "🔁 إعادة السورة مفعّلة",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                )
                            }
                        }
                        if (isShuffle) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Gold.copy(alpha = 0.20f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            ) {
                                Text(
                                    text = "🔀 تشغيل عشوائي مفعّل",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                // أزرار سريعة لاختيار القارئ، التنزيل، والمفضلة
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onPickReciter) {
                        Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("القارئ", fontSize = 12.sp)
                    }
                    TextButton(
                        onClick = onDownload,
                        enabled = !downloadInProgress && !isDownloaded,
                    ) {
                        if (downloadInProgress) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        } else {
                            Icon(
                                imageVector = if (isDownloaded) Icons.Filled.CloudDone else Icons.Filled.Download,
                                contentDescription = null,
                                tint = if (isDownloaded) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Spacer(Modifier.size(4.dp))
                        Text(
                            when {
                                downloadInProgress -> if (downloadPercent > 0) "جارٍ التنزيل ($downloadPercent%)" else "جارٍ التنزيل"
                                isDownloaded -> "محمّلة"
                                else -> "تنزيل"
                            },
                            fontSize = 12.sp,
                        )
                    }
                    TextButton(onClick = onToggleFav) {
                        Icon(
                            imageVector = if (isFav) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = null,
                            tint = if (isFav) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.size(4.dp))
                        Text(if (isFav) "مفضلة" else "تفضيل", fontSize = 12.sp)
                    }
                }

                // شريط حالة التنزيل إن وجد
                if (downloadInProgress) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "جارٍ تنزيل السورة…",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "${ArabicText.toEastern(downloadPercent)}٪",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { (downloadPercent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(50)),
                        color = MaterialTheme.colorScheme.primary,
                    )
                } else if (isDownloaded) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Filled.CloudDone,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.size(6.dp))
                        Text(
                            "محمّلة • جاهزة للتشغيل دون إنترنت",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}
