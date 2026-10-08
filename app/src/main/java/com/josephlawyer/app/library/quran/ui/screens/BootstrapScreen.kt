package com.josephlawyer.app.library.quran.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josephlawyer.app.R
import com.josephlawyer.app.library.quran.data.ArabicText
import com.josephlawyer.app.library.quran.data.DownloadProgress
import com.josephlawyer.app.library.quran.data.QuranDatabase
import com.josephlawyer.app.library.quran.ui.components.GeometricFrame
import com.josephlawyer.app.library.quran.ui.theme.AmiriFont
import com.josephlawyer.app.library.quran.ui.theme.NavyDeep
import com.josephlawyer.app.library.quran.ui.theme.Gold
import androidx.compose.runtime.setValue

@Composable
fun BootstrapScreen(
    progress: DownloadProgress,
    onStart: () -> Unit,
    onRetry: () -> Unit,
    onOffline: () -> Unit,
    onBack: () -> Unit = {},
    /** هل ملف النسخة الإملائية منزّل على الجهاز (فيعمل مسار الطوارئ دون إنترنت)؟ */
    imlaaCached: Boolean = false,
) {
    LaunchedEffect(Unit) { onStart() }
    // تقدم إجمالي موحّد عبر المراحل الثلاث (تنزيل المصحف ← النسخة الإملائية ← الفهرسة):
    // لا يصل الشريط إلى ١٠٠٪ ثم يبدأ من جديد، بل يتقدم باستمرار مع بيان المرحلة الحالية.
    val overall = when (progress.stage) {
        DownloadProgress.Stage.Idle -> 0f
        DownloadProgress.Stage.Checking -> 0.02f
        DownloadProgress.Stage.Downloading -> 0.05f + progress.fraction * 0.55f
        DownloadProgress.Stage.Verifying -> 0.62f
        DownloadProgress.Stage.Copying -> 0.65f + progress.fraction * 0.20f
        DownloadProgress.Stage.Indexing -> 0.85f + progress.fraction * 0.15f
        DownloadProgress.Stage.Ready -> 1f
        DownloadProgress.Stage.Error -> progress.fraction
    }
    val stepLabel = when (progress.stage) {
        DownloadProgress.Stage.Idle,
        DownloadProgress.Stage.Checking,
        DownloadProgress.Stage.Downloading,
        DownloadProgress.Stage.Verifying,
        -> "المرحلة ١ من ٣ — تنزيل بيانات المصحف"
        DownloadProgress.Stage.Copying -> "المرحلة ٢ من ٣ — النسخة الإملائية"
        DownloadProgress.Stage.Indexing -> "المرحلة ٣ من ٣ — فهرسة البحث"
        DownloadProgress.Stage.Ready -> "اكتملت المراحل الثلاث"
        DownloadProgress.Stage.Error -> ""
    }
    val animated by animateFloatAsState(targetValue = overall, label = "boot")
    Box(modifier = Modifier.fillMaxSize()) {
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
                        listOf(
                            NavyDeep.copy(alpha = 0.72f),
                            Color(0xCC0B1410),
                            Color(0xEE0B1410),
                        ),
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(48.dp))
            Text(
                text = "القرآن الكريم",
                fontSize = 40.sp,
                color = Color.White,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "مصحف رقمي أنيق  •  تلاوات  •  بحث ذكي",
                color = Gold,
                style = MaterialTheme.typography.titleSmall,
            )
            Spacer(Modifier.weight(1f))
            GeometricFrame(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = 0.28f)),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    if (stepLabel.isNotBlank()) {
                        Text(
                            text = stepLabel,
                            color = Gold,
                            style = MaterialTheme.typography.labelMedium,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(4.dp))
                    }
                    Text(
                        text = stageTitle(progress.stage),
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = progress.message.ifBlank { "جاري التجهيز…" },
                        color = Color.White.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(16.dp))
                    LinearProgressIndicator(
                        progress = { animated.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(50)),
                        color = Gold,
                        trackColor = Color.White.copy(alpha = 0.2f),
                    )
                    Spacer(Modifier.height(8.dp))
                    val percent = (animated * 100).toInt().coerceIn(0, 100)
                    val sizeLabel = if (progress.bytesRead > 0 || progress.totalBytes > 0) {
                        "${QuranDatabase.formatSize(progress.bytesRead)} / ${QuranDatabase.formatSize(if (progress.totalBytes > 0) progress.totalBytes else QuranDatabase.EXPECTED_BYTES)}"
                    } else if (progress.totalItems > 0) {
                        "${progress.processed} / ${progress.totalItems}"
                    } else ""
                    Text(
                        text = "${ArabicText.toEastern(percent)}٪   $sizeLabel",
                        color = Gold,
                        style = MaterialTheme.typography.labelLarge,
                    )
                    if (progress.stage == DownloadProgress.Stage.Error) {
                        Spacer(Modifier.height(12.dp))
                        Text(progress.error ?: "حدث خطأ", color = Color(0xFFFFB4AB))
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = onRetry) { Text("إعادة المحاولة") }
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onOffline,
                            colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                                contentColor = Gold,
                            ),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = 0.7f)),
                        ) {
                            Text(
                                if (imlaaCached) "القراءة بالنسخة الإملائية المنزّلة (دون إنترنت)"
                                else "المتابعة بالنسخة الإملائية (تنزيل ~١٫٣ م.ب مرة واحدة)",
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            if (imlaaCached) {
                                "النسخة الإملائية الكاملة (٦٢٣٦ آية) موجودة على جهازك\nتتيح القراءة والبحث والفهرسة دون اتصال"
                            } else {
                                "النسخة الإملائية الكاملة (٦٢٣٦ آية) تُنزَّل من Google Drive مرة واحدة\nعند أول فتح للقرآن، ثم تُحفظ على الجهاز وتعمل دون إنترنت"
                            },
                            color = Color.White.copy(alpha = 0.75f),
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
            Text(
                text = "يُنزَّل المصحف (~٢٫٦ م.ب) والنسخة الإملائية (~١٫٣ م.ب) مرة واحدة ثم يعمل دون إنترنت",
                color = Color.White.copy(alpha = 0.7f),
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
        }
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp),
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = Color.White)
        }
    }
}

private fun stageTitle(stage: DownloadProgress.Stage): String = when (stage) {
    DownloadProgress.Stage.Idle -> "بدء التجهيز"
    DownloadProgress.Stage.Checking -> "التحقق من المصدر"
    DownloadProgress.Stage.Downloading -> "تنزيل ملفات المصحف"
    DownloadProgress.Stage.Copying -> "تحميل النسخة الإملائية"
    DownloadProgress.Stage.Verifying -> "التحقق من السلامة"
    DownloadProgress.Stage.Indexing -> "بناء فهرس البحث"
    DownloadProgress.Stage.Ready -> "جاهز"
    DownloadProgress.Stage.Error -> "تعذر التجهيز"
}
