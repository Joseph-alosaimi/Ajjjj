/**
 * CassationDirectoryScreen - دليل النقض (المحكمة العليا اليمنية)
 *
 * يبحث في قضايا المحكمة العليا باسم أي طرف ويعرض:
 * اسم الطاعن/الملتمس، المطعون ضده، الرقم الخاص بخدمة SMS، ورابط التفاصيل.
 * وعند فتح التفاصيل تُعرض حالة القضية (منظورة / تم الفصل فيها) مع نوع الطعن
 * وتاريخ الاستلام.
 */
package com.josephlawyer.app.online.cassation
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.widget.Toast
import com.josephlawyer.app.R
import com.josephlawyer.app.online.data.CassationDetail
import com.josephlawyer.app.online.data.CassationResult
import com.josephlawyer.app.online.data.NetState
import com.josephlawyer.app.online.data.OnlineRepository
import com.josephlawyer.app.online.data.YscOptions
import com.josephlawyer.app.core.data.LawyerSettings
import com.josephlawyer.app.online.data.SavedCassation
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
import com.josephlawyer.app.core.ui.components.statusColor
import com.josephlawyer.app.online.lawyers.DetailLine
import com.josephlawyer.app.online.lawyers.DetailSection
import com.josephlawyer.app.office.components.InputFieldLabel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CassationDirectoryScreen(vm: OnlineViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val clipboard = LocalClipboardManager.current
    val query by vm.cassQuery.collectAsStateWithLifecycle()
    val type by vm.cassType.collectAsStateWithLifecycle()
    val branch by vm.cassBranch.collectAsStateWithLifecycle()
    val appealNo by vm.cassAppealNo.collectAsStateWithLifecycle()
    val state by vm.cassation.collectAsStateWithLifecycle()
    val detailOpen by vm.detailOpen.collectAsStateWithLifecycle()
    val detailState by vm.cassDetail.collectAsStateWithLifecycle()
    val history by vm.cassationHistory.collectAsStateWithLifecycle()
    val saved by vm.savedCassations.collectAsStateWithLifecycle()
    val refreshingCode by vm.refreshingCode.collectAsStateWithLifecycle()
    val loadingMore by vm.loadingMoreCassation.collectAsStateWithLifecycle()

    // بيانات المكتب لترويسة ملفات PDF المصدّرة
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

    var advanced by remember { mutableStateOf(false) }
    // 0 = البحث، 1 = المحفوظات
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var exporting by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<SavedCassation?>(null) }
    var noteTarget by remember { mutableStateOf<SavedCassation?>(null) }
    var savedSortBy by rememberSaveable { mutableStateOf("تاريخ الحفظ") }
    var savedSortAscending by rememberSaveable { mutableStateOf(false) }
    val savedSortOptions = listOf("تاريخ الحفظ", "رقم SMS", "الطاعن", "المطعون ضده", "الحالة", "نوع القضية")
    val sortedSaved = remember(saved, savedSortBy, savedSortAscending) {
        val ordered = when (savedSortBy) {
            "رقم SMS" -> saved.sortedBy { it.smsCode }
            "الطاعن" -> saved.sortedBy { it.appellant }
            "المطعون ضده" -> saved.sortedBy { it.respondent }
            "الحالة" -> saved.sortedBy { it.statusLabel }
            "نوع القضية" -> saved.sortedBy { it.caseType }
            else -> saved.sortedBy { it.savedAt }
        }
        if (savedSortAscending) ordered else ordered.asReversed()
    }

    /** تصدير تفاصيل قضية من البحث المباشر إلى PDF */
    fun exportDetail(d: CassationDetail) {
        if (exporting) return
        exporting = true
        scope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    OnlineExporter.buildCassationPdf(context, d, "", officeName, officePhone)
                }
                Exporter.share(context, file, "application/pdf")
            } catch (e: Exception) {
                snackbarHost.showSnackbar(context.getString(R.string.cassation_export_error, e.message ?: context.getString(R.string.cassation_unexpected_error)))
            } finally {
                exporting = false
            }
        }
    }

    /** تصدير قضية محفوظة إلى PDF */
    fun exportSaved(c: SavedCassation) {
        if (exporting) return
        exporting = true
        scope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    OnlineExporter.buildSavedCassationPdf(context, c, officeName, officePhone)
                }
                Exporter.share(context, file, "application/pdf")
            } catch (e: Exception) {
                snackbarHost.showSnackbar(context.getString(R.string.cassation_export_error, e.message ?: context.getString(R.string.cassation_unexpected_error)))
            } finally {
                exporting = false
            }
        }
    }

    /** تصدير قائمة القضايا المحفوظة كاملة إلى ملف PDF واحد */
    fun exportAllSaved() {
        if (exporting || saved.isEmpty()) return
        exporting = true
        scope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    OnlineExporter.buildSavedCassationsListPdf(context, sortedSaved, officeName, officePhone)
                }
                Exporter.share(context, file, "application/pdf")
            } catch (e: Exception) {
                snackbarHost.showSnackbar(context.getString(R.string.cassation_export_error, e.message ?: context.getString(R.string.cassation_unexpected_error)))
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
                title = { Text(stringResource(R.string.cassation_screen_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cassation_back_cd))
                    }
                },
                actions = {
                    IconButton(onClick = { openUrl(context, OnlineRepository.YSC_SEARCH_URL) }) {
                        Icon(Icons.Default.OpenInNew, contentDescription = stringResource(R.string.cassation_open_site_cd))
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

            // ===== تبويبا البحث والمحفوظات =====
            TabRow(selectedTabIndex = tab) {
                Tab(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    text = { Text(stringResource(R.string.cassation_tab_search)) },
                    icon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(20.dp)) },
                )
                Tab(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    text = { Text(stringResource(R.string.cassation_tab_saved)) },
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
                // ===================== القضايا المحفوظة =====================
                if (saved.isEmpty()) {
                    EmptyState(
                        Icons.Default.Bookmarks,
                        stringResource(R.string.cassation_empty_saved_title),
                        stringResource(R.string.cassation_empty_saved_subtitle),
                    )
                } else {
                    // زر تصدير القائمة المحفوظة كاملة بصيغة PDF
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            stringResource(R.string.cassation_saved_count, saved.size),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = { exportAllSaved() },
                            enabled = !exporting,
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                            ),
                            modifier = Modifier.size(44.dp),
                        ) {
                            Icon(
                                Icons.Default.PictureAsPdf,
                                contentDescription = stringResource(R.string.cassation_export_list_pdf_cd),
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
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(sortedSaved, key = { it.id }) { c ->
                            SavedCassationCard(
                                item = c,
                                refreshing = refreshingCode == c.smsCode,
                                onClick = { vm.openSavedDetail(c) },
                                onCopy = {
                                    clipboard.setText(AnnotatedString(OnlineExporter.savedCassationClipboardText(c)))
                                    Toast.makeText(context, context.getString(R.string.cassation_copy_case_toast), Toast.LENGTH_SHORT).show()
                                },
                                onExport = { exportSaved(c) },
                                onRefresh = { vm.refreshSavedCassation(c) },
                                onNote = { noteTarget = c },
                                onDelete = { deleteTarget = c },
                            )
                        }
                    }
                }
            } else {
                // ===================== البحث =====================
                Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = vm::setCassQuery,
                            modifier = Modifier.fillMaxWidth(),
                            label = { com.josephlawyer.app.office.components.InputFieldLabel(stringResource(R.string.cassation_party_search_label)) },
                            placeholder = { Text(stringResource(R.string.cassation_party_search_placeholder)) },
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Default.PersonSearch, contentDescription = null) },
                            trailingIcon = {
                                if (query.isNotEmpty()) {
                                    IconButton(onClick = { vm.setCassQuery("") }) {
                                        Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.cassation_clear_cd))
                                    }
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = {
                                keyboard?.hide()
                                vm.searchCassation()
                            }),
                        )

                        // خيارات متقدمة
                        TextButton(onClick = { advanced = !advanced }) {
                            Icon(
                                if (advanced) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.cassation_advanced_options))
                        }

                        AnimatedVisibility(visible = advanced) {
                            Column {
                                Text(
                                    stringResource(R.string.cassation_appeal_type_label),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(6.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(YscOptions.types) { t ->
                                        FilterChip(
                                            selected = type == t.code,
                                            onClick = { vm.setCassType(t.code) },
                                            label = { Text(t.name) },
                                        )
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    stringResource(R.string.cassation_branch_label),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(6.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(YscOptions.branches) { b ->
                                        FilterChip(
                                            selected = branch == b.code,
                                            onClick = { vm.setCassBranch(b.code) },
                                            label = { Text(b.name) },
                                        )
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                OutlinedTextField(
                                    value = appealNo,
                                    onValueChange = vm::setCassAppealNo,
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { com.josephlawyer.app.office.components.InputFieldLabel(stringResource(R.string.cassation_appeal_number_label)) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Number,
                                        imeAction = ImeAction.Search,
                                    ),
                                    keyboardActions = KeyboardActions(onSearch = {
                                        keyboard?.hide()
                                        vm.searchCassation()
                                    }),
                                )
                                Spacer(Modifier.height(4.dp))
                            }
                        }

                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = {
                                    keyboard?.hide()
                                    vm.searchCassation()
                                },
                                modifier = Modifier.weight(1f),
                                enabled = state !is NetState.Loading,
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.cassation_search_button))
                            }
                            OutlinedButton(
                                onClick = { vm.clearCassation() },
                                shape = RoundedCornerShape(14.dp),
                            ) { Text(stringResource(R.string.cassation_new_search_button)) }
                        }
                    }
                }

                // سجل عمليات البحث السابقة (آخر 50 مصطلح)
                SearchHistoryRow(
                    history = history,
                    onSelect = {
                        keyboard?.hide()
                        vm.searchCassationWith(it)
                    },
                    onRemove = { vm.removeCassationHistory(it) },
                    onClearAll = { vm.clearCassationHistory() },
                )

                when (val s = state) {
                    is NetState.Idle -> EmptyState(
                        Icons.Default.Gavel,
                        stringResource(R.string.cassation_screen_title),
                        stringResource(R.string.cassation_intro_subtitle),
                    )

                    is NetState.Loading -> LoadingBox(stringResource(R.string.cassation_loading_search))

                    is NetState.Error -> ErrorBox(s.message) { vm.searchCassation() }

                    is NetState.Success -> {
                        val page = s.data
                        if (page.results.isEmpty()) {
                            EmptyState(
                                Icons.Default.Gavel,
                                stringResource(R.string.cassation_empty_results_title),
                                stringResource(R.string.cassation_empty_results_subtitle),
                            )
                        } else {
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        stringResource(R.string.cassation_displayed_count, page.results.size),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(Modifier.weight(1f))
                                    if (page.hasMore) {
                                        Text(
                                            stringResource(R.string.cassation_page_count, page.currentPage, page.totalPages),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.secondary,
                                        )
                                    }
                                }

                                LazyColumn(
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    items(page.results, key = { it.smsCode }) { r ->
                                        CassationCard(
                                            r = r,
                                            isSaved = saved.any { it.smsCode == r.smsCode },
                                            onClick = { vm.openDetail(r.smsCode) },
                                        )
                                    }
                                    // زر «عرض المزيد» — يُلحق دفعة جديدة بالنتائج السابقة
                                    // بنفس أسلوب دليل المحامين بدل التنقل بين صفحات منفصلة.
                                    if (page.hasMore) {
                                        item {
                                            Box(
                                                Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                if (loadingMore) {
                                                    CircularProgressIndicator(modifier = Modifier.size(28.dp))
                                                } else {
                                                    OutlinedButton(
                                                        onClick = { vm.loadMoreCassation() },
                                                        shape = RoundedCornerShape(14.dp),
                                                    ) {
                                                        Text(stringResource(R.string.cassation_load_more, page.currentPage, page.totalPages))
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
    }

    // ===== ورقة تفاصيل القضية =====
    if (detailOpen) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { vm.closeDetail() },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
        ) {
            Box(Modifier.fillMaxWidth().heightIn(min = 420.dp)) {
                when (val d = detailState) {
                    is NetState.Loading -> LoadingBox(stringResource(R.string.cassation_loading_details))
                    is NetState.Error -> ErrorBox(d.message) { }
                    is NetState.Success -> CassationDetailSheet(
                        d = d.data,
                        isSaved = saved.any { it.smsCode == d.data.smsCode },
                        exporting = exporting,
                        onToggleSave = { vm.toggleSaveCassation(d.data) },
                        onExport = { exportDetail(d.data) },
                    )
                    is NetState.Idle -> Unit
                }
            }
        }
    }

    // ===== تأكيد حذف قضية محفوظة =====
    deleteTarget?.let { target ->
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surface,
            onDismissRequest = { deleteTarget = null },
            icon = { Icon(Icons.Default.Delete, contentDescription = null) },
            title = { Text(stringResource(R.string.cassation_delete_saved_title)) },
            text = { Text(stringResource(R.string.cassation_delete_saved_message, target.smsCode)) },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteSavedCassation(target)
                    deleteTarget = null
                }) { Text(stringResource(R.string.common_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }

    // ===== تحرير ملاحظة على قضية محفوظة =====
    noteTarget?.let { target ->
        // الاحتفاظ بمسودة الملاحظة في الـ ViewModel: إن أُغلقت النافذة بالخطأ قبل
        // الحفظ تبقى الكتابة محفوظة وتظهر مجددًا عند إعادة الفتح. تُمسح بعد الحفظ فقط.
        var noteText by remember(target.id) {
            mutableStateOf(vm.cassationNoteDrafts[target.id] ?: target.note)
        }
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surface,
            onDismissRequest = {
                vm.cassationNoteDrafts[target.id] = noteText
                noteTarget = null
            },
            title = { Text(stringResource(R.string.cassation_note_dialog_title, target.smsCode)) },
            text = {
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it; vm.cassationNoteDrafts[target.id] = it },
                    label = { com.josephlawyer.app.office.components.InputFieldLabel(stringResource(R.string.cassation_note_field_label)) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.updateSavedCassationNote(target, noteText)
                    vm.cassationNoteDrafts.remove(target.id)
                    noteTarget = null
                }) { Text(stringResource(R.string.common_save)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    vm.cassationNoteDrafts[target.id] = noteText
                    noteTarget = null
                }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }
}

@Composable
private fun CassationCard(r: CassationResult, isSaved: Boolean, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(14.dp)) {
            PartyRow(stringResource(R.string.cassation_appellant_label), r.appellant, MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(8.dp))
            PartyRow(stringResource(R.string.cassation_respondent_label), r.respondent, MaterialTheme.colorScheme.tertiary)
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Sms,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.secondary,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    stringResource(R.string.cassation_sms_number, r.smsCode),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold,
                )
                if (isSaved) {
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        Icons.Default.Bookmark,
                        contentDescription = stringResource(R.string.cassation_saved_cd),
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(
                    stringResource(R.string.cassation_details_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun PartyRow(label: String, value: String, accent: Color) {
    val dash = stringResource(R.string.common_dash_placeholder)
    Column {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            value.ifBlank { dash },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CassationDetailSheet(
    d: CassationDetail,
    isSaved: Boolean,
    exporting: Boolean,
    onToggleSave: () -> Unit,
    onExport: () -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val dash = stringResource(R.string.common_dash_placeholder)
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .navigationBarsPadding()
            .padding(bottom = 20.dp),
    ) {
        Text(
            stringResource(R.string.cassation_detail_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(14.dp))

        // شارة الحالة
        val pending = d.isPending
        val statusColor = if (pending) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary
        Surface(
            color = statusColor.copy(alpha = 0.15f),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    if (pending) Icons.Default.HourglassTop else Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = statusColor,
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        d.statusLabel,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                    )
                    if (d.status.isNotBlank()) {
                        Text(
                            d.status,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        DetailSection(stringResource(R.string.cassation_parties_section_title)) {
            DetailLine(Icons.Default.PersonSearch, stringResource(R.string.cassation_appellant_label), d.appellant.ifBlank { dash })
            DetailLine(Icons.Default.PersonSearch, stringResource(R.string.cassation_respondent_short_label), d.respondent.ifBlank { dash })
        }

        Spacer(Modifier.height(14.dp))

        DetailSection(stringResource(R.string.cassation_registration_section_title)) {
            DetailLine(Icons.Default.Category, stringResource(R.string.cassation_case_type_label), d.caseType.ifBlank { dash })
            DetailLine(Icons.Default.CalendarMonth, stringResource(R.string.cassation_received_date_label), d.receivedDate.ifBlank { dash })
            DetailLine(Icons.Default.Sms, stringResource(R.string.cassation_sms_label), d.smsCode.ifBlank { dash })
        }

        Spacer(Modifier.height(16.dp))

        // === الحفظ والنسخ والتصدير ===
        // تُقلَّص الحشوة الداخلية للأزرار (contentPadding) وتُصغَّر المسافة بين الأيقونة
        // والنص، كما يُمنح زر الحفظ وزنًا أكبر قليلًا من الزرين الآخرين لأن كلمة "محفوظة"
        // أطول من بقية التسميات ("نسخ" و"PDF")، وكانت المساحة المتساوية تقصّ أول حرف
        // منها (م) داخل الزر الضيق. هذا التوزيع يضمن ظهور الكلمة كاملة دون قص.
        val actionButtonPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onToggleSave,
                modifier = Modifier.weight(1.4f),
                shape = RoundedCornerShape(14.dp),
                contentPadding = actionButtonPadding,
            ) {
                Icon(
                    if (isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(if (isSaved) stringResource(R.string.cassation_saved_button) else stringResource(R.string.cassation_save_button), maxLines = 1, softWrap = false)
            }
            OutlinedButton(
                onClick = {
                    clipboard.setText(AnnotatedString(OnlineExporter.cassationClipboardText(d)))
                    Toast.makeText(context, context.getString(R.string.cassation_copy_case_toast), Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                contentPadding = actionButtonPadding,
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.cassation_copy_button), maxLines = 1, softWrap = false)
            }
            OutlinedButton(
                onClick = onExport,
                enabled = !exporting,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                contentPadding = actionButtonPadding,
            ) {
                if (exporting) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.cassation_pdf_button), maxLines = 1, softWrap = false)
            }
        }

        Spacer(Modifier.height(10.dp))

        OutlinedButton(
            onClick = { openUrl(context, "https://ysc.org.ye/Details.aspx?Sms_c=${d.smsCode}") },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
        ) {
            Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.cassation_view_on_site_button))
        }
    }
}

/** بطاقة قضية نقض محفوظة محليًا */
@Composable
private fun SavedCassationCard(
    item: SavedCassation,
    refreshing: Boolean,
    onClick: () -> Unit,
    onCopy: () -> Unit,
    onExport: () -> Unit,
    onRefresh: () -> Unit,
    onNote: () -> Unit,
    onDelete: () -> Unit,
) {
    val statusColor = if (item.isPending) MaterialTheme.colorScheme.tertiary
    else MaterialTheme.colorScheme.secondary
    val receivedDateLabel = if (item.receivedDate.isNotBlank()) {
        stringResource(R.string.cassation_received_prefix, item.receivedDate)
    } else null

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = statusColor.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(50),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            if (item.isPending) Icons.Default.HourglassTop else Icons.Default.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = statusColor,
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            item.statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                Text(
                    stringResource(R.string.cassation_sms_short, item.smsCode),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold,
                )
            }

            Spacer(Modifier.height(10.dp))
            PartyRow(stringResource(R.string.cassation_appellant_label), item.appellant, MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(8.dp))
            PartyRow(stringResource(R.string.cassation_respondent_label), item.respondent, MaterialTheme.colorScheme.tertiary)

            if (item.caseType.isNotBlank() || item.receivedDate.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    listOfNotNull(
                        item.caseType.takeIf { it.isNotBlank() },
                        receivedDateLabel,
                    ).joinToString(" — "),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (item.note.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        item.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(R.string.cassation_saved_at, formatDate(item.savedAt)),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
            )

            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onCopy) {
                    Icon(Icons.Default.ContentCopy, contentDescription = stringResource(R.string.cassation_copy_cd), modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = onExport) {
                    Icon(
                        Icons.Default.PictureAsPdf,
                        contentDescription = stringResource(R.string.cassation_export_pdf_cd),
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                }
                IconButton(onClick = onRefresh, enabled = !refreshing) {
                    if (refreshing) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = stringResource(R.string.cassation_refresh_status_cd),
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                IconButton(onClick = onNote) {
                    Icon(Icons.Default.EditNote, contentDescription = stringResource(R.string.cassation_note_cd), modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = stringResource(R.string.cassation_delete_cd),
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}
