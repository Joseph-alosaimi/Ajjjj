/**
 * OnlineScreen - الشاشة الرئيسية لقسم "أونلاين"
 *
 * تعرض أزرارًا كبيرة توصل إلى الخدمات الأونلاين المتاحة:
 * 1. دليل المحامين — البحث في سجل نقابة المحامين اليمنيين.
 * 2. دليل النقض   — البحث عن القضايا لدى المحكمة العليا اليمنية.
 */
package com.josephlawyer.app.online
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.josephlawyer.app.R

@Composable
fun OnlineScreen(
    onOpenLawyersDirectory: () -> Unit,
    onOpenNoticesDirectory: () -> Unit,
    onOpenCassationDirectory: () -> Unit,
    onOpenAdenCassationDirectory: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        // ترويسة القسم
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Default.CloudQueue,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(28.dp),
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.online_screen_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(R.string.online_screen_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        Text(
            stringResource(R.string.online_available_directories),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(12.dp))

        ServiceButton(
            icon = Icons.Default.Groups,
            accent = MaterialTheme.colorScheme.tertiary,
            title = stringResource(R.string.online_lawyers_title),
            subtitle = stringResource(R.string.online_bar_subtitle),
            description = stringResource(R.string.online_lawyers_description),
            onClick = onOpenLawyersDirectory,
        )

        Spacer(Modifier.height(14.dp))

        ServiceButton(
            icon = Icons.Default.Balance,
            accent = MaterialTheme.colorScheme.primary,
            title = stringResource(R.string.online_notices_title),
            subtitle = stringResource(R.string.online_bar_subtitle),
            description = stringResource(R.string.online_notices_description),
            onClick = onOpenNoticesDirectory,
        )

        Spacer(Modifier.height(14.dp))

        ServiceButton(
            icon = Icons.Default.Gavel,
            accent = MaterialTheme.colorScheme.secondary,
            title = stringResource(R.string.online_cassation_title),
            subtitle = stringResource(R.string.online_supreme_court_subtitle),
            description = stringResource(R.string.online_cassation_description),
            onClick = onOpenCassationDirectory,
        )

        Spacer(Modifier.height(14.dp))

        ServiceButton(
            icon = Icons.Default.Gavel,
            accent = MaterialTheme.colorScheme.secondary,
            title = stringResource(R.string.online_aden_title),
            subtitle = stringResource(R.string.online_aden_subtitle),
            description = stringResource(R.string.online_aden_description),
            onClick = onOpenAdenCassationDirectory,
        )

        Spacer(Modifier.height(22.dp))

        // ملاحظة توضيحية
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Row(modifier = Modifier.padding(14.dp)) {
                Icon(
                    Icons.Default.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    stringResource(R.string.online_footer_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

/** زر خدمة كبير بتصميم بطاقة */
@Composable
private fun ServiceButton(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    description: String,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(accent.copy(alpha = 0.15f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(26.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = accent,
                    )
                }
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.outline,
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
