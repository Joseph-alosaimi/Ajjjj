package com.josephlawyer.app.core.ui.components.shortcut

import android.content.Context
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.josephlawyer.app.R
import com.josephlawyer.app.library.alraaya.data.AlraayaCategory
import com.josephlawyer.app.library.alraaya.data.AlraayaRepository
import com.josephlawyer.app.library.encyclopedia.data.EncyclopediaRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * بيانات قانون فرعي للاختيار.
 */
data class LawOption(
    val route: String,
    val label: String,
)

/**
 * عقدة شجرة اختيار القانون: قسم رئيسي أو نوع أو قانون فرعي.
 */
data class LawPickerNode(
    val label: String,
    val route: String? = null,
    val children: List<LawPickerNode> = emptyList(),
    val encyclopediaAsset: String? = null,
    val encyclopediaNav: String? = null,
    val alraayaCategory: String? = null,
)

/**
 * شاشة اختصار قانون — تعرض 10 خانات ثابتة.
 * - الخانة الفارغة: أيقونة + وعبارة «إضافة قانون».
 * - الخانة المحفوظة: اسم القانون مع أزرار تعديل/حذف.
 * - عند الضغط على خانة محفوظة: ينتقل مباشرةً إلى صفحة القانون.
 * - عند الضغط على خانة فارغة: يفتح نافذة اختيار القانون.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LawShortcutScreen(
    viewModel: LawShortcutViewModel,
    onNavigateToLaw: (String) -> Unit,
) {
    val state by viewModel.shortcuts.collectAsStateWithLifecycle()
    val slots = state.slots

    var showPicker by remember { mutableStateOf(false) }
    var pickerSlotIndex by remember { mutableIntStateOf(-1) }

    var showDeleteDialog by remember { mutableStateOf(false) }
    var deleteSlotIndex by remember { mutableIntStateOf(-1) }

    val pickerTree = remember { lawShortcutPickerTree() }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        itemsIndexed(slots.take(10)) { index, shortcut ->
            ShortcutSlotCard(
                index = index,
                shortcut = shortcut,
                onClickEmpty = {
                    pickerSlotIndex = index
                    showPicker = true
                },
                onClickFilled = { route ->
                    onNavigateToLaw(route)
                },
                onEdit = {
                    pickerSlotIndex = index
                    showPicker = true
                },
                onDelete = {
                    deleteSlotIndex = index
                    showDeleteDialog = true
                },
            )
        }
    }

    if (showPicker) {
        // نافذة منبثقة وسط الشاشة بنفس تصميم نافذة الأعمال الإدارية (FormSheet)
        LawPickerDialog(
            roots = pickerTree,
            onDismiss = { showPicker = false },
            onSelect = { option ->
                viewModel.saveShortcut(
                    pickerSlotIndex,
                    LawShortcut(route = option.route, label = option.label),
                )
                showPicker = false
            },
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.shortcut_delete_title)) },
            text = { Text(stringResource(R.string.shortcut_delete_message)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.removeShortcut(deleteSlotIndex)
                    showDeleteDialog = false
                }) {
                    Text(stringResource(R.string.common_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }
}

@Composable
private fun ShortcutSlotCard(
    index: Int,
    shortcut: LawShortcut?,
    onClickEmpty: () -> Unit,
    onClickFilled: (String) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (shortcut != null)
                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
            else
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        if (shortcut == null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onClickEmpty)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    Icons.Default.Add,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.shortcut_add_law),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium,
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onClickFilled(shortcut.route) }
                    .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Default.BookmarkAdded,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = shortcut.label,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onEdit) {
                    Icon(
                        Icons.Default.Edit,
                        contentDescription = stringResource(R.string.shortcut_edit),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = stringResource(R.string.common_delete),
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

/**
 * نافذة اختيار القانون — منبثقة في وسط الشاشة بنفس تصميم نافذة الأعمال الإدارية:
 * سطح بزوايا مستديرة (24dp)، عنوان مع أيقونة، فاصل، محتوى قابل للتمرير، ثم زر
 * الإلغاء مثبتًا في أسفل النافذة.
 */
@Composable
private fun LawPickerDialog(
    roots: List<LawPickerNode>,
    onDismiss: () -> Unit,
    onSelect: (LawOption) -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
        ),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 24.dp)
                    .heightIn(max = 640.dp)
                    .navigationBarsPadding(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Gavel,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.shortcut_select_law),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                    ) {
                        items(roots.size) { index ->
                            val node = roots[index]
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            ) {
                                PickerNodeRow(node = node, depth = 0, onSelect = onSelect)
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.common_cancel))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerNodeRow(
    node: LawPickerNode,
    depth: Int,
    onSelect: (LawOption) -> Unit,
) {
    val context = LocalContext.current
    var expanded by remember(node.label, node.route, node.encyclopediaAsset, node.alraayaCategory) { mutableStateOf(false) }
    var loadedChildren by remember(node.label, node.route, node.encyclopediaAsset, node.alraayaCategory) {
        mutableStateOf(node.children)
    }
    var loading by remember(node.label, node.route) { mutableStateOf(false) }
    val hasLoader = node.encyclopediaAsset != null || node.alraayaCategory != null
    val displayChildren = if (loadedChildren.isNotEmpty()) loadedChildren else node.children
    val hasNested = displayChildren.isNotEmpty() || hasLoader

    LaunchedEffect(expanded, hasLoader) {
        if (expanded && hasLoader && loadedChildren.isEmpty()) {
            loading = true
            loadedChildren = loadPickerChildren(context, node)
            loading = false
        }
    }

    val canSelectSelf = node.route != null && displayChildren.isEmpty() && !loading
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Color.Transparent,
    ) {
        ListItem(
            headlineContent = {
                Text(
                    text = node.label,
                    style = if (depth == 0) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
                    fontWeight = if (depth == 0) FontWeight.Bold else FontWeight.Medium,
                    color = if (depth == 0) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                )
            },
            leadingContent = {
                if (depth == 0) {
                    Icon(
                        imageVector = if (node.label.contains("الراية")) Icons.Default.MenuBook else Icons.Default.Gavel,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                } else {
                    Spacer(Modifier.width((12 * depth).dp))
                }
            },
            trailingContent = {
                when {
                    loading -> CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    hasNested -> Icon(
                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    else -> Icon(
                        Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            },
            colors = ListItemDefaults.colors(
                containerColor = when {
                    // الجذور والأقسام الرئيسية: لون مميز دون تغيير مطلوب للجذور
                    depth == 0 -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    // القوائم الفرعية (أقسام مثل المدنية): لون ثانوي
                    hasNested -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)
                    // القوانين المحددة النهائية: خلفية بيضاء
                    else -> Color.White
                },
            ),
            modifier = Modifier.clickable {
                when {
                    loading -> Unit
                    hasNested -> expanded = !expanded
                    canSelectSelf -> onSelect(LawOption(node.route!!, node.label))
                }
            },
        )
    }

    AnimatedVisibility(
        visible = expanded,
        enter = expandVertically(),
        exit = shrinkVertically(),
    ) {
        Column {
            displayChildren.forEach { child ->
                PickerNodeRow(node = child, depth = depth + 1, onSelect = onSelect)
            }
            if (!loading && displayChildren.isEmpty() && canSelectSelf) {
                ListItem(
                    headlineContent = {
                        Text(
                            text = node.label,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    },
                    trailingContent = {
                        Icon(
                            Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    colors = ListItemDefaults.colors(
                        containerColor = Color.White,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(LawOption(node.route!!, node.label)) }
                        .padding(start = 20.dp),
                )
            }
        }
    }
}

private fun lawShortcutPickerTree(): List<LawPickerNode> = listOf(
    LawPickerNode(
        label = "القوانين اليمنية",
        children = listOf(
            yemeniCollection("القوانين المدنية", "encyclopedia/civil-laws", "Civil_laws.json"),
            yemeniCollection("القوانين التجارية", "encyclopedia/commercial-laws", "Commercial_laws.json"),
            yemeniCollection("القوانين الجنائية", "encyclopedia/criminal-laws", "Criminal_laws.json"),
            yemeniCollection("قوانين العمل", "encyclopedia/laws-labor", "laws_labor.json"),
            yemeniCollection("القوانين القضائية", "encyclopedia/judicial-laws", "Administrative_judicial_laws.json"),
            LawPickerNode(
                label = "القوانين الدستورية والإدارية",
                route = "encyclopedia/administrative-laws",
                children = listOf(
                    yemeniCollection(
                        "الدستورية والسيادية",
                        "encyclopedia/administrative-laws/constitutional-sovereign",
                        "Administrative_constitutional_sovereign_laws.json",
                    ),
                    yemeniCollection(
                        "الأمنية والعسكرية",
                        "encyclopedia/administrative-laws/security-military",
                        "Administrative_security_military_laws.json",
                    ),
                    yemeniCollection(
                        "المالية والاقتصادية",
                        "encyclopedia/administrative-laws/financial",
                        "Administrative_financial_laws.json",
                    ),
                    yemeniCollection(
                        "الجمركية والضريبية",
                        "encyclopedia/administrative-laws/customs-tax",
                        "Administrative_customs_tax_laws.json",
                    ),
                    yemeniCollection(
                        "الخدمية والإعلامية",
                        "encyclopedia/administrative-laws/service-media",
                        "Administrative_service_media_laws.json",
                    ),
                    yemeniCollection(
                        "الصحية والتعليمية",
                        "encyclopedia/administrative-laws/health-education",
                        "Administrative_health_education_laws.json",
                    ),
                ),
            ),
            LawPickerNode(label = "القواعد القضائية", route = "encyclopedia/judicial-rules"),
        ),
    ),
    LawPickerNode(
        label = "موسوعة الراية",
        children = listOf(
            alraayaCollection("شروح القوانين المدنية", "CIVIL", "alraaya/civil"),
            alraayaCollection("شروح القوانين الجنائية", "CRIMINAL", "alraaya/criminal"),
            alraayaCollection("القواعد القضائية المصرية", "JUDICIAL_RULES", "alraaya/judicial-rules"),
            yemeniCollection("العقود القانونية المصرية", "alraaya/legal-contracts", "Legal_contracts.json"),
        ),
    ),
)

private fun yemeniCollection(label: String, nav: String, asset: String) = LawPickerNode(
    label = label,
    route = nav,
    encyclopediaAsset = asset,
    encyclopediaNav = nav,
)

private fun alraayaCollection(label: String, category: String, fallbackRoute: String) = LawPickerNode(
    label = label,
    route = fallbackRoute,
    alraayaCategory = category,
)

private suspend fun loadPickerChildren(context: Context, node: LawPickerNode): List<LawPickerNode> =
    withContext(Dispatchers.IO) {
        try {
            val asset = node.encyclopediaAsset
            val nav = node.encyclopediaNav
            if (asset != null && nav != null) {
                val repo = EncyclopediaRepository(context)
                var docs = repo.documents(asset, "")
                if (docs.isEmpty()) {
                    repo.ensureImported(asset)
                    docs = repo.documents(asset, "")
                }
                return@withContext docs.map { doc ->
                    LawPickerNode(
                        label = doc.name,
                        route = "$nav?open=${Uri.encode(doc.name)}",
                    )
                }
            }
            val catName = node.alraayaCategory
            if (catName != null) {
                val cat = AlraayaCategory.entries.find { it.name == catName } ?: return@withContext emptyList()
                val repo = AlraayaRepository(context)
                var laws = repo.lawsByCategory(cat)
                if (laws.isEmpty()) {
                    repo.ensureCategoryImported(cat)
                    laws = repo.lawsByCategory(cat)
                }
                return@withContext laws.map { law ->
                    LawPickerNode(
                        label = com.josephlawyer.app.library.alraaya.data.formatAlraayaLawName(law.lawName),
                        route = "alraaya/${cat.name}/byname/${Uri.encode(law.lawName)}",
                    )
                }
            }
            emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }
