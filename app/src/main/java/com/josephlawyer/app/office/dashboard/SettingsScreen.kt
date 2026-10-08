package com.josephlawyer.app.office.dashboard
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Public
import com.josephlawyer.app.office.components.POPULAR_TIMEZONES
import com.josephlawyer.app.office.components.TimeZonePickerDialog
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.activity.ComponentActivity
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.josephlawyer.app.R
import com.josephlawyer.app.core.data.LawyerSettings
import com.josephlawyer.app.core.data.local.RemoteAssets
import com.josephlawyer.app.core.ui.components.DownloadStatusBlock
import com.josephlawyer.app.core.util.Exporter
import com.josephlawyer.app.core.util.SessionLocale
import com.josephlawyer.app.core.ui.components.settings.SettingsActionRow
import com.josephlawyer.app.core.ui.components.settings.SettingsLeadingIcon
import com.josephlawyer.app.core.ui.components.settings.SettingsSectionTitle
import com.josephlawyer.app.office.viewmodel.AppViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(vm: AppViewModel, darkMode: Boolean, onToggleDark: (Boolean) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirmClear by remember { mutableStateOf(false) }
    var confirmLegalLibraryClear by remember { mutableStateOf(false) }
    var deletingLegalLibrary by remember { mutableStateOf(false) }
    var confirmSeedDemo by remember { mutableStateOf(false) }
    var confirmExtraDemo by remember { mutableStateOf(false) }
    var showReminderPicker by remember { mutableStateOf(false) }
    var encyclopediaDownloading by remember { mutableStateOf(false) }
    var encyclopediaMessage by remember { mutableStateOf<String?>(null) }
    val savedEncyclopediaUrl by LawyerSettings.getEncyclopediaSourceUrl(context).collectAsStateWithLifecycle(initialValue = "")
    var encyclopediaUrlDraft by remember { mutableStateOf("") }
    var encyclopediaUrlMessage by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(savedEncyclopediaUrl) { if (encyclopediaUrlDraft.isEmpty()) encyclopediaUrlDraft = savedEncyclopediaUrl }
    val downloadProgress by RemoteAssets.progress.collectAsStateWithLifecycle()

    // قيم العرض من DataStore (للعرض فقط)
    val reminderHour by LawyerSettings.getReminderHour(context).collectAsStateWithLifecycle(initialValue = 8)
    val reminderMinute by LawyerSettings.getReminderMinute(context).collectAsStateWithLifecycle(initialValue = 0)
    val selectedTimeZoneFlow by LawyerSettings.getSelectedTimeZone(context).collectAsStateWithLifecycle(initialValue = LawyerSettings.inMemoryTimeZone ?: "")
    var localSelectedTimeZone by remember { mutableStateOf(LawyerSettings.inMemoryTimeZone) }
    LaunchedEffect(selectedTimeZoneFlow) {
        if (selectedTimeZoneFlow.isNotEmpty()) {
            localSelectedTimeZone = selectedTimeZoneFlow
        }
    }
    val selectedTimeZone = localSelectedTimeZone ?: selectedTimeZoneFlow
    var showTimeZonePicker by remember { mutableStateOf(false) }
    val timeZoneLabel = remember(selectedTimeZone) {
        val found = POPULAR_TIMEZONES.find { it.id == selectedTimeZone }
        if (found != null) found.arabicName else com.josephlawyer.app.office.components.arabicTimeZoneName(selectedTimeZone)
    }

    // قيمة محلية محدّثة فورًا عند الحفظ — تتجاوز قيمة DataStore حتى يصل التحديث
    var localReminderHour by remember { mutableStateOf(reminderHour) }
    var localReminderMinute by remember { mutableStateOf(reminderMinute) }
    LaunchedEffect(reminderHour, reminderMinute) {
        localReminderHour = reminderHour
        localReminderMinute = reminderMinute
    }

    // قيم TimePicker — تُقرأ من DataStore عند فتح النافذة ولا تتغير أثناء الفتح
    var pickerHour by remember { mutableStateOf(-1) }
    var pickerMinute by remember { mutableStateOf(0) }

    // قراءة القيمة الحالية من DataStore عند فتح نافذة اختيار الوقت
    LaunchedEffect(showReminderPicker) {
        if (showReminderPicker) {
            pickerHour = LawyerSettings.getReminderHourOnce(context)
            pickerMinute = LawyerSettings.getReminderMinuteOnce(context)
        }
    }

    // تنسيق الوقت بنظام 12 ساعة (ص/م)
    val reminderLabel = remember(localReminderHour, localReminderMinute) {
        val cal = java.util.Calendar.getInstance()
        cal.set(java.util.Calendar.HOUR_OF_DAY, localReminderHour)
        cal.set(java.util.Calendar.MINUTE, localReminderMinute)
        val sdf = SimpleDateFormat("hh:mm a", Locale("ar"))
        sdf.format(cal.time)
    }

    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                // كشف نوع الملف: ZIP (يبدأ بـ "PK") يحوي المرفقات مضمّنة، وإلا JSON قديم.
                val head = context.contentResolver.openInputStream(uri)?.use { input ->
                    val b = ByteArray(2); val n = input.read(b); if (n >= 2) b else ByteArray(0)
                } ?: ByteArray(0)
                val isZip = head.size >= 2 && head[0] == 'P'.code.toByte() && head[1] == 'K'.code.toByte()
                if (isZip) {
                    // ملف ZIP: يُمرَّر تياره إلى الاستعادة (تُغلق داخل ViewModel بعد النسخ)
                    val input = context.contentResolver.openInputStream(uri)
                    if (input != null) vm.restoreFromZip(input)
                } else {
                    val json = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    if (json != null) vm.restoreBackup(json)
                }
            } catch (_: Exception) {}
        }
    }

    // تاريخ آخر نسخة احتياطية
    val lastBackupTime by LawyerSettings.getLastBackupTime(context).collectAsStateWithLifecycle(initialValue = 0L)
    val lastBackupLabel = if (lastBackupTime > 0L) {
        stringResource(
            R.string.settings_last_backup,
            SimpleDateFormat("yyyy/MM/dd - hh:mm a", Locale("ar")).format(Date(lastBackupTime)),
        )
    } else {
        stringResource(R.string.settings_no_backup)
    }

    val backupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    // نسخة ZIP مكتفية ذاتيًا: البيانات + ملفات المرفقات مضمّنة، فتعمل
                    // المرفقات دائمًا بعد الاستعادة حتى بعد إلغاء تثبيت التطبيق أو النقل لجهاز آخر.
                    context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                        vm.writeBackupZip(outputStream)
                    }
                    LawyerSettings.saveBackupTime(context, System.currentTimeMillis())
                } catch (_: Exception) {}
            }
        }
    }

    // مشغّل إنشاء نسخة احتياطية بصيغة Excel (ملف واحد .xlsx بعدة صفحات مسماة بالعربية)
    val excelBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val file = vm.buildExcelBackup(context, "نسخة_احتياطية.xlsx")
                    context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                        file.inputStream().use { it.copyTo(outputStream) }
                    }
                    LawyerSettings.saveBackupTime(context, System.currentTimeMillis())
                } catch (_: Exception) {}
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Box(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.primary, RoundedCornerShape(20.dp)).padding(20.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Gavel, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(36.dp))
                    Spacer(Modifier.size(12.dp))
                    Column {
                        Text(stringResource(R.string.settings_header_title), color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.settings_header_subtitle), color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        item { SectionTitle(stringResource(R.string.settings_appearance_section)) }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    SettingIcon(Icons.Default.Brightness6, MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.size(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.settings_dark_mode_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.settings_dark_mode_subtitle), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = darkMode, onCheckedChange = onToggleDark)
                }
            }
        }
        item { SectionTitle(stringResource(R.string.settings_language_section)) }
        item {
            val selected = SessionLocale.currentTag()
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SettingIcon(Icons.Default.Language, MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.size(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.settings_language_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(stringResource(R.string.settings_language_subtitle), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        FilledTonalButton(
                            onClick = {
                                if (SessionLocale.currentTag() != "ar") {
                                    scope.launch {
                                        SessionLocale.setLanguage(context, "ar")
                                        (context as? ComponentActivity)?.recreate()
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                            colors = if (selected == "ar")
                                androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                )
                            else androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(),
                        ) { Text(stringResource(R.string.settings_language_arabic), fontWeight = if (selected == "ar") FontWeight.Bold else FontWeight.Normal) }
                        FilledTonalButton(
                            onClick = {
                                if (SessionLocale.currentTag() != "en") {
                                    scope.launch {
                                        SessionLocale.setLanguage(context, "en")
                                        (context as? ComponentActivity)?.recreate()
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                            colors = if (selected == "en")
                                androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                )
                            else androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(),
                        ) { Text(stringResource(R.string.settings_language_english), fontWeight = if (selected == "en") FontWeight.Bold else FontWeight.Normal) }
                    }
                }
            }
        }
        item { SectionTitle(stringResource(R.string.settings_encyclopedias_section)) }
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    if (encyclopediaDownloading) return@Card
                    encyclopediaMessage = null
                    encyclopediaDownloading = true
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            runCatching {
                                val pending = RemoteAssets.uncachedNames(context)
                                if (pending.isEmpty()) "already" else {
                                    RemoteAssets.prefetchAll(context)
                                    "done"
                                }
                            }
                        }
                        encyclopediaDownloading = false
                        encyclopediaMessage = result.fold(
                            onSuccess = { status ->
                                when (status) {
                                    "already" -> context.getString(R.string.settings_download_all_already)
                                    else -> context.getString(R.string.settings_download_all_done)
                                }
                            },
                            onFailure = { context.getString(R.string.settings_download_all_failed) },
                        )
                    }
                },
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SettingIcon(Icons.Default.CloudDownload, MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.size(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.settings_download_all_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(stringResource(R.string.settings_download_all_subtitle), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = MaterialTheme.colorScheme.outline)
                    }
                    if (encyclopediaDownloading || downloadProgress.active) {
                        Spacer(Modifier.height(16.dp))
                        DownloadStatusBlock(
                            title = stringResource(R.string.settings_download_all_title),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    encyclopediaMessage?.let { msg ->
                        Spacer(Modifier.height(10.dp))
                        Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
        item { SectionTitle(stringResource(R.string.settings_encyclopedia_url_section)) }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.settings_encyclopedia_url_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.settings_encyclopedia_url_subtitle), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = encyclopediaUrlDraft,
                        onValueChange = { encyclopediaUrlDraft = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text(stringResource(R.string.settings_encyclopedia_url_label)) },
                    )
                    Spacer(Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = {
                                scope.launch {
                                    LawyerSettings.saveEncyclopediaSourceUrl(context, encyclopediaUrlDraft)
                                    encyclopediaUrlMessage = context.getString(R.string.settings_encyclopedia_url_saved)
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(stringResource(R.string.settings_encyclopedia_url_save), maxLines = 1, softWrap = false) }
                        FilledTonalButton(
                            onClick = {
                                encyclopediaUrlDraft = ""
                                scope.launch {
                                    LawyerSettings.saveEncyclopediaSourceUrl(context, "")
                                    encyclopediaUrlMessage = context.getString(R.string.settings_encyclopedia_url_restored)
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(stringResource(R.string.settings_encyclopedia_url_reset), maxLines = 1, softWrap = false) }
                    }
                    encyclopediaUrlMessage?.let { msg ->
                        Spacer(Modifier.height(8.dp))
                        Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
        item { SectionTitle("عملة الأتعاب") }
        item {
            val feeCurrency by LawyerSettings.getFeeCurrency(context).collectAsStateWithLifecycle(initialValue = "ر.ي")
            var currencyExpanded by remember { mutableStateOf(false) }
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { currencyExpanded = !currencyExpanded },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("عملة الأتعاب", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("الحالية: $feeCurrency — اضغط للتوسيع", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(
                            if (currencyExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    androidx.compose.animation.AnimatedVisibility(visible = currencyExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            // قائمة عمودية قابلة للتوسيع بدلاً من الأفقية
                            com.josephlawyer.app.core.util.FEE_CURRENCY_OPTIONS.forEach { symbol ->
                                val selected = feeCurrency == symbol
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            scope.launch { LawyerSettings.saveFeeCurrency(context, symbol) }
                                        },
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                    shape = RoundedCornerShape(10.dp),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            symbol,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (selected) {
                                            Icon(
                                                Icons.Default.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimary,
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
        item { SectionTitle(stringResource(R.string.settings_reminders_section)) }
        // إصلاح 15: الإشعار الدائم للملاحظات (التاريخ الهجري/الميلادي) اختياري — الافتراضي مفعّل
        item {
            var ongoingEnabled by remember {
                mutableStateOf(com.josephlawyer.app.office.notes.notification.OngoingNotificationHelper.isEnabled(context))
            }
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    SettingIcon(Icons.Default.NotificationsActive, MaterialTheme.colorScheme.tertiary)
                    Spacer(Modifier.size(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.settings_ongoing_notification_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.settings_ongoing_notification_subtitle), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = ongoingEnabled,
                        onCheckedChange = { enabled ->
                            ongoingEnabled = enabled
                            com.josephlawyer.app.office.notes.notification.OngoingNotificationHelper.setEnabled(context, enabled)
                        },
                    )
                }
            }
        }
        // إصلاح 11 + 18: توضيح إذن المنبهات الدقيقة (أندرويد 12+) مع زر لفتح إعدادات النظام
        if (!com.josephlawyer.app.core.util.NotificationHelper.canScheduleExactAlarms(context)) {
            item {
                SettingRow(
                    Icons.Default.NotificationsActive,
                    stringResource(R.string.dashboard_exact_alarms_title),
                    stringResource(R.string.dashboard_exact_alarms_message),
                    MaterialTheme.colorScheme.secondary,
                ) { com.josephlawyer.app.core.util.NotificationHelper.openExactAlarmSettings(context) }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth(), onClick = { showReminderPicker = true }) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    SettingIcon(Icons.Default.NotificationsActive, MaterialTheme.colorScheme.error)
                    Spacer(Modifier.size(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.settings_reminder_time_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.settings_reminder_time_value, reminderLabel), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = MaterialTheme.colorScheme.outline)
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth(), onClick = { showTimeZonePicker = true }) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    SettingIcon(Icons.Default.Public, MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.size(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("المنطقة الزمنية (Time Zone)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(timeZoneLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = MaterialTheme.colorScheme.outline)
                }
            }
        }
        item { SectionTitle(stringResource(R.string.settings_backup_security_section)) }
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    // مثال: "2026-09-17م نسخة احتياطية.zip"
                    backupLauncher.launch(com.josephlawyer.app.office.viewmodel.BackupFormat.manualBackupFileName())
                },
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    SettingIcon(Icons.Default.Backup, MaterialTheme.colorScheme.tertiary)
                    Spacer(Modifier.size(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.settings_create_backup_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.settings_create_backup_subtitle), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.tertiary)
                            Spacer(Modifier.size(4.dp))
                            Text(lastBackupLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.Medium)
                        }
                    }
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = MaterialTheme.colorScheme.outline)
                }
            }
        }
        item {
            SettingRow(Icons.Default.GridOn, stringResource(R.string.settings_excel_backup_title), stringResource(R.string.settings_excel_backup_subtitle), Color(0xFF1E8449)) {
                val timeStamp = SimpleDateFormat("HH-mm-ss_yyyy-MM-dd", Locale("ar")).format(Date())
                excelBackupLauncher.launch("أجندة_المحامي_نسخة_احتياطية_$timeStamp.xlsx")
            }
        }
        item {
            SettingRow(Icons.Default.Restore, stringResource(R.string.settings_restore_backup_title), stringResource(R.string.settings_restore_backup_subtitle), MaterialTheme.colorScheme.secondary) {
                restoreLauncher.launch(arrayOf("application/zip", "application/json", "*/*"))
            }
        }
        item { SectionTitle(stringResource(R.string.settings_demo_section)) }
        item {
            SettingRow(Icons.Default.Science, stringResource(R.string.settings_load_demo_title), stringResource(R.string.settings_load_demo_subtitle), MaterialTheme.colorScheme.primary) {
                confirmSeedDemo = true
            }
        }
        item {
            SettingRow(Icons.Default.GridOn, stringResource(R.string.settings_extra_demo_title), stringResource(R.string.settings_extra_demo_subtitle), Color(0xFF7D3C98)) {
                confirmExtraDemo = true
            }
        }
        item {
            SettingRow(Icons.Default.DeleteForever, stringResource(R.string.settings_clear_all_title), stringResource(R.string.settings_clear_all_subtitle), MaterialTheme.colorScheme.error) {
                confirmClear = true
            }
        }
        item {
            SettingRow(Icons.Default.DeleteForever, "حذف بيانات الموسوعات القانونية", "القوانين اليمنية، موسوعة الراية، التعاليق والسنهوري فقط", MaterialTheme.colorScheme.error) {
                confirmLegalLibraryClear = true
            }
        }
        item { Spacer(Modifier.height(70.dp)) }
    }

    // نافذة اختيار وقت التذكير — تُعرض فقط بعد قراءة القيمة الحالية من DataStore
    if (showReminderPicker && pickerHour >= 0) {
        val timeState = rememberTimePickerState(
            initialHour = pickerHour,
            initialMinute = pickerMinute,
            is24Hour = false,
        )
        AlertDialog(
            onDismissRequest = { showReminderPicker = false },
            title = { Text(stringResource(R.string.settings_reminder_dialog_title)) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.settings_reminder_dialog_message), style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(16.dp))
                    TimePicker(state = timeState)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    // تحديث الحالة المحلية فورًا حتى يظهر التغيير مباشرة دون الانتقال لصفحة أخرى
                    localReminderHour = timeState.hour
                    localReminderMinute = timeState.minute
                    // تحديث الحالة المحلية للنافذة أيضًا
                    pickerHour = timeState.hour
                    pickerMinute = timeState.minute
                    scope.launch {
                        LawyerSettings.saveReminderTime(context, timeState.hour, timeState.minute)
                        vm.rescheduleAllNotifications()
                    }
                    showReminderPicker = false
                }) { Text(stringResource(R.string.common_save)) }
            },
            dismissButton = {
                TextButton(onClick = { showReminderPicker = false }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }

    if (showTimeZonePicker) {
        TimeZonePickerDialog(
            selectedId = selectedTimeZone,
            onDismiss = { showTimeZonePicker = false },
            onSelect = { tzId ->
                localSelectedTimeZone = tzId
                com.josephlawyer.app.office.components.TimeZonePickerMemory.selectedTimeZoneId = tzId
                scope.launch {
                    LawyerSettings.saveSelectedTimeZone(context, tzId)
                    com.josephlawyer.app.office.notes.notification.OngoingNotificationHelper.showOrUpdateNotification(context)
                    vm.rescheduleAllNotifications()
                }
            }
        )
    }

    if (confirmSeedDemo) {
        AlertDialog(
            onDismissRequest = { confirmSeedDemo = false },
            title = { Text(stringResource(R.string.settings_demo_warning_title)) },
            text = { Text(stringResource(R.string.settings_demo_warning_message)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmSeedDemo = false
                    vm.seedDemo()
                }) { Text(stringResource(R.string.settings_warning_continue), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmSeedDemo = false }) { Text(stringResource(R.string.common_cancel)) } },
        )
    }

    if (confirmExtraDemo) {
        AlertDialog(
            onDismissRequest = { confirmExtraDemo = false },
            title = { Text(stringResource(R.string.settings_extra_demo_warning_title)) },
            text = { Text(stringResource(R.string.settings_extra_demo_warning_message)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmExtraDemo = false
                    vm.appendExtraDemo()
                }) { Text(stringResource(R.string.settings_warning_continue), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmExtraDemo = false }) { Text(stringResource(R.string.common_cancel)) } },
        )
    }

    if (confirmLegalLibraryClear) {
        AlertDialog(
            onDismissRequest = { if (!deletingLegalLibrary) confirmLegalLibraryClear = false },
            title = { Text("حذف بيانات الموسوعات القانونية") },
            text = { Text("هل تريد حذف بيانات القوانين اليمنية وموسوعة الراية والتعاليق والسنهوري؟ لن يُحذف القرآن أو الأحاديث أو بيانات المكتب والمحفوظات الشخصية.") },
            confirmButton = {
                TextButton(enabled = !deletingLegalLibrary, onClick = {
                    deletingLegalLibrary = true
                    scope.launch {
                        val result = runCatching { com.josephlawyer.app.library.LegalLibraryDataCleaner.clear(context) }
                        deletingLegalLibrary = false
                        confirmLegalLibraryClear = false
                        android.widget.Toast.makeText(context, if (result.isSuccess) "تم حذف بيانات الموسوعات القانونية" else "تعذر حذف البيانات", android.widget.Toast.LENGTH_SHORT).show()
                    }
                }) { Text(if (deletingLegalLibrary) "جارٍ الحذف…" else "حذف", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(enabled = !deletingLegalLibrary, onClick = { confirmLegalLibraryClear = false }) { Text("إلغاء") } },
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.settings_clear_dialog_title)) },
            text = { Text(stringResource(R.string.settings_clear_dialog_message)) },
            confirmButton = { TextButton(onClick = { vm.clearAll(); confirmClear = false }) { Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(stringResource(R.string.common_cancel)) } },
        )
    }
}

@Composable
private fun SectionTitle(t: String) = SettingsSectionTitle(t)


@Composable
private fun SettingIcon(icon: ImageVector, tint: Color) = SettingsLeadingIcon(icon, tint)


@Composable
private fun SettingRow(icon: ImageVector, title: String, subtitle: String, tint: Color, onClick: () -> Unit) =
    SettingsActionRow(icon = icon, title = title, subtitle = subtitle, tint = tint, onClick = onClick)
