package com.josephlawyer.app.core.ui.components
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.josephlawyer.app.R
import com.josephlawyer.app.core.data.local.RemoteAssets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun StatusBadge(text: String, color: Color) {
    Surface(color = color.copy(alpha = 0.16f), shape = RoundedCornerShape(50)) {
        Text(
            text = text,
            color = color,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, subtitle: String = "") {
    Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier.size(72.dp),
                tint = MaterialTheme.colorScheme.outline,
            )
            Spacer(Modifier.height(16.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            if (subtitle.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Text(
            value.ifEmpty { stringResource(R.string.common_dash_placeholder) },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
        )
    }
}

@Composable
fun statusColor(status: String): Color = when (status) {
    "منظورة" -> MaterialTheme.colorScheme.tertiary
    "مؤجلة" -> Color(0xFFB58900)
    "محجوزة" -> MaterialTheme.colorScheme.outline
    "محكوم فيها" -> MaterialTheme.colorScheme.primary
    "تنفيذ" -> MaterialTheme.colorScheme.secondary
    "قيد المعاملة" -> Color(0xFF8E44AD)
    else -> MaterialTheme.colorScheme.primary
}

/**
 * ترتيب حالات القضايا الرسمي: منظورة - مؤجلة - محجوزة - محكوم فيها - تنفيذ - قيد المعاملة.
 * يُستخدم لفرز القضايا بحسب الحالة وفق هذا الترتيب المنطقي بدلاً من الترتيب الأبجدي.
 */
val caseStatusOrder = listOf("منظورة", "مؤجلة", "محجوزة", "محكوم فيها", "تنفيذ", "قيد المعاملة")

fun caseStatusRank(status: String): Int {
    val idx = caseStatusOrder.indexOf(status)
    return if (idx >= 0) idx else caseStatusOrder.size
}

/** زر يظهر فقط إن لم يُنزَّل الملف بعد، ويختفي فور اكتمال التنزيل حتى قبل الاستيراد. */
@Composable
fun RemoteDownloadButton(names: List<String>, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val taaliqVerified by RemoteAssets.taaliqVerifiedForUse.collectAsStateWithLifecycle()
    var missing by remember(names, taaliqVerified) { mutableStateOf(names.any { !RemoteAssets.isUsableCached(context, it) }) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(names, taaliqVerified) {
        missing = names.any { !RemoteAssets.isUsableCached(context, it) }
    }
    if (!missing || names.isEmpty()) return
    TextButton(
        onClick = {
            if (busy) return@TextButton
            busy = true
            scope.launch {
                withContext(Dispatchers.IO) {
                    names.forEach { name ->
                        if (!RemoteAssets.isUsableCached(context, name)) runCatching { RemoteAssets.fetch(context, name) }
                    }
                }
                missing = names.any { !RemoteAssets.isUsableCached(context, it) }
                busy = false
            }
        },
        enabled = !busy,
        modifier = modifier,
    ) {
        if (busy) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
        else Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(4.dp))
        Text(stringResource(R.string.download_file_button))
    }
}

/** مؤشر تنزيل دائري يعرض الحجم المنقول والإجمالي أثناء جلب ملفات الموسوعات. */
@Composable
fun DownloadStatusBlock(
    title: String,
    hint: String? = null,
    unpackingTitle: String? = null,
    modifier: Modifier = Modifier,
) {
    val progress by RemoteAssets.progress.collectAsStateWithLifecycle()
    val displayTitle = if (!progress.active && unpackingTitle != null) unpackingTitle else title
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        if (progress.active && progress.totalBytes > 0L) {
            CircularProgressIndicator(progress = { progress.fraction }, modifier = Modifier.size(56.dp))
        } else {
            CircularProgressIndicator(modifier = Modifier.size(56.dp))
        }
        Spacer(Modifier.height(14.dp))
        Text(displayTitle, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        if (progress.active) {
            Spacer(Modifier.height(8.dp))
            val sizeText = if (progress.totalBytes > 0L) {
                stringResource(
                    R.string.download_progress_size,
                    RemoteAssets.formatBytes(progress.bytesRead),
                    RemoteAssets.formatBytes(progress.totalBytes),
                )
            } else {
                stringResource(R.string.download_progress_size_unknown, RemoteAssets.formatBytes(progress.bytesRead))
            }
            Text(sizeText, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            if (progress.fileCount > 1) {
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(R.string.download_progress_file, progress.fileIndex, progress.fileCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
        }
        if (!hint.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline, textAlign = TextAlign.Center)
        }
    }
}