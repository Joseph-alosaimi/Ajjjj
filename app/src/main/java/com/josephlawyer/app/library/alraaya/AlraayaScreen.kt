package com.josephlawyer.app.library.alraaya

/**
 * ===================== تجزئة AlraayaScreen =====================
 * كان هذا الملف يتجاوز 1100 سطر ويجمع كل شاشات موسوعة الراية ومكوناتها.
 * قُسّم إلى ملفات متخصصة داخل الحزمة نفسها بلا أي تغيير في المنطق أو التصميم:
 *   • AlraayaScreen.kt             — الصفحة الرئيسية وبطاقات الأقسام.
 *   • AlraayaCategoryScreen.kt     — قائمة قوانين القسم.
 *   • AlraayaLawDetailScreen.kt    — تفاصيل القانون ومواده وشاشة التحميل الأولى.
 *   • AlraayaArticleDetailDialog.kt— حوار تفاصيل المادة وأقسامها.
 *   • AlraayaTextHighlight.kt      — تطبيع النص وتمييز نتائج البحث.
 *   • AlraayaSectionStyle.kt       — أيقونة ولون كل قسم من أقسام المادة.
 */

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
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.josephlawyer.app.R
import com.josephlawyer.app.library.encyclopedia.EncyclopediaReaderSettingsSheet
import com.josephlawyer.app.library.alraaya.AlraayaViewModel
import kotlinx.coroutines.withContext
import com.josephlawyer.app.office.components.InputFieldLabel

import kotlinx.coroutines.withContext
import com.josephlawyer.app.office.components.InputFieldLabel
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

// ═══════════════════════════════════════════════════════════════
// الصفحة الرئيسية — أقسام موسوعة الراية (بنفس تنسيق الموسوعة)
// ═══════════════════════════════════════════════════════════════
@Composable
fun AlraayaScreen(
    onOpenCivil: () -> Unit,
    onOpenCriminal: () -> Unit,
    onOpenJudicialRules: () -> Unit,
    onOpenLegalContracts: () -> Unit,
) {
    // مفتاح ثابت خاص بالصفحة الرئيسية — بنفس أسلوب LawsViewModel (يُفتح بمعرّف واحد ثابت)
    // حتى لا يُشارك نموذج العرض هذا نسخته مع صفحات الأقسام أو التفاصيل عند استعادة
    // حالة المكدس (saveState/restoreState) بين التنقل بين تبويبات الشريط السفلي.
    val vm: AlraayaViewModel = viewModel(key = "alraaya-root")
    val state by vm.state.collectAsStateWithLifecycle()
    var showReaderSettings by remember { mutableStateOf(false) }

    // لا نحمّل كل الملفات — الصفحة الرئيسية ثابتة
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
            // النافذة العلوية
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(52.dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) { Icon(Icons.Default.Balance, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(28.dp)) }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.alraaya_screen_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Spacer(Modifier.height(4.dp))
                        Text(stringResource(R.string.alraaya_header_subtitle), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.alraaya_sections_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = { showReaderSettings = true }) {
                    Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(stringResource(R.string.encyclopedia_reader_settings_button))
                }
            }
            Spacer(Modifier.height(12.dp))

            // بطاقة القوانين المدنية
            AlraayaSectionCard(icon = Icons.Default.AccountBalance, accent = MaterialTheme.colorScheme.tertiary, title = stringResource(R.string.alraaya_civil_title), subtitle = stringResource(R.string.alraaya_civil_subtitle), description = stringResource(R.string.alraaya_civil_description), downloadNames = listOf("alrayh/morafaat_data.jsongzip", "alrayh/tanfeez_data.jsongzip", "alrayh/ethbat_data.jsongzip", "alrayh/madani_data.jsongzip", "alrayh/madani_data_part2.jsongzip", "alrayh/madani_data_part3.jsongzip", "alrayh/madani_data_part4.jsongzip", "alrayh/labor_law_data.jsongzip"), onClick = onOpenCivil)
            Spacer(Modifier.height(14.dp))
            // بطاقة القوانين الجنائية
            AlraayaSectionCard(icon = Icons.Default.Gavel, accent = MaterialTheme.colorScheme.error, title = stringResource(R.string.alraaya_criminal_title), subtitle = stringResource(R.string.alraaya_criminal_subtitle), description = stringResource(R.string.alraaya_criminal_description), downloadNames = listOf("alrayh/jaza_data.jsongzip", "alrayh/oqubat_data.jsongzip", "alrayh/mokhadarat_data.jsongzip", "alrayh/alrayh_data.jsongzip"), onClick = onOpenCriminal)
            Spacer(Modifier.height(14.dp))
            // نسخة كاملة من تدفق صفحة القوانين الجنائية، مخصّصة لأقسام القواعد القضائية المدنية والجزائية.
            AlraayaSectionCard(icon = Icons.Default.AccountBalance, accent = MaterialTheme.colorScheme.secondary, title = stringResource(R.string.alraaya_judicial_rules_title), subtitle = stringResource(R.string.alraaya_judicial_rules_subtitle), description = stringResource(R.string.alraaya_judicial_rules_description), downloadNames = listOf("alrayh/judicial_rules_data.jsongzip", "alrayh/penal_judicial_rules_data.jsongzip"), onClick = onOpenJudicialRules)
            Spacer(Modifier.height(14.dp))
            // بطاقة العقود القانونية — نُقلت من تبويب «الموسوعة» إلى هنا بعد القواعد القضائية.
            AlraayaSectionCard(icon = Icons.Default.Article, accent = MaterialTheme.colorScheme.secondary, title = "العقود القانونية المصرية", subtitle = stringResource(R.string.encyclopedia_contracts_subtitle), description = stringResource(R.string.encyclopedia_contracts_description), downloadNames = listOf("Legal_contracts.jsongzip"), onClick = onOpenLegalContracts)

            Spacer(Modifier.height(22.dp))
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Row(Modifier.padding(14.dp)) { Icon(Icons.Default.Info, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(10.dp)); Text(stringResource(R.string.alraaya_offline_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            Spacer(Modifier.height(24.dp))
    }
    if (showReaderSettings) {
        EncyclopediaReaderSettingsSheet(onDismiss = { showReaderSettings = false })
    }
}

/** بطاقة قسم — بنفس تنسيق EncyclopediaButton */
@Composable
private fun AlraayaSectionCard(icon: ImageVector, accent: Color, title: String, subtitle: String, description: String, downloadNames: List<String> = emptyList(), onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), elevation = CardDefaults.cardElevation(2.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).background(accent.copy(alpha = 0.15f), RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) { Icon(icon, null, tint = accent, modifier = Modifier.size(26.dp)) }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) { Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold); Text(subtitle, style = MaterialTheme.typography.bodySmall, color = accent) }
                com.josephlawyer.app.core.ui.components.RemoteDownloadButton(downloadNames)
                Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = MaterialTheme.colorScheme.outline)
            }
            Spacer(Modifier.height(10.dp))
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
