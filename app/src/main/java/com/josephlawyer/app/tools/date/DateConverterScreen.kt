package com.josephlawyer.app.tools.date
import com.josephlawyer.app.tools.common.*
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.josephlawyer.app.R
import com.josephlawyer.app.core.util.toArabicNumerals
import com.josephlawyer.app.tools.common.DateToolBookmarksButton
import com.josephlawyer.app.tools.common.DateToolSaveDialog
import com.josephlawyer.app.tools.common.DateWheelPicker
import com.josephlawyer.app.tools.common.copyToolText
import com.josephlawyer.app.tools.common.shareToolText

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateConverterScreen(onBack: () -> Unit, onOpenSaved: () -> Unit = {}) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val today = remember { todayAsUtcDate() }
    val todayGregorian = remember(today) { gregorianParts(today) }
    val todayHijri = remember(today) { gregorianToHijri(today) }
    val conversionErrorText = stringResource(R.string.date_converter_error)

    var direction by rememberSaveable { mutableIntStateOf(0) } // 0: ميلادي إلى هجري
    var year by rememberSaveable { mutableIntStateOf(todayGregorian.year) }
    var month by rememberSaveable { mutableIntStateOf(todayGregorian.month) }
    var day by rememberSaveable { mutableIntStateOf(todayGregorian.day) }
    var convertedMillis by rememberSaveable { mutableLongStateOf(today) }
    var hasResult by rememberSaveable { mutableStateOf(true) }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var showSave by remember { mutableStateOf(false) }

    fun currentSourceMillis(): Long = if (direction == 0) {
        gregorianMillis(year, month, day)
    } else {
        hijriMillis(year, month, day)
    }

    fun convert() {
        runCatching { currentSourceMillis() }
            .onSuccess {
                convertedMillis = it
                hasResult = true
                errorMessage = null
            }
            .onFailure {
                hasResult = false
                errorMessage = it.message ?: conversionErrorText
            }
    }

    fun resetToToday() {
        val source = if (direction == 0) todayGregorian else todayHijri
        year = source.year
        month = source.month
        day = source.day
        convertedMillis = today
        hasResult = true
        errorMessage = null
    }

    // النتيجة حية: كل حركة في عجلة اليوم/الشهر/السنة تعيد التحويل فورًا.
    LaunchedEffect(direction, year, month, day) { convert() }

    fun swapDirection() {
        val baseMillis = runCatching { currentSourceMillis() }.getOrDefault(convertedMillis)
        direction = 1 - direction
        val parts = if (direction == 0) gregorianParts(baseMillis) else gregorianToHijri(baseMillis)
        year = parts.year
        month = parts.month
        day = parts.day
        convertedMillis = baseMillis
        hasResult = true
        errorMessage = null
    }

    val resultText = remember(convertedMillis, direction, hasResult) {
        if (!hasResult) "" else if (direction == 0) {
            val gregorian = formatGregorianFull(convertedMillis).toArabicNumerals()
            val hijri = formatHijriFull(gregorianToHijri(convertedMillis)).toArabicNumerals()
            "تحويل التاريخ\nالهجري: ${currentDayName(convertedMillis)}، $hijri\nالميلادي: ${formatGregorianDateOnly(convertedMillis).toArabicNumerals()}"
        } else {
            val hijri = formatHijriFull(gregorianToHijri(convertedMillis)).toArabicNumerals()
            val gregorian = formatGregorianDateOnly(convertedMillis).toArabicNumerals()
            "تحويل التاريخ\nالميلادي: ${currentDayName(convertedMillis)}، $gregorian (${formatGregorianNumeric(convertedMillis).toArabicNumerals()})\nالهجري: $hijri"
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.date_converter_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.date_converter_back_cd))
                    }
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
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(10.dp, 9.dp, 10.dp, 60.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            item {
                TodayCalendarSummary(today = today, hijri = todayHijri, onOpenSaved = onOpenSaved)
            }
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Column(Modifier.padding(horizontal = 9.dp, vertical = 6.dp)) {
                        Text(stringResource(R.string.date_converter_direction), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DirectionPill(stringResource(R.string.date_converter_gregorian_to_hijri), direction == 0, Modifier.weight(1f)) {
                                if (direction != 0) swapDirection()
                            }
                            DirectionPill(stringResource(R.string.date_converter_hijri_to_gregorian), direction == 1, Modifier.weight(1f)) {
                                if (direction != 1) swapDirection()
                            }
                        }
                    }
                }
            }
            item {
                DateWheelCard(
                    isHijri = direction == 1,
                    year = year,
                    month = month,
                    day = day,
                    onYearChange = { newYear ->
                        year = newYear
                        val max = if (direction == 0) daysInGregorianMonth(year, month) else daysInHijriMonth(year, month)
                        day = day.coerceAtMost(max)
                    },
                    onMonthChange = { newMonth ->
                        month = newMonth
                        val max = if (direction == 0) daysInGregorianMonth(year, month) else daysInHijriMonth(year, month)
                        day = day.coerceAtMost(max)
                    },
                    onDayChange = { day = it },
                )
            }
            item {
                FilledTonalButton(
                    onClick = ::resetToToday,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 10.dp),
                ) {
                    Icon(Icons.Default.Today, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.date_converter_today_cd), fontWeight = FontWeight.Bold)
                }
            }
            errorMessage?.let { message ->
                item {
                    Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(15.dp)) {
                        Text(message, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(14.dp))
                    }
                }
            }
            if (hasResult) {
                item {
                    ConverterResultCard(
                        direction = direction,
                        millis = convertedMillis,
                        onCopy = { copyToolText(context, context.getString(R.string.date_converter_result_title), resultText) },
                        onShare = { shareToolText(context, context.getString(R.string.date_converter_result_title), resultText) },
                        onSave = { showSave = true },
                    )
                }
            }
            item {
                Text(
                    stringResource(R.string.date_converter_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f),
                )
            }
        }
    }
    DateToolSaveDialog(
        visible = showSave,
        example = stringResource(R.string.date_tools_save_example_converter),
        body = resultText,
        kind = "converter",
        onDismiss = { showSave = false },
    )
}

@Composable
private fun TodayCalendarSummary(today: Long, hijri: ToolDate, onOpenSaved: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(color = MaterialTheme.colorScheme.primary, shape = RoundedCornerShape(12.dp), modifier = Modifier.size(39.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.CalendarMonth, null, tint = MaterialTheme.colorScheme.onPrimary) }
                }
                Spacer(Modifier.width(9.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.date_converter_today_title), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(currentDayName(today), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Spacer(Modifier.width(7.dp))
                        Text(formatGregorianDateOnly(today).toArabicNumerals(), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
                DateToolBookmarksButton(kind = "converter", onOpenSaved = onOpenSaved)
            }
            Spacer(Modifier.height(9.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                CurrentValueTile(stringResource(R.string.date_converter_hijri_date), formatHijriFull(hijri).toArabicNumerals(), Modifier.weight(1f))
                CurrentValueTile(stringResource(R.string.date_converter_solar_calendar), formatSolarFull(today).toArabicNumerals(), Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun CurrentValueTile(title: String, value: String, modifier: Modifier) {
    Surface(modifier = modifier, color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f), shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.padding(8.dp)) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(3.dp))
            Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, maxLines = 2)
        }
    }
}

@Composable
private fun DirectionPill(text: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(13.dp),
    ) {
        Text(text, modifier = Modifier.padding(vertical = 6.dp, horizontal = 6.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun DateWheelCard(
    isHijri: Boolean,
    year: Int,
    month: Int,
    day: Int,
    onYearChange: (Int) -> Unit,
    onMonthChange: (Int) -> Unit,
    onDayChange: (Int) -> Unit,
) {
    val maxDay = if (isHijri) daysInHijriMonth(year, month) else daysInGregorianMonth(year, month)
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(17.dp)) {
        Column(Modifier.padding(vertical = 10.dp)) {
            Text(
                if (isHijri) stringResource(R.string.date_converter_adjust_hijri) else stringResource(R.string.date_converter_adjust_gregorian),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
            Spacer(Modifier.height(2.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                LabeledDateWheel(stringResource(R.string.date_converter_day), 1, maxDay, day.coerceAtMost(maxDay), (1..maxDay).map { it.toString().toArabicNumerals() }, Modifier.weight(0.8f), onDayChange)
                LabeledDateWheel(stringResource(R.string.date_converter_month), 1, 12, month, if (isHijri) hijriMonthLabels else gregorianMonthLabels, Modifier.weight(1.65f), onMonthChange)
                val years = if (isHijri) 1300..1600 else 1900..2100
                LabeledDateWheel(stringResource(R.string.date_converter_year), years.first, years.last, year, years.map { it.toString().toArabicNumerals() }, Modifier.weight(1f), onYearChange)
            }
        }
    }
}

@Composable
private fun LabeledDateWheel(
    label: String,
    min: Int,
    max: Int,
    value: Int,
    values: List<String>,
    modifier: Modifier,
    onValueChange: (Int) -> Unit,
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(2.dp))
        DateWheelPicker(
            minValue = min,
            maxValue = max,
            value = value,
            labels = values,
            modifier = Modifier.fillMaxWidth(),
            onValueChange = onValueChange,
        )
    }
}

@Composable
private fun ConverterResultCard(direction: Int, millis: Long, onCopy: () -> Unit, onShare: () -> Unit, onSave: () -> Unit) {
    val hijri = gregorianToHijri(millis)
    val gregorianText = formatGregorianDateOnly(millis).toArabicNumerals()
    val hijriText = formatHijriFull(hijri).toArabicNumerals()
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(13.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(25.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.date_converter_result_section), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onTertiaryContainer)
            }
            Spacer(Modifier.height(7.dp))
            if (direction == 0) {
                ResultDateLine(stringResource(R.string.date_converter_hijri_label), "${currentDayName(millis)}، $hijriText")
                ResultDateLine(stringResource(R.string.date_converter_gregorian_label), gregorianText)
            } else {
                ResultDateLine(stringResource(R.string.date_converter_gregorian_label), "${currentDayName(millis)}، $gregorianText")
                ResultDateLine(stringResource(R.string.date_converter_hijri_label), hijriText)
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.15f))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilledTonalButton(onClick = onCopy, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.date_converter_copy_button))
                }
                FilledTonalButton(onClick = onShare, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.date_converter_share_button))
                }
                FilledTonalButton(onClick = onSave, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Bookmark, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.date_tools_save_button))
                }
            }
        }
    }
}

@Composable
private fun ResultDateLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
        Text("$label:", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.72f), modifier = Modifier.width(68.dp))
        Text(value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.weight(1f))
    }
}
