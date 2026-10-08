package com.josephlawyer.app.library.encyclopedia
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import com.josephlawyer.app.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.josephlawyer.app.core.data.LawyerSettings
import com.josephlawyer.app.online.data.SavedLawArticle
import com.josephlawyer.app.library.encyclopedia.data.LawArticle
import com.josephlawyer.app.library.encyclopedia.data.documentKey
import com.josephlawyer.app.library.encyclopedia.data.lawArticleDisplayLabel
import com.josephlawyer.app.library.encyclopedia.data.shortLawTitle
import com.josephlawyer.app.library.encyclopedia.data.toLawArticle
import com.josephlawyer.app.library.encyclopedia.data.toSavedLawArticle
import com.josephlawyer.app.core.ui.components.EmptyState
import com.josephlawyer.app.library.encyclopedia.LawArticleCard
import com.josephlawyer.app.library.encyclopedia.LawArticleDialog
import com.josephlawyer.app.library.encyclopedia.LawDocumentCard
import com.josephlawyer.app.library.encyclopedia.LawFastScrollbar
import com.josephlawyer.app.library.encyclopedia.LawIndexPicker
import com.josephlawyer.app.library.encyclopedia.LawSearchCard
import com.josephlawyer.app.library.encyclopedia.LawsSummaryCard
import com.josephlawyer.app.library.encyclopedia.SavedLawCard
import com.josephlawyer.app.core.util.Exporter
import com.josephlawyer.app.library.encyclopedia.LawsViewModel
import com.josephlawyer.app.online.OnlineViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.josephlawyer.app.office.components.InputFieldLabel

/**
 * حاوية واجهة خفيفة فقط. الاستيراد والبحث والفهرسة وجلب مواد الوثيقة انتقلت إلى
 * [LawsViewModel] وEncyclopediaRepository، والمكونات المرئية إلى LawsComponents.
 *
 * استخدم [copy] لتخصيص كل التسميات (قوانين / عقود) دون تكرار الشاشة.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LawsScreen(
    vm: OnlineViewModel,
    onBack: () -> Unit,
    assetFileName: String = "Civil_laws.json",
    screenTitle: String = stringResource(R.string.laws_copy_screen_title),
    headerTitle: String = stringResource(R.string.laws_copy_header_title),
    headerSubtitle: String = stringResource(R.string.laws_copy_header_subtitle),
    loadingText: String = stringResource(R.string.laws_copy_loading_text),
    errorTitle: String = stringResource(R.string.laws_copy_error_title),
    openDocumentName: String? = null,
    copy: LawsScreenCopy = LawsScreenCopy.laws().copy(
        screenTitle = screenTitle,
        headerTitle = headerTitle,
        headerSubtitle = headerSubtitle,
        loadingText = loadingText,
        errorTitle = errorTitle,
    ),
) {
    val context = LocalContext.current
    val lawsVm: LawsViewModel = viewModel(key = "laws-$assetFileName")
    val state by lawsVm.state.collectAsStateWithLifecycle()
    val savedArticles by vm.savedLawArticles.collectAsStateWithLifecycle()
    val savedBySerial = remember(savedArticles) { savedArticles.associateBy { it.serial } }
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val snackbarHost = remember { SnackbarHostState() }
    val documentListState = rememberLazyListState()
    val articleListState = rememberLazyListState()
    val officeName by LawyerSettings.getLawyerName(context).collectAsStateWithLifecycle(initialValue = "")
    val officePhone by LawyerSettings.getLawyerPhone(context).collectAsStateWithLifecycle(initialValue = "")

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showDocumentInfo by rememberSaveable { mutableStateOf(false) }
    var amendmentsExpanded by rememberSaveable(state.openedDocument?.documentKey) { mutableStateOf(false) }
    var selectedArticle by remember { mutableStateOf<LawArticle?>(null) }
    var deleteTarget by remember { mutableStateOf<SavedLawArticle?>(null) }
    var noteTarget by remember { mutableStateOf<SavedLawArticle?>(null) }

    LaunchedEffect(assetFileName) { lawsVm.loadSource(assetFileName) }
    LaunchedEffect(assetFileName, openDocumentName, state.loading, state.documents) {
        val target = openDocumentName?.trim().orEmpty()
        if (target.isBlank() || state.loading || state.openedDocument != null) return@LaunchedEffect
        val match = state.documents.firstOrNull { it.name == target }
            ?: state.documents.firstOrNull { it.name.contains(target) }
        if (match != null) lawsVm.openDocument(match)
    }
    LaunchedEffect(state.openedDocument?.documentKey) {
        selectedTab = 0
        if (state.openedDocument != null) articleListState.scrollToItem(0)
    }

    val snackMessage by vm.snackbar.collectAsStateWithLifecycle()
    LaunchedEffect(snackMessage) {
        snackMessage?.let {
            snackbarHost.showSnackbar(it)
            vm.consumeSnackbar()
        }
    }

    BackHandler(enabled = state.openedDocument != null) { lawsVm.closeDocument() }

    val docKey = state.openedDocument?.documentKey
    LaunchedEffect(docKey) {
        // no-op placeholder for resume key
    }
    androidx.compose.runtime.DisposableEffect(docKey) {
        onDispose {
            val key = docKey
            if (key != null) {
                val idx = articleListState.firstVisibleItemIndex
                val off = articleListState.firstVisibleItemScrollOffset
                if (idx > 0 || off > 0) AlternativeViewPositionStore.put("law:$key", AlternativeViewPositionStore.Position(idx, off))
            }
        }
    }


    val currentSaved = remember(savedArticles, state.openedDocument) {
        val doc = state.openedDocument ?: return@remember emptyList()
        val key = doc.documentKey
        // نطابق بمفتاح الوثيقة، ومعه اسم المجموعة/القانون كاحتياط عند اختلاف بادئة التسلسل القديمة.
        savedArticles
            .filter { saved ->
                saved.documentKey() == key ||
                    saved.law == doc.name ||
                    (copy.isContractsMode && saved.serial.startsWith("K") && saved.law == doc.name)
            }
            .sortedByDescending { it.savedAt }
    }
    val (amendmentArticles, originalArticles) = remember(state.articles, state.amendmentArticleSerials) {
        state.articles.partition { it.serial in state.amendmentArticleSerials }
    }
    fun copyArticle(article: LawArticle) {
        clipboard.setText(AnnotatedString(article.copyText()))
        Toast.makeText(context, copy.copyToast, Toast.LENGTH_SHORT).show()
    }

    fun exportSaved() {
        if (currentSaved.isEmpty()) return
        scope.launch {
            runCatching {
                val title = state.openedDocument?.name ?: copy.screenTitle
                val sections = currentSaved.map { saved ->
                    lawArticleDisplayLabel(saved.articleLabel, saved.articleNumber) to listOf(
                        "${copy.exportPathLabel}: ${listOf(saved.book, saved.section, saved.chapter, saved.part, saved.subheading).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { saved.law.ifBlank { "—" } }}",
                        "${copy.exportBodyLabel}: ${saved.body.ifBlank { "—" }}",
                    )
                }
                val file = withContext(Dispatchers.IO) {
                    Exporter.buildPdf(
                        context,
                        copy.exportPdfFileName,
                        "${copy.exportPdfTitlePrefix} — $title",
                        sections,
                        officeName,
                        officePhone,
                    )
                }
                Exporter.share(context, file, "application/pdf")
            }.onFailure { snackbarHost.showSnackbar(copy.pdfError) }
        }
    }

    Scaffold(
        // رفع كامل محتوى الصفحة فوق أزرار/شريط تنقل النظام، بنفس المسافة
        // الآمنة المستخدمة أسفل صفحة الموسوعة الرئيسية.
        modifier = Modifier.navigationBarsPadding(),
        snackbarHost = { SnackbarHost(snackbarHost) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        state.openedDocument?.name?.shortLawTitle() ?: copy.screenTitle,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { if (state.openedDocument != null) lawsVm.closeDocument() else onBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.laws_screen_back_cd))
                    }
                },
                actions = {
                    // نُقل زر معلومات القانون/المجموعة من التبويبات إلى جوار الاسم في الأعلى.
                    if (state.openedDocument != null) {
                        IconButton(onClick = { showDocumentInfo = true }) {
                            Icon(Icons.Default.Info, contentDescription = copy.infoTab, tint = MaterialTheme.colorScheme.onPrimary)
                        }
                    }
                },
                // استخدام المقاس وحواف النظام الافتراضية نفسها لشريط صفحة الموسوعة؛
                // تصفير الحواف كان يضع العنوان تحت شريط الحالة فيظهر مقصوصًا.
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when {
                state.loading && state.documents.isEmpty() -> InitialLawLoading(copy.loadingText, copy.loadingOnceHint)
                state.error != null && state.documents.isEmpty() -> {
                    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            EmptyState(Icons.Default.Info, copy.errorTitle, state.error.orEmpty())
                        }
                        TextButton(onClick = lawsVm::retry) {
                            Icon(Icons.Default.Refresh, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(copy.retryLabel)
                        }
                    }
                }
                state.openedDocument == null -> {
                    LazyColumn(
                        state = documentListState,
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        item {
                            LawsSummaryCard(
                                total = state.totalArticles,
                                lawCount = state.documents.size,
                                title = copy.headerTitle,
                                subtitle = copy.headerSubtitle,
                                unitLabel = copy.unitLabel,
                            )
                        }
                        item {
                            LawSearchCard(
                                initialQuery = state.documentQuery,
                                label = copy.documentSearchLabel,
                                onSearch = lawsVm::searchDocuments,
                            )
                        }
                        if (state.documents.isEmpty()) {
                            item {
                                Box(Modifier.fillMaxWidth().height(320.dp)) {
                                    EmptyState(Icons.Default.Search, copy.emptySearchTitle, copy.emptySearchSubtitle)
                                }
                            }
                        } else {
                            items(state.documents, key = { it.documentKey }) { document ->
                                LawDocumentCard(
                                    document = document,
                                    onOpen = { lawsVm.openDocument(document) },
                                    unitLabel = copy.unitLabel,
                                    metaLine = if (copy.useLawIssueReference) {
                                        null
                                    } else {
                                        document.info.ifBlank { copy.documentFallbackMeta }
                                    },
                                    useContractsIcon = copy.isContractsMode,
                                )
                            }
                        }
                    }
                }
                else -> {
                    Box(Modifier.fillMaxSize()) {
                    com.josephlawyer.app.library.ResumeReadingBanner(
                    positionKey = "law:${state.openedDocument?.documentKey.orEmpty()}",
                    onResume = { pos ->
                        scope.launch {
                            articleListState.scrollToItem(pos.firstVisibleItemIndex, pos.firstVisibleItemOffset)
                        }
                    },
                )
                LazyColumn(
                        state = articleListState,
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        item(key = "document-summary") {
                            LawsSummaryCard(
                                total = state.articleCount,
                                lawCount = 1,
                                title = state.openedDocument?.name.orEmpty(),
                                subtitle = copy.openedDocumentSubtitle,
                                unitLabel = copy.unitLabel,
                            )
                        }
                        item(key = "document-tabs") {
                            TabRow(selectedTabIndex = selectedTab) {
                                Tab(
                                    selected = selectedTab == 0,
                                    onClick = { selectedTab = 0 },
                                    text = { Text(copy.articlesTab) },
                                    icon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(20.dp)) },
                                )
                                Tab(
                                    selected = selectedTab == 1,
                                    onClick = { selectedTab = 1 },
                                    text = { Text(copy.savedTab) },
                                    icon = {
                                        BadgedBox(badge = { if (currentSaved.isNotEmpty()) Badge { Text(currentSaved.size.toString()) } }) {
                                            Icon(Icons.Default.Bookmarks, contentDescription = null, modifier = Modifier.size(20.dp))
                                        }
                                    },
                                )
                            }
                        }
                        if (selectedTab == 0) {
                            item(key = "article-search") {
                                LawSearchCard(
                                    initialQuery = state.articleQuery,
                                    label = copy.articleSearchLabel,
                                    onSearch = { lawsVm.filterArticles(query = it) },
                                )
                            }
                            item(key = "article-index") {
                                val indexOptions = remember(state.indexOptions, copy.indexAllLabel) {
                                    state.indexOptions.map { option ->
                                        if (option.key == "الكل" || option.depth == 0) {
                                            option.copy(title = copy.indexAllLabel)
                                        } else {
                                            option
                                        }
                                    }
                                }
                                LawIndexPicker(
                                    selectedKey = state.selectedIndexKey,
                                    options = indexOptions,
                                    onSelected = { lawsVm.filterArticles(indexKey = it) },
                                    allLabel = copy.indexAllLabel,
                                    buttonPrefix = copy.indexButtonPrefix,
                                    dialogTitle = copy.indexDialogTitle,
                                    dialogSubtitle = copy.indexDialogSubtitle,
                                    searchPlaceholder = copy.indexSearchPlaceholder,
                                    clearSearchCd = copy.indexClearSearchCd,
                                    noMatchLabel = copy.indexNoMatch,
                                )
                            }
                            if (state.articles.isEmpty() && !state.loading) {
                                item {
                                    Box(Modifier.fillMaxWidth().height(300.dp)) {
                                        EmptyState(Icons.Default.Search, copy.emptyArticlesTitle, copy.emptyArticlesSubtitle)
                                    }
                                }
                            } else {
                                items(originalArticles, key = { it.serial }) { article ->
                                    val saved = savedBySerial[article.serial]
                                    LawArticleCard(
                                        article = article,
                                        isSaved = saved != null,
                                        onOpen = { selectedArticle = article },
                                        onCopy = { copyArticle(article) },
                                        onSave = {
                                            vm.toggleSaveLawArticle(
                                                article.toSavedLawArticle(),
                                                savedMessage = copy.savedToast,
                                                removedMessage = copy.unsavedToast,
                                            )
                                        },
                                        onNote = { noteTarget = saved ?: article.toSavedLawArticle() },
                                    )
                                }
                                if (amendmentArticles.isNotEmpty()) {
                                    item(key = "later-amendments-toggle") {
                                        Card(
                                            onClick = { amendmentsExpanded = !amendmentsExpanded },
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Column(Modifier.weight(1f)) {
                                                    Text(copy.laterAmendmentsTitle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                                    Text(
                                                        "${amendmentArticles.size} ${copy.laterAmendmentsCountSuffix} — ${if (amendmentsExpanded) copy.collapseHint else copy.expandHint}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    )
                                                }
                                                Icon(
                                                    if (amendmentsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                                    contentDescription = if (amendmentsExpanded) copy.collapseHint else copy.expandHint,
                                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                )
                                            }
                                        }
                                    }
                                    if (amendmentsExpanded) {
                                        items(amendmentArticles, key = { "amendment-${it.serial}" }) { article ->
                                            val saved = savedBySerial[article.serial]
                                            LawArticleCard(
                                                article = article,
                                                isSaved = saved != null,
                                                onOpen = { selectedArticle = article },
                                                onCopy = { copyArticle(article) },
                                                onSave = {
                                                    vm.toggleSaveLawArticle(
                                                        article.toSavedLawArticle(),
                                                        savedMessage = copy.savedToast,
                                                        removedMessage = copy.unsavedToast,
                                                    )
                                                },
                                                onNote = { noteTarget = saved ?: article.toSavedLawArticle() },
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            item(key = "saved-header") {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("${copy.savedHeaderPrefix} (${currentSaved.size})", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    IconButton(onClick = ::exportSaved, enabled = currentSaved.isNotEmpty()) {
                                        Icon(Icons.Default.PictureAsPdf, contentDescription = stringResource(R.string.laws_screen_export_pdf_cd), tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                            if (currentSaved.isEmpty()) {
                                item {
                                    Box(Modifier.fillMaxWidth().height(300.dp)) {
                                        EmptyState(Icons.Default.Bookmarks, copy.emptySavedTitle, copy.emptySavedSubtitle)
                                    }
                                }
                            } else {
                                items(currentSaved, key = { it.id }) { saved ->
                                    SavedLawCard(
                                        article = saved,
                                        onOpen = { selectedArticle = saved.toLawArticle() },
                                        onCopy = { copyArticle(saved.toLawArticle()) },
                                        onNote = { noteTarget = saved },
                                        onDelete = { deleteTarget = saved },
                                    )
                                }
                            }
                        }
                    }

                    if (selectedTab == 0 && originalArticles.isNotEmpty()) {
                        LawFastScrollbar(
                            listState = articleListState,
                            articles = originalArticles,
                            articleStartIndex = 4,
                            modifier = Modifier.align(Alignment.CenterEnd),
                            onJump = { index -> scope.launch { articleListState.scrollToItem(4 + index) } },
                        )
                    }
                }
                                }
                }
            if (state.loading && state.documents.isNotEmpty()) {
                LinearProgressIndicator(Modifier.fillMaxWidth().align(Alignment.TopCenter))
            }
        }
    }

    if (showDocumentInfo && state.openedDocument != null) {
        val details = state.documentInfo
        val unavailable = copy.infoUnavailable
        val opened = state.openedDocument
        AlertDialog(
            onDismissRequest = { showDocumentInfo = false },
            icon = { Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text(copy.infoDialogTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (copy.isContractsMode) {
                        LawInfoLine(copy.infoNameLabel, opened?.name.orEmpty())
                        LawInfoLine(copy.infoCountLabel, "${opened?.count ?: 0} ${copy.unitLabel}")
                        val source = opened?.info?.ifBlank { null }
                            ?: details?.name?.takeIf { it.isNotBlank() && it != opened?.name }
                            ?: unavailable
                        LawInfoLine(copy.infoSourceLabel, source)
                    } else {
                        LawInfoLine(copy.infoNameLabel, details?.name ?: opened?.name.orEmpty())
                        LawInfoLine(copy.infoNumberLabel, details?.number?.ifBlank { unavailable } ?: unavailable)
                        LawInfoLine(copy.infoYearLabel, details?.year?.ifBlank { unavailable } ?: unavailable)
                        LawInfoLine(copy.infoHijriDateLabel, details?.hijriIssueDate?.ifBlank { unavailable } ?: unavailable)
                        LawInfoLine(copy.infoGregorianDateLabel, details?.gregorianIssueDate?.ifBlank { unavailable } ?: unavailable)
                        LawInfoLine(copy.infoGazetteNumberLabel, details?.gazetteIssueNumber?.ifBlank { unavailable } ?: unavailable)
                        LawInfoLine(copy.infoGazetteYearLabel, details?.gazetteIssueYear?.ifBlank { unavailable } ?: unavailable)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDocumentInfo = false }) { Text(copy.closeLabel) }
            },
        )
    }

    selectedArticle?.let { article ->
        val saved = savedBySerial[article.serial]
        LawArticleDialog(
            article = article,
            isSaved = saved != null,
            onDismiss = { selectedArticle = null },
            onCopy = { copyArticle(article) },
            onSave = {
                vm.toggleSaveLawArticle(
                    article.toSavedLawArticle(),
                    savedMessage = copy.savedToast,
                    removedMessage = copy.unsavedToast,
                )
            },
            onNote = { noteTarget = saved ?: article.toSavedLawArticle() },
            pathSectionTitle = copy.pathSectionTitle,
            bodySectionTitle = copy.bodySectionTitle,
            closeDetailsLabel = copy.closeDetailsLabel,
            savedChipLabel = copy.savedChipLabel,
            saveChipLabel = copy.saveChipLabel,
            noteChipLabel = copy.noteChipLabel,
            copyChipLabel = copy.copyChipLabel,
            showPathSection = true,
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            icon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text(copy.deleteSavedTitle) },
            text = { Text(stringResource(R.string.laws_screen_delete_article_confirm, target.articleLabel)) },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteSavedLawArticle(target, removedMessage = copy.deletedSavedToast)
                    deleteTarget = null
                }) {
                    Text(copy.deleteConfirm, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text(copy.cancelLabel) } },
        )
    }

    noteTarget?.let { target ->
        val draftKey = if (target.id > 0) target.id else target.serial.hashCode().toLong()
        var note by remember(draftKey) { mutableStateOf(vm.lawArticleNoteDrafts[draftKey] ?: target.note) }
        // خلفية النافذة من ثيم التطبيق (بلا أبيض قسري) لتتسق مع الوضع الداكن
        AlertDialog(
            onDismissRequest = { vm.lawArticleNoteDrafts[draftKey] = note; noteTarget = null },
            icon = { Icon(Icons.Default.Edit, contentDescription = null) },
            title = { Text(copy.noteDialogTitle) },
            text = {
                Column {
                    Text(target.articleLabel, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it; vm.lawArticleNoteDrafts[draftKey] = it },
                        label = { com.josephlawyer.app.office.components.InputFieldLabel(copy.noteFieldLabel) },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.updateSavedLawArticleNote(target, note.trim(), savedMessage = copy.noteSavedToast)
                    vm.lawArticleNoteDrafts.remove(draftKey)
                    noteTarget = null
                }) { Text(copy.saveLabel) }
            },
            dismissButton = { TextButton(onClick = { noteTarget = null }) { Text(copy.cancelLabel) } },
        )
    }
}

@Composable
private fun LawInfoLine(label: String, value: String) {
    Column {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(3.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun InitialLawLoading(text: String, hint: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        com.josephlawyer.app.core.ui.components.DownloadStatusBlock(
            title = text,
            hint = hint,
            unpackingTitle = stringResource(R.string.download_unpacking),
            modifier = Modifier.padding(32.dp),
        )
    }
}
