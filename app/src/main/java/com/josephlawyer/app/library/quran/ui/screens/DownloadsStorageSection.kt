package com.josephlawyer.app.library.quran.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.SdCard
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josephlawyer.app.library.quran.data.ArabicText
import com.josephlawyer.app.library.quran.data.DualVerificationResult
import com.josephlawyer.app.library.quran.data.Reciter
import com.josephlawyer.app.library.quran.data.StorageInfo
import com.josephlawyer.app.library.quran.data.StorageKind
import com.josephlawyer.app.library.quran.data.StorageOption
import com.josephlawyer.app.library.quran.ui.theme.Gold
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

// ─────────────────────────────────────────────────────────────────────────────
// بطاقة التخزين ونافذة اختيار مكان حفظ التلاوات
// ─────────────────────────────────────────────────────────────────────────────

@Composable
internal fun StorageHeaderCard(
    totalDownloadedSurahs: Int,
    totalStorageBytes: Long,
    currentReciter: Reciter?,
    currentReciterDownloaded: Int,
    currentReciterBytes: Long,
    storageInfo: StorageInfo,
    indexReady: Boolean,
    onChangeStorage: () -> Unit,
    isVerifying: Boolean,
    verificationResult: DualVerificationResult?,
    incompleteCount: Int,
    onRunVerification: () -> Unit,
    onResumeIncomplete: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Outlined.Folder,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "إدارة تنزيلات التلاوة",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (!indexReady) "جارٍ فحص الملفات المحفوظة…"
                            else "إجمالي التحميلات: ${ArabicText.toEastern(totalDownloadedSurahs)} سورة (${formatBytes(totalStorageBytes)})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                            fontSize = 11.sp,
                        )
                    }
                }
                if (!indexReady) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                }
            }

            if (currentReciter != null) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 8.dp),
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.15f),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = currentReciter.nameAr,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "تم تنزيل ${ArabicText.toEastern(currentReciterDownloaded)} من ١١٤ سورة • الحجم: ${formatBytes(currentReciterBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                            fontSize = 10.sp,
                        )
                    }

                    val pct = (currentReciterDownloaded / 114f).coerceIn(0f, 1f)
                    Box(contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            progress = { pct },
                            modifier = Modifier.size(34.dp),
                            color = Gold,
                            trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                            strokeWidth = 3.5.dp,
                        )
                        Text(
                            text = "${(pct * 100).toInt()}%",
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            // مكان حفظ التلاوات الحالي
            Spacer(Modifier.height(6.dp))
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.75f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onChangeStorage),
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = storageIconFor(storageInfo.kind),
                        contentDescription = null,
                        tint = if (storageInfo.available) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "مكان الحفظ: ${storageInfo.title}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = storageInfo.path.ifBlank { "—" },
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (storageInfo.freeBytes > 0) {
                            Text(
                                text = "المساحة المتاحة: ${formatBytes(storageInfo.freeBytes)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 9.sp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        if (!storageInfo.available) {
                            Text(
                                text = "⚠ هذا المكان غير متاح للكتابة — اختر مكاناً آخر",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 9.sp,
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Icon(
                        Icons.Outlined.FolderOpen,
                        contentDescription = "تغيير مكان الحفظ",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            // أزرار إدارة التخزين والتحقق
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = onChangeStorage,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Icon(Icons.Outlined.Folder, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("تغيير مكان الحفظ", fontSize = 10.sp)
                }

                OutlinedButton(
                    onClick = onRunVerification,
                    modifier = Modifier.weight(1f),
                    enabled = !isVerifying && indexReady,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    if (isVerifying) {
                        CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                    }
                    Spacer(Modifier.width(4.dp))
                    Text(if (isVerifying) "جارٍ الفحص..." else "فحص الملفات", fontSize = 10.sp)
                }
            }

            // نتيجة التحقق المزدوج إن وُجدت
            if (verificationResult != null && verificationResult.isSuccess) {
                Spacer(Modifier.height(6.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "فحص الفهرس: ${ArabicText.toEastern(verificationResult.verifiedCount)} مؤكدة • ${ArabicText.toEastern(verificationResult.autoDiscoveredCount)} مضافة تلقائياً • ${ArabicText.toEastern(verificationResult.correctedMissingCount)} مصححة",
                            fontSize = 9.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // تنبيه التنزيلات غير المكتملة
            if (incompleteCount > 0) {
                Spacer(Modifier.height(6.dp))
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "يوجد ${ArabicText.toEastern(incompleteCount)} تنزيل متوقف أو غير مكتمل",
                            fontSize = 9.sp,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontWeight = FontWeight.Medium,
                        )
                        TextButton(
                            onClick = onResumeIncomplete,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                        ) {
                            Text("استكمال الكل", fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// نافذة اختيار مكان حفظ التلاوات
// ─────────────────────────────────────────────────────────────────────────────

private fun storageIconFor(kind: StorageKind) = when (kind) {
    StorageKind.APP_PRIMARY -> Icons.Outlined.PhoneAndroid
    StorageKind.APP_SECONDARY -> Icons.Outlined.SdCard
    StorageKind.CUSTOM_TREE -> Icons.Outlined.FolderOpen
}

@Composable
internal fun StoragePickerDialog(
    options: List<StorageOption>,
    currentId: String,
    loading: Boolean,
    isMigrating: Boolean,
    migrationDone: Int,
    migrationTotal: Int,
    hasDownloads: Boolean,
    moveExisting: Boolean,
    onMoveExistingChange: (Boolean) -> Unit,
    onPick: (StorageOption) -> Unit,
    onChooseCustomFolder: () -> Unit,
    onDismiss: () -> Unit,
) {
    var pendingId by remember(currentId) { mutableStateOf(currentId) }

    AlertDialog(
        onDismissRequest = { if (!isMigrating) onDismiss() },
        icon = {
            Icon(
                Icons.Outlined.Folder,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = { Text("مكان حفظ التلاوات", fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.heightIn(max = 460.dp)) {
                Text(
                    "اختر المكان الذي تُحفظ فيه ملفات التلاوة على جهازك.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))

                if (loading && options.isEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("جارٍ قراءة وحدات التخزين…", style = MaterialTheme.typography.bodySmall)
                    }
                }

                options.forEach { option ->
                    val selected = option.id == pendingId
                    Surface(
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                        else MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = option.available && !isMigrating) { pendingId = option.id },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = { if (option.available && !isMigrating) pendingId = option.id },
                                enabled = option.available && !isMigrating,
                                modifier = Modifier.size(28.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                storageIconFor(option.kind),
                                contentDescription = null,
                                tint = if (option.available) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    option.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    option.path,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 9.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (option.freeBytes > 0) {
                                    Text(
                                        "متاح ${formatBytes(option.freeBytes)} من ${formatBytes(option.totalBytes)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 9.sp,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                if (!option.available) {
                                    Text(
                                        "غير متاح حالياً",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 9.sp,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                            if (option.id == currentId) {
                                Icon(
                                    Icons.Filled.Check,
                                    contentDescription = "المستخدم حالياً",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = onChooseCustomFolder,
                    enabled = !isMigrating,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Icon(Icons.Filled.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("اختيار مجلد مخصّص من الجهاز…", fontSize = 11.sp)
                }

                if (hasDownloads) {
                    Spacer(Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = !isMigrating) { onMoveExistingChange(!moveExisting) },
                    ) {
                        Checkbox(
                            checked = moveExisting,
                            onCheckedChange = { if (!isMigrating) onMoveExistingChange(it) },
                            enabled = !isMigrating,
                        )
                        Text(
                            "نقل التلاوات المنزّلة إلى المكان الجديد",
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = 11.sp,
                        )
                    }
                    if (!moveExisting && pendingId != currentId) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Filled.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "التلاوات القديمة ستبقى في مكانها ولن تظهر هنا",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 9.sp,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }

                if (isMigrating) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "جارٍ النقل… ${ArabicText.toEastern(migrationDone)} / ${ArabicText.toEastern(migrationTotal)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = {
                            if (migrationTotal > 0) (migrationDone.toFloat() / migrationTotal).coerceIn(0f, 1f) else 0f
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(50)),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val option = options.firstOrNull { it.id == pendingId } ?: return@Button
                    onPick(option)
                },
                enabled = !isMigrating && options.any { it.id == pendingId && it.available },
            ) {
                Text(if (pendingId == currentId) "تم" else "اعتماد المكان", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isMigrating) { Text("إلغاء") }
        },
    )
}
