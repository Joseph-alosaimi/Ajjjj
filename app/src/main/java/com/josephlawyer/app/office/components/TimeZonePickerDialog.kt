package com.josephlawyer.app.office.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch

data class TimeZoneItem(
    val id: String,
    val arabicName: String,
    val gmtOffset: String,
)

private val arabicLocale = java.util.Locale.forLanguageTag("ar")

fun arabicTimeZoneName(id: String): String {
    if (id.isBlank()) return "التلقائي (حسب ضبط الجهاز)"
    val city = runCatching {
        android.icu.text.TimeZoneNames.getInstance(android.icu.util.ULocale("ar")).getExemplarLocationName(id)
    }.getOrNull().orEmpty()
    val localized = java.util.TimeZone.getTimeZone(id).getDisplayName(false, java.util.TimeZone.LONG, arabicLocale)
    val label = if (city.isNotBlank() && city.none { it in 'A'..'Z' || it in 'a'..'z' }) city else localized
    return if (label.any { it in 'A'..'Z' || it in 'a'..'z' }) "منطقة التوقيت ${java.util.TimeZone.getTimeZone(id).rawOffset / 3_600_000}"
    else label
}

val POPULAR_TIMEZONES = listOf(
    TimeZoneItem("", "التلقائي (حسب ضبط الجهاز)", "النظام"),
    TimeZoneItem("Asia/Aden", "اليمن (صنعاء / عدن)", "GMT+3"),
    TimeZoneItem("Asia/Riyadh", "المملكة العربية السعودية (الرياض)", "GMT+3"),
    TimeZoneItem("Africa/Cairo", "جمهورية مصر العربية (القاهرة)", "GMT+2/3"),
    TimeZoneItem("Asia/Dubai", "الإمارات العربية المتحدة (دبي / أبوظبي)", "GMT+4"),
    TimeZoneItem("Asia/Kuwait", "دولة الكويت", "GMT+3"),
    TimeZoneItem("Asia/Qatar", "دولة قطر (الدوحة)", "GMT+3"),
    TimeZoneItem("Asia/Bahrain", "مملكة البحرين (المنامة)", "GMT+3"),
    TimeZoneItem("Asia/Muscat", "سلطنة عمان (مسقط)", "GMT+4"),
    TimeZoneItem("Asia/Amman", "المملكة الأردنية الهاشمية (عمان)", "GMT+3"),
    TimeZoneItem("Asia/Baghdad", "جمهورية العراق (بغداد)", "GMT+3"),
    TimeZoneItem("Asia/Damascus", "الجمهورية العربية السورية (دمشق)", "GMT+3"),
    TimeZoneItem("Asia/Beirut", "الجمهورية اللبنانية (بيروت)", "GMT+2/3"),
    TimeZoneItem("Asia/Gaza", "فلسطين (القدس / غزة)", "GMT+2/3"),
    TimeZoneItem("Africa/Khartoum", "جمهورية السودان (الخرطوم)", "GMT+2"),
    TimeZoneItem("Africa/Tripoli", "دولة ليبيا (طرابلس)", "GMT+2"),
    TimeZoneItem("Africa/Tunis", "الجمهورية التونسية (تونس)", "GMT+1"),
    TimeZoneItem("Africa/Algiers", "الجمهورية الجزائرية (الجزائر)", "GMT+1"),
    TimeZoneItem("Africa/Casablanca", "المملكة المغربية (الدار البيضاء / الرباط)", "GMT+1"),
    TimeZoneItem("Africa/Nouakchott", "الجمهورية الإسلامية الموريتانية (نواكشوط)", "GMT+0"),
    TimeZoneItem("Africa/Mogadishu", "جمهورية الصومال (مقديشو)", "GMT+3"),
    TimeZoneItem("Africa/Djibouti", "جمهورية جيبوتي", "GMT+3"),
    TimeZoneItem("Europe/Istanbul", "تركيا (إسطنبول)", "GMT+3"),
    TimeZoneItem("Europe/London", "بريطانيا (لندن)", "GMT+0/1"),
    TimeZoneItem("Europe/Paris", "فرنسا (باريس)", "GMT+1/2"),
    TimeZoneItem("America/New_York", "الولايات المتحدة (نيويورك)", "GMT-5/4"),
    TimeZoneItem("UTC", "التوقيت العالمي المنسق (UTC)", "GMT+0"),
)

object TimeZonePickerMemory {
    var sortByOffset: Boolean? = null
    var selectedTimeZoneId: String? = null
}

@Composable
fun TimeZonePickerDialog(
    selectedId: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var query by remember { mutableStateOf("") }
    val initialSort = remember {
        TimeZonePickerMemory.sortByOffset
            ?: com.josephlawyer.app.core.data.LawyerSettings.getTimeZoneSortByOffsetSync(context)
    }
    var sortByOffset by remember { mutableStateOf(initialSort) }
    var currentSelectedId by remember { mutableStateOf(TimeZonePickerMemory.selectedTimeZoneId ?: selectedId) }

    LaunchedEffect(selectedId) {
        if (TimeZonePickerMemory.selectedTimeZoneId == null && selectedId.isNotEmpty()) {
            currentSelectedId = selectedId
            TimeZonePickerMemory.selectedTimeZoneId = selectedId
        }
    }

    val handleDismiss = {
        TimeZonePickerMemory.selectedTimeZoneId?.let { tzId ->
            if (tzId != selectedId) {
                onSelect(tzId)
            }
        }
        onDismiss()
    }

    val allZones = remember {
        val featured = POPULAR_TIMEZONES.map { it.id }.toSet()
        POPULAR_TIMEZONES + java.util.TimeZone.getAvailableIDs().asSequence()
            .filter { it !in featured && "/" in it }
            .sorted()
            .map { id ->
                val zone = java.util.TimeZone.getTimeZone(id)
                TimeZoneItem(id, arabicTimeZoneName(id), "غرينتش${if (zone.rawOffset >= 0) "+" else ""}${zone.rawOffset / 3_600_000}")
            }.toList()
    }
    val filtered = remember(query, allZones, sortByOffset) {
        val matching = if (query.isBlank()) allZones else {
            val q = query.trim().lowercase()
            allZones.filter { it.arabicName.lowercase().contains(q) || it.id.lowercase().contains(q) || it.gmtOffset.lowercase().contains(q) }
        }
        if (sortByOffset) matching.sortedWith(compareBy<TimeZoneItem> { if (it.id.isBlank()) Int.MIN_VALUE else java.util.TimeZone.getTimeZone(it.id).rawOffset }.thenBy { it.arabicName }) else matching
    }

    val listState = rememberLazyListState()

    // عند فتح قائمة المنطقة الزمنية، تظهر مباشرة على المنطقة المختارة
    LaunchedEffect(currentSelectedId, filtered) {
        val targetIndex = filtered.indexOfFirst { it.id == currentSelectedId }
        if (targetIndex >= 0) {
            listState.scrollToItem(targetIndex)
        }
    }

    Dialog(
        onDismissRequest = handleDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 580.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Public,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "اختيار المنطقة الزمنية",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    IconButton(onClick = handleDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "إغلاق")
                    }
                }

                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("بحث عن دولة أو مدينة...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                )

                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !sortByOffset,
                        onClick = {
                            sortByOffset = false
                            TimeZonePickerMemory.sortByOffset = false
                            coroutineScope.launch {
                                com.josephlawyer.app.core.data.LawyerSettings.saveTimeZoneSortByOffset(context, false)
                            }
                        },
                        label = { Text("الترتيب الافتراضي") }
                    )
                    FilterChip(
                        selected = sortByOffset,
                        onClick = {
                            sortByOffset = true
                            TimeZonePickerMemory.sortByOffset = true
                            coroutineScope.launch {
                                com.josephlawyer.app.core.data.LawyerSettings.saveTimeZoneSortByOffset(context, true)
                            }
                        },
                        label = { Text("رقم المنطقة الزمنية") }
                    )
                }
                Spacer(Modifier.height(10.dp))

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(filtered, key = { it.id }) { item ->
                        val isSelected = item.id == currentSelectedId
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    currentSelectedId = item.id
                                    TimeZonePickerMemory.selectedTimeZoneId = item.id
                                    onSelect(item.id)
                                    onDismiss()
                                },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        item.arabicName,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        if (item.id.isBlank()) "حسب ضبط الجهاز" else "غرينتش${if (java.util.TimeZone.getTimeZone(item.id).rawOffset >= 0) "+" else ""}${java.util.TimeZone.getTimeZone(item.id).rawOffset / 3_600_000}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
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
