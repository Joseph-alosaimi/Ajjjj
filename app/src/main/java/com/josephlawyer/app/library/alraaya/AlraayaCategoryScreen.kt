package com.josephlawyer.app.library.alraaya

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import com.josephlawyer.app.library.alraaya.data.formatAlraayaLawName
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.josephlawyer.app.R
import com.josephlawyer.app.library.alraaya.data.AlraayaCategory
import com.josephlawyer.app.core.ui.components.EmptyState
import com.josephlawyer.app.library.alraaya.AlraayaViewModel
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

// ═══════════════════════════════════════════════════════════════
// صفحة قسم (مدنية/جنائية) — قائمة القوانين في القسم
// ═══════════════════════════════════════════════════════════════
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlraayaCategoryScreen(category: String, onOpenLaw: (Int) -> Unit, onBack: () -> Unit) {
    // === إصلاح تضارب التنقل بين أقسام موسوعة الراية ===
    // بدون مفتاح صريح هنا، قد يُعاد استخدام نفس نسخة AlraayaViewModel (بما تحمله من
    // currentLawName/allLaws سابقة) بين صفحة «القوانين المدنية» وصفحة «القوانين
    // الجنائية» عند استعادة حالة المكدس (saveState/restoreState) الخاصة بتبويبات
    // الشريط السفلي، فيظهر أحيانًا محتوى قسم مختلف عن القسم الذي فُتح فعليًا.
    // تخصيص مفتاح فريد باسم القسم (مطابقًا لأسلوب LawsViewModel المُستخدَم في
    // الموسوعة القانونية عبر viewModel(key = "laws-$assetFileName")) يضمن نسخة
    // مستقلة تمامًا لكل قسم (مدني/جنائي) فلا يتسرّب أي حالة بينهما مطلقًا.
    val vm: AlraayaViewModel = viewModel(key = "alraaya-category-$category")
    val state by vm.state.collectAsStateWithLifecycle()
    val catEnum = AlraayaCategory.entries.find { it.name == category }
    val title = catEnum?.title ?: stringResource(R.string.alraaya_screen_title)
    val isJudicialRules = catEnum == AlraayaCategory.JUDICIAL_RULES

    // استيراد ملفات القسم إلى Room عند أول فتح
    LaunchedEffect(category) { catEnum?.let { vm.ensureCategoryLoaded(it) } }

    val laws = remember(state.allLaws, category) { vm.lawsByCategory(category) }

    BackHandler { onBack() }

    Scaffold(
        modifier = Modifier.navigationBarsPadding(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleLarge) }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.alraaya_back_cd)) } }, colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.primary, titleContentColor = MaterialTheme.colorScheme.onPrimary, navigationIconContentColor = MaterialTheme.colorScheme.onPrimary))
        },
    ) { padding ->
        when {
            state.loading -> Box(Modifier.padding(padding).fillMaxSize()) {
                AlraayaInitialLoading(firstTime = state.firstTimeImport, isJudicialRules = isJudicialRules)
            }
            // فشل التحميل (لا إنترنت/تعذّر التنزيل): تظهر رسالة الخطأ مع زر إعادة المحاولة
            // بدل رسالة «لا توجد أقسام» المضلّلة — مطابقةً لسلوك الموسوعة القانونية.
            state.error != null && laws.isEmpty() -> Column(
                Modifier.padding(padding).fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    EmptyState(Icons.Default.Info, stringResource(R.string.alraaya_error_title), state.error.orEmpty())
                }
                TextButton(onClick = { catEnum?.let { vm.retry(it) } }, modifier = Modifier.padding(bottom = 24.dp)) {
                    Icon(Icons.Default.Refresh, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.alraaya_retry))
                }
            }
            laws.isEmpty() -> Box(Modifier.padding(padding).fillMaxSize()) {
                EmptyState(
                    Icons.Default.Info,
                    stringResource(if (isJudicialRules) R.string.alraaya_judicial_empty_sections_title else R.string.alraaya_empty_laws_title),
                    stringResource(if (isJudicialRules) R.string.alraaya_judicial_empty_sections_subtitle else R.string.alraaya_empty_laws_subtitle),
                )
            }
            else -> Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                laws.forEachIndexed { i, law ->
                    Card(onClick = { onOpenLaw(i) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), elevation = CardDefaults.cardElevation(2.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                val accent = if (isJudicialRules) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary
                                Box(Modifier.size(48.dp).background(accent.copy(alpha = 0.15f), RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                                    Icon(if (isJudicialRules) Icons.Default.AccountBalance else Icons.Default.Gavel, null, tint = accent, modifier = Modifier.size(26.dp))
                                }
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(formatAlraayaLawName(law.lawName), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        stringResource(if (isJudicialRules) R.string.alraaya_judicial_section_count else R.string.alraaya_law_count_detailed, law.count),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = accent,
                                    )
                                }
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = MaterialTheme.colorScheme.outline)
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                stringResource(if (isJudicialRules) R.string.alraaya_judicial_section_description else R.string.alraaya_law_card_description),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (i < laws.lastIndex) Spacer(Modifier.height(14.dp))
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
