package com.josephlawyer.app.office.components
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

@Composable
fun InputFieldLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f),
    )
}

/**
 * === حقل نص موحّد يحافظ على موضع العرض والمؤشر (إصلاح مشكلة النصوص الطويلة) ===
 *
 * كانت مربعات النصوص في نماذج FormSheet مبنية على النسخة القديمة من
 * OutlinedTextField (القائمة على String)، وفيها خلل معروف مع النصوص الطويلة:
 * عند النقر على موضع معيّن داخل الحقل لتحريره كان العرض يُنقل تلقائيًا إلى
 * بداية النص (بسبب تصفير التحديد الداخلي عند اكتساب التركيز) فلا يرى
 * المستخدم الجزء الذي ينوي تعديله.
 *
 * هذا الغلاف يستخدم الجيل الجديد من حقول النص المبني على [TextFieldState]
 * (إعادة كتابة BasicTextField الرسمية التي عالجت هذا الخلل جذريًا): موضع
 * التمرير الداخلي للحقل يبقى كما هو عند النقر، ويوضع مؤشر الكتابة (Cursor)
 * عند نقطة النقر تمامًا، فيظهر للمستخدم الجزء الذي يحرّره مباشرة.
 *
 * يحافظ الغلاف على واجهة (value/onValueChange) النصية القائمة في كل النماذج:
 * - (داخلي → خارجي): كل تغيير كتابة يُدفع فورًا عبر [onValueChange].
 * - (خارجي → داخلي): أي تغيير خارجي للقيمة (اختيار اقتراح، استيراد جهة اتصال،
 *   توليد رقم ملف، استعادة مسودة…) يُزامَن إلى الحقل مع نقل المؤشر إلى نهاية النص.
 * - أصداء القيم التي أرسلها الحقل نفسه (echo) تُميَّز عبر قائمة إرسالات معلّقة
 *   وتُتجاهل، حتى لا تُلغى حروف كتبها المستخدم أثناء الكتابة السريعة.
 */
@Composable
fun SyncedOutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: @Composable (() -> Unit)? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    singleLine: Boolean = true,
    minLines: Int = 1,
    onUserInput: (() -> Unit)? = null,
) {
    val state = rememberTextFieldState(value)
    val latestValue by rememberUpdatedState(value)
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val latestOnUserInput by rememberUpdatedState(onUserInput)
    // القيم المُرسلة إلى الأب ولم يصل صداها بعد عبر recomposition.
    val pendingSends = remember { ArrayDeque<String>() }

    // (داخلي → خارجي): مراقبة نص الحقل ودفع كل تغيير كتابة إلى الأعلى فورًا،
    // دون أي مساس بموضع المؤشر أو تمرير الحقل.
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collect { text ->
            if (text != latestValue) {
                pendingSends.addLast(text)
                latestOnValueChange(text)
                latestOnUserInput?.invoke()
            }
        }
    }

    // (خارجي → داخلي): مزامنة التغييرات الخارجية الحقيقية فقط. القيم التي هي
    // مجرد صدى لما أرسله الحقل نفسه تُستهلك من قائمة الإرسالات المعلّقة وتُتجاهل.
    LaunchedEffect(value) {
        // إسقاط الإرسالات الأقدم التي تخطّاها الأب (قد يدمج Compose عدة تغييرات)
        while (pendingSends.isNotEmpty() && pendingSends.first() != value) {
            pendingSends.removeFirst()
        }
        if (pendingSends.isNotEmpty()) {
            // القيمة صدى لإرسال سابق من الحقل نفسه — لا حاجة لأي مزامنة.
            pendingSends.removeFirst()
            return@LaunchedEffect
        }
        if (state.text.toString() != value) {
            state.setTextAndPlaceCursorAtEnd(value)
        }
    }

    OutlinedTextField(
        state = state,
        modifier = modifier,
        label = label?.let { l -> { l() } },
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        keyboardOptions = keyboardOptions,
        lineLimits = if (singleLine) {
            TextFieldLineLimits.SingleLine
        } else {
            TextFieldLineLimits.MultiLine(minHeightInLines = minLines)
        },
    )
}

@Composable
fun LabeledField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    minLines: Int = 1,
    leadingIcon: ImageVector? = null,
) {
    SyncedOutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { InputFieldLabel(label) },
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        singleLine = singleLine,
        minLines = minLines,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        leadingIcon = leadingIcon?.let { icon ->
            { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
        },
    )
}

object Fields {
    @Composable
    fun LabeledField(
        value: String,
        onValueChange: (String) -> Unit,
        label: String,
        modifier: Modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        keyboardType: KeyboardType = KeyboardType.Text,
        singleLine: Boolean = true,
        minLines: Int = 1,
    ) {
        SyncedOutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { InputFieldLabel(label) },
            modifier = modifier,
            singleLine = singleLine,
            minLines = minLines,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutoCompleteField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    suggestions: List<String>,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    minLines: Int = 1,
    leadingIcon: ImageVector? = null,
) {
    var expanded by remember { mutableStateOf(false) }

    val filtered = remember(value, suggestions) {
        val q = value.trim()
        val base = if (q.isEmpty()) suggestions
        else suggestions.filter { it.contains(q, ignoreCase = true) && it != q }
        base.take(6)
    }

    ExposedDropdownMenuBox(
        expanded = expanded && filtered.isNotEmpty(),
        onExpandedChange = { expanded = it },
        modifier = Modifier.fillMaxWidth(),
    ) {
        SyncedOutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            // تُفتح قائمة الاقتراحات فقط عند كتابة المستخدم الفعلية داخل الحقل
            // (لا عند مزامنة قيمة خارجية كاختيار اقتراح).
            onUserInput = { expanded = true },
            label = { InputFieldLabel(label) },
            singleLine = singleLine,
            minLines = minLines,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            leadingIcon = leadingIcon?.let { icon ->
                { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
            },
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryEditable)
                .fillMaxWidth()
                .padding(vertical = 4.dp),
        )
        if (filtered.isNotEmpty()) {
            // ألوان القائمة تُستمد من ثيم التطبيق (surfaceContainer/onSurface) بدل
            // الأبيض القسري حتى تبقى متسقة مع الوضع الداكن.
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.heightIn(max = 240.dp),
            ) {
                filtered.forEach { suggestion ->
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(Icons.Default.History, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        },
                        text = { Text(suggestion, color = MaterialTheme.colorScheme.onSurface) },
                        onClick = {
                            onValueChange(suggestion)
                            expanded = false
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun ChipSelector(
    options: List<String>,
    selected: String,
    modifier: Modifier = Modifier,
    // إصلاح 2: فصل المفتاح الداخلي عن التسمية المعروضة — الخيارات تبقى مفاتيح ثابتة
    // والعرض يمر عبر labelOf (الافتراضي: المفتاح نفسه للتوافق).
    labelOf: @Composable (String) -> String = { it },
    onSelect: (String) -> Unit,
) {
    Row(
        modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp),
    ) {
        options.forEach { opt ->
            FilterChip(
                selected = selected == opt,
                onClick = { onSelect(opt) },
                label = { Text(labelOf(opt)) },
                modifier = Modifier.padding(end = 8.dp),
            )
        }
    }
}
