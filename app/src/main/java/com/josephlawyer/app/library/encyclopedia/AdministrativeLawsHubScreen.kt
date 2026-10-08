package com.josephlawyer.app.library.encyclopedia
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.LocalPolice
import androidx.compose.material.icons.filled.Paid
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.josephlawyer.app.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdministrativeLawsHubScreen(
    onBack: () -> Unit,
    onOpenConstitutionalSovereign: () -> Unit,
    onOpenSecurityMilitary: () -> Unit,
    onOpenFinancial: () -> Unit,
    onOpenCustomsTax: () -> Unit,
    onOpenServiceMedia: () -> Unit,
    onOpenHealthEducation: () -> Unit,
) {
    Scaffold(
        modifier = Modifier.navigationBarsPadding(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.admin_laws_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.admin_laws_back_cd))
                    }
                },
                // نفس المقاس وحواف الحالة الافتراضية لرأس صفحة الموسوعة.
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        },
    ) { scaffoldPadding ->
        Column(
            modifier = Modifier
                .padding(scaffoldPadding)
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
                    Icon(Icons.Default.AccountBalance, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(28.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.admin_laws_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(R.string.admin_laws_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }

        Spacer(Modifier.height(20.dp))
        Text(stringResource(R.string.admin_laws_sections), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))

        AdministrativeLawButton(
            icon = Icons.Default.Public,
            accent = MaterialTheme.colorScheme.primary,
            title = stringResource(R.string.admin_laws_constitutional_title),
            subtitle = stringResource(R.string.admin_laws_constitutional_subtitle),
            description = stringResource(R.string.admin_laws_constitutional_description),
            downloadNames = listOf("Administrative_constitutional_sovereign_laws.jsongzip"),
            onClick = onOpenConstitutionalSovereign,
        )
        Spacer(Modifier.height(14.dp))
        AdministrativeLawButton(
            icon = Icons.Default.Security,
            accent = MaterialTheme.colorScheme.error,
            title = stringResource(R.string.admin_laws_security_title),
            subtitle = stringResource(R.string.admin_laws_security_subtitle),
            description = stringResource(R.string.admin_laws_security_description),
            downloadNames = listOf("Administrative_security_military_laws.jsongzip"),
            onClick = onOpenSecurityMilitary,
        )
        Spacer(Modifier.height(14.dp))
        AdministrativeLawButton(
            icon = Icons.Default.Paid,
            accent = Color(0xFF2E7D32),
            title = stringResource(R.string.admin_laws_financial_title),
            subtitle = stringResource(R.string.admin_laws_financial_subtitle),
            description = stringResource(R.string.admin_laws_financial_description),
            downloadNames = listOf("Administrative_financial_laws.jsongzip"),
            onClick = onOpenFinancial,
        )
        Spacer(Modifier.height(14.dp))
        AdministrativeLawButton(
            icon = Icons.Default.Policy,
            accent = Color(0xFF00695C),
            title = stringResource(R.string.admin_laws_customs_title),
            subtitle = stringResource(R.string.admin_laws_customs_subtitle),
            description = stringResource(R.string.admin_laws_customs_description),
            downloadNames = listOf("Administrative_customs_tax_laws.jsongzip"),
            onClick = onOpenCustomsTax,
        )
        Spacer(Modifier.height(14.dp))
        AdministrativeLawButton(
            icon = Icons.Default.LocalPolice,
            accent = MaterialTheme.colorScheme.secondary,
            title = stringResource(R.string.admin_laws_services_title),
            subtitle = stringResource(R.string.admin_laws_services_subtitle),
            description = stringResource(R.string.admin_laws_services_description),
            downloadNames = listOf("Administrative_service_media_laws.jsongzip"),
            onClick = onOpenServiceMedia,
        )
        Spacer(Modifier.height(14.dp))
        AdministrativeLawButton(
            icon = Icons.Default.HealthAndSafety,
            accent = Color(0xFF0277BD),
            title = stringResource(R.string.admin_laws_health_title),
            subtitle = stringResource(R.string.admin_laws_health_subtitle),
            description = stringResource(R.string.admin_laws_health_description),
            downloadNames = listOf("Administrative_health_education_laws.jsongzip"),
            onClick = onOpenHealthEducation,
        )
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun AdministrativeLawButton(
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
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(3.dp))
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = accent)
                }
                com.josephlawyer.app.core.ui.components.RemoteDownloadButton(downloadNames)
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = MaterialTheme.colorScheme.outline)
            }
            Spacer(Modifier.height(10.dp))
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
