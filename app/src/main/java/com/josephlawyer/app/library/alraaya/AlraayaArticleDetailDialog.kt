package com.josephlawyer.app.library.alraaya

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.josephlawyer.app.R
import com.josephlawyer.app.library.alraaya.data.AlraayaArticle
import kotlinx.coroutines.delay
import com.josephlawyer.app.office.components.InputFieldLabel
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

@Composable
internal fun AlraayaArticleDetailDialog(
    article: AlraayaArticle,
    isSaved: Boolean,
    isJudicialRule: Boolean,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    onCopy: () -> Unit,
) {
    var expandedSection by remember { mutableStateOf<String?>(null) }
    // === بحث بالنقر فقط (بدون بحث فوري لكل حرف) ===
    // sectionSearchDraft: قيمة حقل الكتابة اللحظية (تتحدّث مع كل حرف بلا أي كلفة حساب).
    // sectionSearchQuery: القيمة "المُعتمدة" التي يُبنى عليها البحث الفعلي (searchTerms/matches)،
    // ولا تتحدّث إلا عند الضغط على زر البحث الصريح أو زر البحث في الكيبورد. هذا يمنع
    // إعادة فحص نص المادة وكل الأقسام (وقد تكون آلاف الأحرف) عند كل ضغطة حرف، وهو ما
    // كان يُعلّق الشاشة ويُبطئ الجهاز.
    var sectionSearchDraft by remember { mutableStateOf("") }
    var sectionSearchQuery by remember { mutableStateOf("") }
    var sectionSearchActive by remember { mutableStateOf(false) }
    // مؤشر النتيجة الحالية ضمن كل نتائج البحث المتطابقة (للتنقل بينها)
    var currentMatchIndex by remember { mutableStateOf(0) }
    val contentListState = rememberLazyListState()
    val keyboardController = LocalSoftwareKeyboardController.current

    // === تتبّع مواضع النصوص المرسومة فعليًا للتنقل الدقيق داخل نتائج البحث ===
    // نص المادة له طالب "إحضار إلى العرض" واحد؛ وكل قسم (عند توسيعه) له طالبه الخاص
    // مربوطًا باسمه. TextLayoutResult يمنحنا الإحداثيات الدقيقة لأي نطاق أحرف داخل
    // النص المرسوم فعليًا، فنستطيع تمرير القائمة بدقة إلى موضع الكلمة المطابقة نفسها
    // بدل الاكتفاء بالتمرير إلى بداية الشريط فقط.
    var articleTextLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val articleBringRequester = remember { BringIntoViewRequester() }
    val sectionTextLayouts = remember { mutableStateMapOf<String, TextLayoutResult>() }
    val sectionBringRequesters = remember { mutableStateMapOf<String, BringIntoViewRequester>() }

    // ترتيب الأقسام الثابت
    val sectionOrder = remember { listOf("المذكرة الإيضاحية", "الأحكام القضائية", "شرح خبراء القانون", "الفقه الإسلامي") }
    val orderedSections = remember(article) {
        sectionOrder.mapNotNull { n -> article.sections[n]?.let { n to it } } +
            article.sections.filter { it.key !in sectionOrder }.toList()
    }

    // ثابت يميّز وحدة النص الأساسية ضمن نتائج البحث في النافذة.
    val articleTextUnitName = if (isJudicialRule) "نص القاعدة القضائية" else "نص المادة"

    // مصطلحات البحث المطبّعة
    val searchTerms = remember(sectionSearchQuery) {
        val q = sectionSearchQuery.trim()
        if (q.isEmpty()) emptyList()
        else normalizeIndexed(q).text.split(' ').filter { it.isNotBlank() }
    }

    // نطاقات التطابق داخل نص المادة نفسها (البحث في النافذة يشمل المادة + الأقسام)
    val articleTextRanges = remember(article.articleText, searchTerms) {
        if (searchTerms.isEmpty()) emptyList() else findMatchRanges(article.articleText, searchTerms)
    }

    // الأقسام الظاهرة = التي تحتوي على تطابق (عند البحث)، أو الكل بلا بحث
    val visibleSections = remember(orderedSections, searchTerms) {
        if (searchTerms.isEmpty()) orderedSections
        else orderedSections.filter { (_, body) -> findMatchRanges(body, searchTerms).isNotEmpty() }
    }

    // مواضع كل نتيجة: نص المادة أولًا (unitIndex = -1) ثم كل قسم ظاهر (unitIndex = فهرسه).
    val matches = remember(article.articleText, visibleSections, searchTerms, articleTextRanges) {
        if (searchTerms.isEmpty()) emptyList()
        else {
            val fromArticle = articleTextRanges.map { range -> Triple(-1, articleTextUnitName, range) }
            val fromSections = visibleSections.flatMapIndexed { sectionIdx, (name, body) ->
                findMatchRanges(body, searchTerms).map { range -> Triple(sectionIdx, name, range) }
            }
            fromArticle + fromSections
        }
    }

    // ضبط مؤشر النتيجة ضمن الحدود عند تغيّر عدد النتائج
    LaunchedEffect(matches.size) {
        if (currentMatchIndex >= matches.size) currentMatchIndex = 0
    }

    // عند تغيّر النتيجة الحالية: افتح قسمها وانتقل إلى موضع الكلمة المطابقة نفسها بالضبط
    // (وليس فقط إلى بداية الشريط) عبر BringIntoViewRequester + TextLayoutResult.
    LaunchedEffect(currentMatchIndex, matches) {
        val m = matches.getOrNull(currentMatchIndex) ?: return@LaunchedEffect
        if (m.first >= 0) {
            expandedSection = m.second
            // فهرس عنصر القائمة = 1 (نص المادة) + فهرس القسم الظاهر — تمرير تقريبي أولًا
            // لضمان تركيب (composition) عنصر القسم قبل قياس موضع النص بداخله.
            contentListState.animateScrollToItem(1 + m.first)
            // انتظار اكتمال حركة التوسّع (expandVertically) قبل قياس الموضع الدقيق،
            // وإلا قد يكون ارتفاع القسم لا يزال في منتصف الحركة فيُحسب الموضع خطأً.
            delay(360)
            val layout = sectionTextLayouts[m.second]
            val requester = sectionBringRequesters[m.second]
            if (layout != null && requester != null) {
                runCatching { requester.bringIntoView(layout.boundingRectForRange(m.third)) }
            }
        } else {
            // نتيجة داخل نص المادة نفسها → مرّر إلى أعلى القائمة ثم اضبط الموضع بدقة
            contentListState.animateScrollToItem(0)
            delay(60)
            val layout = articleTextLayout
            if (layout != null) {
                runCatching { articleBringRequester.bringIntoView(layout.boundingRectForRange(m.third)) }
            }
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Card(Modifier.fillMaxWidth().fillMaxHeight(0.92f).padding(12.dp), shape = RoundedCornerShape(20.dp), elevation = CardDefaults.cardElevation(2.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.background(MaterialTheme.colorScheme.surface)) {
                // رأس النافذة
                Surface(color = MaterialTheme.colorScheme.primaryContainer) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Article, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (isJudicialRule) article.articleNumber else stringResource(R.string.alraaya_article_label, article.articleNumber),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                stringResource(if (isJudicialRule) R.string.alraaya_judicial_rules_title else R.string.alraaya_screen_title),
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, stringResource(R.string.alraaya_close_cd)) }
                    }
                }
                // أزرار: حفظ + نسخ + بحث في الأقسام
                Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = onSave, modifier = Modifier.weight(1f)) {
                        Icon(if (isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp)); Text(if (isSaved) stringResource(R.string.alraaya_saved_button) else stringResource(R.string.alraaya_save_button))
                    }
                    FilledTonalButton(onClick = onCopy, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.ContentCopy, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp)); Text(stringResource(R.string.alraaya_copy_button))
                    }
                    OutlinedButton(
                        onClick = {
                            sectionSearchActive = !sectionSearchActive
                            if (!sectionSearchActive) { sectionSearchDraft = ""; sectionSearchQuery = "" }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.Search, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp)); Text(stringResource(R.string.alraaya_search_button))
                    }
                }
                // حقل البحث داخل النافذة (بنفس تنسيق مربع بحث العقود) + شريط التنقل بين النتائج
                // يبحث في نص المادة والمذكرة والأحكام والشرح والفقه معًا.
                // === بحث بالنقر فقط ===
                // الكتابة لا تُشغّل البحث بأي حال (sectionSearchDraft فقط)؛ البحث الفعلي
                // (تحديث sectionSearchQuery) لا يبدأ إلا بالنقر على أيقونة البحث الأمامية أو
                // بالضغط على زر البحث في لوحة المفاتيح (imeAction = Search)، فلا يتعلّق الجهاز
                // أثناء الكتابة مهما طال نص المادة والشروح.
                AnimatedVisibility(visible = sectionSearchActive) {
                    Column {
                        Card(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 4.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                fun commitSearch() {
                                    sectionSearchQuery = sectionSearchDraft
                                    currentMatchIndex = 0
                                    keyboardController?.hide()
                                }
                                OutlinedTextField(
                                    value = sectionSearchDraft,
                                    onValueChange = { sectionSearchDraft = it },
                                    label = { com.josephlawyer.app.office.components.InputFieldLabel(stringResource(if (isJudicialRule) R.string.alraaya_judicial_detail_search_label else R.string.alraaya_detail_search_label)) },
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 18.sp),
                                    leadingIcon = {
                                        IconButton(onClick = { commitSearch() }) {
                                            Icon(Icons.Default.Search, contentDescription = stringResource(R.string.alraaya_search_cd))
                                        }
                                    },
                                    trailingIcon = {
                                        if (sectionSearchDraft.isNotBlank()) IconButton(onClick = { sectionSearchDraft = ""; sectionSearchQuery = ""; currentMatchIndex = 0 }) {
                                            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.alraaya_clear_search_cd))
                                        }
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                    keyboardActions = KeyboardActions(onSearch = { commitSearch() }),
                                    modifier = Modifier.weight(1f).height(56.dp),
                                )
                            }
                        }
                        // عدّاد النتائج وأزرار الانتقال (السابق/التالي)
                        if (searchTerms.isNotEmpty()) {
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    if (matches.isEmpty()) stringResource(R.string.alraaya_empty_results_title)
                                    else stringResource(R.string.alraaya_search_result_count, currentMatchIndex + 1, matches.size),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (matches.isEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = { if (matches.isNotEmpty()) currentMatchIndex = (currentMatchIndex - 1 + matches.size) % matches.size },
                                    enabled = matches.size > 1,
                                ) { Icon(Icons.Default.KeyboardArrowUp, stringResource(R.string.alraaya_previous_result_cd)) }
                                IconButton(
                                    onClick = { if (matches.isNotEmpty()) currentMatchIndex = (currentMatchIndex + 1) % matches.size },
                                    enabled = matches.size > 1,
                                ) { Icon(Icons.Default.KeyboardArrowDown, stringResource(R.string.alraaya_next_result_cd)) }
                            }
                        }
                    }
                }
                HorizontalDivider()
                // ألوان التمييز تُقرأ هنا (سياق @Composable) لأن LazyListScope ليس كذلك
                val activeMatch = matches.getOrNull(currentMatchIndex)
                val highlightColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)
                val activeHighlightColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                // المحتوى
                LazyColumn(state = contentListState, modifier = Modifier.weight(1f), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    // نص المادة (مع تمييز نتائج البحث فيه)
                    item {
                        Text(
                            stringResource(if (isJudicialRule) R.string.alraaya_judicial_rule_text_title else R.string.alraaya_article_text_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(8.dp))
                        val activeArticleRange = if (activeMatch != null && activeMatch.first == -1) activeMatch.third else null
                        val articleAnnotated = remember(article.articleText, articleTextRanges, activeArticleRange, highlightColor, activeHighlightColor) {
                            buildHighlightedText(article.articleText.ifBlank { "—" }, articleTextRanges, activeArticleRange, highlightColor, activeHighlightColor)
                        }
                        Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(18.dp), shadowElevation = 2.dp) {
                            SelectionContainer {
                                Text(
                                    articleAnnotated,
                                    style = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface, lineHeight = 30.sp),
                                    modifier = Modifier
                                        .padding(16.dp)
                                        .bringIntoViewRequester(articleBringRequester),
                                    onTextLayout = { articleTextLayout = it },
                                )
                            }
                        }
                    }
                    // رسالة عدم وجود أي نتيجة (لا في نص المادة ولا في الأقسام)
                    if (searchTerms.isNotEmpty() && matches.isEmpty()) {
                        item {
                            Box(Modifier.fillMaxWidth().height(100.dp), contentAlignment = Alignment.Center) {
                                Text(stringResource(R.string.alraaya_empty_results_title), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    // أشرطة الأقسام
                    if (article.sections.isNotEmpty()) {
                        itemsIndexed(visibleSections, key = { _, it -> it.first }) { sectionIdx, (sectionName, sectionBody) ->
                            val isExpanded = expandedSection == sectionName
                            val icon = sectionIcon(sectionName); val color = sectionColor(sectionName)
                            // نطاقات التطابق داخل هذا القسم
                            val sectionRanges = remember(sectionBody, searchTerms) {
                                if (searchTerms.isEmpty()) emptyList() else findMatchRanges(sectionBody, searchTerms)
                            }
                            // النطاق الحالي إن كان ضمن هذا القسم
                            val activeRange = if (activeMatch != null && activeMatch.first == sectionIdx) activeMatch.third else null

                            // خلفية بطاقة القسم شفافة تمامًا؛ يبقى اللون في الشريط العلوي
                            // فقط (عند طيّه)، بينما تكون خلفية نص القسم خافتة جدًا من ذات اللون.
                            Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), elevation = CardDefaults.cardElevation(1.dp), shape = RoundedCornerShape(14.dp)) {
                                Column {
                                    // شريط الطي/التوسيع — يحتفظ بلونه المميّز الأوضح
                                    Row(Modifier.fillMaxWidth().background(color.copy(alpha = 0.18f)).clickable { expandedSection = if (isExpanded) null else sectionName }.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(icon, null, tint = color, modifier = Modifier.size(24.dp))
                                        Spacer(Modifier.width(10.dp))
                                        // حجم عنوان الشريط = حجم نص المادة نفسه (bodyLarge 17sp)
                                        Text(sectionName, fontWeight = FontWeight.Bold, color = color, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp), modifier = Modifier.weight(1f))
                                        // شارة عدد النتائج داخل القسم عند البحث
                                        if (sectionRanges.isNotEmpty()) {
                                            Surface(color = color.copy(alpha = 0.28f), shape = RoundedCornerShape(50)) {
                                                Text("${sectionRanges.size}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = color, modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp))
                                            }
                                            Spacer(Modifier.width(8.dp))
                                        }
                                        Icon(if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, if (isExpanded) stringResource(R.string.alraaya_collapse_cd) else stringResource(R.string.alraaya_expand_cd), tint = color, modifier = Modifier.size(24.dp))
                                    }
                                    AnimatedVisibility(visible = isExpanded, enter = expandVertically(), exit = shrinkVertically()) {
                                        // خلفية نص القسم: ذات لون الشريط لكن خافتة جدًا (أخف بكثير)
                                        Column(Modifier.fillMaxWidth().background(color.copy(alpha = 0.05f)).padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 14.dp)) {
                                            // نص القسم مع تمييز الكلمات المبحوث عنها — بنفس حجم نص المادة (bodyLarge 17sp)
                                            val annotated = remember(sectionBody, sectionRanges, activeRange, highlightColor, activeHighlightColor) {
                                                buildHighlightedText(sectionBody, sectionRanges, activeRange, highlightColor, activeHighlightColor)
                                            }
                                            SelectionContainer {
                                                Text(
                                                    annotated,
                                                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, lineHeight = 30.sp),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    // محاذاة البداية (بدل Justify) حتى يكون تحديد النص دقيقًا
                                                    // مطابقًا للكلمات — التمدّد في Justify كان يجعل التحديد
                                                    // يقع على نصف كلمة ونصف أخرى.
                                                    textAlign = TextAlign.Start,
                                                    modifier = Modifier.bringIntoViewRequester(
                                                        sectionBringRequesters.getOrPut(sectionName) { BringIntoViewRequester() },
                                                    ),
                                                    onTextLayout = { sectionTextLayouts[sectionName] = it },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                FilledTonalButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth().padding(12.dp)) { Text(stringResource(R.string.alraaya_close_details)) }
            }
        }
    }
}
