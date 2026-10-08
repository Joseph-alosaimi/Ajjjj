package com.josephlawyer.app.library.encyclopedia
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * مكوّنات مشتركة لصفحات "العرض بتنسيق آخر" في الموسوعة القانونية وموسوعة الراية،
 * مطابقة تمامًا لتنسيق وخصائص شاشة قراءة موسوعة السنهوري ([SanhouryReaderScreen]):
 * نفس شريط التقدّم الرفيع، نفس صف العدّاد وأزرار حجم الخط، نفس نمط شريط البحث
 * القابل للطي، نفس أسلوب عرض العناوين والفقرات كنص متصل بلا بطاقات، ونفس نافذة
 * الفهرس السفلية القابلة للنقر للانتقال المباشر.
 */

/** مقاس خط العنوان حسب المستوى — مطابق تمامًا لدالة headingFontSize في شاشة السنهوري. */
fun alternativeHeadingFontSize(level: Int): Int = when (level) {
    1 -> 22
    2 -> 20
    3 -> 19
    4 -> 18
    5 -> 17
    6 -> 16
    7 -> 15
    8 -> 14
    else -> 13
}

/** مسافة بادئة العنوان حسب المستوى — مطابقة تمامًا لدالة headingIndent في شاشة السنهوري. */
fun alternativeHeadingIndent(level: Int): Dp = when (level) {
    1, 2 -> 0.dp
    3 -> 8.dp
    4 -> 16.dp
    5 -> 24.dp
    6 -> 30.dp
    7 -> 36.dp
    8 -> 42.dp
    else -> 48.dp
}

/** شريط تقدّم رفيع (2dp) — بنفس ارتفاع وتنسيق شريط التقدّم في شاشة قراءة السنهوري. */
@Composable
fun AlternativeThinProgressBar(progress: Float, modifier: Modifier = Modifier) {
    LinearProgressIndicator(
        progress = { progress },
        modifier = modifier.fillMaxWidth().height(2.dp),
        color = MaterialTheme.colorScheme.primary,
        trackColor = MaterialTheme.colorScheme.surfaceVariant,
    )
}

/**
 * صف عدد العناصر الإجمالي + كبسولة التحكم بحجم الخط — مطابق تمامًا لعنصر
 * "font-controls" في شاشة قراءة السنهوري (بلا خلفية أو أيقونة أو عنوان، فقط
 * نص العدّاد وكبسولة الخط).
 */
@Composable
fun AlternativeCountRow(
    totalLabel: String,
    fontSize: Int,
    onFontSizeChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    minFont: Int = 13,
    maxFont: Int = 22,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            totalLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceVariant, tonalElevation = 1.dp) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 2.dp)) {
                IconButton(onClick = { onFontSizeChange((fontSize - 1).coerceAtLeast(minFont)) }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Remove, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                }
                Text("${fontSize}sp", style = MaterialTheme.typography.labelSmall)
                IconButton(onClick = { onFontSizeChange((fontSize + 1).coerceAtMost(maxFont)) }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

/**
 * شريط بحث قابل للطي — مطابق تمامًا لتنسيق شريط بحث السنهوري (حقل نص + زر إغلاق،
 * مع صف عدّاد نتائج وأزرار تنقل بين النتائج إن وُجدت نتائج قابلة للتنقل).
 * matchCount = 0 يخفي صف عدّاد النتائج تلقائيًا (مناسب للشاشات التي تعتمد فلترة
 * القائمة مباشرة بدل تمييز نتيجة داخل نفس القائمة).
 */
@Composable
fun AlternativeSearchBar(
    query: String,
    onSearch: (String) -> Unit,
    onClose: () -> Unit,
    placeholder: String,
    closeCd: String,
    clearCd: String,
    matchCount: Int = 0,
    activePosition: Int = 0,
    onNext: () -> Unit = {},
    onPrevious: () -> Unit = {},
    /** قالب بصيغة "%1$d / %2$d" — تنسيق عادي (ليس Composable) لتفادي استدعاء stringResource داخل lambda. */
    matchPositionTemplate: String = "%1\$d / %2\$d",
    noResultsLabel: String = "",
    previousCd: String = "",
    nextCd: String = "",
) {
    var draft by rememberSaveable(query) { mutableStateOf(query) }
    Surface(color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text(placeholder) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearch(draft) }),
                    trailingIcon = {
                        if (draft.isNotBlank()) {
                            IconButton(onClick = { draft = ""; onSearch("") }) {
                                Icon(Icons.Default.Close, contentDescription = clearCd)
                            }
                        }
                    },
                )
                Spacer(Modifier.width(6.dp))
                IconButton(onClick = onClose) { Icon(Icons.Default.Close, contentDescription = closeCd) }
            }
            if (query.isNotBlank() && matchCount > 0) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                    Text(
                        matchPositionTemplate.format(activePosition + 1, matchCount),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onPrevious, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.KeyboardArrowUp, contentDescription = previousCd)
                    }
                    IconButton(onClick = onNext, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = nextCd)
                    }
                }
            } else if (query.isNotBlank() && noResultsLabel.isNotBlank()) {
                Text(
                    noResultsLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

/**
 * رأس عنوان (مادة/قاعدة) في العرض المتصل — مطابق تمامًا لتنسيق عناوين شاشة
 * السنهوري: نص عريض بمقاس المستوى الرابع الافتراضي، مع أزرار إجراء (نسخ وأي
 * أيقونات إضافية كالحفظ) بجوار النص مباشرة بلا أي بطاقة أو خلفية شارة.
 */
@Composable
fun AlternativeHeadingRow(
    text: String,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier,
    level: Int = 4,
    trailingActions: @Composable RowScope.() -> Unit = {},
) {
    Column(modifier = modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Text(
                text,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = alternativeHeadingFontSize(level).sp,
                    lineHeight = (alternativeHeadingFontSize(level) + 8).sp,
                ),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            trailingActions()
            IconButton(onClick = onCopy, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(26.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** فقرة متن — نص عادي مسطّر (Justify)، مطابق تمامًا لتنسيق فقرات شاشة السنهوري. */
@Composable
fun AlternativeBodyParagraph(
    text: String,
    fontSize: Int,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
) {
    Text(
        text,
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp),
        style = MaterialTheme.typography.bodyMedium.copy(fontSize = fontSize.sp, lineHeight = (fontSize + 9).sp),
        color = color,
        textAlign = TextAlign.Justify,
    )
}

/** نص نهاية المستند — مطابق تمامًا للنص الظاهر أسفل شاشة قراءة السنهوري. */
@Composable
fun AlternativeEndOfDocumentText(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.fillMaxWidth().padding(vertical = 18.dp),
        textAlign = TextAlign.Center,
    )
}

/**
 * نافذة فهرس سفلية بمستوى واحد (قائمة مسطّحة من العناصر القابلة للنقر) — مطابقة
 * تمامًا لتنسيق نافذة فهرس السنهوري (أيقونة كتاب + عنوان، ثم قائمة عناصر عريضة
 * الخط قابلة للنقر للانتقال المباشر).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlternativeTocSheet(
    items: List<Pair<Int, String>>,
    titleText: String,
    emptyText: String,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(Modifier.fillMaxWidth().heightIn(max = 560.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Text(titleText, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            HorizontalDivider()
            if (items.isEmpty()) {
                Box(Modifier.fillMaxWidth().padding(24.dp)) {
                    Text(emptyText, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(vertical = 8.dp, horizontal = 8.dp)) {
                    items(items, key = { it.first }) { (idx, label) ->
                        Text(
                            label,
                            modifier = Modifier.fillMaxWidth()
                                .clickable { onSelect(idx) }
                                .padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 16.sp),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}
