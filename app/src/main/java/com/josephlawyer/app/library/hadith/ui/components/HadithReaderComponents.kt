@file:OptIn(ExperimentalMaterial3Api::class)

package com.josephlawyer.app.library.hadith.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josephlawyer.app.library.hadith.data.toArabicDigits
import kotlin.math.roundToInt

/** تجريد التشكيل من نص الحديث — مقابل «نسخ بدون تشكيل» في المصحف. */
private val hadithDiacritics = Regex("[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06EDـ]")

fun stripHadithDiacritics(text: String): String = text.replace(hadithDiacritics, "")

/**
 * الشريط السفلي لقراءة الحديث — مبنيّ على شريط قارئ القرآن نفسه:
 * زر «السابق» على اليمين، وزر «التالي» على اليسار، وفي الوسط بيان الموضع
 * (يفتح نافذة الانتقال عند النقر) مع «ضبط» وأزرار تكبير/تصغير الخط.
 */
@Composable
fun HadithReaderBottomBar(
    title: String,
    subtitle: String,
    fontScale: Float,
    onFontScale: (Float) -> Unit,
    canPrev: Boolean,
    canNext: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onJump: () -> Unit,
    onOpenSettings: () -> Unit,
    prevLabel: String = "السابق",
    nextLabel: String = "التالي",
) {
    Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            FilledIconButton(
                onClick = onPrev,
                enabled = canPrev,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.primary,
                ),
                modifier = Modifier.size(44.dp),
            ) {
                Icon(Icons.Outlined.ChevronRight, contentDescription = prevLabel)
            }

            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onJump)
                    .padding(vertical = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        onClick = onOpenSettings,
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Outlined.Tune,
                                contentDescription = "ضبط القراءة",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "ضبط",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    HadithFontStepButton("أ+", "تكبير الخط") { onFontScale(0.05f) }
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "${(fontScale * 100).roundToInt().toString().toArabicDigits()}٪",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(4.dp))
                    HadithFontStepButton("أ−", "تصغير الخط") { onFontScale(-0.05f) }
                }
            }

            FilledIconButton(
                onClick = onNext,
                enabled = canNext,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier.size(44.dp),
            ) {
                Icon(Icons.Outlined.ChevronLeft, contentDescription = nextLabel)
            }
        }
    }
}

@Composable
private fun HadithFontStepButton(label: String, contentDesc: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.semantics { contentDescription = contentDesc },
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

/** نافذة الانتقال إلى رقم حديث داخل النطاق الحالي — مقابل نافذة الانتقال في المصحف. */
@Composable
fun HadithJumpDialog(
    title: String,
    hint: String,
    minValue: Int,
    maxValue: Int,
    onDismiss: () -> Unit,
    onJump: (Int) -> Unit,
) {
    var input by remember { mutableStateOf("") }
    val parsed = input.trim().toIntOrNull()
    val valid = parsed != null && parsed in minValue..maxValue
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text(
                    hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = input,
                    onValueChange = { value -> input = value.filter { it.isDigit() }.take(6) },
                    singleLine = true,
                    label = {
                        Text(
                            "من ${minValue.toString().toArabicDigits()} إلى ${maxValue.toString().toArabicDigits()}",
                        )
                    },
                    isError = input.isNotBlank() && !valid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = { parsed?.let(onJump) },
            ) { Text("انتقال", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } },
    )
}

/**
 * ورقة إجراءات الحديث — نظير [com.josephlawyer.app.library.quran.ui.components.VerseActionsSheet]:
 * النسخ (بالتشكيل/بدونه/بالإنجليزية/باللغتين) والمشاركة والحفظ في مكان واحد موحّد.
 */
@Composable
fun HadithActionsSheet(
    headerLine: String,
    arabicText: String,
    englishText: String,
    englishNarrator: String,
    arabicNarrator: String,
    sourceLine: String,
    sourceLineEn: String,
    isSaved: Boolean,
    arabicFontFamily: FontFamily?,
    onDismiss: () -> Unit,
    onToggleSave: () -> Unit,
    onCopied: (String) -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val hasEnglish = englishText.isNotBlank()

    val arabicBlock = buildString {
        append(arabicText)
        append("\n\nالراوي: $arabicNarrator\n")
        append(sourceLine)
    }
    val englishBlock = buildString {
        if (englishNarrator.isNotBlank()) append("$englishNarrator\n")
        append(englishText)
        append("\n\n")
        append(sourceLineEn)
    }
    val bothBlock = buildString {
        append(arabicBlock)
        append("\n\n————\n\n")
        append(englishBlock)
    }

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
                headerLine,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = arabicText.take(220) + if (arabicText.length > 220) "…" else "",
                fontFamily = arabicFontFamily,
                fontSize = 18.sp,
                lineHeight = 32.sp,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(8.dp))

            HadithActionRow(
                icon = Icons.Outlined.ContentCopy,
                title = "نسخ بالتشكيل",
                subtitle = "نص الحديث كما ورد مع المصدر",
            ) {
                copyToClip(context, arabicBlock)
                onCopied("تم نسخ الحديث بالتشكيل")
                onDismiss()
            }
            HadithActionRow(
                icon = Icons.Outlined.TextFields,
                title = "نسخ بدون تشكيل",
                subtitle = "نص مجرد يسهل البحث واللصق",
            ) {
                copyToClip(context, stripHadithDiacritics(arabicBlock))
                onCopied("تم نسخ الحديث بدون تشكيل")
                onDismiss()
            }
            if (hasEnglish) {
                HadithActionRow(
                    icon = Icons.Outlined.Translate,
                    title = "نسخ بالإنجليزية",
                    subtitle = "الترجمة الإنجليزية مع اسم الراوي",
                ) {
                    copyToClip(context, englishBlock)
                    onCopied("Copied in English")
                    onDismiss()
                }
                HadithActionRow(
                    icon = Icons.Outlined.Translate,
                    title = "نسخ باللغتين",
                    subtitle = "النص العربي مع الترجمة الإنجليزية",
                ) {
                    copyToClip(context, bothBlock)
                    onCopied("تم نسخ الحديث باللغتين")
                    onDismiss()
                }
            }
            HadithActionRow(
                icon = Icons.Outlined.Share,
                title = "مشاركة الحديث",
                subtitle = "أرسل النص العربي مع مصدره",
            ) {
                shareText(context, arabicBlock)
            }
            if (hasEnglish) {
                HadithActionRow(
                    icon = Icons.Outlined.Share,
                    title = "مشاركة باللغتين",
                    subtitle = "النص العربي والترجمة الإنجليزية معًا",
                ) {
                    shareText(context, bothBlock)
                }
            }
            HadithActionRow(
                icon = if (isSaved) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                title = if (isSaved) "إزالة من المحفوظات" else "حفظ في المحفوظات",
                subtitle = "العودة إليه لاحقًا من صفحة المحفوظات",
            ) {
                onToggleSave()
                onDismiss()
            }
        }
    }
}

@Composable
private fun HadithActionRow(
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

fun copyToClip(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("hadith", text))
}

fun shareText(context: Context, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "مشاركة الحديث"))
}
