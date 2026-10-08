/**
 * NoticesDirectoryScreen - دليل البلاغات الواردة (نقابة المحامين اليمنيين)
 *
 * يبحث في دليل البلاغات الواردة باللقب أو الاسم ويعرض النتائج بواجهة عربية أصلية:
 * رقم البلاغ، رقم القرار، الاسم، التاريخ، وقرار اللجنة.
 * عند الضغط على أي بلاغ تُفتح ورقة سفلية بكامل بياناته مع أزرار الحفظ/النسخ/التصدير.
 */
package com.josephlawyer.app.online.notices
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AssignmentLate
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.josephlawyer.app.R
import com.josephlawyer.app.core.data.LawyerSettings
import com.josephlawyer.app.online.data.SavedNotice
import com.josephlawyer.app.online.data.NetState
import com.josephlawyer.app.online.data.NoticeRecord
import com.josephlawyer.app.online.data.OnlineRepository
import com.josephlawyer.app.core.ui.components.EmptyState
import com.josephlawyer.app.online.SearchHistoryRow
import com.josephlawyer.app.office.components.SimpleSortControls
import com.josephlawyer.app.core.util.Exporter
import com.josephlawyer.app.core.util.FileManager
import com.josephlawyer.app.online.OnlineExporter
import com.josephlawyer.app.core.util.formatDate
import com.josephlawyer.app.online.OnlineViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.josephlawyer.app.online.lawyers.ErrorBox
import com.josephlawyer.app.online.lawyers.LoadingBox
import com.josephlawyer.app.online.lawyers.openUrl
import com.josephlawyer.app.online.lawyers.DetailLine
import com.josephlawyer.app.online.lawyers.DetailSection
import com.josephlawyer.app.office.components.InputFieldLabel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoticesDirectoryScreen(vm: OnlineViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val clipboard = LocalClipboardManager.current
    val query by vm.noticeQuery.collectAsStateWithLifecycle()
    val state by vm.notices.collectAsStateWithLifecycle()
    val selected by vm.selectedNotice.collectAsStateWithLifecycle()
    val history by vm.noticeHistory.collectAsStateWithLifecycle()
    val saved by vm.savedNotices.collectAsStateWithLifecycle()
    val loadingMoreNotices by vm.loadingMoreNotices.collectAsStateWithLifecycle()

    val officeName by LawyerSettings.getLawyerName(context).collectAsStateWithLifecycle(initialValue = "")
    val officePhone by LawyerSettings.getLawyerPhone(context).collectAsStateWithLifecycle(initialValue = "")

    val snackbarHost = remember { SnackbarHostState() }
    val snackMsg by vm.snackbar.collectAsStateWithLifecycle()
    LaunchedEffect(snackMsg) {
        snackMsg?.let {
            snackbarHost.showSnackbar(it)
            vm.consumeSnackbar()
        }
    }

    var tab by rememberSaveable { mutableIntStateOf(0) }
    var exporting by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<SavedNotice?>(null) }
    var noteTarget by remember { mutableStateOf<SavedNotice?>(null) }
    var savedSortBy by rememberSaveable { mutableStateOf("تاريخ الحفظ") }
    var savedSortAscending by rememberSaveable { mutableStateOf(false) }
    val savedSortOptions = listOf("تاريخ الحفظ", "الاسم", "رقم البلاغ", "التاريخ", "القرار")
    val sortedSaved = remember(saved, savedSortBy, savedSortAscending) {
        val ordered = when (savedSortBy) {
            "الاسم" -> saved.sortedBy { it.name }
            "رقم البلاغ" -> saved.sortedBy { it.reportNo }
            "التاريخ" -> saved.sortedBy { it.date }
            "القرار" -> saved.sortedBy { it.decision }
            else -> saved.sortedBy { it.savedAt }
        }
        if (savedSortAscending) ordered else ordered.asReversed()
    }

    fun exportNotice(n: NoticeRecord) {
        if (exporting) return
        exporting = true
        scope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    OnlineExporter.buildNoticePdf(context, n, "", officeName, officePhone)
                }
                Exporter.share(context, file, "application/pdf")
            } catch (e: Exception) {
                snackbarHost.showSnackbar(context.getString(R.string.directory_export_error, e.message ?: context.getString(R.string.directory_unexpected_error)))
            } finally {
                exporting = false
            }
        }
    }

    fun exportSavedNotice(sn: SavedNotice) {
        if (exporting) return
        exporting = true
        scope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    OnlineExporter.buildSavedNoticePdf(context, sn, officeName, officePhone)
                }
                Exporter.share(context, file, "application/pdf")
            } catch (e: Exception) {
                snackbarHost.showSnackbar(context.getString(R.string.directory_export_error, e.message ?: context.getString(R.string.directory_unexpected_error)))
            } finally {
                exporting = false
            }
        }
    }

    /** تصدير قائمة البلاغات المحفوظة كاملة إلى ملف PDF واحد */
    fun exportAllSavedNotices() {
        if (exporting || saved.isEmpty()) return
        exporting = true
        scope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    OnlineExporter.buildSavedNoticesListPdf(context, sortedSaved, officeName, officePhone)
                }
                Exporter.share(context, file, "application/pdf")
            } catch (e: Exception) {
                snackbarHost.showSnackbar(context.getString(R.string.directory_export_error, e.message ?: context.getString(R.string.directory_unexpected_error)))
            } finally {
                exporting = false
            }
        }
    }

    Scaffold(
        modifier = Modifier.navigationBarsPadding(),
        snackbarHost = { SnackbarHost(snackbarHost) },
        // insets الجزء العلوي والسفلي مطبّقة أصلًا من Scaffold الرئيسي في MainActivity،
        // لذا نُصفّر insets هذا الـ Scaffold لتجنّب ازدواج الحشوة (مسافة زائدة أعلى الشريط وأسفل الشاشة)
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.notices_screen_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.directory_back_cd))
                    }
                },
                actions = {
                    IconButton(onClick = {
                        openUrl(context, OnlineRepository.NOTICES_URL)
                    }) {
                        Icon(Icons.Default.OpenInNew, contentDescription = stringResource(R.string.directory_open_site_cd))
                    }
                },
                // استخدام حواف النظام والمقاس الافتراضيين لرأس صفحة أونلاين.
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {

            TabRow(selectedTabIndex = tab) {
                Tab(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    text = { Text(stringResource(R.string.directory_tab_search)) },
                    icon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(20.dp)) },
                )
                Tab(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    text = { Text(stringResource(R.string.directory_tab_saved)) },
                    icon = {
                        if (saved.isNotEmpty()) {
                            BadgedBox(badge = { Badge { Text(saved.size.toString()) } }) {
                                Icon(Icons.Default.Bookmarks, contentDescription = null, modifier = Modifier.size(20.dp))
                            }
                        } else {
                            Icon(Icons.Default.Bookmarks, contentDescription = null, modifier = Modifier.size(20.dp))
                        }
                    },
                )
            }

            if (tab == 1) {
                if (saved.isEmpty()) {
                    EmptyState(
                        Icons.Default.Bookmarks,
                        stringResource(R.string.notices_empty_saved_title),
                        stringResource(R.string.notices_empty_saved_subtitle),
                    )
                } else {
                    // زر تصدير القائمة المحفوظة كاملة بصيغة PDF
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            stringResource(R.string.directory_saved_count, saved.size),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = { exportAllSavedNotices() },
                            enabled = !exporting,
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                            ),
                            modifier = Modifier.size(44.dp),
                        ) {
                            Icon(
                                Icons.Default.PictureAsPdf,
                                contentDescription = stringResource(R.string.directory_export_list_pdf_cd),
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    SimpleSortControls(
                        sortBy = savedSortBy,
                        options = savedSortOptions,
                        ascending = savedSortAscending,
                        onSortByChange = { savedSortBy = it },
                        onToggleAscending = { savedSortAscending = !savedSortAscending },
                    )
                    LazyColumn(
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(sortedSaved, key = { it.id }) { sn ->
                            SavedNoticeCard(
                                item = sn,
                                onClick = { vm.selectSavedNotice(sn) },
                                onCopy = {
                                    clipboard.setText(AnnotatedString(OnlineExporter.savedNoticeClipboardText(sn)))
                                    Toast.makeText(context, context.getString(R.string.notices_copy_toast), Toast.LENGTH_SHORT).show()
                                },
                                onExport = { exportSavedNotice(sn) },
                                onNote = { noteTarget = sn },
                                onDelete = { deleteTarget = sn },
                            )
                        }
                    }
                }
            } else {
                // حقل البحث وزره في صف واحد لتوفير المساحة الرأسية لنتائج البحث
                Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = vm::setNoticeQuery,
                            modifier = Modifier.weight(1f),
                            label = { com.josephlawyer.app.office.components.InputFieldLabel(stringResource(R.string.notices_search_label)) },
                            placeholder = { Text(stringResource(R.string.notices_search_placeholder)) },
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Default.PersonSearch, contentDescription = null) },
                            trailingIcon = {
                                if (query.isNotEmpty()) {
                                    IconButton(onClick = { vm.clearNotices() }) {
                                        Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.notices_clear_cd))
                                    }
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = {
                                keyboard?.hide()
                                vm.searchNotices()
                            }),
                        )
                        Spacer(Modifier.width(8.dp))
                        IconButton(
                            onClick = {
                                keyboard?.hide()
                                vm.searchNotices()
                            },
                            enabled = state !is NetState.Loading,
                            modifier = Modifier
                                .size(52.dp)
                                .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp)),
                        ) {
                            Icon(
                                Icons.Default.Search,
                                contentDescription = stringResource(R.string.notices_search_button),
                                tint = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                    }
                }

                SearchHistoryRow(
                    history = history,
                    onSelect = {
                        keyboard?.hide()
                        vm.searchNoticesWith(it)
                    },
                    onRemove = { vm.removeNoticeHistory(it) },
                    onClearAll = { vm.clearNoticeHistory() },
                )

                when (val s = state) {
                    is NetState.Idle -> EmptyState(
                        Icons.Default.Balance,
                        stringResource(R.string.notices_screen_title),
                        stringResource(R.string.notices_intro_subtitle),
                    )

                    is NetState.Loading -> LoadingBox(stringResource(R.string.notices_loading_search))

                    is NetState.Error -> ErrorBox(s.message) { vm.searchNotices() }

                    is NetState.Success -> {
                        val page = s.data
                        if (page.records.isEmpty()) {
                            EmptyState(
                                Icons.Default.PersonSearch,
                                stringResource(R.string.notices_empty_results_title),
                                stringResource(R.string.notices_empty_results_subtitle),
                            )
                        } else {
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        stringResource(R.string.notices_displayed_count, page.records.size),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Spacer(Modifier.weight(1f))
                                    if (page.totalCount > 0) {
                                        Text(
                                            stringResource(R.string.notices_total_count, page.totalCount),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.secondary,
                                        )
                                    }
                                }

                                LazyColumn(
                                    modifier = Modifier.weight(1f),
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    items(page.records) { notice ->
                                        NoticeCard(
                                            notice = notice,
                                            isSaved = saved.any {
                                                it.reportNo == notice.reportNo && it.decisionNo == notice.decisionNo && it.name == notice.name
                                            },
                                            onClick = { vm.selectNotice(notice) },
                                            onToggleSave = { vm.toggleSaveNotice(notice) },
                                        )
                                    }
                                    if (page.hasMore) {
                                        item {
                                            OutlinedButton(
                                                onClick = { vm.loadMoreNotices() },
                                                enabled = !loadingMoreNotices,
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = RoundedCornerShape(14.dp),
                                            ) {
                                                if (loadingMoreNotices) {
                                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                                    Spacer(Modifier.width(8.dp))
                                                    Text(stringResource(R.string.notices_loading_more))
                                                } else {
                                                    Text(stringResource(R.string.notices_load_more, page.records.size, page.totalCount))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val notice = selected
    if (notice != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { vm.selectNotice(null) },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
        ) {
            NoticeDetailSheet(
                notice = notice,
                isSaved = saved.any {
                    it.reportNo == notice.reportNo && it.decisionNo == notice.decisionNo && it.name == notice.name
                },
                exporting = exporting,
                onToggleSave = { vm.toggleSaveNotice(notice) },
                onCopy = {
                    clipboard.setText(AnnotatedString(OnlineExporter.noticeClipboardText(notice)))
                    Toast.makeText(context, context.getString(R.string.notices_copy_toast), Toast.LENGTH_SHORT).show()
                },
                onExport = { exportNotice(notice) },
            )
        }
    }

    deleteTarget?.let { target ->
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surface,
            onDismissRequest = { deleteTarget = null },
            icon = { Icon(Icons.Default.Delete, contentDescription = null) },
            title = { Text(stringResource(R.string.directory_delete_saved_title)) },
            text = { Text(stringResource(R.string.notices_delete_saved_message, target.name)) },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteSavedNotice(target)
                    deleteTarget = null
                }) { Text(stringResource(R.string.common_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }

    noteTarget?.let { target ->
        // الاحتفاظ بمسودة الملاحظة في الـ ViewModel: إن أُغلقت النافذة بالخطأ قبل
        // الحفظ تبقى الكتابة محفوظة وتظهر مجددًا عند إعادة الفتح. تُمسح بعد الحفظ فقط.
        var noteText by remember(target.id) {
            mutableStateOf(vm.noticeNoteDrafts[target.id] ?: target.note)
        }
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surface,
            onDismissRequest = {
                vm.noticeNoteDrafts[target.id] = noteText
                noteTarget = null
            },
            title = { Text(stringResource(R.string.notices_note_dialog_title)) },
            text = {
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it; vm.noticeNoteDrafts[target.id] = it },
                    label = { com.josephlawyer.app.office.components.InputFieldLabel(stringResource(R.string.directory_note_field_label)) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.updateSavedNoticeNote(target, noteText)
                    vm.noticeNoteDrafts.remove(target.id)
                    noteTarget = null
                }) { Text(stringResource(R.string.common_save)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    vm.noticeNoteDrafts[target.id] = noteText
                    noteTarget = null
                }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }
}

@Composable
private fun NoticeCard(
    notice: NoticeRecord,
    isSaved: Boolean,
    onClick: () -> Unit,
    onToggleSave: () -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Default.Balance,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    notice.name.ifBlank { stringResource(R.string.notices_no_name) },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (notice.reportNo.isNotBlank()) {
                        Text(
                            stringResource(R.string.notices_report_number, notice.reportNo),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    if (notice.decisionNo.isNotBlank()) {
                        Text(
                            stringResource(R.string.notices_decision_number, notice.decisionNo),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                }
                if (notice.decision.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        notice.decision,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(onClick = onToggleSave) {
                Icon(
                    if (isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                    contentDescription = if (isSaved) stringResource(R.string.notices_unsave_cd) else stringResource(R.string.notices_save_cd),
                    tint = if (isSaved) MaterialTheme.colorScheme.secondary
                    else MaterialTheme.colorScheme.outline,
                )
            }
        }
    }
}

@Composable
private fun SavedNoticeCard(
    item: SavedNotice,
    onClick: () -> Unit,
    onCopy: () -> Unit,
    onExport: () -> Unit,
    onNote: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Default.Balance,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        item.name.ifBlank { stringResource(R.string.notices_no_name) },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        stringResource(R.string.notices_report_decision_numbers, item.reportNo, item.decisionNo),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }

            if (item.decision.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        stringResource(R.string.notices_committee_decision, item.decision),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            if (item.note.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        stringResource(R.string.notices_note_value, item.note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(R.string.notices_saved_at, formatDate(item.savedAt)),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
            )

            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onCopy) {
                    Icon(Icons.Default.ContentCopy, contentDescription = stringResource(R.string.directory_copy_cd), modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = onExport) {
                    Icon(
                        Icons.Default.PictureAsPdf,
                        contentDescription = stringResource(R.string.directory_export_pdf_cd),
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                }
                IconButton(onClick = onNote) {
                    Icon(Icons.Default.Badge, contentDescription = stringResource(R.string.directory_note_cd), modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = stringResource(R.string.directory_delete_cd),
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

@Composable
private fun NoticeDetailSheet(
    notice: NoticeRecord,
    isSaved: Boolean,
    exporting: Boolean,
    onToggleSave: () -> Unit,
    onCopy: () -> Unit,
    onExport: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .navigationBarsPadding()
            .padding(bottom = 20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f), RoundedCornerShape(15.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Default.Balance,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(30.dp),
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    notice.name.ifBlank { stringResource(R.string.notices_no_name) },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    stringResource(R.string.notices_report_number, notice.reportNo.ifBlank { "—" }),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = onToggleSave,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(
                    if (isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(if (isSaved) stringResource(R.string.directory_saved_button) else stringResource(R.string.directory_save_button))
            }
            OutlinedButton(
                onClick = onCopy,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.directory_copy_button))
            }
            OutlinedButton(
                onClick = onExport,
                enabled = !exporting,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
            ) {
                if (exporting) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.directory_pdf_button))
            }
        }

        Spacer(Modifier.height(18.dp))

        DetailSection(stringResource(R.string.notices_detail_title)) {
            DetailLine(Icons.Default.Badge, stringResource(R.string.notices_report_number_label), notice.reportNo)
            DetailLine(Icons.Default.Gavel, stringResource(R.string.notices_decision_number_label), notice.decisionNo)
            DetailLine(Icons.Default.PersonSearch, stringResource(R.string.notices_name_label), notice.name)
            DetailLine(Icons.Default.Badge, stringResource(R.string.notices_date_label), notice.date)
        }

        Spacer(Modifier.height(14.dp))

        DetailSection(stringResource(R.string.notices_committee_decision_section)) {
            DetailLine(Icons.Default.Balance, stringResource(R.string.notices_decision_label), notice.decision)
        }
    }
}
