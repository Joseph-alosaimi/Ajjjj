package com.josephlawyer.app.library.encyclopedia
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Rule
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.josephlawyer.app.R
import com.josephlawyer.app.library.encyclopedia.EncyclopediaReaderSettingsSheet

@Composable
fun EncyclopediaScreen(
    onOpenLaws: () -> Unit,
    onOpenCommercialLaws: () -> Unit,
    onOpenCriminalLaws: () -> Unit,
    onOpenLaborLaws: () -> Unit,
    onOpenJudicialLaws: () -> Unit,
    onOpenAdministrativeLaws: () -> Unit,
    onOpenJudicialRules: () -> Unit,
) {
    var showReaderSettings by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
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
                        Icons.Default.MenuBook,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(28.dp),
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.encyclopedia_header_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(R.string.encyclopedia_header_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                stringResource(R.string.encyclopedia_sections_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { showReaderSettings = true }) {
                Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(5.dp))
                Text(stringResource(R.string.encyclopedia_reader_settings_button))
            }
        }
        Spacer(Modifier.height(12.dp))

        EncyclopediaButton(
            icon = Icons.Default.AccountBalance,
            accent = MaterialTheme.colorScheme.tertiary,
            title = stringResource(R.string.encyclopedia_civil_title),
            subtitle = stringResource(R.string.encyclopedia_civil_subtitle),
            description = stringResource(R.string.encyclopedia_civil_description),
            downloadNames = listOf("Civil_laws.jsongzip"),
            onClick = onOpenLaws,
        )

        Spacer(Modifier.height(14.dp))

        EncyclopediaButton(
            icon = Icons.Default.Storefront,
            accent = MaterialTheme.colorScheme.secondary,
            title = stringResource(R.string.encyclopedia_commercial_title),
            subtitle = stringResource(R.string.encyclopedia_commercial_subtitle),
            description = stringResource(R.string.encyclopedia_commercial_description),
            downloadNames = listOf("Commercial_laws.jsongzip"),
            onClick = onOpenCommercialLaws,
        )

        Spacer(Modifier.height(14.dp))

        EncyclopediaButton(
            icon = Icons.Default.Gavel,
            accent = MaterialTheme.colorScheme.error,
            title = stringResource(R.string.encyclopedia_criminal_title),
            subtitle = stringResource(R.string.encyclopedia_criminal_subtitle),
            description = stringResource(R.string.encyclopedia_criminal_description),
            downloadNames = listOf("Criminal_laws.jsongzip"),
            onClick = onOpenCriminalLaws,
        )

        Spacer(Modifier.height(14.dp))

        EncyclopediaButton(
            icon = Icons.Default.Work,
            accent = MaterialTheme.colorScheme.tertiary,
            title = stringResource(R.string.encyclopedia_labor_title),
            subtitle = stringResource(R.string.encyclopedia_labor_subtitle),
            description = stringResource(R.string.encyclopedia_labor_description),
            downloadNames = listOf("laws_labor.jsongzip"),
            onClick = onOpenLaborLaws,
        )

        Spacer(Modifier.height(14.dp))

        EncyclopediaButton(
            icon = Icons.Default.Balance,
            accent = MaterialTheme.colorScheme.tertiary,
            title = stringResource(R.string.encyclopedia_judicial_title),
            subtitle = stringResource(R.string.encyclopedia_judicial_subtitle),
            description = stringResource(R.string.encyclopedia_judicial_description),
            downloadNames = listOf("Administrative_judicial_laws.jsongzip"),
            onClick = onOpenJudicialLaws,
        )

        Spacer(Modifier.height(14.dp))

        EncyclopediaButton(
            icon = Icons.Default.AccountBalance,
            accent = MaterialTheme.colorScheme.primary,
            title = stringResource(R.string.encyclopedia_administrative_title),
            subtitle = stringResource(R.string.encyclopedia_administrative_subtitle),
            description = stringResource(R.string.encyclopedia_administrative_description),
            downloadNames = listOf(
                "Administrative_constitutional_sovereign_laws.jsongzip",
                "Administrative_security_military_laws.jsongzip",
                "Administrative_financial_laws.jsongzip",
                "Administrative_customs_tax_laws.jsongzip",
                "Administrative_service_media_laws.jsongzip",
                "Administrative_health_education_laws.jsongzip",
            ),
            onClick = onOpenAdministrativeLaws,
        )

        Spacer(Modifier.height(14.dp))

        EncyclopediaButton(
            icon = Icons.Default.Rule,
            accent = MaterialTheme.colorScheme.primary,
            title = stringResource(R.string.encyclopedia_judicial_rules_title),
            subtitle = stringResource(R.string.encyclopedia_judicial_rules_subtitle),
            description = stringResource(R.string.encyclopedia_judicial_rules_description),
            downloadNames = listOf("Judicial_rules.jsongzip"),
            onClick = onOpenJudicialRules,
        )

        Spacer(Modifier.height(22.dp))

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
                    stringResource(R.string.encyclopedia_footer_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.height(24.dp))
    }
    if (showReaderSettings) {
        EncyclopediaReaderSettingsSheet(onDismiss = { showReaderSettings = false })
    }
}

@Composable
private fun EncyclopediaButton(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    description: String,
    downloadNames: List<String> = emptyList(),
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
                com.josephlawyer.app.core.ui.components.RemoteDownloadButton(downloadNames)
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
