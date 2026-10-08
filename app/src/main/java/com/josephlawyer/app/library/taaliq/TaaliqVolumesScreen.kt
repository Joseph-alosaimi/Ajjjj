package com.josephlawyer.app.library.taaliq
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.josephlawyer.app.R
import com.josephlawyer.app.core.data.local.RemoteAssets
import com.josephlawyer.app.library.sanhoury.data.TAALIQ_VOLUMES
import com.josephlawyer.app.library.sanhoury.data.SanhouryVolumeInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.runtime.setValue

/**
 * الشاشة الرئيسية لتبويب «التعاليق» — تعرض بطاقات مجلدات التعاليق على الأحكام
 * القضائية بنفس قالب تبويب السنهوري وخصائصه. عند فتح أي مجلد يُعاد استخدام
 * قارئ السنهوري نفسه (SanhouryReaderScreen) مع مصدر بيانات التعاليق.
 */
@Composable
fun TaaliqVolumesScreen(onOpenVolume: (Int) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val verified by RemoteAssets.taaliqVerifiedForUse.collectAsStateWithLifecycle()
    // إصلاح 1: حالة التحقق الظاهرة للمستخدم (جارٍ/فشل/آخر تحقق) مع زر إعادة المحاولة
    val verification by RemoteAssets.taaliqVerification.collectAsStateWithLifecycle()
    val usable = verified && RemoteAssets.isTaaliqUsable(context)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "taaliq-header") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(52.dp).background(MaterialTheme.colorScheme.primary, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Default.RateReview, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.taaliq_header_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            stringResource(R.string.taaliq_header_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }
        }
        if (!usable) {
            item(key = "taaliq-verification-pending") {
                val failed = verification.lastFailure != null && !verification.inProgress
                Surface(
                    color = if (failed) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                ) {
                    val onColor = if (failed) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer
                    Column(Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (verification.inProgress) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = onColor)
                                Spacer(Modifier.width(10.dp))
                            }
                            Text(
                                when {
                                    verification.inProgress -> stringResource(R.string.taaliq_verification_checking)
                                    failed -> stringResource(R.string.taaliq_verification_failed)
                                    else -> stringResource(R.string.taaliq_verification_pending)
                                },
                                color = onColor,
                            )
                        }
                        val lastAt = verification.lastCheckedAt
                        if (lastAt > 0L) {
                            Spacer(Modifier.height(6.dp))
                            val stamp = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault()).format(Date(lastAt))
                            Text(
                                stringResource(R.string.taaliq_verification_last_checked, stamp),
                                style = MaterialTheme.typography.bodySmall,
                                color = onColor,
                            )
                        }
                        if (!verification.inProgress) {
                            TextButton(
                                onClick = {
                                    scope.launch(Dispatchers.IO) { RemoteAssets.retryTaaliqVerification(context) }
                                },
                            ) { Text(stringResource(R.string.taaliq_verification_retry), color = onColor, fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
        }
        // لا نعرض ملفات التعاليق إطلاقًا قبل نجاح فحص Drive عند الفتح، أو إذا ثبت
        // أن الأرشيف لم يعد موجودًا. الكاش يبقى محفوظًا بلا حذف حتى يعود المصدر.
        if (usable) {
            items(TAALIQ_VOLUMES, key = { it.volume }) { volume ->
                Box(Modifier.padding(horizontal = 16.dp)) {
                    TaaliqVolumeCard(volume = volume, enabled = true, onClick = { onOpenVolume(volume.volume) })
                }
            }
        }
    }
}

@Composable
private fun TaaliqVolumeCard(volume: SanhouryVolumeInfo, enabled: Boolean, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(48.dp).background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "${volume.volume}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(
                        when (volume.volume) {
                            1 -> R.string.taaliq_vol1_title
                            2 -> R.string.taaliq_vol2_title
                            3 -> R.string.taaliq_vol3_title
                            4 -> R.string.taaliq_vol4_title
                            5 -> R.string.taaliq_vol5_title
                            6 -> R.string.taaliq_vol6_title
                            else -> R.string.taaliq_vol7_title
                        }
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            com.josephlawyer.app.core.ui.components.RemoteDownloadButton(listOf("taaliq/taaliq_vol${volume.volume}.jsongzip"))
            Icon(Icons.Default.ChevronLeft, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}
