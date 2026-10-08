package com.josephlawyer.app.tools.duration
import com.josephlawyer.app.tools.common.*
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.josephlawyer.app.R
import com.josephlawyer.app.office.components.FullWeekdayCalendarPicker
import com.josephlawyer.app.core.util.toArabicNumerals
import com.josephlawyer.app.tools.common.DateToolBookmarksButton
import com.josephlawyer.app.tools.common.DateToolSaveDialog
import com.josephlawyer.app.tools.common.DateWheelPicker
import com.josephlawyer.app.tools.common.copyToolText
import com.josephlawyer.app.tools.common.shareToolText

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DurationCalculatorScreen(onBack: () -> Unit, onOpenSaved: () -> Unit = {}) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val today = remember { todayAsUtcDate() }
    val invalidDatesText = stringResource(R.string.duration_invalid_dates)

    // أنواع Bundle فقط داخل rememberSaveable. عدم حفظ DateSpan المخصص يمنع خطأ
    // حفظ الحالة عند فتح قائمة التطبيقات الحديثة والعودة للشاشة.
    var oldDate by rememberSaveable { mutableLongStateOf(today) }
    var newDate by rememberSaveable { mutableLongStateOf(today) }
    var inputMode by rememberSaveable { mutableIntStateOf(0) } // تقويم / عجلة / نص
    var pickerTarget by rememberSaveable { mutableIntStateOf(-1) }
    var hasCalculated by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var showSave by remember { mutableStateOf(false) }

    val oldInitial = remember(oldDate) { if (oldDate > 0) gregorianParts(oldDate) else null }
    val newInitial = remember(newDate) { if (newDate > 0) gregorianParts(newDate) else null }
    var oldYearText by rememberSaveable { mutableStateOf(oldInitial?.year?.toString().orEmpty()) }
    var oldMonthText by rememberSaveable { mutableStateOf(oldInitial?.month?.toString().orEmpty()) }
    var oldDayText by rememberSaveable { mutableStateOf(oldInitial?.day?.toString().orEmpty()) }
    var newYearText by rememberSaveable { mutableStateOf(newInitial?.year?.toString().orEmpty()) }
    var newMonthText by rememberSaveable { mutableStateOf(newInitial?.month?.toString().orEmpty()) }
    var newDayText by rememberSaveable { mutableStateOf(newInitial?.day?.toString().orEmpty()) }

    val span = remember(oldDate, newDate, hasCalculated) {
        if (hasCalculated && oldDate > 0 && newDate > 0) calculateDateSpan(oldDate, newDate) else null
    }

    fun syncOldText(millis: Long) {
        val p = gregorianParts(millis)
        oldYearText = p.year.toString(); oldMonthText = p.month.toString(); oldDayText = p.day.toString()
    }
    fun syncNewText(millis: Long) {
        val p = gregorianParts(millis)
        newYearText = p.year.toString(); newMonthText = p.month.toString(); newDayText = p.day.toString()
    }
    fun updateOldFromText() {
        val y = oldYearText.toIntOrNull(); val m = oldMonthText.toIntOrNull(); val d = oldDayText.toIntOrNull()
        oldDate = if (y != null && m != null && d != null) runCatching { gregorianMillis(y, m, d) }.getOrDefault(0L) else 0L
        hasCalculated = false
    }
    fun updateNewFromText() {
        val y = newYearText.toIntOrNull(); val m = newMonthText.toIntOrNull(); val d = newDayText.toIntOrNull()
        newDate = if (y != null && m != null && d != null) runCatching { gregorianMillis(y, m, d) }.getOrDefault(0L) else 0L
        hasCalculated = false
    }
    fun setOld(millis: Long) { oldDate = millis; syncOldText(millis); hasCalculated = false; error = null }
    fun setNew(millis: Long) { newDate = millis; syncNewText(millis); hasCalculated = false; error = null }
    fun clear() {
        oldDate = 0L; newDate = 0L
        oldYearText = ""; oldMonthText = ""; oldDayText = ""
        newYearText = ""; newMonthText = ""; newDayText = ""
        hasCalculated = false; error = null; pickerTarget = -1
    }
    fun calculate() {
        if (oldDate <= 0L || newDate <= 0L) {
            hasCalculated = false
            error = invalidDatesText
        } else {
            hasCalculated = true
            error = null
        }
    }

    val resultText = remember(span, oldDate, newDate) {
        if (span == null) "" else buildString {
            appendLine("حساب المدة بين تاريخين")
            appendLine("التاريخ الأول (القديم - السابق): ${formatGregorianFull(oldDate)} — ${formatHijriFull(gregorianToHijri(oldDate))}")
            appendLine("التاريخ الثاني (الجديد - اللاحق): ${formatGregorianFull(newDate)} — ${formatHijriFull(gregorianToHijri(newDate))}")
            appendLine("الفرق: ${span.years} سنة، ${span.months} شهر، ${span.days} يوم")
            appendLine("إجمالي الأيام: ${span.totalDays} يوم")
            append("عدد الأسابيع + الأيام المتبقية: ${span.fullWeeks} أسبوع، ${span.remainingDays} يوم")
        }.toArabicNumerals()
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.duration_screen_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.duration_back_cd)) }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).imePadding(),
            contentPadding = PaddingValues(12.dp, 10.dp, 12.dp, 70.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(18.dp)) {
                    Row(Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(color = MaterialTheme.colorScheme.primary, shape = RoundedCornerShape(12.dp), modifier = Modifier.size(42.dp)) {
                            Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.Calculate, null, tint = MaterialTheme.colorScheme.onPrimary) }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                stringResource(R.string.duration_header_short),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                stringResource(R.string.duration_header_appeals_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f),
                            )
                        }
                        DateToolBookmarksButton(kind = "duration", onOpenSaved = onOpenSaved)
                    }
                }
            }
            item {
                InputModeSelector(inputMode) { inputMode = it; error = null }
            }
            item {
                DurationDateInput(
                    title = stringResource(R.string.duration_old_date_title),
                    mode = inputMode,
                    value = oldDate,
                    yearText = oldYearText,
                    monthText = oldMonthText,
                    dayText = oldDayText,
                    onYearText = { oldYearText = normalizeNumericDateText(it, 4); updateOldFromText() },
                    onMonthText = { oldMonthText = normalizeNumericDateText(it, 2); updateOldFromText() },
                    onDayText = { oldDayText = normalizeNumericDateText(it, 2); updateOldFromText() },
                    onPickCalendar = { pickerTarget = 0 },
                    onDateChange = ::setOld,
                    onToday = { setOld(today) },
                )
            }
            item {
                DurationDateInput(
                    title = stringResource(R.string.duration_new_date_title),
                    mode = inputMode,
                    value = newDate,
                    yearText = newYearText,
                    monthText = newMonthText,
                    dayText = newDayText,
                    onYearText = { newYearText = normalizeNumericDateText(it, 4); updateNewFromText() },
                    onMonthText = { newMonthText = normalizeNumericDateText(it, 2); updateNewFromText() },
                    onDayText = { newDayText = normalizeNumericDateText(it, 2); updateNewFromText() },
                    onPickCalendar = { pickerTarget = 1 },
                    onDateChange = ::setNew,
                    onToday = { setNew(today) },
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = ::calculate, modifier = Modifier.weight(1f), contentPadding = PaddingValues(vertical = 11.dp)) {
                        Icon(Icons.Default.Calculate, null); Spacer(Modifier.width(7.dp)); Text(stringResource(R.string.duration_calculate_button), fontWeight = FontWeight.Bold)
                    }
                    FilledTonalButton(onClick = ::clear, contentPadding = PaddingValues(horizontal = 15.dp, vertical = 11.dp)) {
                        Icon(Icons.Default.DeleteSweep, null); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.duration_clear_button))
                    }
                }
            }
            error?.let { message ->
                item { Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(14.dp)) { Text(message, Modifier.padding(13.dp), color = MaterialTheme.colorScheme.onErrorContainer) } }
            }
            span?.let { value ->
                item {
                    DurationResultCard(
                        span = value,
                        onCopy = { copyToolText(context, context.getString(R.string.duration_result_title), resultText) },
                        onShare = { shareToolText(context, context.getString(R.string.duration_result_title), resultText) },
                        onSave = { showSave = true },
                    )
                }
                item { PeriodSummary(oldDate, newDate, value) }
            }
        }
    }

    if (pickerTarget >= 0) {
        val target = pickerTarget
        val current = if (target == 0) oldDate else newDate
        DurationDatePickerDialog(
            initialMillis = current.takeIf { it > 0 } ?: today,
            title = if (target == 0) stringResource(R.string.duration_pick_old_date) else stringResource(R.string.duration_pick_new_date),
            onDismiss = { pickerTarget = -1 },
            onClear = {
                if (target == 0) {
                    oldDate = 0L; oldYearText = ""; oldMonthText = ""; oldDayText = ""
                } else {
                    newDate = 0L; newYearText = ""; newMonthText = ""; newDayText = ""
                }
                hasCalculated = false; error = null; pickerTarget = -1
            },
            onConfirm = { selected ->
                if (target == 0) setOld(selected) else setNew(selected)
                pickerTarget = -1
            },
        )
    }
    DateToolSaveDialog(
        visible = showSave,
        example = stringResource(R.string.date_tools_save_example_duration),
        body = resultText,
        kind = "duration",
        onDismiss = { showSave = false },
    )
}

@Composable
private fun InputModeSelector(selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        listOf(stringResource(R.string.duration_mode_calendar), stringResource(R.string.duration_mode_wheel), stringResource(R.string.duration_mode_text)).forEachIndexed { index, label ->
            Surface(
                onClick = { onSelect(index) }, modifier = Modifier.weight(1f),
                color = if (selected == index) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(12.dp),
            ) {
                Text(label, Modifier.padding(horizontal = 4.dp, vertical = 10.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium, fontWeight = if (selected == index) FontWeight.Bold else FontWeight.Normal)
            }
        }
    }
}

@Composable
private fun DurationDateInput(
    title: String,
    mode: Int,
    value: Long,
    yearText: String,
    monthText: String,
    dayText: String,
    onYearText: (String) -> Unit,
    onMonthText: (String) -> Unit,
    onDayText: (String) -> Unit,
    onPickCalendar: () -> Unit,
    onDateChange: (Long) -> Unit,
    onToday: () -> Unit,
) {
    val base = value.takeIf { it > 0 } ?: todayAsUtcDate()
    val parts = gregorianParts(base)
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(17.dp)) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = onToday) { Icon(Icons.Default.Today, null, Modifier.size(17.dp)); Spacer(Modifier.width(4.dp)); Text(stringResource(R.string.duration_today_button)) }
            }
            when (mode) {
                0 -> Surface(
                    onClick = onPickCalendar,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(13.dp), modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CalendarMonth, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(9.dp))
                        Text(if (value > 0) formatGregorianFull(value).toArabicNumerals() else stringResource(R.string.duration_pick_date_hint), fontWeight = FontWeight.Medium)
                    }
                }
                1 -> DurationWheelInput(parts, onDateChange)
                else -> Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    // في اتجاه RTL يظهر ترتيب الحقول من اليمين: اليوم، الشهر، السنة.
                    CompactNumberField(stringResource(R.string.duration_day_label), dayText, onDayText, Modifier.weight(0.8f), 2)
                    CompactNumberField(stringResource(R.string.duration_month_label), monthText, onMonthText, Modifier.weight(0.85f), 2)
                    CompactNumberField(stringResource(R.string.duration_year_label), yearText, onYearText, Modifier.weight(1.15f), 4)
                }
            }
            if (value > 0 && mode != 0) {
                Spacer(Modifier.height(5.dp))
                Text(formatGregorianFull(value).toArabicNumerals(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

/** يقبل أرقام التاريخ العربية والفارسية والإنجليزية ويحوّلها لصيغة قابلة للتحليل. */
private fun normalizeNumericDateText(value: String, maxLength: Int): String = value.mapNotNull { char ->
    when (char) {
        in '0'..'9' -> char
        in '٠'..'٩' -> '0' + (char - '٠')
        in '۰'..'۹' -> '0' + (char - '۰')
        else -> null
    }
}.joinToString("").take(maxLength)

@Composable
private fun CompactNumberField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier, max: Int) {
    OutlinedTextField(
        value = value, onValueChange = { onChange(it.take(max)) }, label = { Text(label) }, modifier = modifier,
        singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
}

@Composable
private fun DurationWheelInput(parts: ToolDate, onDateChange: (Long) -> Unit) {
    val maxDay = daysInGregorianMonth(parts.year, parts.month)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        DurationWheel(1, maxDay, parts.day.coerceAtMost(maxDay), (1..maxDay).map { it.toString().toArabicNumerals() }, Modifier.weight(0.75f)) {
            runCatching { gregorianMillis(parts.year, parts.month, it) }.onSuccess(onDateChange)
        }
        DurationWheel(1, 12, parts.month, gregorianMonthLabels, Modifier.weight(1.55f)) { m ->
            val safeDay = parts.day.coerceAtMost(daysInGregorianMonth(parts.year, m))
            onDateChange(gregorianMillis(parts.year, m, safeDay))
        }
        val years = 1900..2100
        DurationWheel(years.first, years.last, parts.year, years.map { it.toString().toArabicNumerals() }, Modifier.weight(1f)) { y ->
            val safeDay = parts.day.coerceAtMost(daysInGregorianMonth(y, parts.month))
            onDateChange(gregorianMillis(y, parts.month, safeDay))
        }
    }
}

@Composable
private fun DurationWheel(min: Int, max: Int, value: Int, labels: List<String>, modifier: Modifier, onChange: (Int) -> Unit) {
    DateWheelPicker(
        minValue = min,
        maxValue = max,
        value = value,
        labels = labels,
        modifier = modifier,
        onValueChange = onChange,
    )
}

@Composable
private fun DurationResultCard(span: DateSpan, onCopy: () -> Unit, onShare: () -> Unit, onSave: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxWidth().padding(15.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.duration_detailed_difference), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Spacer(Modifier.height(11.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                DurationMetric(span.years.toString().toArabicNumerals(), stringResource(R.string.duration_year_unit), Modifier.weight(1f))
                DurationMetric(span.months.toString().toArabicNumerals(), stringResource(R.string.duration_month_unit), Modifier.weight(1f))
                DurationMetric(span.days.toString().toArabicNumerals(), stringResource(R.string.duration_day_unit), Modifier.weight(1f))
            }
            Spacer(Modifier.height(11.dp))
            Surface(color = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.duration_total_days, span.totalDays.toString().toArabicNumerals()), Modifier.padding(12.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            HorizontalDivider(Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.15f))
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                FilledTonalButton(onClick = onCopy, modifier = Modifier.weight(1f)) { Icon(Icons.Default.ContentCopy, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.duration_copy_button)) }
                FilledTonalButton(
                    onClick = onShare,
                    modifier = Modifier.weight(1.15f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                ) {
                    Icon(Icons.Default.Share, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.duration_share_button), maxLines = 1, softWrap = false)
                }
                FilledTonalButton(onClick = onSave, modifier = Modifier.weight(1f)) { Icon(Icons.Default.Bookmark, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.date_tools_save_button)) }
            }
        }
    }
}

@Composable
private fun DurationMetric(value: String, label: String, modifier: Modifier) {
    Surface(modifier = modifier, color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f), shape = RoundedCornerShape(13.dp)) {
        Column(Modifier.padding(vertical = 11.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PeriodSummary(oldDate: Long, newDate: Long, span: DateSpan) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(14.dp)) {
            Text(stringResource(R.string.duration_period_summary), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(7.dp))
            SummaryDateBlock(stringResource(R.string.duration_old_date_title), oldDate)
            HorizontalDivider(Modifier.padding(vertical = 7.dp))
            SummaryDateBlock(stringResource(R.string.duration_new_date_title), newDate)
            HorizontalDivider(Modifier.padding(vertical = 7.dp))
            SummaryLine(stringResource(R.string.duration_full_weeks), span.fullWeeks.toString().toArabicNumerals())
            SummaryLine(stringResource(R.string.duration_remaining_days), span.remainingDays.toString().toArabicNumerals())
            if (span.totalDays < 0) {
                Spacer(Modifier.height(7.dp))
                Text(stringResource(R.string.duration_negative_result), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun SummaryDateBlock(label: String, millis: Long) {
    Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
    Text(stringResource(R.string.duration_gregorian_value, formatGregorianFull(millis).toArabicNumerals()), style = MaterialTheme.typography.bodySmall)
    Text(stringResource(R.string.duration_hijri_value, formatHijriFull(gregorianToHijri(millis)).toArabicNumerals()), style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun SummaryLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(130.dp))
        Text(value, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DurationDatePickerDialog(
    initialMillis: Long,
    title: String,
    onDismiss: () -> Unit,
    onClear: () -> Unit,
    onConfirm: (Long) -> Unit,
) {
    var selectedMillis by remember(initialMillis) { mutableLongStateOf(initialMillis) }
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = { onConfirm(selectedMillis) }) { Text(stringResource(R.string.duration_choose_button)) } },
        dismissButton = {
            Row {
                // ظاهر دائمًا سواء كان الحقل يحمل تاريخًا أم لا.
                TextButton(onClick = onClear) { Text(stringResource(R.string.date_picker_clear_date)) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
            }
        },
    ) {
        Column(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 8.dp)) {
            Text(title, Modifier.padding(horizontal = 24.dp, vertical = 8.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            FullWeekdayCalendarPicker(
                selectedDateMillis = selectedMillis,
                onDateSelected = { selectedMillis = it },
                useUtc = true,
            )
        }
    }
}
