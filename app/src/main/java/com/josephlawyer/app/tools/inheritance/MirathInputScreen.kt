/*
 * صفحة «حساب المواريث» — مدخلات المسألة.
 * مبنية على كود الفرائض المرفق (مشروع Zaid / libjfaraid، GPL-3.0) مع حذف
 * صفحة «حول التطبيق» ومطابقة التصميم لبقية صفحات «أجندة المحامي».
 */

package com.josephlawyer.app.tools.inheritance
import com.josephlawyer.app.tools.common.DateToolBookmarksButton
import com.josephlawyer.app.tools.common.DateToolSaveDialog
import com.josephlawyer.app.tools.common.DateToolSavedScreen
import com.josephlawyer.app.tools.common.copyToolText
import com.josephlawyer.app.tools.common.shareToolText
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.FamilyRestroom
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.josephlawyer.app.tools.inheritance.data.Madhab
import com.josephlawyer.app.tools.inheritance.FaraidForm
import com.josephlawyer.app.tools.inheritance.FaraidViewModel
import kotlinx.coroutines.launch

private const val MAX_COUNT = 15
private const val MAX_WIVES = 4

/**
 * صفحة «حساب المواريث» في تبويب أدوات هامة.
 * تستضيف شاشتي الإدخال والنتيجة وتتنقل بينهما داخليًا.
 */
@Composable
fun InheritanceCalculatorScreen(
    viewModel: FaraidViewModel,
    onBack: () -> Unit,
    onOpenSaved: () -> Unit = {},
) {
    var showResult by rememberSaveable { mutableStateOf(false) }
    var showSaved by rememberSaveable { mutableStateOf(false) }

    // زر النظام للرجوع من النتيجة/المحفوظات يعيد إلى المستوى السابق داخل الأداة.
    BackHandler(enabled = showSaved || showResult) {
        when {
            showSaved -> showSaved = false
            showResult -> showResult = false
        }
    }

    when {
        showSaved -> {
            DateToolSavedScreen(kind = "mirath", onBack = { showSaved = false })
        }
        showResult -> {
            MirathOutputScreen(
                viewModel = viewModel,
                onChange = { showResult = false },
                onRestart = {
                    viewModel.restart()
                    showResult = false
                },
                onOpenSaved = { showSaved = true },
            )
        }
        else -> {
            MirathInputScreen(
                viewModel = viewModel,
                onBack = onBack,
                onSolve = { showResult = true },
                onOpenSaved = { showSaved = true },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MirathInputScreen(
    viewModel: FaraidViewModel,
    onBack: () -> Unit,
    onSolve: () -> Unit,
    onOpenSaved: () -> Unit = {},
) {
    val form = viewModel.form
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("حساب المواريث", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "الفَرائض على المذاهب الأربعة",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                actions = {
                    DateToolBookmarksButton(kind = "mirath", onOpenSaved = onOpenSaved)
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    if (form.heirsCount() == 0) {
                        scope.launch {
                            snackbarHostState.showSnackbar("الرجاء إدخال وارث واحد على الأقل")
                        }
                    } else {
                        viewModel.solve()
                        onSolve()
                    }
                },
                icon = { Icon(Icons.Default.Calculate, contentDescription = null) },
                text = { Text("حل المسألة", fontWeight = FontWeight.Bold) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Spacer(Modifier.height(2.dp))

            SectionCard(
                title = "المذهب الفقهي",
                icon = Icons.Outlined.AccountBalance,
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MadhabChip("شافعي", Madhab.CHAFI3I, form, viewModel)
                    MadhabChip("مالكي", Madhab.MALIKI, form, viewModel)
                    MadhabChip("حنبلي", Madhab.HAMBALI, form, viewModel)
                    MadhabChip("حنفي", Madhab.HANAFI, form, viewModel)
                }
            }

            SectionCard(
                title = "معلومات المتوفى",
                icon = Icons.Outlined.Person,
            ) {
                Text(
                    "جنس المتوفى",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = form.male,
                        onClick = { viewModel.updateForm { it.copy(male = true, zawj = false) } },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    ) { Text("ذكر") }
                    SegmentedButton(
                        selected = !form.male,
                        onClick = { viewModel.updateForm { it.copy(male = false, azawjat = 0) } },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    ) { Text("أنثى") }
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = form.tarikaText,
                    onValueChange = { value ->
                        val filtered = value.filter { it.isDigit() || it == '.' }
                        if (filtered.count { it == '.' } <= 1) {
                            viewModel.updateForm { it.copy(tarikaText = filtered) }
                        }
                    },
                    label = { Text("مبلغ التركة (اختياري)") },
                    placeholder = { Text("0") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            SectionCard(
                title = "الأصول الأحياء",
                icon = Icons.Outlined.FamilyRestroom,
            ) {
                SwitchRow("الأب", form.alab) {
                    viewModel.updateForm { f -> f.copy(alab = it) }
                }
                SwitchRow("الأم", form.alom) {
                    viewModel.updateForm { f -> f.copy(alom = it) }
                }
                SwitchRow("الجد الصحيح(لأب)", form.aljad) {
                    viewModel.updateForm { f -> f.copy(aljad = it) }
                }
                SwitchRow("الجدة لأب", form.aljadahLiAb) {
                    viewModel.updateForm { f -> f.copy(aljadahLiAb = it) }
                }
                SwitchRow("الجدة لأم", form.aljadahLiOm) {
                    viewModel.updateForm { f -> f.copy(aljadahLiOm = it) }
                }
            }

            SectionCard(
                title = "الأزواج والفروع الأحياء",
                icon = Icons.Outlined.People,
            ) {
                AnimatedVisibility(visible = form.male, enter = fadeIn(), exit = fadeOut()) {
                    CounterRow("الزوجات", form.azawjat, MAX_WIVES) {
                        viewModel.updateForm { f -> f.copy(azawjat = it) }
                    }
                }
                AnimatedVisibility(visible = !form.male, enter = fadeIn(), exit = fadeOut()) {
                    SwitchRow("الزوج", form.zawj) {
                        viewModel.updateForm { f -> f.copy(zawj = it) }
                    }
                }
                CounterRow("الأبناء", form.alabna, MAX_COUNT) {
                    viewModel.updateForm { f -> f.copy(alabna = it) }
                }
                CounterRow("البنات", form.albanat, MAX_COUNT) {
                    viewModel.updateForm { f -> f.copy(albanat = it) }
                }
                CounterRow("أبناء الأبناء", form.abnaAlabna, MAX_COUNT) {
                    viewModel.updateForm { f -> f.copy(abnaAlabna = it) }
                }
                CounterRow("بنات الأبناء", form.banatAlabna, MAX_COUNT) {
                    viewModel.updateForm { f -> f.copy(banatAlabna = it) }
                }
            }

            SectionCard(
                title = "الحواشي الأحياء",
                icon = Icons.Outlined.People,
            ) {
                CounterRow("الإخوة لأم", form.alikhwaLiOm, MAX_COUNT) {
                    viewModel.updateForm { f -> f.copy(alikhwaLiOm = it) }
                }
                CounterRow("الأخوات لأم", form.alakhawatLiOm, MAX_COUNT) {
                    viewModel.updateForm { f -> f.copy(alakhawatLiOm = it) }
                }
                CounterRow("الإخوة الأشقاء", form.alikhwaAlashika, MAX_COUNT) {
                    viewModel.updateForm { f -> f.copy(alikhwaAlashika = it) }
                }
                CounterRow("الأخوات الشقيقات", form.alakhawatAshakikat, MAX_COUNT) {
                    viewModel.updateForm { f -> f.copy(alakhawatAshakikat = it) }
                }
                CounterRow("الإخوة لأب", form.alikhwaLiAb, MAX_COUNT) {
                    viewModel.updateForm { f -> f.copy(alikhwaLiAb = it) }
                }
                CounterRow("الأخوات لأب", form.alakhawatLiAb, MAX_COUNT) {
                    viewModel.updateForm { f -> f.copy(alakhawatLiAb = it) }
                }
                CounterRow("أبناء الإخوة الأشقاء", form.abnaAlikhwaAlashika, MAX_COUNT) {
                    viewModel.updateForm { f -> f.copy(abnaAlikhwaAlashika = it) }
                }
                CounterRow("أبناء الإخوة لأب", form.abnaAlikhwaLiAb, MAX_COUNT) {
                    viewModel.updateForm { f -> f.copy(abnaAlikhwaLiAb = it) }
                }
                CounterRow("الأعمام الأشقاء", form.ala3mamAlashika, MAX_COUNT) {
                    viewModel.updateForm { f -> f.copy(ala3mamAlashika = it) }
                }
                CounterRow("الأعمام لأب", form.ala3mamLiAb, MAX_COUNT) {
                    viewModel.updateForm { f -> f.copy(ala3mamLiAb = it) }
                }
                CounterRow("أبناء الأعمام الأشقاء", form.abnaAla3mamAlashika, MAX_COUNT) {
                    viewModel.updateForm { f -> f.copy(abnaAla3mamAlashika = it) }
                }
                CounterRow("أبناء الأعمام لأب", form.abnaAla3mamLiAb, MAX_COUNT) {
                    viewModel.updateForm { f -> f.copy(abnaAla3mamLiAb = it) }
                }
            }

            Text(
                "ملاحظة: الحساب يشمل حالات الجد مع الإخوة على مذهب الجمهور، ولا يشمل بعدُ الحالات الخاصة " +
                    "مثل الأكدرية الكاملة وميراث ذوي الأرحام والحمل والمفقود.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )

            Spacer(Modifier.height(88.dp))
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.size(10.dp))
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun SwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun CounterRow(
    label: String,
    value: Int,
    max: Int,
    onChange: (Int) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        IconButton(
            onClick = { if (value > 0) onChange(value - 1) },
            enabled = value > 0,
            modifier = Modifier.size(36.dp),
        ) {
            Icon(Icons.Default.Remove, contentDescription = "إنقاص", modifier = Modifier.size(20.dp))
        }
        Text(
            value.toString(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = 36.dp),
        )
        IconButton(
            onClick = { if (value < max) onChange(value + 1) },
            enabled = value < max,
            modifier = Modifier.size(36.dp),
        ) {
            Icon(Icons.Default.Add, contentDescription = "زيادة", modifier = Modifier.size(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MadhabChip(
    label: String,
    madhab: Madhab,
    form: FaraidForm,
    viewModel: FaraidViewModel,
) {
    FilterChip(
        selected = form.madhab == madhab,
        onClick = { viewModel.updateForm { it.copy(madhab = madhab) } },
        label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    )
}
