package com.josephlawyer.app.library.encyclopedia
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TextSnippet
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import com.josephlawyer.app.R
import com.josephlawyer.app.online.data.SavedLawArticle
import com.josephlawyer.app.library.encyclopedia.data.LawArticle
import com.josephlawyer.app.library.encyclopedia.data.LawDocumentSummary
import com.josephlawyer.app.library.encyclopedia.data.LawIndexOption
import com.josephlawyer.app.library.encyclopedia.data.containsNormalizedLawQuery
import com.josephlawyer.app.library.encyclopedia.data.issueReferenceLabel
import com.josephlawyer.app.library.encyclopedia.data.previewForCard
import com.josephlawyer.app.library.encyclopedia.data.resolvedDisplayLabel
import com.josephlawyer.app.library.encyclopedia.data.withoutLawSymbols
import kotlin.math.roundToInt
import com.josephlawyer.app.office.components.InputFieldLabel

private val AMENDMENT_REFERENCE_PATTERN = Regex("←\\s*⦃([\\s\\S]*?)⦄\\s*\\.?\\s*→")
private val AMENDMENT_REFERENCE_COLOR = Color(0xFF1B5E20)

@Composable
private fun AmendmentAwareLawText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
) {
    val annotatedText = remember(text) {
        buildAnnotatedString {
            append(text)
            AMENDMENT_REFERENCE_PATTERN.findAll(text).forEach { match ->
                val enclosedText = match.groups[1]?.value.orEmpty().trim()
                val wordCount = enclosedText.split(Regex("\\s+")).count { it.isNotBlank() }
                if (wordCount <= 20) {
                    val closeBrace = match.range.first + match.value.lastIndexOf('⦄')
                    val rightArrow = match.range.first + match.value.lastIndexOf('→')
                    addStyle(SpanStyle(color = AMENDMENT_REFERENCE_COLOR), match.range.first, closeBrace + 1)
                    addStyle(SpanStyle(color = AMENDMENT_REFERENCE_COLOR), rightArrow, rightArrow + 1)
                }
            }
        }
    }
    Text(
        text = annotatedText,
        style = style,
        modifier = modifier,
        maxLines = maxLines,
        overflow = overflow,
    )
}

@Composable
fun LawsSummaryCard(
    total: Int,
    lawCount: Int,
    title: String,
    subtitle: String,
    unitLabel: String = "نص",
) {
    Surface(shadowElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(44.dp).background(MaterialTheme.colorScheme.tertiaryContainer, RoundedCornerShape(13.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.LibraryBooks, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(lawCount.toString(), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                Text("$total $unitLabel", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun LawSearchCard(
    initialQuery: String,
    label: String,
    onSearch: (String) -> Unit,
) {
    var draft by rememberSaveable(initialQuery) { mutableStateOf(initialQuery) }
    val keyboard = LocalSoftwareKeyboardController.current
    fun submitSearch() {
        keyboard?.hide()
        onSearch(draft.trim())
    }
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                label = { com.josephlawyer.app.office.components.InputFieldLabel(label) },
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 18.sp),
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (draft.isNotBlank()) IconButton(onClick = { draft = ""; onSearch("") }) {
                        Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.laws_component_clear_cd))
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { submitSearch() }),
                modifier = Modifier.weight(1f).height(56.dp),
            )
            Spacer(Modifier.width(6.dp))
            FilledTonalButton(
                onClick = { submitSearch() },
                modifier = Modifier.height(56.dp),
            ) {
                Icon(Icons.Default.Search, contentDescription = stringResource(R.string.laws_component_search_cd))
            }
        }
    }
}

@Composable
fun LawDocumentCard(
    document: LawDocumentSummary,
    onOpen: () -> Unit,
    unitLabel: String = "نص",
    metaLine: String? = null,
    useContractsIcon: Boolean = false,
) {
    val resolvedMeta = metaLine ?: document.issueReferenceLabel()
    Card(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = RoundedCornerShape(18.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(46.dp).background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(13.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (useContractsIcon) Icons.Default.Article else Icons.Default.AccountBalance,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(document.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Text(
                    resolvedMeta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(5.dp))
                Text("${document.count} $unitLabel", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = MaterialTheme.colorScheme.outline)
        }
    }
}

@Composable
fun LawIndexPicker(
    selectedKey: String,
    options: List<LawIndexOption>,
    onSelected: (String) -> Unit,
    allLabel: String = "كل الفهرس",
    buttonPrefix: String = "الفهرس",
    dialogTitle: String = "فهرس القانون",
    dialogSubtitle: String = "وسّع الأبواب والفصول أو ابحث داخل الفهرس",
    searchPlaceholder: String = "بحث في عناوين الفهرس",
    clearSearchCd: String = "مسح بحث الفهرس",
    noMatchLabel: String = "لا توجد عناوين مطابقة",
) {
    var visible by remember { mutableStateOf(false) }
    var indexQuery by rememberSaveable { mutableStateOf("") }
    var expandedKeys by remember(options) { mutableStateOf<Set<String>>(emptySet()) }
    val selected = options.firstOrNull { it.key == selectedKey }?.title ?: allLabel
    val separator = " / "
    fun parentKey(key: String): String = key.substringBeforeLast(separator, "")
    val childrenByParent = remember(options) {
        options.filter { it.depth > 0 }.groupBy { parentKey(it.key) }
    }

    OutlinedButton(
        onClick = { visible = true },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Icon(Icons.Default.FilterList, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text("$buttonPrefix: $selected", maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Icon(Icons.Default.KeyboardArrowDown, contentDescription = null)
    }

    if (visible) {
        LaunchedEffect(selectedKey) {
            if (selectedKey != "الكل") {
                val ancestors = generateSequence(parentKey(selectedKey)) { key ->
                    parentKey(key).takeIf { it.isNotBlank() }
                }.filter { it.isNotBlank() }.toSet()
                expandedKeys = expandedKeys + ancestors
            }
        }

        val visibleOptions = remember(options, indexQuery, expandedKeys) {
            if (indexQuery.isBlank()) {
                options.filter { option ->
                    option.depth == 0 || option.depth == 1 ||
                        generateSequence(parentKey(option.key)) { key ->
                            parentKey(key).takeIf { it.isNotBlank() }
                        }.filter { it.isNotBlank() }.all { it in expandedKeys }
                }
            } else {
                val matches = options.filter { option ->
                    option.depth > 0 && (option.title.containsNormalizedLawQuery(indexQuery) ||
                        option.key.containsNormalizedLawQuery(indexQuery))
                }
                val keysToShow = buildSet {
                    add("الكل")
                    matches.forEach { match ->
                        add(match.key)
                        var parent = parentKey(match.key)
                        while (parent.isNotBlank()) {
                            add(parent)
                            parent = parentKey(parent)
                        }
                    }
                }
                options.filter { it.key in keysToShow }
            }
        }

        Dialog(onDismissRequest = { visible = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Card(
                modifier = Modifier.fillMaxWidth().fillMaxHeight(0.86f).padding(16.dp),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(dialogTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(dialogSubtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { visible = false }) { Icon(Icons.Default.Close, contentDescription = stringResource(R.string.laws_component_close_cd)) }
                    }
                    OutlinedTextField(
                        value = indexQuery,
                        onValueChange = { indexQuery = it },
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        placeholder = { Text(searchPlaceholder) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (indexQuery.isNotBlank()) IconButton(onClick = { indexQuery = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = clearSearchCd)
                            }
                        },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium,
                    )
                    HorizontalDivider()
                    if (visibleOptions.size == 1 && indexQuery.isNotBlank()) {
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text(noMatchLabel, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        LazyColumn(Modifier.weight(1f)) {
                            items(visibleOptions, key = { it.key }) { option ->
                                val hasChildren = childrenByParent[option.key].orEmpty().isNotEmpty()
                                val expanded = option.key in expandedKeys
                                Surface(
                                    onClick = { onSelected(option.key); visible = false },
                                    color = if (selectedKey == option.key) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = (8 + (option.depth - 1).coerceAtLeast(0) * 18).dp, end = 6.dp, top = 3.dp, bottom = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        if (hasChildren && indexQuery.isBlank()) {
                                            IconButton(
                                                onClick = {
                                                    expandedKeys = if (expanded) expandedKeys - option.key else expandedKeys + option.key
                                                },
                                                modifier = Modifier.size(40.dp),
                                            ) {
                                                Icon(
                                                    if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                                    contentDescription = if (expanded) stringResource(R.string.laws_component_collapse_cd) else stringResource(R.string.laws_component_expand_cd),
                                                )
                                            }
                                        } else {
                                            Icon(Icons.Default.ChevronLeft, contentDescription = null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(40.dp).padding(10.dp))
                                        }
                                        Text(
                                            option.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (selectedKey == option.key || option.depth <= 1) FontWeight.Bold else FontWeight.Normal,
                                            modifier = Modifier.weight(1f).padding(vertical = 10.dp),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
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

@Composable
fun LawArticleCard(
    article: LawArticle,
    isSaved: Boolean,
    onOpen: () -> Unit,
    onCopy: () -> Unit,
    onSave: () -> Unit,
    onNote: () -> Unit,
) {
    Card(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = RoundedCornerShape(18.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    run {
                        val full = article.pathLabel.ifBlank { article.documentTitle }
                        val parts = full.split('.', '·', '،', '/').map { it.trim() }.filter { it.isNotEmpty() }
                        parts.lastOrNull() ?: full
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onSave) {
                    Icon(if (isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder, contentDescription = stringResource(R.string.laws_component_save_cd), tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = onNote) { Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.laws_component_note_cd), tint = MaterialTheme.colorScheme.tertiary) }
                IconButton(onClick = onCopy) { Icon(Icons.Default.ContentCopy, contentDescription = stringResource(R.string.laws_component_copy_cd)) }
            }
            AmendmentAwareLawText(
                text = article.body.previewForCard(),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 5,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                AssistChip(
                    onClick = onOpen,
                    label = { Text(article.resolvedDisplayLabel()) },
                    leadingIcon = { Icon(Icons.Default.TextSnippet, contentDescription = null, modifier = Modifier.size(16.dp)) },
                )
                if (article.markedModified) {
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                        contentColor = MaterialTheme.colorScheme.error,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                    ) {
                        Text(
                            stringResource(R.string.laws_component_modified_badge),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SavedLawCard(
    article: SavedLawArticle,
    onOpen: () -> Unit,
    onCopy: () -> Unit,
    onNote: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = RoundedCornerShape(18.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Bookmark, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Spacer(Modifier.width(8.dp))
                Text(article.articleLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                IconButton(onClick = onNote) { Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.laws_component_note_cd)) }
                IconButton(onClick = onCopy) { Icon(Icons.Default.ContentCopy, contentDescription = stringResource(R.string.laws_component_copy_cd)) }
                TextButton(onClick = onDelete) { Text(stringResource(R.string.laws_component_delete_cd), color = MaterialTheme.colorScheme.error) }
            }
            if (article.note.isNotBlank()) Text(stringResource(R.string.laws_component_note_value, article.note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
            Spacer(Modifier.height(7.dp))
            AmendmentAwareLawText(
                text = article.body.previewForCard(),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun LawArticleDialog(
    article: LawArticle,
    isSaved: Boolean,
    onDismiss: () -> Unit,
    onCopy: () -> Unit,
    onSave: () -> Unit,
    onNote: () -> Unit,
    pathSectionTitle: String = "المسار التشريعي",
    bodySectionTitle: String = "نص المادة",
    closeDetailsLabel: String = "إغلاق التفاصيل",
    savedChipLabel: String = "محفوظ",
    saveChipLabel: String = "حفظ",
    noteChipLabel: String = "ملاحظة",
    copyChipLabel: String = "نسخ",
    showPathSection: Boolean = true,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Card(
            modifier = Modifier.fillMaxWidth().fillMaxHeight(0.92f).padding(12.dp),
            shape = RoundedCornerShape(20.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(Modifier.background(MaterialTheme.colorScheme.surface)) {
                Surface(color = MaterialTheme.colorScheme.primaryContainer) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Article, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(article.resolvedDisplayLabel(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(article.documentTitle.withoutLawSymbols(), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = stringResource(R.string.laws_component_close_cd)) }
                    }
                }
                Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = onSave, modifier = Modifier.weight(1f)) {
                        Icon(if (isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp)); Text(if (isSaved) savedChipLabel else saveChipLabel)
                    }
                    OutlinedButton(onClick = onNote, modifier = Modifier.weight(1f)) { Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text(noteChipLabel) }
                    FilledTonalButton(onClick = onCopy, modifier = Modifier.weight(1f)) { Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text(copyChipLabel) }
                }
                HorizontalDivider()
                LazyColumn(Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (showPathSection && (article.pathLabel.isNotBlank() || article.documentTitle.isNotBlank())) item {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(18.dp),
                            shadowElevation = 2.dp,
                        ) {
                            Column(Modifier.padding(16.dp)) {
                                Text(pathSectionTitle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.height(6.dp))
                                Text(article.pathLabel.ifBlank { article.documentTitle.withoutLawSymbols() }, lineHeight = 23.sp)
                            }
                        }
                    }
                    item {
                        Text(bodySectionTitle, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(18.dp),
                            shadowElevation = 2.dp,
                        ) {
                            SelectionContainer {
                                AmendmentAwareLawText(
                                    text = article.body.ifBlank { "—" },
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        color = MaterialTheme.colorScheme.onSurface,
                                        lineHeight = 30.sp,
                                    ),
                                    modifier = Modifier.padding(16.dp),
                                )
                            }
                        }
                    }
                }
                FilledTonalButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth().padding(12.dp)) { Text(closeDetailsLabel) }
            }
        }
    }
}

/** شريط انتقال مباشر؛ جميع المواد موجودة في LazyColumn فلا نحتاج تركيب آلاف البطاقات مسبقًا. */
@Composable
fun LawFastScrollbar(
    listState: LazyListState,
    articles: List<LawArticle>,
    articleStartIndex: Int,
    modifier: Modifier = Modifier,
    onJump: (Int) -> Unit,
) {
    if (articles.size < 2) return
    val density = LocalDensity.current
    var trackHeight by remember { mutableStateOf(1f) }
    val thumbHeight = 42.dp
    val thumbPx = with(density) { thumbHeight.toPx() }
    val current = (listState.firstVisibleItemIndex - articleStartIndex).coerceIn(0, articles.lastIndex)
    var preview by remember { mutableStateOf(false) }
    var previewIndex by remember { mutableIntStateOf(current) }
    var interaction by remember { mutableIntStateOf(0) }
    val width by animateDpAsState(if (preview) 10.dp else 6.dp, label = "thumb")
    val color by animateColorAsState(if (preview) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, label = "thumbColor")
    val offset = ((trackHeight - thumbPx).coerceAtLeast(0f) * current / articles.lastIndex).roundToInt()

    LaunchedEffect(interaction) {
        if (interaction > 0) {
            kotlinx.coroutines.delay(2_000)
            preview = false
        }
    }
    fun jump(y: Float) {
        val index = ((y / trackHeight.coerceAtLeast(1f)).coerceIn(0f, 1f) * articles.lastIndex).roundToInt()
        previewIndex = index; preview = true; interaction += 1; onJump(index)
    }
    Box(modifier.fillMaxHeight().width(58.dp).padding(vertical = 20.dp), contentAlignment = Alignment.CenterEnd) {
        Box(
            Modifier.fillMaxHeight(.9f).width(38.dp)
                .onGloballyPositioned { trackHeight = it.size.height.toFloat().coerceAtLeast(1f) }
                .pointerInput(articles.size) {
                    detectVerticalDragGestures(
                        onDragStart = { /* لا قفز عند بداية اللمس — فقط عند السحب */ },
                        onVerticalDrag = { change, _ -> change.consume(); jump(change.position.y) },
                        onDragEnd = { interaction += 1 },
                    )
                },
            contentAlignment = Alignment.TopEnd,
        ) {
            Surface(Modifier.fillMaxHeight().width(2.dp), color = MaterialTheme.colorScheme.outlineVariant, shape = RoundedCornerShape(50)) {}
            Surface(Modifier.offset { IntOffset(0, offset) }.size(width, thumbHeight), color = color, shape = RoundedCornerShape(50)) {}
            AnimatedVisibility(visible = preview, modifier = Modifier.offset { IntOffset(-12, offset) }.align(Alignment.TopStart)) {
                Surface(color = MaterialTheme.colorScheme.inverseSurface, shape = RoundedCornerShape(10.dp), shadowElevation = 5.dp) {
                    Text(
                        articles.getOrNull(previewIndex)?.let { article ->
                            article.articleNumber.trim().ifBlank {
                                article.resolvedDisplayLabel()
                                    .replace("المادة", "")
                                    .replace("الماده", "")
                                    .trim()
                                    .removeSurrounding("(", ")")
                            }
                        }.orEmpty(),
                        color = MaterialTheme.colorScheme.inverseOnSurface,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.width(72.dp).padding(7.dp),
                    )
                }
            }
        }
    }
}

/**
 * شريط تمرير سريع عام — يقبل قائمة تسميات بدلاً من LawArticle.
 * يعمل بالسحب المستمر فقط (لا ينتقل عند النقرة الواحدة).
 */
@Composable
fun GenericFastScrollbar(
    listState: LazyListState,
    itemCount: Int,
    itemStartIndex: Int,
    labelAt: (Int) -> String,
    modifier: Modifier = Modifier,
    onJump: (Int) -> Unit,
) {
    if (itemCount < 2) return
    val density = LocalDensity.current
    var trackHeight by remember { mutableStateOf(1f) }
    val thumbHeight = 42.dp
    val thumbPx = with(density) { thumbHeight.toPx() }
    val lastIndex = itemCount - 1
    val current = (listState.firstVisibleItemIndex - itemStartIndex).coerceIn(0, lastIndex)
    var preview by remember { mutableStateOf(false) }
    var previewIndex by remember { mutableIntStateOf(current) }
    var interaction by remember { mutableIntStateOf(0) }
    val width by animateDpAsState(if (preview) 10.dp else 6.dp, label = "gthumb")
    val color by animateColorAsState(if (preview) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, label = "gthumbColor")
    val offset = ((trackHeight - thumbPx).coerceAtLeast(0f) * current / lastIndex.coerceAtLeast(1)).roundToInt()

    LaunchedEffect(interaction) {
        if (interaction > 0) { kotlinx.coroutines.delay(2_000); preview = false }
    }
    fun jump(y: Float) {
        val index = ((y / trackHeight.coerceAtLeast(1f)).coerceIn(0f, 1f) * lastIndex).roundToInt()
        previewIndex = index; preview = true; interaction += 1; onJump(index)
    }
    Box(modifier.fillMaxHeight().width(58.dp).padding(vertical = 20.dp), contentAlignment = Alignment.CenterEnd) {
        Box(
            Modifier.fillMaxHeight(.9f).width(38.dp)
                .onGloballyPositioned { trackHeight = it.size.height.toFloat().coerceAtLeast(1f) }
                .pointerInput(itemCount) {
                    detectVerticalDragGestures(
                        onDragStart = { },
                        onVerticalDrag = { change, _ -> change.consume(); jump(change.position.y) },
                        onDragEnd = { interaction += 1 },
                    )
                },
            contentAlignment = Alignment.TopEnd,
        ) {
            Surface(Modifier.fillMaxHeight().width(2.dp), color = MaterialTheme.colorScheme.outlineVariant, shape = RoundedCornerShape(50)) {}
            Surface(Modifier.offset { IntOffset(0, offset) }.size(width, thumbHeight), color = color, shape = RoundedCornerShape(50)) {}
            AnimatedVisibility(visible = preview, modifier = Modifier.offset { IntOffset(-12, offset) }.align(Alignment.TopStart)) {
                Surface(color = MaterialTheme.colorScheme.inverseSurface, shape = RoundedCornerShape(10.dp), shadowElevation = 5.dp) {
                    Text(
                        labelAt(previewIndex.coerceIn(0, lastIndex)),
                        color = MaterialTheme.colorScheme.inverseOnSurface,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp, lineHeight = 12.sp,
                        textAlign = TextAlign.Center, maxLines = 1,
                        modifier = Modifier.width(72.dp).padding(7.dp),
                    )
                }
            }
        }
    }
}
