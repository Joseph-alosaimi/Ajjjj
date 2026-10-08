/**
 * LawyersDirectoryScreen - دليل المحامين (نقابة المحامين اليمنيين)
 *
 * يبحث في سجل النقابة بلقب المحامي ويعرض النتائج بواجهة عربية أصلية:
 * الاسم، الدرجة، الفرع، أرقام الهاتف، العنوان، البريد الإلكتروني.
 * عند الضغط على أي محامٍ تُفتح ورقة سفلية بكامل بياناته مع أزرار
 * اتصال مباشر / رسالة / بريد.
 */
package com.josephlawyer.app.online.lawyers
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Message
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.josephlawyer.app.R
import com.josephlawyer.app.core.data.LawyerSettings
import com.josephlawyer.app.online.data.SavedLawyer
import com.josephlawyer.app.online.data.LawyerRecord
import com.josephlawyer.app.online.data.NetState
import com.josephlawyer.app.online.data.OnlineRepository
import com.josephlawyer.app.core.ui.components.EmptyState
import com.josephlawyer.app.online.SearchHistoryRow
import com.josephlawyer.app.office.components.SimpleSortControls
import com.josephlawyer.app.core.util.Exporter
import com.josephlawyer.app.core.util.FileManager
import com.josephlawyer.app.online.OnlineExporter
import com.josephlawyer.app.core.util.formatDate
import com.josephlawyer.app.online.OnlineViewModel
import com.josephlawyer.app.office.components.InputFieldLabel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LawyersDirectoryScreen(vm: OnlineViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val clipboard = LocalClipboardManager.current
    val query by vm.lawyerQuery.collectAsStateWithLifecycle()
    val state by vm.lawyers.collectAsStateWithLifecycle()
    val branchFilter by vm.lawyerBranchFilter.collectAsStateWithLifecycle()
    val selected by vm.selectedLawyer.collectAsStateWithLifecycle()
    val loadingMore by vm.loadingMoreLawyers.collectAsStateWithLifecycle()
    val history by vm.lawyerHistory.collectAsStateWithLifecycle()
    val saved by vm.savedLawyers.collectAsStateWithLifecycle()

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

    // 0 = البحث، 1 = المحفوظات
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var exporting by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<SavedLawyer?>(null) }
    var noteTarget by remember { mutableStateOf<SavedLawyer?>(null) }
    var savedSortBy by rememberSaveable { mutableStateOf("تاريخ الحفظ") }
    var savedSortAscending by rememberSaveable { mutableStateOf(false) }
    val savedSortOptions = listOf("تاريخ الحفظ", "الاسم", "رقم القيد", "الفرع", "الدرجة")
    val sortedSaved = remember(saved, savedSortBy, savedSortAscending) {
        val ordered = when (savedSortBy) {
            "الاسم" -> saved.sortedBy { it.name }
            "رقم القيد" -> saved.sortedBy { it.registryNo }
            "الفرع" -> saved.sortedBy { it.branch }
            "الدرجة" -> saved.sortedBy { it.degree }
            else -> saved.sortedBy { it.savedAt }
        }
        if (savedSortAscending) ordered else ordered.asReversed()
    }

    /** تصدير ملف محامٍ من نتائج البحث إلى PDF */
    fun exportLawyer(l: LawyerRecord) {
        if (exporting) return
        exporting = true
        scope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    OnlineExporter.buildLawyerPdf(context, l, "", officeName, officePhone)
                }
                Exporter.share(context, file, "application/pdf")
            } catch (e: Exception) {
                snackbarHost.showSnackbar(context.getString(R.string.directory_export_error, e.message ?: context.getString(R.string.directory_unexpected_error)))
            } finally {
                exporting = false
            }
        }
    }

    /** تصدير محامٍ محفوظ إلى PDF */
    fun exportSavedLawyer(l: SavedLawyer) {
        if (exporting) return
        exporting = true
        scope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    OnlineExporter.buildSavedLawyerPdf(context, l, officeName, officePhone)
                }
                Exporter.share(context, file, "application/pdf")
            } catch (e: Exception) {
                snackbarHost.showSnackbar(context.getString(R.string.directory_export_error, e.message ?: context.getString(R.string.directory_unexpected_error)))
            } finally {
                exporting = false
            }
        }
    }

    /** تصدير قائمة المحامين المحفوظين كاملة إلى ملف PDF واحد */
    fun exportAllSavedLawyers() {
        if (exporting || saved.isEmpty()) return
        exporting = true
        scope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    OnlineExporter.buildSavedLawyersListPdf(context, sortedSaved, officeName, officePhone)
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
        // الصفحة الفرعية لا تحتوي شريطًا سفليًا؛ نرفع قوائم البحث والمحفوظات
        // فوق أزرار تنقل الهاتف حتى تبقى آخر بطاقة ظاهرة بالكامل.
        modifier = Modifier.navigationBarsPadding(),
        snackbarHost = { SnackbarHost(snackbarHost) },
        // insets الجزء العلوي والسفلي مطبّقة أصلًا من Scaffold الرئيسي في MainActivity،
        // لذا نُصفّر insets هذا الـ Scaffold لتجنّب ازدواج الحشوة (مسافة زائدة أعلى الشريط وأسفل الشاشة)
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.lawyers_screen_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.directory_back_cd))
                    }
                },
                actions = {
                    IconButton(onClick = {
                        openUrl(context, OnlineRepository.BAR_URL)
                    }) {
                        Icon(Icons.Default.OpenInNew, contentDescription = stringResource(R.string.directory_open_site_cd))
                    }
                },
                // استخدام حواف النظام الافتراضية نفسها لرأس صفحة أونلاين؛ الصفحة
                // الفرعية لا يعرض فوقها MainActivity شريطًا آخر، لذا لا توجد ازدواجية.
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
                // ===================== المحامون المحفوظون =====================
                if (saved.isEmpty()) {
                    EmptyState(
                        Icons.Default.Bookmarks,
                        stringResource(R.string.lawyers_empty_saved_title),
                        stringResource(R.string.lawyers_empty_saved_subtitle),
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
                            onClick = { exportAllSavedLawyers() },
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
                        items(sortedSaved, key = { it.id }) { l ->
                            SavedLawyerCard(
                                lawyer = l,
                                onClick = { vm.selectSavedLawyer(l) },
                                onCopy = {
                                    clipboard.setText(AnnotatedString(OnlineExporter.savedLawyerClipboardText(l)))
                                    Toast.makeText(context, context.getString(R.string.lawyers_copy_toast), Toast.LENGTH_SHORT).show()
                                },
                                onExport = { exportSavedLawyer(l) },
                                onNote = { noteTarget = l },
                                onDelete = { deleteTarget = l },
                                onCall = { dial(context, it) },
                            )
                        }
                    }
                }
            } else {
                // ===================== البحث =====================
                // حقل البحث وزره في صف واحد لتوفير المساحة الرأسية لنتائج البحث
                Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = vm::setLawyerQuery,
                            modifier = Modifier.weight(1f),
                            label = { com.josephlawyer.app.office.components.InputFieldLabel(stringResource(R.string.lawyers_search_label)) },
                            placeholder = { Text(stringResource(R.string.lawyers_search_placeholder)) },
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Default.PersonSearch, contentDescription = null) },
                            trailingIcon = {
                                if (query.isNotEmpty()) {
                                    IconButton(onClick = { vm.clearLawyers() }) {
                                        Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.lawyers_clear_cd))
                                    }
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = {
                                keyboard?.hide()
                                vm.searchLawyers()
                            }),
                        )
                        Spacer(Modifier.width(8.dp))
                        IconButton(
                            onClick = {
                                keyboard?.hide()
                                vm.searchLawyers()
                            },
                            enabled = state !is NetState.Loading,
                            modifier = Modifier
                                .size(52.dp)
                                .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp)),
                        ) {
                            Icon(
                                Icons.Default.Search,
                                contentDescription = stringResource(R.string.lawyers_search_registry_button),
                                tint = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                    }
                }

                // سجل عمليات البحث السابقة (آخر 50 مصطلح)
                SearchHistoryRow(
                    history = history,
                    onSelect = {
                        keyboard?.hide()
                        vm.searchLawyersWith(it)
                    },
                    onRemove = { vm.removeLawyerHistory(it) },
                    onClearAll = { vm.clearLawyerHistory() },
                )

                when (val s = state) {
                    is NetState.Idle -> EmptyState(
                        Icons.Default.Groups,
                        stringResource(R.string.lawyers_screen_title),
                        stringResource(R.string.lawyers_intro_subtitle),
                    )

                    is NetState.Loading -> LoadingBox(stringResource(R.string.lawyers_loading_search))

                    is NetState.Error -> ErrorBox(s.message) { vm.searchLawyers() }

                    is NetState.Success -> {
                        val page = s.data
                        // تُعاد الفلترة كلما تغيّر الفرع المحدد أو نتائج البحث نفسها.
                        // ربط الحساب بـ branchFilter عبر remember يجعل هذا الجزء يشترك في
                        // تغييرات الفلتر فيُعاد بناء القائمة فورًا عند النقر على أي فرع.
                        val filtered = remember(s, branchFilter) { vm.filteredLawyers() }
                        if (page.records.isEmpty()) {
                            EmptyState(
                                Icons.Default.PersonSearch,
                                stringResource(R.string.lawyers_empty_results_title),
                                stringResource(R.string.lawyers_empty_results_subtitle),
                            )
                        } else {
                            val branches = remember(s) { vm.availableBranches() }
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        stringResource(R.string.lawyers_displayed_count, filtered.size),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(Modifier.weight(1f))
                                    if (page.totalCount > 0) {
                                        Text(
                                            stringResource(R.string.lawyers_total_count, page.totalCount),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.secondary,
                                        )
                                    }
                                }
                                if (branches.size > 2) {
                                    // شرائح الفرز بحسب الفرع (صنعاء - الحديدة - إب …)
                                    LazyRow(
                                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        items(branches) { b ->
                                            FilterChip(
                                                selected = branchFilter == b,
                                                onClick = { vm.setLawyerBranchFilter(b) },
                                                label = { Text(b) },
                                                leadingIcon = if (b != "الكل") {
                                                    {
                                                        Icon(
                                                            Icons.Default.LocationOn,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(16.dp),
                                                        )
                                                    }
                                                } else null,
                                            )
                                        }
                                    }
                                }

                                LazyColumn(
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    items(filtered) { lawyer ->
                                        LawyerCard(
                                            lawyer = lawyer,
                                            isSaved = saved.any {
                                                it.registryNo == lawyer.registryNo && it.name == lawyer.name
                                            },
                                            onClick = { vm.selectLawyer(lawyer) },
                                            onToggleSave = { vm.toggleSaveLawyer(lawyer) },
                                        )
                                    }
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
                                                        onClick = { vm.loadMoreLawyers() },
                                                        shape = RoundedCornerShape(14.dp),
                                                    ) {
                                                        Text(stringResource(R.string.lawyers_load_more, page.loadedPages, page.totalPages))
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

    // ===== ورقة تفاصيل المحامي =====
    val lawyer = selected
    if (lawyer != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { vm.selectLawyer(null) },
            sheetState = sheetState,
            // رمادي فاتح في الوضع النهاري ورمادي داكن مناسب في الوضع الليلي.
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
        ) {
            LawyerDetailSheet(
                lawyer = lawyer,
                isSaved = saved.any { it.registryNo == lawyer.registryNo && it.name == lawyer.name },
                exporting = exporting,
                onToggleSave = { vm.toggleSaveLawyer(lawyer) },
                onCopy = {
                    clipboard.setText(AnnotatedString(OnlineExporter.lawyerClipboardText(lawyer)))
                    Toast.makeText(context, context.getString(R.string.lawyers_copy_toast), Toast.LENGTH_SHORT).show()
                },
                onExport = { exportLawyer(lawyer) },
            )
        }
    }

    // ===== تأكيد حذف محامٍ محفوظ =====
    deleteTarget?.let { target ->
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surface,
            onDismissRequest = { deleteTarget = null },
            icon = { Icon(Icons.Default.Delete, contentDescription = null) },
            title = { Text(stringResource(R.string.directory_delete_saved_title)) },
            text = { Text(stringResource(R.string.lawyers_delete_saved_message, target.name)) },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteSavedLawyer(target)
                    deleteTarget = null
                }) { Text(stringResource(R.string.common_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }

    // ===== تحرير ملاحظة على محامٍ محفوظ =====
    noteTarget?.let { target ->
        // الاحتفاظ بمسودة الملاحظة في الـ ViewModel: إن أُغلقت النافذة بالخطأ قبل
        // الحفظ تبقى الكتابة محفوظة وتظهر مجددًا عند إعادة الفتح. تُمسح بعد الحفظ فقط.
        var noteText by remember(target.id) {
            mutableStateOf(vm.lawyerNoteDrafts[target.id] ?: target.note)
        }
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surface,
            onDismissRequest = {
                vm.lawyerNoteDrafts[target.id] = noteText
                noteTarget = null
            },
            title = { Text(stringResource(R.string.lawyers_note_dialog_title, target.name)) },
            text = {
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it; vm.lawyerNoteDrafts[target.id] = it },
                    label = { com.josephlawyer.app.office.components.InputFieldLabel(stringResource(R.string.directory_note_field_label)) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.updateSavedLawyerNote(target, noteText)
                    vm.lawyerNoteDrafts.remove(target.id)
                    noteTarget = null
                }) { Text(stringResource(R.string.common_save)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    vm.lawyerNoteDrafts[target.id] = noteText
                    noteTarget = null
                }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }
}

@Composable
private fun LawyerCard(
    lawyer: LawyerRecord,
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
                    .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.15f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Default.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    lawyer.name.ifBlank { stringResource(R.string.lawyers_no_name) },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (lawyer.degree.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(50),
                        ) {
                            Text(
                                lawyer.degree,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                    }
                    if (lawyer.branch.isNotBlank()) {
                        Text(
                            lawyer.branch,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (lawyer.primaryPhone.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        lawyer.primaryPhone,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            if (lawyer.registryNo.isNotBlank()) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        stringResource(R.string.lawyers_registry_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline,
                    )
                    Text(
                        lawyer.registryNo,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
            // زر حفظ سريع من القائمة مباشرة
            IconButton(onClick = onToggleSave) {
                Icon(
                    if (isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                    contentDescription = if (isSaved) stringResource(R.string.lawyers_unsave_cd) else stringResource(R.string.lawyers_save_cd),
                    tint = if (isSaved) MaterialTheme.colorScheme.secondary
                    else MaterialTheme.colorScheme.outline,
                )
            }
        }
    }
}

/** بطاقة محامٍ محفوظ محليًا مع أزرار النسخ والتصدير والملاحظة والحذف */
@Composable
private fun SavedLawyerCard(
    lawyer: SavedLawyer,
    onClick: () -> Unit,
    onCopy: () -> Unit,
    onExport: () -> Unit,
    onNote: () -> Unit,
    onDelete: () -> Unit,
    onCall: (String) -> Unit,
) {
    val phones = listOf(
        lawyer.mobile, lawyer.mobile2, lawyer.yo, lawyer.sabafon,
        lawyer.why, lawyer.office, lawyer.home,
    ).filter { it.isNotBlank() }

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
                        .background(
                            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.15f),
                            RoundedCornerShape(12.dp),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Default.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        lawyer.name.ifBlank { stringResource(R.string.lawyers_no_name) },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        listOf(lawyer.degree, lawyer.branch).filter { it.isNotBlank() }
                            .joinToString(" — ").ifBlank { "—" },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (lawyer.registryNo.isNotBlank()) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            stringResource(R.string.lawyers_registry_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline,
                        )
                        Text(
                            lawyer.registryNo,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
            }

            if (phones.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Call,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.width(6.dp))
                    TextButton(onClick = { onCall(phones.first()) }) {
                        Text(phones.first(), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            if (lawyer.note.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        lawyer.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(R.string.lawyers_saved_at, formatDate(lawyer.savedAt)),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
            )

            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onCopy) {
                    Icon(
                        Icons.Default.ContentCopy,
                        contentDescription = stringResource(R.string.directory_copy_cd),
                        modifier = Modifier.size(20.dp),
                    )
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
                    Icon(
                        Icons.Default.Badge,
                        contentDescription = stringResource(R.string.directory_note_cd),
                        modifier = Modifier.size(20.dp),
                    )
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
private fun LawyerDetailSheet(
    lawyer: LawyerRecord,
    isSaved: Boolean,
    exporting: Boolean,
    onToggleSave: () -> Unit,
    onCopy: () -> Unit,
    onExport: () -> Unit,
) {
    val context = LocalContext.current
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
                    .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.15f), RoundedCornerShape(15.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Default.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(30.dp),
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    lawyer.name.ifBlank { stringResource(R.string.lawyers_no_name) },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                if (lawyer.registryNo.isNotBlank()) {
                    Text(
                        stringResource(R.string.lawyers_registry_number, lawyer.registryNo),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // === أزرار الحفظ والنسخ والتصدير ===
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
                Icon(
                    Icons.Default.ContentCopy,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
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
                    Icon(
                        Icons.Default.PictureAsPdf,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.directory_pdf_button))
            }
        }

        Spacer(Modifier.height(12.dp))

        // أزرار الإجراءات السريعة
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (lawyer.primaryPhone.isNotBlank()) {
                AssistChip(
                    onClick = { dial(context, lawyer.primaryPhone) },
                    label = { Text(stringResource(R.string.lawyers_call_button)) },
                    leadingIcon = { Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
                AssistChip(
                    onClick = { sms(context, lawyer.primaryPhone) },
                    label = { Text(stringResource(R.string.lawyers_message_button)) },
                    leadingIcon = { Icon(Icons.Default.Message, contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
            }
            lawyer.emails.firstOrNull()?.let { mail ->
                AssistChip(
                    onClick = { email(context, mail) },
                    label = { Text(stringResource(R.string.lawyers_email_button)) },
                    leadingIcon = { Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        DetailSection(stringResource(R.string.lawyers_registry_section)) {
            DetailLine(Icons.Default.Badge, stringResource(R.string.lawyers_degree_label), lawyer.degree)
            DetailLine(Icons.Default.LocationOn, stringResource(R.string.lawyers_branch_label), lawyer.branch)
        }

        if (lawyer.phones.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            DetailSection(stringResource(R.string.lawyers_contact_numbers_section)) {
                lawyer.phones.forEach { (label, number) ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Default.Call,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { dial(context, number) }) { Text(number) }
                    }
                }
            }
        }

        if (lawyer.address.isNotBlank() || lawyer.emails.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            DetailSection(stringResource(R.string.lawyers_address_email_section)) {
                if (lawyer.address.isNotBlank()) {
                    DetailLine(Icons.Default.LocationOn, stringResource(R.string.lawyers_address_label), lawyer.address)
                }
                lawyer.emails.forEach { mail ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Default.Email,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            stringResource(R.string.lawyers_email_label),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { email(context, mail) }) { Text(mail) }
                    }
                }
            }
        }
    }
}

@Composable
internal fun DetailSection(title: String, content: @Composable () -> Unit) {
    Text(
        title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
    )
    Spacer(Modifier.height(6.dp))
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) { content() }
    }
}

@Composable
internal fun DetailLine(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
) {
    if (value.isBlank()) return
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(10.dp))
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(12.dp))
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
internal fun LoadingBox(message: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator()
            Spacer(Modifier.height(16.dp))
            Text(
                message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun ErrorBox(message: String, onRetry: () -> Unit) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                Icons.Default.CloudOff,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.error,
            )
            Spacer(Modifier.height(14.dp))
            Text(
                stringResource(R.string.directory_operation_failed),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            if (message.contains("500")) {
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.directory_open_site_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
            Spacer(Modifier.height(16.dp))
            OutlinedButton(onClick = onRetry) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.directory_retry))
            }
        }
    }
}

// ===== إجراءات النظام =====

internal fun dial(context: android.content.Context, number: String) {
    safeStart(context, Intent(Intent.ACTION_DIAL, Uri.parse("tel:${number.trim()}")))
}

internal fun sms(context: android.content.Context, number: String) {
    safeStart(context, Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${number.trim()}")))
}

internal fun email(context: android.content.Context, address: String) {
    safeStart(context, Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${address.trim()}")))
}

internal fun openUrl(context: android.content.Context, url: String) {
    safeStart(context, Intent(Intent.ACTION_VIEW, Uri.parse(url)))
}

private fun safeStart(context: android.content.Context, intent: Intent) {
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, context.getString(R.string.directory_no_supporting_app), Toast.LENGTH_SHORT).show()
    }
}
