package com.josephlawyer.app.library.alraaya

import com.josephlawyer.app.library.encyclopedia.AlternativeViewPositionStore

import android.widget.Toast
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TextSnippet
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import com.josephlawyer.app.library.alraaya.data.formatAlraayaLawName
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.lifecycle.viewmodel.compose.viewModel
import com.josephlawyer.app.R
import com.josephlawyer.app.core.data.LawyerSettings
import com.josephlawyer.app.library.alraaya.data.AlraayaArticle
import com.josephlawyer.app.library.alraaya.data.AlraayaCategory
import com.josephlawyer.app.library.alraaya.data.SavedAlraayaArticle
import com.josephlawyer.app.core.ui.components.EmptyState
import com.josephlawyer.app.library.encyclopedia.GenericFastScrollbar
import com.josephlawyer.app.library.encyclopedia.LawSearchCard
import com.josephlawyer.app.core.util.Exporter
import com.josephlawyer.app.library.alraaya.AlraayaViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.josephlawyer.app.office.components.InputFieldLabel
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

// ═══════════════════════════════════════════════════════════════
// شاشة مواد القانون — route مستقل (بدون شريط سفلي)
// ═══════════════════════════════════════════════════════════════
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlraayaLawDetailScreen(category: String, lawIndex: Int, onBack: () -> Unit, lawNameOverride: String? = null) {
    // نفس إصلاح صفحة الأقسام: مفتاح فريد بالقسم ورقم القانون معًا، لأن هذه الشاشة
    // تُستخدم لعرض أي قانون في أي قسم عبر مسار واحد "alraaya/{category}/{lawIndex}".
    // دون هذا المفتاح، قد تُعاد نفس نسخة نموذج العرض (بمادتها ومقالاتها المحمّلة
    // مسبقًا لقانون مختلف) عند التنقل بين قانونين مختلفين، فيظهر محتوى القانون
    // الخطأ (كما في حالة فتح «قانون الإثبات» عند محاولة فتح قانون جنائي).
    val vm: AlraayaViewModel = viewModel(key = "alraaya-law-$category-$lawIndex-${lawNameOverride.orEmpty()}")
    val state by vm.state.collectAsStateWithLifecycle()
    val catEnum = AlraayaCategory.entries.find { it.name == category }
    val isJudicialRules = catEnum == AlraayaCategory.JUDICIAL_RULES
    val laws = remember(state.allLaws, category) { vm.lawsByCategory(category) }
    val lawSummary = remember(laws, lawIndex, lawNameOverride) {
        val override = lawNameOverride?.trim().orEmpty()
        if (override.isNotBlank()) {
            laws.firstOrNull { it.lawName == override } ?: laws.firstOrNull { it.lawName.contains(override) }
        } else {
            laws.getOrNull(lawIndex)
        }
    }
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val snackbarHost = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val articleListState = rememberLazyListState()
    val resumeKey = remember(lawNameOverride, lawIndex, category) { "alraaya:$category:${lawNameOverride.orEmpty()}:$lawIndex" }
    androidx.compose.runtime.DisposableEffect(resumeKey) {
        onDispose {
            val index = articleListState.firstVisibleItemIndex
            val offset = articleListState.firstVisibleItemScrollOffset
            if (index > 0 || offset > 0) AlternativeViewPositionStore.put(resumeKey, AlternativeViewPositionStore.Position(index, offset))
        }
    }
    var selectedArticle by remember { mutableStateOf<AlraayaArticle?>(null) }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var deleteTarget by remember { mutableStateOf<SavedAlraayaArticle?>(null) }
    var noteTarget by remember { mutableStateOf<SavedAlraayaArticle?>(null) }
    val officeName by LawyerSettings.getLawyerName(context).collectAsStateWithLifecycle(initialValue = "")
    val officePhone by LawyerSettings.getLawyerPhone(context).collectAsStateWithLifecycle(initialValue = "")

    // استيراد الملفات وتحميل مواد القانون من Room
    LaunchedEffect(category, lawSummary?.lawName) {
        catEnum?.let { vm.ensureCategoryLoaded(it) }
        lawSummary?.let { vm.openLaw(it.lawName) }
    }

    val lawName = lawSummary?.lawName ?: state.currentLawName
    val savedTabIndex = 1
    val savedForLaw = remember(state.savedArticles, lawName) { vm.savedForLaw(lawName) }
    val snackMsg by vm.snackbar.collectAsStateWithLifecycle()
    LaunchedEffect(snackMsg) { snackMsg?.let { snackbarHost.showSnackbar(it); vm.consumeSnackbar() } }

    LaunchedEffect(selectedTab) {
        articleListState.scrollToItem(0)
    }

    if (lawName.isBlank() && state.loading) { Box(Modifier.fillMaxSize()) { AlraayaInitialLoading(firstTime = state.firstTimeImport, isJudicialRules = isJudicialRules) }; return }

    fun exportSaved() {
        if (savedForLaw.isEmpty()) return
        scope.launch {
            runCatching {
                val sections = savedForLaw.map { saved ->
                    (if (isJudicialRules) saved.article.articleNumber else "مادة ${saved.article.articleNumber}") to buildList {
                        add("النص: ${saved.article.articleText.ifBlank { "—" }}")
                        saved.article.sections.forEach { (name, body) -> add("$name: $body") }
                        if (saved.note.isNotBlank()) add("ملاحظة: ${saved.note}")
                    }
                }
                val fileName = if (isJudicialRules) "القواعد_القضائية_المحفوظة.pdf" else "مواد_محفوظة_موسوعة_الراية.pdf"
                val documentTitle = if (isJudicialRules) "القواعد القضائية المحفوظة — $lawName" else "المواد المحفوظة — $lawName"
                val file = withContext(Dispatchers.IO) { Exporter.buildPdf(context, fileName, documentTitle, sections, officeName, officePhone) }
                Exporter.share(context, file, "application/pdf")
            }.onFailure { snackbarHost.showSnackbar(context.getString(R.string.alraaya_pdf_error)) }
        }
    }

    val displayLawName = remember(lawName) { formatAlraayaLawName(lawName) }

    Scaffold(
        modifier = Modifier.navigationBarsPadding(), snackbarHost = { SnackbarHost(snackbarHost) }, contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text(displayLawName, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleLarge) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.alraaya_back_cd)) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.primary, titleContentColor = MaterialTheme.colorScheme.onPrimary, navigationIconContentColor = MaterialTheme.colorScheme.onPrimary),
            )
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
        com.josephlawyer.app.library.ResumeReadingBanner(
                positionKey = resumeKey,
                onResume = { pos ->
                    scope.launch {
                        runCatching { articleListState.scrollToItem(pos.firstVisibleItemIndex, pos.firstVisibleItemOffset) }
                    }
                },
            )
            LazyColumn(
            state = articleListState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Surface(shadowElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(44.dp).background(MaterialTheme.colorScheme.tertiaryContainer, RoundedCornerShape(13.dp)), contentAlignment = Alignment.Center) {
                            Icon(if (isJudicialRules) Icons.Default.AccountBalance else Icons.Default.LibraryBooks, null, tint = MaterialTheme.colorScheme.tertiary)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(displayLawName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                stringResource(if (isJudicialRules) R.string.alraaya_judicial_detail_header_subtitle else R.string.alraaya_detail_header_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(stringResource(R.string.alraaya_volume_number), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            Text(
                                stringResource(if (isJudicialRules) R.string.alraaya_judicial_card_count else R.string.alraaya_article_count, state.currentArticleCount),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            item {
                TabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text(stringResource(if (isJudicialRules) R.string.alraaya_judicial_tab_cards else R.string.alraaya_tab_articles)) },
                        icon = { Icon(Icons.Default.Search, null, Modifier.size(20.dp)) },
                    )
                    Tab(
                        selected = selectedTab == savedTabIndex,
                        onClick = { selectedTab = savedTabIndex },
                        text = { Text(stringResource(R.string.alraaya_tab_saved)) },
                        icon = { BadgedBox(badge = { if (savedForLaw.isNotEmpty()) Badge { Text(savedForLaw.size.toString()) } }) { Icon(Icons.Default.Bookmarks, null, Modifier.size(20.dp)) } },
                    )
                }
            }
            if (selectedTab == 0) {
                item {
                    LawSearchCard(
                        initialQuery = state.searchQuery,
                        label = stringResource(if (isJudicialRules) R.string.alraaya_judicial_search_label else R.string.alraaya_search_articles_label),
                        onSearch = vm::search,
                    )
                }
                if (state.filteredArticles.isEmpty()) { item { Box(Modifier.fillMaxWidth().height(300.dp)) { EmptyState(Icons.Default.Search, stringResource(R.string.alraaya_empty_results_title), stringResource(R.string.alraaya_empty_results_subtitle)) } } }
                else { items(state.filteredArticles, key = { it.id }) { lite ->
                    val isSaved = vm.isSavedNumber(lite.articleNumber, lawName)
                    // نص المادة في القائمة بلا بادئة «المادة رقم» (تظهر بأسفل البطاقة)
                    val preview = com.josephlawyer.app.library.alraaya.data.AlraayaRepository.stripArticleNumberPrefix(lite.articleText)
                    // فتح التفاصيل: نجلب المادة الكاملة (مع أقسامها) عند الطلب فقط
                    val openDetail: () -> Unit = { scope.launch { selectedArticle = vm.fullArticle(lite.id) } }
                    Card(onClick = openDetail, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), shape = RoundedCornerShape(18.dp), elevation = CardDefaults.cardElevation(2.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(lawName, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                IconButton(onClick = { vm.toggleSaveLite(lite, lawName, isJudicialRules) }) { Icon(if (isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder, stringResource(R.string.alraaya_save_cd), tint = MaterialTheme.colorScheme.primary) }
                                IconButton(
                                    onClick = {
                                        val heading = if (isJudicialRules) lite.articleNumber else "مادة ${lite.articleNumber}"
                                        clipboard.setText(AnnotatedString("$heading\n$preview"))
                                        Toast.makeText(context, context.getString(R.string.alraaya_copy_text_toast), Toast.LENGTH_SHORT).show()
                                    },
                                ) { Icon(Icons.Default.ContentCopy, stringResource(R.string.alraaya_copy_cd)) }
                            }
                            // عنوان البطاقة القضائية هو نص فقرة Word ذات النمط «13عنوان4».
                            if (isJudicialRules) {
                                Text(
                                    lite.articleNumber,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(Modifier.height(8.dp))
                            }
                            Text(
                                preview.ifBlank { "—" }.take(200) + if (preview.length > 200) "…" else "",
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 5,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AssistChip(
                                    onClick = openDetail,
                                    label = {
                                        Text(
                                            if (isJudicialRules) lite.articleNumber else stringResource(R.string.alraaya_article_label, lite.articleNumber),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    leadingIcon = { Icon(Icons.Default.TextSnippet, null, Modifier.size(16.dp)) },
                                )
                                // أسماء الشروح المتوفّرة فعليًا (المذكرة/الأحكام/الشرح/الفقه) — من حقل خفيف بلا تحميل نصوص
                                val sectionLabel = lite.sectionNames.split('|').filter { it.isNotBlank() }.joinToString(" • ")
                                if (sectionLabel.isNotBlank()) { Spacer(Modifier.width(8.dp)); Text(sectionLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)) }
                            }
                        }
                    }
                } }
            } else {
                item {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(if (isJudicialRules) R.string.alraaya_judicial_saved_header else R.string.alraaya_saved_header, savedForLaw.size),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = ::exportSaved, enabled = savedForLaw.isNotEmpty()) { Icon(Icons.Default.PictureAsPdf, stringResource(R.string.alraaya_export_pdf_cd), tint = MaterialTheme.colorScheme.error) }
                    }
                }
                if (savedForLaw.isEmpty()) {
                    item {
                        Box(Modifier.fillMaxWidth().height(300.dp)) {
                            EmptyState(
                                Icons.Default.Bookmarks,
                                stringResource(R.string.alraaya_empty_saved_title),
                                stringResource(if (isJudicialRules) R.string.alraaya_judicial_empty_saved_subtitle else R.string.alraaya_empty_saved_subtitle),
                            )
                        }
                    }
                }
                else {
                    items(savedForLaw, key = { it.key }) { saved ->
                        Card(onClick = { selectedArticle = saved.article }, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), shape = RoundedCornerShape(18.dp), elevation = CardDefaults.cardElevation(2.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Bookmark, null, tint = MaterialTheme.colorScheme.secondary)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        if (isJudicialRules) saved.article.articleNumber else stringResource(R.string.alraaya_article_label, saved.article.articleNumber),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(onClick = { noteTarget = saved }) { Icon(Icons.Default.Edit, stringResource(R.string.alraaya_note_cd)) }
                                    IconButton(
                                        onClick = {
                                            val heading = if (isJudicialRules) saved.article.articleNumber else "مادة ${saved.article.articleNumber}"
                                            clipboard.setText(AnnotatedString("$heading\n${saved.article.articleText}"))
                                            Toast.makeText(context, context.getString(R.string.alraaya_copy_text_toast), Toast.LENGTH_SHORT).show()
                                        },
                                    ) { Icon(Icons.Default.ContentCopy, stringResource(R.string.alraaya_copy_cd)) }
                                    TextButton(onClick = { deleteTarget = saved }) { Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error) }
                                }
                                if (saved.note.isNotBlank()) Text(stringResource(R.string.alraaya_note_value, saved.note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
                                Spacer(Modifier.height(7.dp))
                                Text(saved.article.articleText.ifBlank { "—" }.take(200) + if (saved.article.articleText.length > 200) "…" else "", style = MaterialTheme.typography.bodyMedium, maxLines = 4, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
        if (selectedTab == 0 && state.filteredArticles.size >= 2) {
            GenericFastScrollbar(listState = articleListState, itemCount = state.filteredArticles.size, itemStartIndex = 3, labelAt = { i -> state.filteredArticles.getOrNull(i)?.articleNumber ?: "" }, modifier = Modifier.align(Alignment.CenterEnd), onJump = { index -> scope.launch { articleListState.scrollToItem(3 + index) } })
        }
        }
    }

    selectedArticle?.let { article ->
        AlraayaArticleDetailDialog(
            article = article,
            isSaved = vm.isSaved(article, lawName),
            isJudicialRule = isJudicialRules,
            onDismiss = { selectedArticle = null },
            onSave = { vm.toggleSave(article, lawName, isJudicialRules) },
            onCopy = {
                clipboard.setText(
                    AnnotatedString(
                        buildString {
                            appendLine(if (isJudicialRules) article.articleNumber else "مادة ${article.articleNumber}")
                            appendLine(article.articleText)
                            article.sections.forEach { (n, b) -> appendLine("\n--- $n ---\n$b") }
                        },
                    ),
                )
                Toast.makeText(
                    context,
                    context.getString(if (isJudicialRules) R.string.alraaya_judicial_copy_rule_toast else R.string.alraaya_copy_article_toast),
                    Toast.LENGTH_SHORT,
                ).show()
            },
        )
    }
    deleteTarget?.let { t ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            icon = { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) },
            title = { Text(stringResource(if (isJudicialRules) R.string.alraaya_judicial_delete_saved_title else R.string.alraaya_delete_saved_title)) },
            text = { Text(stringResource(if (isJudicialRules) R.string.alraaya_judicial_delete_saved_message else R.string.alraaya_delete_saved_message, t.article.articleNumber)) },
            confirmButton = { TextButton(onClick = { vm.deleteSaved(t, isJudicialRules); deleteTarget = null }) { Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text(stringResource(R.string.common_cancel)) } },
        )
    }
    noteTarget?.let { t ->
        var note by remember(t.key) { mutableStateOf(vm.noteDrafts[t.key] ?: t.note) }
        AlertDialog(
            onDismissRequest = { vm.noteDrafts[t.key] = note; noteTarget = null },
            icon = { Icon(Icons.Default.Edit, null) },
            title = { Text(stringResource(R.string.alraaya_note_dialog_title)) },
            text = {
                Column {
                    Text(if (isJudicialRules) t.article.articleNumber else stringResource(R.string.alraaya_article_label, t.article.articleNumber), fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = note, onValueChange = { note = it; vm.noteDrafts[t.key] = it }, label = { com.josephlawyer.app.office.components.InputFieldLabel(stringResource(R.string.alraaya_note_field_label)) }, minLines = 3, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = { TextButton(onClick = { vm.updateNote(t, note.trim()); vm.noteDrafts.remove(t.key); noteTarget = null }) { Text(stringResource(R.string.common_save)) } },
            dismissButton = { TextButton(onClick = { noteTarget = null }) { Text(stringResource(R.string.common_cancel)) } },
        )
    }
}

// ═══════════════════════════════════════════════════════════════
// النافذة المنبثقة
// ═══════════════════════════════════════════════════════════════
/**
 * شاشة تحميل موسوعة الراية. عند أول تجهيز فقط يظهر تلميح «يتم التجهيز مرة واحدة»
 * (مطابقةً لسلوك القوانين في تبويب الموسوعة)؛ وبعد التجهيز يصبح التصفّح سريعًا.
 */
@Composable
internal fun AlraayaInitialLoading(firstTime: Boolean, isJudicialRules: Boolean = false) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        com.josephlawyer.app.core.ui.components.DownloadStatusBlock(
            title = when {
                !firstTime -> stringResource(R.string.alraaya_loading_general)
                isJudicialRules -> stringResource(R.string.alraaya_loading_prepare_judicial)
                else -> stringResource(R.string.alraaya_loading_prepare)
            },
            hint = if (firstTime) stringResource(R.string.alraaya_loading_once_hint) else null,
            unpackingTitle = stringResource(R.string.download_unpacking),
            modifier = Modifier.padding(32.dp),
        )
    }
}
