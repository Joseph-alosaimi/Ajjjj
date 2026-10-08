package com.josephlawyer.app.library.encyclopedia

/**
 * ===================== تجزئة JudicialRulesScreen =====================
 * كان هذا الملف يتجاوز 1270 سطرًا ويجمع الشاشة ونموذجها ومكوناتها وأدوات فرزها.
 * قُسّم إلى ملفات متخصصة داخل الحزمة نفسها بلا أي تغيير في المنطق أو التصميم:
 *   • JudicialRulesScreen.kt     — الشاشة الرئيسية وحالتها.
 *   • JudicialRuleModel.kt       — نموذج القاعدة القضائية ومحوّلاته من/إلى المحفوظات.
 *   • JudicialRulesComponents.kt — بطاقة الترويسة والبحث والفلاتر وبطاقات القواعد.
 *   • JudicialRuleDialog.kt      — حوار تفاصيل القاعدة وبطاقاته الداخلية.
 *   • JudicialRuleSorting.kt     — التطبيع والتصنيف وترتيب الأعداد والإصدارات.
 */

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.josephlawyer.app.R
import com.josephlawyer.app.core.data.LawyerSettings
import com.josephlawyer.app.online.data.SavedJudicialRule
import com.josephlawyer.app.core.data.local.EmbeddedJsonAssets
import com.josephlawyer.app.core.ui.components.EmptyState
import com.josephlawyer.app.office.components.SimpleSortControls
import com.josephlawyer.app.library.encyclopedia.AlternativeBodyParagraph
import com.josephlawyer.app.library.encyclopedia.AlternativeCountRow
import com.josephlawyer.app.library.encyclopedia.AlternativeEndOfDocumentText
import com.josephlawyer.app.library.encyclopedia.AlternativeHeadingRow
import com.josephlawyer.app.library.encyclopedia.AlternativeSearchBar
import com.josephlawyer.app.library.encyclopedia.AlternativeThinProgressBar
import com.josephlawyer.app.library.encyclopedia.AlternativeTocSheet
import com.josephlawyer.app.library.encyclopedia.GenericFastScrollbar
import com.josephlawyer.app.core.util.Exporter
import com.josephlawyer.app.online.OnlineViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JudicialRulesScreen(vm: OnlineViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val savedRules by vm.savedJudicialRules.collectAsStateWithLifecycle()
    val officeName by LawyerSettings.getLawyerName(context).collectAsStateWithLifecycle(initialValue = "")
    val officePhone by LawyerSettings.getLawyerPhone(context).collectAsStateWithLifecycle(initialValue = "")

    // === نصوص جاهزة (سياق composable) — تُستخدم في دوال عادية غير composable أدناه ===
    val defaultRuleTitle = stringResource(R.string.jr_default_title)
    val jrSummaryLabel = stringResource(R.string.jr_summary_label)
    val jrSubjectLabel = stringResource(R.string.jr_subject_label)
    val dash = stringResource(R.string.common_dash_placeholder)
    val readErrorText = stringResource(R.string.jr_read_error)
    val openErrorText = stringResource(R.string.jr_open_error)
    val copyToastText = stringResource(R.string.jr_copy_toast)
    val exportPdfErrorToast = stringResource(R.string.jr_export_pdf_error_toast)
    val exportPdfFileName = stringResource(R.string.jr_export_pdf_file_name)
    val exportPdfTitle = stringResource(R.string.jr_export_pdf_title)
    val pdfSummaryLabelTemplate = stringResource(R.string.jr_pdf_summary_label)
    val pdfSubjectLabelTemplate = stringResource(R.string.jr_pdf_subject_label)
    val pdfIssueLabelTemplate = stringResource(R.string.jr_pdf_issue_label)
    val pdfPageLabelTemplate = stringResource(R.string.jr_pdf_page_label)
    val pdfAppealLabelTemplate = stringResource(R.string.jr_pdf_appeal_label)

    val snackbarHost = remember { SnackbarHostState() }
    val snackMsg by vm.snackbar.collectAsStateWithLifecycle()
    LaunchedEffect(snackMsg) {
        snackMsg?.let {
            snackbarHost.showSnackbar(it)
            vm.consumeSnackbar()
        }
    }
    var rules by remember { mutableStateOf<List<JudicialRule>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var selectedRule by remember { mutableStateOf<JudicialRule?>(null) }
    var deleteTarget by remember { mutableStateOf<SavedJudicialRule?>(null) }

    var queryText by rememberSaveable { mutableStateOf("") }
    var appliedQuery by rememberSaveable { mutableStateOf("") }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var alternativeFontSize by rememberSaveable { mutableIntStateOf(16) }
    var showAlternativeToc by remember { mutableStateOf(false) }
    var showAlternativeSearch by remember { mutableStateOf(false) }
    // بحث محلي داخل قائمة العرض المتصل فقط (لا يُغيّر قائمة القواعد الفعلية) —
    // مطابق تمامًا لآلية البحث في شاشة قراءة السنهوري: مطابقات + تمييز + تنقل.
    var altSearchQuery by rememberSaveable { mutableStateOf("") }
    var altSearchMatches by remember { mutableStateOf<List<Int>>(emptyList()) }
    var altActiveMatchPosition by rememberSaveable { mutableIntStateOf(0) }
    var selectedCategory by rememberSaveable { mutableStateOf("الكل") }
    var selectedIssue by rememberSaveable { mutableStateOf("الكل") }
    var sortBy by rememberSaveable { mutableStateOf("تسلسلي") }
    var ascending by rememberSaveable { mutableStateOf(true) }
    var savedSortBy by rememberSaveable { mutableStateOf("تاريخ الحفظ") }
    var savedAscending by rememberSaveable { mutableStateOf(false) }
    val savedSortOptions = listOf("تاريخ الحفظ", "نوع القاعدة ورقمها", "العدد", "رقم الصفحة", "رقم الطعن", "موضوع القاعدة")
    val rulePageSize = 40
    var visibleRuleLimit by rememberSaveable { mutableStateOf(rulePageSize) }
    val listState = rememberLazyListState()

    LaunchedEffect(Unit) {
        loading = true
        error = null
        runCatching {
            withContext(Dispatchers.IO) {
                EmbeddedJsonAssets.readText(context, "Judicial_rules.json")
            }
        }.onSuccess { jsonText ->
            runCatching {
                Json { ignoreUnknownKeys = true }.decodeFromString<List<JudicialRule>>(jsonText)
            }.onSuccess { loaded ->
                rules = loaded
                loading = false
            }.onFailure { e ->
                error = com.josephlawyer.app.core.data.local.RemoteAssets.userMessage(e)
                loading = false
            }
        }.onFailure { e ->
            // رسالة عربية موجزة بحسب سبب الفشل (لا إنترنت / لا بيانات / فشل تنزيل)
            // دون كشف اسم ملف البيانات.
            error = com.josephlawyer.app.core.data.local.RemoteAssets.userMessage(e)
            loading = false
        }
    }

    // بعد حذف نافذتَي «العرض بتنسيق آخر» للقواعد المدنية والجزائية، صارت التبويبات:
    // 0 = القواعد المدنية، 1 = القواعد الجزائية، 2 = المحفوظات.
    val savedTabIndex = 2
    val isCriminalBranch = tab == 1
    val isAlternativeTab = false

    val categoryOptions = remember(rules, isCriminalBranch) {
        val base = if (isCriminalBranch) {
            listOf("الكل", "جزائية")
        } else {
            listOf("الكل", "دستورية", "إدارية", "مدنية", "تجارية", "شخصية", "أخرى")
        }
        base.filter { option -> option == "الكل" || rules.any { it.category == option } }
    }
    val issueOptions = remember(rules) {
        listOf("الكل") + rules.map { it.issue }.filter { it.isNotBlank() }.distinct()
            .sortedWith(compareBy<String> { issueRank(it) }.thenBy { it })
    }
    val sortOptions = listOf("تسلسلي", "نوع القاعدة ورقمها", "العدد", "رقم الصفحة", "رقم الطعن", "موضوع القاعدة")

    val filteredRules = remember(rules, appliedQuery, selectedCategory, selectedIssue, sortBy, ascending, isCriminalBranch) {
        val tokens = appliedQuery.normalizedForSearch().split(' ').filter { it.isNotBlank() }
        val filtered = rules.asSequence()
            // صفحتان رئيستان: القواعد المدنية بمعناها الواسع (دستورية/إدارية/مدنية/تجارية/شخصية/أخرى)
            // وصفحة مستقلة للقواعد الجزائية.
            .filter { rule -> if (isCriminalBranch) rule.category == "جزائية" else rule.category != "جزائية" }
            .filter { rule -> selectedCategory == "الكل" || rule.category == selectedCategory }
            .filter { rule -> selectedIssue == "الكل" || rule.issue == selectedIssue }
            .filter { rule ->
                if (tokens.isEmpty()) true else {
                    val haystack = buildString {
                        append(rule.typeNumber).append(' ')
                        append(rule.issue).append(' ')
                        append(rule.page).append(' ')
                        append(rule.appeal).append(' ')
                        append(rule.summary).append(' ')
                        append(rule.subject)
                    }.normalizedForSearch()
                    tokens.all { haystack.contains(it) }
                }
            }
            .toList()

        val sorted = when (sortBy) {
            "نوع القاعدة ورقمها" -> filtered.sortedWith(
                compareBy<JudicialRule> { categoryRank(it.category) }
                    .thenBy { it.typeNumber.extractFirstNumber() }
                    .thenBy { it.serialNumber }
            )
            "العدد" -> filtered.sortedWith(compareBy<JudicialRule> { issueRank(it.issue) }.thenBy { it.serialNumber })
            "رقم الصفحة" -> filtered.sortedWith(compareBy<JudicialRule> { it.page.extractFirstNumber() }.thenBy { it.serialNumber })
            "رقم الطعن" -> filtered.sortedWith(compareBy<JudicialRule> { it.appeal.extractFirstNumber() }.thenBy { it.serialNumber })
            "موضوع القاعدة" -> filtered.sortedWith(compareBy<JudicialRule> { it.summary.normalizedForSearch() }.thenBy { it.serialNumber })
            else -> filtered.sortedBy { it.serialNumber }
        }
        if (ascending) sorted else sorted.asReversed()
    }

    val sortedSavedRules = remember(savedRules, savedSortBy, savedAscending) {
        val ordered = when (savedSortBy) {
            "نوع القاعدة ورقمها" -> savedRules.sortedWith(
                compareBy<SavedJudicialRule> { categoryRank(ruleCategory(it.typeNumber)) }
                    .thenBy { it.typeNumber.extractFirstNumber() }
                    .thenBy { it.serial.extractFirstNumber() }
            )
            "العدد" -> savedRules.sortedWith(compareBy<SavedJudicialRule> { issueRank(it.issue) }.thenBy { it.serial.extractFirstNumber() })
            "رقم الصفحة" -> savedRules.sortedWith(compareBy<SavedJudicialRule> { it.page.extractFirstNumber() }.thenBy { it.serial.extractFirstNumber() })
            "رقم الطعن" -> savedRules.sortedWith(compareBy<SavedJudicialRule> { it.appeal.extractFirstNumber() }.thenBy { it.serial.extractFirstNumber() })
            "موضوع القاعدة" -> savedRules.sortedWith(compareBy<SavedJudicialRule> { it.summary.normalizedForSearch() }.thenBy { it.serial.extractFirstNumber() })
            else -> savedRules.sortedBy { it.savedAt }
        }
        if (savedAscending) ordered else ordered.asReversed()
    }

    LaunchedEffect(isCriminalBranch) {
        selectedCategory = "الكل"
        selectedIssue = "الكل"
        altSearchQuery = ""
        altSearchMatches = emptyList()
        altActiveMatchPosition = 0
        showAlternativeSearch = false
    }

    LaunchedEffect(appliedQuery, selectedCategory, selectedIssue, sortBy, ascending, tab) {
        if (tab != savedTabIndex) visibleRuleLimit = rulePageSize
    }

    val visibleRules = remember(filteredRules, visibleRuleLimit) {
        filteredRules.take(visibleRuleLimit.coerceAtMost(filteredRules.size))
    }
    // عرض القواعد كصفحة واحدة متصلة (بدون دفعات) — تعتمد فقط على فرع القسم
    // الحالي (مدني/جزائي) بمعزل تام عن فلاتر البحث/التصنيف/الفرز الخاصة بالتبويب
    // العادي، بنفس مبدأ استقلال شاشة قراءة السنهوري عن أي عناصر تحكم خارجية.
    // القائمة الكاملة تُعرض عبر LazyColumn الذي يحمّل عناصره بشكل كسول تلقائيًا
    // دون أي قفز أو إعادة تحميل يدوي.
    val alternativeRules = remember(rules, isCriminalBranch) {
        rules.filter { rule -> if (isCriminalBranch) rule.category == "جزائية" else rule.category != "جزائية" }
            .sortedBy { it.serialNumber }
    }
    // فهرس أول عنصر لقائمة القواعد داخل LazyColumn: بطاقة الرأس + شريط التبويبات +
    // شريط التقدّم + صف العدّاد + شريط البحث المحلي (إن ظهر).
    val alternativeRulesStartIndex = 4 + if (showAlternativeSearch) 1 else 0

    LaunchedEffect(isAlternativeTab, isCriminalBranch) {
        if (isAlternativeTab) listState.scrollToItem(0)
    }

    LaunchedEffect(listState, tab, visibleRules.size, filteredRules.size) {
        if (!isAlternativeTab && tab != savedTabIndex && visibleRules.size < filteredRules.size) {
            snapshotFlow {
                val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                val totalItems = listState.layoutInfo.totalItemsCount
                totalItems > 0 && lastVisible >= totalItems - 4
            }
                .distinctUntilChanged()
                .filter { it }
                .collect {
                    visibleRuleLimit = (visibleRuleLimit + rulePageSize).coerceAtMost(filteredRules.size)
                }
        }
    }

    fun copyRule(rule: JudicialRule) {
        clipboard.setText(AnnotatedString(rule.buildCopyText(defaultRuleTitle, jrSummaryLabel, jrSubjectLabel, dash)))
        Toast.makeText(context, copyToastText, Toast.LENGTH_SHORT).show()
    }

    // بحث محلي داخل قائمة العرض المتصل (بلا فلترة لقائمة القواعد الفعلية) —
    // مطابق تمامًا لآلية vm.search في شاشة قراءة السنهوري: نبني قائمة فهارس
    // المطابقات، ننتقل مباشرة لأول نتيجة، ونوفّر تنقلاً بين النتائج.
    fun jumpToAlternativeIndex(target: Int) {
        scope.launch {
            runCatching {
                listState.scrollToItem((alternativeRulesStartIndex + target).coerceIn(0, (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)))
            }
        }
    }
    fun performAlternativeSearch(query: String) {
        val q = query.trim()
        altSearchQuery = q
        if (q.isBlank()) {
            altSearchMatches = emptyList()
            altActiveMatchPosition = 0
            return
        }
        val normalized = q.normalizedForSearch()
        val matches = alternativeRules.indices.filter { idx ->
            val rule = alternativeRules[idx]
            val haystack = buildString {
                append(rule.typeNumber).append(' ')
                append(rule.issue).append(' ')
                append(rule.page).append(' ')
                append(rule.appeal).append(' ')
                append(rule.summary).append(' ')
                append(rule.subject)
            }.normalizedForSearch()
            haystack.contains(normalized)
        }
        altSearchMatches = matches
        altActiveMatchPosition = 0
        matches.firstOrNull()?.let { jumpToAlternativeIndex(it) }
    }
    fun nextAlternativeMatch() {
        if (altSearchMatches.isEmpty()) return
        altActiveMatchPosition = (altActiveMatchPosition + 1) % altSearchMatches.size
        jumpToAlternativeIndex(altSearchMatches[altActiveMatchPosition])
    }
    fun previousAlternativeMatch() {
        if (altSearchMatches.isEmpty()) return
        altActiveMatchPosition = (altActiveMatchPosition - 1 + altSearchMatches.size) % altSearchMatches.size
        jumpToAlternativeIndex(altSearchMatches[altActiveMatchPosition])
    }

    fun exportSavedRulesPdf() {
        if (sortedSavedRules.isEmpty()) return
        scope.launch {
            try {
                val sections = sortedSavedRules.map { saved ->
                    saved.typeNumber.ifBlank { defaultRuleTitle } to listOf(
                        pdfSummaryLabelTemplate.format(saved.summary.ifBlank { dash }),
                        pdfSubjectLabelTemplate.format(saved.subject.ifBlank { dash }),
                        pdfIssueLabelTemplate.format(saved.issue.ifBlank { dash }),
                        pdfPageLabelTemplate.format(saved.page.ifBlank { dash }),
                        pdfAppealLabelTemplate.format(saved.appeal.ifBlank { dash }),
                    )
                }
                val file = withContext(Dispatchers.IO) {
                    Exporter.buildPdf(context, exportPdfFileName, exportPdfTitle, sections, officeName, officePhone)
                }
                Exporter.share(context, file, "application/pdf")
            } catch (_: Exception) {
                snackbarHost.showSnackbar(exportPdfErrorToast)
            }
        }
    }

    Scaffold(
        // إبقاء آخر قاعدة وآخر بطاقة فوق أزرار تنقل النظام.
        modifier = Modifier.navigationBarsPadding(),
        snackbarHost = { SnackbarHost(snackbarHost) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.jr_screen_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.jr_back_cd))
                    }
                },
                actions = {
                    // في تبويب «العرض بتنسيق آخر» تظهر أيقونتا البحث والفهرس هنا، بنفس
                    // موضعهما وتنسيقهما في شريط عنوان شاشة قراءة موسوعة السنهوري.
                    // (أُزيلت أيقونتا بحث/فهرس العرض البديل بعد حذف تلك النافذة)
                },
                // الحواف والمقاس الافتراضيان يطابقان رأس صفحة الموسوعة ويمنعان
                // تداخل العنوان مع شريط الحالة أو قصّه.
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        },
    ) { pad ->
        when {
            loading -> {
                Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.Center) {
                    com.josephlawyer.app.core.ui.components.DownloadStatusBlock(
                        title = stringResource(R.string.jr_loading_text),
                        unpackingTitle = stringResource(R.string.download_unpacking),
                        modifier = Modifier.padding(32.dp),
                    )
                }
            }
            error != null -> {
                Box(Modifier.padding(pad).fillMaxSize()) {
                    EmptyState(Icons.Default.Info, stringResource(R.string.jr_load_failed_title), error.orEmpty())
                }
            }
            else -> {
                Box(Modifier.padding(pad).fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 20.dp),
                    verticalArrangement = if (isAlternativeTab) Arrangement.Top else Arrangement.spacedBy(10.dp),
                ) {
                    item { HeaderCard(total = rules.size, displayed = filteredRules.size) }
                    item {
                        ScrollableTabRow(selectedTabIndex = tab, edgePadding = 6.dp) {
                            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text(stringResource(R.string.jr_tab_civil)) }, icon = { Icon(Icons.Default.Search, null, Modifier.size(20.dp)) })
                            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text(stringResource(R.string.jr_tab_criminal)) }, icon = { Icon(Icons.Default.Gavel, null, Modifier.size(20.dp)) })
                            Tab(
                                selected = tab == savedTabIndex,
                                onClick = { tab = savedTabIndex },
                                text = { Text(stringResource(R.string.jr_tab_saved)) },
                                icon = {
                                    if (savedRules.isNotEmpty()) BadgedBox(badge = { Badge { Text(savedRules.size.toString()) } }) { Icon(Icons.Default.Bookmarks, null, Modifier.size(20.dp)) }
                                    else Icon(Icons.Default.Bookmarks, null, Modifier.size(20.dp))
                                },
                            )
                        }
                    }

                    if (tab != savedTabIndex) {
                        if (isAlternativeTab) {
                            item(key = "alternative-progress") {
                                val readProgress by remember {
                                    derivedStateOf {
                                        if (alternativeRules.isEmpty()) 0f
                                        else ((listState.firstVisibleItemIndex - alternativeRulesStartIndex).coerceIn(0, alternativeRules.lastIndex) + 1).toFloat() / alternativeRules.size
                                    }
                                }
                                AlternativeThinProgressBar(progress = readProgress)
                            }
                            item(key = "alternative-count-row") {
                                AlternativeCountRow(
                                    totalLabel = stringResource(R.string.encyclopedia_articles_total, alternativeRules.size),
                                    fontSize = alternativeFontSize,
                                    onFontSizeChange = { alternativeFontSize = it },
                                )
                            }
                            if (showAlternativeSearch) {
                                item(key = "alternative-search") {
                                    val matchPositionTemplate = stringResource(R.string.sanhoury_search_match_position)
                                    AlternativeSearchBar(
                                        query = altSearchQuery,
                                        onSearch = { performAlternativeSearch(it) },
                                        onClose = { showAlternativeSearch = false; performAlternativeSearch("") },
                                        placeholder = stringResource(R.string.jr_search_field_label),
                                        closeCd = stringResource(R.string.sanhoury_search_close_cd),
                                        clearCd = stringResource(R.string.sanhoury_search_clear_cd),
                                        matchCount = altSearchMatches.size,
                                        activePosition = altActiveMatchPosition,
                                        onNext = { nextAlternativeMatch() },
                                        onPrevious = { previousAlternativeMatch() },
                                        matchPositionTemplate = matchPositionTemplate,
                                        noResultsLabel = stringResource(R.string.sanhoury_search_no_results),
                                        previousCd = stringResource(R.string.sanhoury_search_previous_cd),
                                        nextCd = stringResource(R.string.sanhoury_search_next_cd),
                                    )
                                }
                            }
                            if (alternativeRules.isEmpty()) {
                                item {
                                    Box(Modifier.fillMaxWidth().height(320.dp)) {
                                        EmptyState(Icons.Default.Search, stringResource(R.string.jr_empty_results_title), stringResource(R.string.jr_empty_results_subtitle))
                                    }
                                }
                            } else {
                                itemsIndexed(alternativeRules, key = { _, rule -> "judicial-word-${rule.serial}" }) { index, rule ->
                                    val highlighted = altSearchMatches.isNotEmpty() && index == altSearchMatches.getOrNull(altActiveMatchPosition)
                                    val highlightModifier = if (highlighted) {
                                        Modifier.background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f))
                                    } else {
                                        Modifier
                                    }
                                    AlternativeHeadingRow(
                                        text = rule.typeNumber.ifBlank { defaultRuleTitle },
                                        onCopy = { copyRule(rule) },
                                        modifier = highlightModifier,
                                    )
                                    Text(
                                        listOf(rule.issue, rule.page, rule.appeal).filter(String::isNotBlank).joinToString(" • "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.fillMaxWidth().then(highlightModifier).padding(horizontal = 16.dp, vertical = 2.dp),
                                    )
                                    AlternativeBodyParagraph(text = rule.summary.ifBlank { dash }, fontSize = alternativeFontSize, modifier = highlightModifier)
                                    if (rule.subject.isNotBlank()) {
                                        AlternativeBodyParagraph(text = rule.subject, fontSize = alternativeFontSize, modifier = highlightModifier)
                                    }
                                }
                                item(key = "alternative-footer") {
                                    AlternativeEndOfDocumentText(stringResource(R.string.alraaya_word_end_document))
                                }
                            }
                        } else {
                        item {
                            SearchAndFiltersCard(
                                query = queryText,
                                onQueryChange = { queryText = it },
                                onSearch = { appliedQuery = queryText.trim() },
                                onClear = {
                                    queryText = ""
                                    appliedQuery = ""
                                },
                                selectedCategory = selectedCategory,
                                categoryOptions = categoryOptions,
                                onCategorySelected = { selectedCategory = it },
                                selectedIssue = selectedIssue,
                                issueOptions = issueOptions,
                                onIssueSelected = { selectedIssue = it },
                            )
                        }
                        item {
                            SimpleSortControls(
                                sortBy = sortBy,
                                options = sortOptions,
                                ascending = ascending,
                                onSortByChange = { sortBy = it },
                                onToggleAscending = { ascending = !ascending },
                                label = stringResource(R.string.jr_sort_label),
                            )
                        }
                        if (filteredRules.isEmpty()) {
                            item {
                                Box(Modifier.fillMaxWidth().height(320.dp)) {
                                    EmptyState(Icons.Default.Search, stringResource(R.string.jr_empty_results_title), stringResource(R.string.jr_empty_results_subtitle))
                                }
                            }
                        } else {
                            items(visibleRules, key = { it.serial }) { rule ->
                                val isSaved = savedRules.any { it.serial == rule.serial }
                                JudicialRuleCard(
                                    rule = rule,
                                    isSaved = isSaved,
                                    onOpen = { selectedRule = rule },
                                    onCopy = { copyRule(rule) },
                                    onToggleSave = { vm.toggleSaveJudicialRule(rule.toSavedJudicialRule()) },
                                )
                            }
                            if (visibleRules.size < filteredRules.size) {
                                item(key = "rules_load_more_indicator") {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            stringResource(R.string.jr_load_more_progress, visibleRules.size, filteredRules.size),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                        }
                    } else {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(stringResource(R.string.jr_saved_count_title, savedRules.size), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                IconButton(onClick = { exportSavedRulesPdf() }, enabled = savedRules.isNotEmpty()) {
                                    Icon(Icons.Default.PictureAsPdf, contentDescription = stringResource(R.string.jr_export_pdf_cd), tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                        item {
                            SimpleSortControls(
                                sortBy = savedSortBy,
                                options = savedSortOptions,
                                ascending = savedAscending,
                                onSortByChange = { savedSortBy = it },
                                onToggleAscending = { savedAscending = !savedAscending },
                                label = stringResource(R.string.jr_sort_saved_label),
                            )
                        }
                        if (sortedSavedRules.isEmpty()) {
                            item {
                                Box(Modifier.fillMaxWidth().height(320.dp)) {
                                    EmptyState(Icons.Default.Bookmarks, stringResource(R.string.jr_empty_saved_title), stringResource(R.string.jr_empty_saved_subtitle))
                                }
                            }
                        } else {
                            items(sortedSavedRules, key = { it.id }) { saved ->
                                val rule = saved.toJudicialRule()
                                SavedJudicialRuleCard(
                                    rule = saved,
                                    onOpen = { selectedRule = rule },
                                    onCopy = { copyRule(rule) },
                                    onDelete = { deleteTarget = saved },
                                )
                            }
                        }
                    }
                }
                if (isAlternativeTab && alternativeRules.size >= 2) {
                    GenericFastScrollbar(
                        listState = listState,
                        itemCount = alternativeRules.size,
                        itemStartIndex = alternativeRulesStartIndex,
                        labelAt = { i -> alternativeRules.getOrNull(i)?.typeNumber ?: "" },
                        modifier = Modifier.align(Alignment.CenterEnd),
                        onJump = { index -> jumpToAlternativeIndex(index) },
                    )
                }
                }
            }
        }
    }

    if (showAlternativeToc) {
        AlternativeTocSheet(
            items = alternativeRules.mapIndexed { index, rule -> index to rule.typeNumber.ifBlank { defaultRuleTitle } },
            titleText = stringResource(R.string.sanhoury_toc_title),
            emptyText = stringResource(R.string.sanhoury_toc_empty),
            onDismiss = { showAlternativeToc = false },
            onSelect = { index ->
                showAlternativeToc = false
                jumpToAlternativeIndex(index)
            },
        )
    }

    selectedRule?.let { rule ->
        val isSaved = savedRules.any { it.serial == rule.serial }
        JudicialRuleDialog(
            rule = rule,
            isSaved = isSaved,
            onDismiss = { selectedRule = null },
            onCopy = { copyRule(rule) },
            onToggleSave = { vm.toggleSaveJudicialRule(rule.toSavedJudicialRule()) },
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            icon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text(stringResource(R.string.jr_delete_dialog_title)) },
            text = { Text(stringResource(R.string.jr_delete_dialog_message, target.typeNumber.ifBlank { stringResource(R.string.jr_delete_fallback_name) })) },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteSavedJudicialRule(target)
                    deleteTarget = null
                }) { Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }
}
