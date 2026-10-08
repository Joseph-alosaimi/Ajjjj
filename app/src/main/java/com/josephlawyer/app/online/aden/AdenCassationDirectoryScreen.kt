/**
 * AdenCassationDirectoryScreen - دليل النقض(عدن)
 *
 * يستعلم عن قضايا المحكمة العليا (عدن) عبر
 * https://sc-yemen.com/query → API: https://cp.sc-yemen.com/api/issues
 *
 * المزايا مطابقة لدليل النقض (صنعاء): بحث، محفوظات، ملاحظات، نسخ، PDF، تحديث.
 */
package com.josephlawyer.app.online.aden
import android.widget.Toast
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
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
import androidx.compose.ui.graphics.Color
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
import com.josephlawyer.app.online.data.SavedAdenCassation
import com.josephlawyer.app.online.data.AdenCassationIssue
import com.josephlawyer.app.online.data.NetState
import com.josephlawyer.app.online.data.OnlineRepository
import com.josephlawyer.app.core.ui.components.EmptyState
import com.josephlawyer.app.online.SearchHistoryRow
import com.josephlawyer.app.office.components.SimpleSortControls
import com.josephlawyer.app.core.util.Exporter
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
fun AdenCassationDirectoryScreen(vm: OnlineViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val clipboard = LocalClipboardManager.current

    val appellant by vm.adenAppellant.collectAsStateWithLifecycle()
    val against by vm.adenAgainst.collectAsStateWithLifecycle()
    val state by vm.adenCassation.collectAsStateWithLifecycle()
    val detailOpen by vm.adenDetailOpen.collectAsStateWithLifecycle()
    val detail by vm.adenDetail.collectAsStateWithLifecycle()
    val history by vm.adenCassationHistory.collectAsStateWithLifecycle()
    val saved by vm.savedAdenCassations.collectAsStateWithLifecycle()
    val refreshingId by vm.adenRefreshingId.collectAsStateWithLifecycle()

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
    // واجهة عدن تعيد النتائج كاملة؛ نعرضها محليًا على دفعات من 20 نتيجة.
    var visibleResultLimit by rememberSaveable { mutableIntStateOf(20) }
    var exporting by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<SavedAdenCassation?>(null) }
    var noteTarget by remember { mutableStateOf<SavedAdenCassation?>(null) }
    var savedSortBy by rememberSaveable { mutableStateOf("تاريخ الحفظ") }
    LaunchedEffect(state) {
        if (state is NetState.Loading) visibleResultLimit = 20
    }
    var savedSortAscending by rememberSaveable { mutableStateOf(false) }
    val savedSortOptions = listOf("تاريخ الحفظ", "رقم القضية", "الطاعن", "المطعون ضده", "الحالة", "جهة الورود")
    val sortedSaved = remember(saved, savedSortBy, savedSortAscending) {
        val ordered = when (savedSortBy) {
            "رقم القضية" -> saved.sortedBy { it.issueNumber }
            "الطاعن" -> saved.sortedBy { it.appellantName }
            "المطعون ضده" -> saved.sortedBy { it.againstAppellantName }
            "الحالة" -> saved.sortedBy { it.statusLabel }
            "جهة الورود" -> saved.sortedBy { it.arrivalSide }
            else -> saved.sortedBy { it.savedAt }
        }
        if (savedSortAscending) ordered else ordered.asReversed()
    }

    fun exportDetail(issue: AdenCassationIssue) {
        if (exporting) return
        exporting = true
        scope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    OnlineExporter.buildAdenCassationPdf(context, issue, "", officeName, officePhone)
                }
                Exporter.share(context, file, "application/pdf")
            } catch (e: Exception) {
                snackbarHost.showSnackbar(context.getString(R.string.directory_export_error, e.message ?: context.getString(R.string.directory_unexpected_error)))
            } finally {
                exporting = false
            }
        }
    }

    fun exportSaved(c: SavedAdenCassation) {
        if (exporting) return
        exporting = true
        scope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    OnlineExporter.buildSavedAdenCassationPdf(context, c, officeName, officePhone)
                }
                Exporter.share(context, file, "application/pdf")
            } catch (e: Exception) {
                snackbarHost.showSnackbar(context.getString(R.string.directory_export_error, e.message ?: context.getString(R.string.directory_unexpected_error)))
            } finally {
                exporting = false
            }
        }
    }

    fun exportAllSaved() {
        if (exporting || saved.isEmpty()) return
        exporting = true
        scope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    OnlineExporter.buildSavedAdenCassationsListPdf(context, sortedSaved, officeName, officePhone)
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
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.aden_screen_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.directory_back_cd))
                    }
                },
                actions = {
                    IconButton(onClick = { openUrl(context, OnlineRepository.ADEN_SEARCH_URL) }) {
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
                        stringResource(R.string.aden_empty_saved_title),
                        stringResource(R.string.aden_empty_saved_subtitle),
                    )
                } else {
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
                            onClick = { exportAllSaved() },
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
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(sortedSaved, key = { it.id }) { c ->
                            SavedAdenCassationCard(
                                item = c,
                                refreshing = refreshingId == c.remoteId,
                                onClick = { vm.openSavedAdenDetail(c) },
                                onCopy = {
                                    clipboard.setText(AnnotatedString(OnlineExporter.savedAdenCassationClipboardText(c)))
                                    Toast.makeText(context, context.getString(R.string.aden_copy_case_toast), Toast.LENGTH_SHORT).show()
                                },
                                onExport = { exportSaved(c) },
                                onRefresh = { vm.refreshSavedAdenCassation(c) },
                                onNote = { noteTarget = c },
                                onDelete = { deleteTarget = c },
                            )
                        }
                    }
                }
            } else {
                Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        OutlinedTextField(
                            value = appellant,
                            onValueChange = vm::setAdenAppellant,
                            modifier = Modifier.fillMaxWidth(),
                            label = { com.josephlawyer.app.office.components.InputFieldLabel(stringResource(R.string.aden_appellant_search_label)) },
                            placeholder = { Text(stringResource(R.string.aden_name_placeholder)) },
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Default.PersonSearch, contentDescription = null) },
                            trailingIcon = {
                                if (appellant.isNotEmpty()) {
                                    IconButton(onClick = { vm.setAdenAppellant("") }) {
                                        Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.aden_clear_cd))
                                    }
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = against,
                            onValueChange = vm::setAdenAgainst,
                            modifier = Modifier.fillMaxWidth(),
                            label = { com.josephlawyer.app.office.components.InputFieldLabel(stringResource(R.string.aden_against_search_label)) },
                            placeholder = { Text(stringResource(R.string.aden_name_placeholder)) },
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Default.PersonSearch, contentDescription = null) },
                            trailingIcon = {
                                if (against.isNotEmpty()) {
                                    IconButton(onClick = { vm.setAdenAgainst("") }) {
                                        Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.aden_clear_cd))
                                    }
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = {
                                keyboard?.hide()
                                vm.searchAdenCassation()
                            }),
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            stringResource(R.string.aden_search_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = {
                                    keyboard?.hide()
                                    vm.searchAdenCassation()
                                },
                                modifier = Modifier.weight(1f),
                                enabled = state !is NetState.Loading,
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.directory_search_button))
                            }
                            OutlinedButton(
                                onClick = { vm.clearAdenCassation() },
                                shape = RoundedCornerShape(14.dp),
                            ) { Text(stringResource(R.string.directory_new_search_button)) }
                        }
                    }
                }

                SearchHistoryRow(
                    history = history,
                    onSelect = {
                        keyboard?.hide()
                        vm.searchAdenCassationWith(it)
                    },
                    onRemove = { vm.removeAdenCassationHistory(it) },
                    onClearAll = { vm.clearAdenCassationHistory() },
                )

                when (val s = state) {
                    is NetState.Idle -> EmptyState(
                        Icons.Default.Gavel,
                        stringResource(R.string.aden_screen_title),
                        stringResource(R.string.aden_intro_subtitle),
                    )

                    is NetState.Loading -> LoadingBox(stringResource(R.string.aden_loading_search))

                    is NetState.Error -> ErrorBox(s.message) { vm.searchAdenCassation() }

                    is NetState.Success -> {
                        val page = s.data
                        if (page.results.isEmpty()) {
                            EmptyState(
                                Icons.Default.Gavel,
                                stringResource(R.string.aden_empty_results_title),
                                stringResource(R.string.aden_empty_results_subtitle),
                            )
                        } else {
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        stringResource(R.string.aden_results_title),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(Modifier.weight(1f))
                                    Text(
                                        stringResource(R.string.aden_results_count, minOf(visibleResultLimit, page.results.size), page.results.size),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.secondary,
                                    )
                                }

                                LazyColumn(
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    val visibleResults = page.results.take(visibleResultLimit)
                                    items(visibleResults, key = { it.id }) { r ->
                                        AdenCassationCard(
                                            r = r,
                                            isSaved = saved.any { it.remoteId == r.id },
                                            onClick = { vm.openAdenDetail(r) },
                                        )
                                    }
                                    if (visibleResults.size < page.results.size) {
                                        item {
                                            val currentPage = (visibleResults.size + 19) / 20
                                            val totalPages = (page.results.size + 19) / 20
                                            OutlinedButton(
                                                onClick = { visibleResultLimit += 20 },
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = RoundedCornerShape(14.dp),
                                            ) {
                                                Text(stringResource(R.string.aden_load_more, currentPage, totalPages))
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

    val d = detail
    if (detailOpen && d != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { vm.closeAdenDetail() },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
        ) {
            Box(Modifier.fillMaxWidth().heightIn(min = 420.dp)) {
                AdenCassationDetailSheet(
                    d = d,
                    isSaved = saved.any { it.remoteId == d.id },
                    exporting = exporting,
                    onToggleSave = { vm.toggleSaveAdenCassation(d) },
                    onExport = { exportDetail(d) },
                )
            }
        }
    }

    deleteTarget?.let { target ->
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surface,
            onDismissRequest = { deleteTarget = null },
            icon = { Icon(Icons.Default.Delete, contentDescription = null) },
            title = { Text(stringResource(R.string.directory_delete_saved_title)) },
            text = {
                Text(stringResource(R.string.aden_delete_saved_message, target.issueNumber.ifBlank { target.remoteId.toString() }))
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteSavedAdenCassation(target)
                    deleteTarget = null
                }) { Text(stringResource(R.string.common_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }

    noteTarget?.let { target ->
        var noteText by remember(target.id) {
            mutableStateOf(vm.adenCassationNoteDrafts[target.id] ?: target.note)
        }
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surface,
            onDismissRequest = {
                vm.adenCassationNoteDrafts[target.id] = noteText
                noteTarget = null
            },
            title = {
                Text(stringResource(R.string.aden_note_dialog_title, target.issueNumber.ifBlank { target.remoteId.toString() }))
            },
            text = {
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it; vm.adenCassationNoteDrafts[target.id] = it },
                    label = { com.josephlawyer.app.office.components.InputFieldLabel(stringResource(R.string.directory_note_field_label)) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.updateSavedAdenCassationNote(target, noteText)
                    vm.adenCassationNoteDrafts.remove(target.id)
                    noteTarget = null
                }) { Text(stringResource(R.string.common_save)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    vm.adenCassationNoteDrafts[target.id] = noteText
                    noteTarget = null
                }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }
}

@Composable
private fun AdenCassationCard(r: AdenCassationIssue, isSaved: Boolean, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val statusColor = if (r.isPending) MaterialTheme.colorScheme.tertiary
                else MaterialTheme.colorScheme.secondary
                Surface(
                    color = statusColor.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(50),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            if (r.isPending) Icons.Default.HourglassTop else Icons.Default.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = statusColor,
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            r.statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                if (r.issueNumber.isNotBlank()) {
                    Text(
                        stringResource(R.string.aden_issue_number, r.issueNumber),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (isSaved) {
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        Icons.Default.Bookmark,
                        contentDescription = stringResource(R.string.directory_saved_cd),
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            AdenPartyRow(stringResource(R.string.aden_appellant_label), r.appellantName, MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(8.dp))
            AdenPartyRow(stringResource(R.string.aden_against_label), r.againstAppellantName, MaterialTheme.colorScheme.tertiary)
            if (r.issueType.isNotBlank() || r.arrivalDateM.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    listOfNotNull(
                        r.issueType.takeIf { it.isNotBlank() },
                        r.arrivalDateM.takeIf { it.isNotBlank() }?.let { stringResource(R.string.aden_arrival_prefix, it) },
                        r.arrivalSide.takeIf { it.isNotBlank() },
                    ).joinToString(" — "),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.directory_details_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.align(Alignment.End),
            )
        }
    }
}

@Composable
private fun AdenPartyRow(label: String, value: String, accent: Color) {
    Column {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            value.ifBlank { "—" },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AdenCassationDetailSheet(
    d: AdenCassationIssue,
    isSaved: Boolean,
    exporting: Boolean,
    onToggleSave: () -> Unit,
    onExport: () -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .navigationBarsPadding()
            .padding(bottom = 20.dp),
    ) {
        Text(
            stringResource(R.string.aden_detail_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(14.dp))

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

        DetailSection(stringResource(R.string.aden_parties_section)) {
            DetailLine(Icons.Default.PersonSearch, stringResource(R.string.aden_appellant_label), d.appellantName.ifBlank { "—" })
            DetailLine(Icons.Default.PersonSearch, stringResource(R.string.aden_against_label), d.againstAppellantName.ifBlank { "—" })
        }

        Spacer(Modifier.height(14.dp))

        DetailSection(stringResource(R.string.aden_registration_section)) {
            DetailLine(Icons.Default.Numbers, stringResource(R.string.aden_issue_number_label), d.issueNumber.ifBlank { "—" })
            DetailLine(Icons.Default.Category, stringResource(R.string.aden_issue_type_label), d.issueType.ifBlank { "—" })
            DetailLine(Icons.Default.CalendarMonth, stringResource(R.string.aden_arrival_date_label), d.arrivalDateM.ifBlank { "—" })
            DetailLine(Icons.Default.Gavel, stringResource(R.string.aden_arrival_side_label), d.arrivalSide.ifBlank { "—" })
            if (d.releaseDateM.isNotBlank()) {
                DetailLine(Icons.Default.CalendarMonth, stringResource(R.string.aden_issuance_date_label), d.releaseDateM)
            }
            if (d.sentTo.isNotBlank()) {
                DetailLine(Icons.Default.Send, stringResource(R.string.aden_sent_to_label), d.sentTo)
            }
        }

        Spacer(Modifier.height(16.dp))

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
                Text(if (isSaved) stringResource(R.string.directory_saved_cd) else stringResource(R.string.directory_save_button), maxLines = 1, softWrap = false)
            }
            OutlinedButton(
                onClick = {
                    clipboard.setText(AnnotatedString(OnlineExporter.adenCassationClipboardText(d)))
                    Toast.makeText(context, context.getString(R.string.aden_copy_case_toast), Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                contentPadding = actionButtonPadding,
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.directory_copy_button), maxLines = 1, softWrap = false)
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
                Text(stringResource(R.string.directory_pdf_button), maxLines = 1, softWrap = false)
            }
        }

        Spacer(Modifier.height(10.dp))

        OutlinedButton(
            onClick = { openUrl(context, OnlineRepository.ADEN_SEARCH_URL) },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
        ) {
            Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.aden_open_site_button))
        }
    }
}

@Composable
private fun SavedAdenCassationCard(
    item: SavedAdenCassation,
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
                    stringResource(R.string.aden_issue_number, item.issueNumber.ifBlank { item.remoteId.toString() }),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold,
                )
            }

            Spacer(Modifier.height(10.dp))
            AdenPartyRow(stringResource(R.string.aden_appellant_label), item.appellantName, MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(8.dp))
            AdenPartyRow(stringResource(R.string.aden_against_label), item.againstAppellantName, MaterialTheme.colorScheme.tertiary)

            if (item.issueType.isNotBlank() || item.arrivalDateM.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    listOfNotNull(
                        item.issueType.takeIf { it.isNotBlank() },
                        item.arrivalDateM.takeIf { it.isNotBlank() }?.let { stringResource(R.string.aden_arrival_prefix, it) },
                        item.arrivalSide.takeIf { it.isNotBlank() },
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
                stringResource(R.string.aden_saved_at, formatDate(item.savedAt)),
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
                IconButton(onClick = onRefresh, enabled = !refreshing) {
                    if (refreshing) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = stringResource(R.string.directory_refresh_cd),
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                IconButton(onClick = onNote) {
                    Icon(Icons.Default.EditNote, contentDescription = stringResource(R.string.directory_note_cd), modifier = Modifier.size(20.dp))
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
