/*
 * صفحة «حساب الزكاة» في تبويب الأدوات الهامة.
 * المنطق والواجهة مستمدّان من مساحة عمل حاسبة الزكاة المرفقة،
 * مع مطابقة تنسيق صفحات حساب المواريث (Scaffold + TopAppBar).
 */
package com.josephlawyer.app.tools.zakat
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Park
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Diamond
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.josephlawyer.app.tools.zakat.data.LivestockKind
import com.josephlawyer.app.tools.zakat.data.ZakatCalculator
import com.josephlawyer.app.tools.zakat.data.ZakatDefaults
import com.josephlawyer.app.tools.zakat.data.ZakatFormatters
import com.josephlawyer.app.tools.zakat.data.ZakatHistoryEntry
import com.josephlawyer.app.tools.zakat.data.ZakatKind
import com.josephlawyer.app.tools.zakat.data.ZakatResult
import com.josephlawyer.app.tools.zakat.ZakatViewModel
import kotlinx.coroutines.launch

@Composable
fun ZakatCalculatorScreen(
    viewModel: ZakatViewModel,
    onBack: () -> Unit,
) {
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showSaved by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = showSettings || showSaved) {
        when {
            showSaved -> showSaved = false
            showSettings -> showSettings = false
        }
    }

    when {
        showSaved -> {
            ZakatSavedPage(
                viewModel = viewModel,
                onBack = { showSaved = false },
            )
        }
        showSettings -> {
            ZakatSettingsPage(
                viewModel = viewModel,
                onBack = { showSettings = false },
            )
        }
        else -> {
            ZakatHomePage(
                viewModel = viewModel,
                onBack = onBack,
                onOpenSettings = { showSettings = true },
                onOpenSaved = { showSaved = true },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ZakatHomePage(
    viewModel: ZakatViewModel,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSaved: () -> Unit,
) {
    val prices by viewModel.prices.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0

    var selected by remember { mutableStateOf(ZakatKind.GOLD) }
    var result by remember { mutableStateOf<ZakatResult?>(null) }

    var goldWeight by remember { mutableStateOf("") }
    var goldKarat by remember { mutableIntStateOf(21) }
    var silverWeight by remember { mutableStateOf("") }
    var cashAmount by remember { mutableStateOf("") }
    var tradeAmount by remember { mutableStateOf("") }
    var cropWeight by remember { mutableStateOf("") }
    var cropPrice by remember { mutableStateOf("") }
    var cropIrrigated by remember { mutableStateOf(false) }
    var livestockKind by remember { mutableStateOf(LivestockKind.SHEEP) }
    var livestockCount by remember { mutableStateOf("") }
    var rikazAmount by remember { mutableStateOf("") }
    var fitrPeople by remember { mutableStateOf("") }

    fun hideKeyboard() {
        keyboard?.hide()
        focusManager.clearFocus()
    }

    fun compute(): ZakatResult? = when (selected) {
        ZakatKind.GOLD -> {
            val w = ZakatFormatters.parseNumber(goldWeight) ?: return null
            if (w <= 0) null else ZakatCalculator.gold(w, goldKarat, prices)
        }
        ZakatKind.SILVER -> {
            val w = ZakatFormatters.parseNumber(silverWeight) ?: return null
            if (w <= 0) null else ZakatCalculator.silver(w, prices)
        }
        ZakatKind.CASH -> {
            val a = ZakatFormatters.parseNumber(cashAmount) ?: return null
            if (a <= 0) null else ZakatCalculator.cash(a, prices)
        }
        ZakatKind.TRADE -> {
            val a = ZakatFormatters.parseNumber(tradeAmount) ?: return null
            if (a <= 0) null else ZakatCalculator.trade(a, prices)
        }
        ZakatKind.CROPS -> {
            val w = ZakatFormatters.parseNumber(cropWeight) ?: return null
            if (w <= 0) null else ZakatCalculator.crops(w, cropIrrigated, ZakatFormatters.parseNumber(cropPrice))
        }
        ZakatKind.LIVESTOCK -> {
            val n = ZakatFormatters.parseNumber(livestockCount)?.toInt() ?: return null
            if (n <= 0) null else ZakatCalculator.livestock(livestockKind, n)
        }
        ZakatKind.RIKAZ -> {
            val a = ZakatFormatters.parseNumber(rikazAmount) ?: return null
            if (a <= 0) null else ZakatCalculator.rikaz(a)
        }
        ZakatKind.FITR -> {
            val n = ZakatFormatters.parseNumber(fitrPeople)?.toInt() ?: return null
            if (n <= 0) null else ZakatCalculator.fitr(n, prices)
        }
    }

    fun calculate() {
        hideKeyboard()
        val computed = compute() ?: return
        result = computed
        // لا يُضاف تلقائيًا للسجل؛ الحفظ عبر زر «حفظ» فقط.
        scope.launch { listState.animateScrollToItem(0) }
    }

    fun saveCurrentResult() {
        val r = result ?: return
        viewModel.record(r) { added ->
            scope.launch {
                snackbar.showSnackbar(
                    if (added) "تم حفظ العملية في المحفوظات"
                    else "هذه النتيجة محفوظة مسبقًا",
                )
            }
        }
    }

    LaunchedEffect(selected) { result = null }
    LaunchedEffect(imeVisible) {
        if (imeVisible) listState.animateScrollToItem(2)
    }

    val categories = listOf(
        Triple(ZakatKind.GOLD, Icons.Outlined.WorkspacePremium, "عيار ووزن"),
        Triple(ZakatKind.SILVER, Icons.Outlined.WorkspacePremium, "وزن الفضة"),
        Triple(ZakatKind.CASH, Icons.Outlined.Payments, "نقود ومدخرات"),
        Triple(ZakatKind.TRADE, Icons.Outlined.Storefront, "عروض التجارة"),
        Triple(ZakatKind.CROPS, Icons.Filled.Park, "حبوب وثمار"),
        Triple(ZakatKind.LIVESTOCK, Icons.Outlined.Pets, "إبل وبقر وغنم"),
        Triple(ZakatKind.RIKAZ, Icons.Outlined.Diamond, "الخُمس 20%"),
        Triple(ZakatKind.FITR, Icons.Filled.Person, "عن كل فرد"),
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("حساب الزكاة", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "حسب المذهب الشافعي · ريال يمني",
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
                    // في RTL: أول actions يظهر في أقصى اليسار (شمال الشاشة) بجوار الإعدادات.
                    IconButton(onClick = onOpenSaved) {
                        if (history.isNotEmpty()) {
                            BadgedBox(badge = { Badge { Text(history.size.toString()) } }) {
                                Icon(Icons.Default.Bookmarks, contentDescription = "المحفوظات")
                            }
                        } else {
                            Icon(Icons.Default.Bookmarks, contentDescription = "المحفوظات")
                        }
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Outlined.Tune, contentDescription = "الضبط")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    categories.chunked(4).forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            row.forEach { (kind, icon, subtitle) ->
                                ZakatCategoryTile(
                                    title = kind.title,
                                    subtitle = subtitle,
                                    icon = icon,
                                    selected = selected == kind,
                                    onClick = {
                                        selected = kind
                                        hideKeyboard()
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }

            item {
                AnimatedContent(
                    targetState = selected,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "zakat-form",
                ) { kind ->
                    ZakatSectionCard {
                        Text(
                            "حساب ${kind.title}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        when (kind) {
                            ZakatKind.GOLD -> {
                                ZakatNumberField(goldWeight, { goldWeight = it }, "وزن الذهب", "جرام") { calculate() }
                                Text("العيار", style = MaterialTheme.typography.labelLarge)
                                ZakatChoiceChipRow(listOf("24", "22", "21", "18"), goldKarat.toString()) {
                                    goldKarat = it.toInt()
                                }
                                ZakatHintRow("النصاب 85 جرام عيار 24 · سعر الجرام ${ZakatFormatters.money(prices.gold24PerGram)}")
                            }
                            ZakatKind.SILVER -> {
                                ZakatNumberField(silverWeight, { silverWeight = it }, "وزن الفضة", "جرام") { calculate() }
                                ZakatHintRow("النصاب 595 جرام · سعر الجرام ${ZakatFormatters.money(prices.silverPerGram)}")
                            }
                            ZakatKind.CASH -> {
                                ZakatNumberField(cashAmount, { cashAmount = it }, "المبلغ النقدي", "ر.ي") { calculate() }
                                ZakatHintRow("نصاب النقد يعادل قيمة 85 جرام ذهب عيار 24")
                            }
                            ZakatKind.TRADE -> {
                                ZakatNumberField(tradeAmount, { tradeAmount = it }, "قيمة عروض التجارة", "ر.ي") { calculate() }
                                ZakatHintRow("تحسب الزكاة على قيمة البضاعة بسعر السوق يوم الحول")
                            }
                            ZakatKind.CROPS -> {
                                ZakatNumberField(cropWeight, { cropWeight = it }, "وزن المحصول", "كجم", ImeAction.Next)
                                ZakatNumberField(cropPrice, { cropPrice = it }, "سعر الكيلو (اختياري)", "ر.ي") { calculate() }
                                Text("طريقة الري", style = MaterialTheme.typography.labelLarge)
                                ZakatChoiceChipRow(
                                    listOf("سقي المطر", "مسقي"),
                                    if (cropIrrigated) "مسقي" else "سقي المطر",
                                ) { cropIrrigated = it == "مسقي" }
                                ZakatHintRow("النصاب 653 كجم · سقي المطر 10% والمسقي 5%")
                            }
                            ZakatKind.LIVESTOCK -> {
                                Text("نوع الأنعام", style = MaterialTheme.typography.labelLarge)
                                ZakatChoiceChipRow(
                                    LivestockKind.entries.map { it.title },
                                    livestockKind.title,
                                ) { label ->
                                    livestockKind = LivestockKind.entries.first { it.title == label }
                                }
                                ZakatNumberField(livestockCount, { livestockCount = it }, "عدد الرؤوس", "رأس") { calculate() }
                                ZakatHintRow("نصاب الإبل 5 · البقر 30 · الغنم 40")
                            }
                            ZakatKind.RIKAZ -> {
                                ZakatNumberField(rikazAmount, { rikazAmount = it }, "قيمة الركاز / باطن الأرض", "ر.ي") { calculate() }
                                ZakatHintRow("فيه الخمس (20%) من قيمته دون اشتراط نصاب على القول المعتمد")
                            }
                            ZakatKind.FITR -> {
                                ZakatNumberField(fitrPeople, { fitrPeople = it }, "عدد الأفراد", "فرد") { calculate() }
                                ZakatHintRow("زكاة الفطر عن كل فرد ${ZakatFormatters.money(prices.fitrAmount)}")
                            }
                        }
                        ZakatHintRow("مع الأخذ بعين الاعتبار بلوغ النصاب وحلول الحول(مرور سنة)")
                        Button(
                            onClick = { calculate() },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        ) {
                            Icon(Icons.Default.Calculate, null, Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("احسب الزكاة", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            item {
                ZakatResultCard(
                    result = result,
                    onSave = { saveCurrentResult() },
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.History, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "آخر العمليات (للمعاينة)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onOpenSaved) { Text("المحفوظات") }
                }
            }

            if (history.isEmpty()) {
                item {
                    ZakatSectionCard {
                        Text("لا توجد عمليات محفوظة بعد", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("اضغط «حفظ» أعلى نتيجة الحساب لإضافتها إلى المحفوظات.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                items(history.take(5), key = { it.id }) { entry ->
                    ZakatHistoryRow(entry = entry, showSave = false, onDelete = null)
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ZakatSettingsPage(
    viewModel: ZakatViewModel,
    onBack: () -> Unit,
) {
    val prices by viewModel.prices.collectAsStateWithLifecycle()
    val saveMessage by viewModel.saveMessage.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current

    var gold by remember { mutableStateOf("") }
    var silver by remember { mutableStateOf("") }
    var fitr by remember { mutableStateOf("") }
    var primed by remember { mutableStateOf(false) }

    LaunchedEffect(prices) {
        if (!primed) {
            gold = ZakatFormatters.amount(prices.gold24PerGram)
            silver = ZakatFormatters.amount(prices.silverPerGram)
            fitr = ZakatFormatters.amount(prices.fitrAmount)
            primed = true
        }
    }
    LaunchedEffect(saveMessage) {
        val msg = saveMessage ?: return@LaunchedEffect
        snackbar.showSnackbar(msg)
        viewModel.consumeSaveMessage()
    }

    fun persist() {
        keyboard?.hide()
        focusManager.clearFocus()
        val g = ZakatFormatters.parseNumber(gold) ?: prices.gold24PerGram
        val s = ZakatFormatters.parseNumber(silver) ?: prices.silverPerGram
        val f = ZakatFormatters.parseNumber(fitr) ?: prices.fitrAmount
        viewModel.savePrices(g, s, f)
        gold = ZakatFormatters.amount(g)
        silver = ZakatFormatters.amount(s)
        fitr = ZakatFormatters.amount(f)
    }

    fun restoreDefaults() {
        gold = ZakatFormatters.amount(ZakatDefaults.GOLD_24)
        silver = ZakatFormatters.amount(ZakatDefaults.SILVER)
        fitr = ZakatFormatters.amount(ZakatDefaults.FITR)
        viewModel.resetPrices()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("إعدادات الزكاة", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "أسعار السوق المستخدمة في الحساب",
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
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ZakatSectionCard {
                Text("أسعار المعادن والفطر", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                ZakatNumberField(gold, { gold = it }, "جرام ذهب عيار 24", "ر.ي")
                ZakatNumberField(silver, { silver = it }, "جرام فضة", "ر.ي")
                ZakatNumberField(fitr, { fitr = it }, "زكاة الفطر", "ر.ي") { persist() }
                ZakatHintRow(
                    "القيم الافتراضية: ذهب ${ZakatFormatters.amount(ZakatDefaults.GOLD_24)} · فضة ${ZakatFormatters.amount(ZakatDefaults.SILVER)} · فطر ${ZakatFormatters.amount(ZakatDefaults.FITR)} ر.ي",
                )
                Button(
                    onClick = { persist() },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Outlined.Save, null, Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("حفظ الأسعار")
                }
                TextButton(onClick = { restoreDefaults() }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.RestartAlt, null)
                    Spacer(Modifier.width(6.dp))
                    Text("استعادة القيم الافتراضية")
                }
            }
            ZakatSectionCard {
                Text("ملاحظات الحساب", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text(
                    text = "· نصاب الذهب 85 جرام عيار 24.\n· نصاب الفضة 595 جرام.\n· نصاب النقد والتجارة يعادل قيمة 85 جرام ذهب.\n· الزروع والمحاصيل: 10% لسقي المطر و 5% للمسقي، والنصاب 653 كجم.\n· الأنعام وفق أنصبة السنة.\n· الركاز وباطن الأرض: الخمس (20%).\n· تُحفظ الأسعار والمحفوظات محلياً ولا تُحذف عند إغلاق التطبيق.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ZakatSectionCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            content()
        }
    }
}

@Composable
private fun ZakatCategoryTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        label = "zakat_tile_bg",
    )
    val iconTint by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "zakat_tile_icon",
    )
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, title, tint = iconTint, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(4.dp))
        Text(
            title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontSize = 9.sp,
        )
    }
}

@Composable
private fun ZakatNumberField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    suffix: String,
    imeAction: ImeAction = ImeAction.Done,
    onDone: (() -> Unit)? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { text -> onValueChange(text.filter { it.isDigit() || it == '.' }) },
        label = { Text(label) },
        suffix = { Text(suffix) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = imeAction),
        keyboardActions = KeyboardActions(onDone = { onDone?.invoke() }),
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ZakatChoiceChipRow(
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
            FilterChip(
                selected = option == selected,
                onClick = { onSelect(option) },
                label = { Text(option) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                    selectedLabelColor = MaterialTheme.colorScheme.primary,
                ),
            )
        }
    }
}

@Composable
private fun ZakatHintRow(text: String) {
    Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Outlined.Info, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ZakatResultCard(
    result: ZakatResult?,
    onSave: () -> Unit,
) {
    AnimatedVisibility(
        visible = result != null,
        enter = fadeIn() + slideInVertically(),
        exit = fadeOut() + slideOutVertically(),
    ) {
        result?.let { r ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (r.reachedNisab) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.errorContainer,
                ),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // زر الحفظ فوق نتيجة العملية
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        OutlinedButton(
                            onClick = onSave,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Icon(Icons.Default.Bookmark, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("حفظ")
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (r.reachedNisab) Icons.Outlined.CheckCircle else Icons.Outlined.Warning,
                            null,
                            tint = if (r.reachedNisab) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(24.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(r.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        r.zakatText,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        color = if (r.reachedNisab) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.error,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        r.details,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        color = if (r.reachedNisab) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        else MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.8f),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        r.nisabNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (r.reachedNisab) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.6f)
                        else MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.6f),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ZakatSavedPage(
    viewModel: ZakatViewModel,
    onBack: () -> Unit,
) {
    val history by viewModel.history.collectAsStateWithLifecycle()
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }
    var confirmClear by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("محفوظات الزكاة", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "${history.size} عملية محفوظة",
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
                    if (history.isNotEmpty()) {
                        IconButton(onClick = { confirmClear = true }) {
                            Icon(Icons.Outlined.DeleteSweep, contentDescription = "مسح الكل")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        },
    ) { padding ->
        if (history.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.Bookmarks,
                        null,
                        tint = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(56.dp),
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "لا توجد محفوظات بعد",
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "احسب الزكاة ثم اضغط «حفظ» أعلى نتيجة العملية.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(history, key = { it.id }) { entry ->
                    ZakatHistoryRow(
                        entry = entry,
                        showSave = false,
                        onDelete = { pendingDeleteId = entry.id },
                    )
                }
            }
        }
    }

    val deleteTarget = pendingDeleteId
    if (deleteTarget != null) {
        ZakatConfirmDialog(
            title = "حذف المحفوظة",
            message = "هل تريد حذف هذه العملية من المحفوظات؟",
            onConfirm = {
                viewModel.deleteEntry(deleteTarget)
                pendingDeleteId = null
            },
            onDismiss = { pendingDeleteId = null },
        )
    }
    if (confirmClear) {
        ZakatConfirmDialog(
            title = "مسح المحفوظات",
            message = "هل تريد حذف جميع العمليات المحفوظة؟",
            confirmLabel = "مسح الكل",
            onConfirm = {
                viewModel.clearHistory()
                confirmClear = false
            },
            onDismiss = { confirmClear = false },
        )
    }
}

@Composable
private fun ZakatHistoryRow(
    entry: ZakatHistoryEntry,
    showSave: Boolean = false,
    onSave: (() -> Unit)? = null,
    onDelete: (() -> Unit)?,
) {
    ZakatSectionCard {
        if (showSave && onSave != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                OutlinedButton(
                    onClick = onSave,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Icon(Icons.Default.Bookmark, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("حفظ")
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.History, null, tint = MaterialTheme.colorScheme.onSurface)
            }
            Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(entry.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(entry.details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(ZakatFormatters.date(entry.timestamp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Outlined.Delete, "حذف", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Text("الزكاة: ${entry.zakatText}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun ZakatConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String = "حذف",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(confirmLabel, color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        },
    )
}
