package com.josephlawyer.app.office.components
import android.Manifest
import android.content.Context
import android.os.Build
import java.util.Calendar
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.josephlawyer.app.R
import com.josephlawyer.app.core.util.NotificationHelper
import com.josephlawyer.app.core.util.formatDate
import com.josephlawyer.app.core.util.formatDateWithHijri
import com.josephlawyer.app.core.util.formatHijriUmmAlQura
import com.josephlawyer.app.core.data.LawyerSettings
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePickerField(
    label: String,
    value: Long,
    onPick: (Long) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var show by remember { mutableStateOf(false) }
    var showNotificationDialog by remember { mutableStateOf(false) }
    var pendingDate by remember { mutableStateOf<Long?>(null) }

    // مشغّل طلب إذن الإشعارات (POST_NOTIFICATIONS) للأجهزة من Android 13 فأحدث.
    // يُستخدم فقط في الحالة التي لم يسبق فيها للمستخدم اتخاذ قرار بشأن الإذن.
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        // إذا رفض المستخدم الإذن من نافذة النظام، نفتح شاشة إعدادات الإشعارات
        // مباشرةً لأن نافذة الطلب لن تظهر مرة أخرى (رفض دائم)، وهي السبب في أن
        // "التفعيل" لم يكن يعمل سابقًا.
        if (!granted && !areNotificationsEnabled(context)) {
            NotificationHelper.openNotificationSettings(context)
        }
        // نثبت التاريخ الذي اختاره المستخدم في كل الأحوال
        pendingDate?.let { d ->
            onPick(d)
            pendingDate = null
        }
    }

    // إعادة فحص حالة الإشعارات عند العودة من الإعدادات. نستخدم مزامنة تفاضلية
    // حتى لا تعيد كل حقول التاريخ إلغاء وجدولة جميع منبهات التطبيق عند كل Resume.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && areNotificationsEnabled(context)) {
                val appContext = context.applicationContext
                kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                    try {
                        NotificationHelper.synchronizeNotificationsOnAppStart(appContext)
                    } catch (_: Exception) {}
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val hijriOffset by LawyerSettings.getHijriOffset(context).collectAsStateWithLifecycle(initialValue = 0)
    var useHijriPicker by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    OutlinedButton(
        onClick = { show = true },
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
    ) {
        Icon(Icons.Default.CalendarMonth, contentDescription = null)
        val dateText = if (value > 0L) {
            "$label: " + formatDateWithHijri(value, hijriOffset)
        } else {
            "$label: " + stringResource(R.string.date_picker_choose_date)
        }
        Text("  $dateText")
    }

    if (show) {
        val initialLocalMillis = if (value > 0L) value else System.currentTimeMillis()
        val initialCalendar = remember(show, value) {
            Calendar.getInstance().apply { timeInMillis = initialLocalMillis }
        }
        var manualMode by remember(show) { mutableStateOf(false) }
        var manualDay by remember(show) { mutableStateOf(initialCalendar.get(Calendar.DAY_OF_MONTH).toString()) }
        var manualMonth by remember(show) { mutableStateOf((initialCalendar.get(Calendar.MONTH) + 1).toString()) }
        var manualYear by remember(show) { mutableStateOf(initialCalendar.get(Calendar.YEAR).toString()) }
        var manualError by remember(show) { mutableStateOf(false) }
        var calendarSelected by remember(show) { mutableStateOf(localDateAtMidnight(initialLocalMillis)) }

        fun applyPickedDate(picked: Long) {
            show = false
            // التحقق من تفعيل إشعارات التطبيق قبل إثبات التاريخ
            if (!areNotificationsEnabled(context)) {
                pendingDate = picked
                showNotificationDialog = true
            } else {
                onPick(picked)
            }
        }

        DatePickerDialog(
            onDismissRequest = { show = false },
            confirmButton = {
                Button(onClick = {
                    val picked = if (manualMode) {
                        if (useHijriPicker) {
                            parseManualHijriDate(manualDay, manualMonth, manualYear, hijriOffset)
                        } else {
                            parseManualLocalDate(manualDay, manualMonth, manualYear)
                        }
                    } else {
                        calendarSelected
                    }
                    if (picked == null) {
                        manualError = true
                    } else {
                        applyPickedDate(picked)
                    }
                }) { Text(stringResource(R.string.date_picker_confirm)) }
            },
            dismissButton = {
                Row {
                    // يبقى ظاهرًا دائمًا حتى يمكن مسح القيمة الحالية أو إغلاق
                    // المنتقي بلا تاريخ حتى لو فُتح الحقل وهو فارغ أصلًا.
                    TextButton(
                        onClick = {
                            show = false
                            pendingDate = null
                            onPick(0L)
                        },
                    ) { Text(stringResource(R.string.date_picker_clear_date)) }
                    TextButton(onClick = { show = false }) { Text(stringResource(R.string.common_cancel)) }
                }
            },
        ) {
            // نستخدم إدخالاً كتابياً مخصصاً بدل الإدخال الداخلي للمنتقي، لأن الأخير
            // يرفض الأرقام الإنجليزية في بعض البيئات العربية رغم أن لوحة الأرقام
            // تعرضها. الحقول أدناه تطبّع العربية والإنجليزية إلى قيمة واحدة.
            // يعمل الإدخال الكتابي بنفس الطريقة وبكل الخصائص لكلا التقويمين
            // (الهجري والميلادي)؛ تختلف فقط دلالة الأرقام المُدخلة ونظام التحويل.
            Column(Modifier.fillMaxWidth().height(520.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(
                        onClick = {
                            if (!manualMode) {
                                // من التقويم إلى الإدخال الكتابي: نحسب الحقول بحسب
                                // النظام المعروض حاليًا (هجري أو ميلادي).
                                if (useHijriPicker) {
                                    val (hy, hm, hd) = gregorianMillisToHijriYmd(calendarSelected, hijriOffset)
                                    manualDay = hd.toString()
                                    manualMonth = (hm + 1).toString()
                                    manualYear = hy.toString()
                                } else {
                                    val cal = Calendar.getInstance().apply { timeInMillis = calendarSelected }
                                    manualDay = cal.get(Calendar.DAY_OF_MONTH).toString()
                                    manualMonth = (cal.get(Calendar.MONTH) + 1).toString()
                                    manualYear = cal.get(Calendar.YEAR).toString()
                                }
                            } else {
                                // من الإدخال الكتابي إلى التقويم: نحوّل القيم المُدخلة
                                // (بحسب النظام الحالي) إلى تاريخ ميلادي مخزَّن دائمًا.
                                val parsed = if (useHijriPicker) {
                                    parseManualHijriDate(manualDay, manualMonth, manualYear, hijriOffset)
                                } else {
                                    parseManualLocalDate(manualDay, manualMonth, manualYear)
                                }
                                parsed?.let { selected -> calendarSelected = selected }
                            }
                            manualMode = !manualMode
                            manualError = false
                        },
                    ) {
                        Icon(if (manualMode) Icons.Default.CalendarMonth else Icons.Default.Edit, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(if (manualMode) R.string.date_picker_calendar_mode else R.string.date_picker_input_mode))
                    }
                }
                // عرض التاريخ المختار بالميلادي والهجري
                val preview = if (manualMode) {
                    (
                        if (useHijriPicker) parseManualHijriDate(manualDay, manualMonth, manualYear, hijriOffset)
                        else parseManualLocalDate(manualDay, manualMonth, manualYear)
                        ) ?: calendarSelected
                } else calendarSelected
                if (preview > 0L) {
                    Text(
                        "ميلادي: ${formatDate(preview)}  |  هجري: ${formatHijriUmmAlQura(preview, hijriOffset)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        textAlign = TextAlign.Center,
                    )
                }
                if (manualMode) {
                    ManualDateInput(
                        day = manualDay,
                        month = manualMonth,
                        year = manualYear,
                        error = manualError,
                        onDayChange = { manualDay = normalizeDateDigits(it, 2); manualError = false },
                        onMonthChange = { manualMonth = normalizeDateDigits(it, 2); manualError = false },
                        onYearChange = { manualYear = normalizeDateDigits(it, 4); manualError = false },
                        modifier = Modifier.weight(1f),
                    )
                } else if (useHijriPicker) {
                    HijriCalendarPicker(
                        selectedDateMillis = calendarSelected,
                        hijriOffset = hijriOffset,
                        onDateSelected = { calendarSelected = it },
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    FullWeekdayCalendarPicker(
                        selectedDateMillis = calendarSelected,
                        onDateSelected = { calendarSelected = it },
                        modifier = Modifier.weight(1f),
                    )
                }
                // زر التبديل بين الميلادي والهجري — أسفل المنتقي أقصى اليمين (Start في RTL).
                // عند النقر يظهر منتقي التاريخ الهجري بنفس تنسيق وخصائص الميلادي.
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.Start,
                ) {
                    TextButton(
                        onClick = {
                            // عند التبديل أثناء الإدخال الكتابي: نحوّل القيم المُدخلة
                            // حاليًا إلى النظام الجديد حتى لا تُفقد بيانات المستخدم.
                            if (manualMode) {
                                val parsedCurrent = if (useHijriPicker) {
                                    parseManualHijriDate(manualDay, manualMonth, manualYear, hijriOffset)
                                } else {
                                    parseManualLocalDate(manualDay, manualMonth, manualYear)
                                }
                                val baseMillis = parsedCurrent ?: calendarSelected
                                calendarSelected = baseMillis
                                val willBeHijri = !useHijriPicker
                                if (willBeHijri) {
                                    val (hy, hm, hd) = gregorianMillisToHijriYmd(baseMillis, hijriOffset)
                                    manualDay = hd.toString()
                                    manualMonth = (hm + 1).toString()
                                    manualYear = hy.toString()
                                } else {
                                    val cal = Calendar.getInstance().apply { timeInMillis = baseMillis }
                                    manualDay = cal.get(Calendar.DAY_OF_MONTH).toString()
                                    manualMonth = (cal.get(Calendar.MONTH) + 1).toString()
                                    manualYear = cal.get(Calendar.YEAR).toString()
                                }
                                manualError = false
                            }
                            useHijriPicker = !useHijriPicker
                        },
                    ) {
                        Text(if (useHijriPicker) "ميلادي" else "هجري")
                    }
                }
            }
        }
    }

    // مربع حوار طلب تفعيل الإشعارات
    if (showNotificationDialog) {
        AlertDialog(
            onDismissRequest = {
                showNotificationDialog = false
                // حتى عند الإلغاء نثبت التاريخ الذي اختاره المستخدم
                pendingDate?.let { d ->
                    onPick(d)
                    pendingDate = null
                }
            },
            title = { Text(stringResource(R.string.date_picker_notifications_dialog_title)) },
            text = {
                Text(stringResource(R.string.date_picker_notifications_dialog_message))
            },
            confirmButton = {
                TextButton(onClick = {
                    showNotificationDialog = false
                    // على Android 13+ نحاول أولًا طلب الإذن عبر نافذة النظام.
                    // إن كان الإذن مرفوضًا رفضًا دائمًا فلن تظهر النافذة، لذا يعالج
                    // مُستقبِل النتيجة هذه الحالة بفتح شاشة الإعدادات مباشرةً.
                    // أما على الإصدارات الأقدم (حيث لا يوجد إذن وقت التشغيل) فالسبب
                    // الوحيد لتعطّل الإشعارات هو تعطيلها يدويًا من الإعدادات، لذا نفتح
                    // شاشة الإعدادات مباشرةً لأن نافذة الطلب غير متاحة أصلًا.
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        NotificationHelper.openNotificationSettings(context)
                        pendingDate?.let { d ->
                            onPick(d)
                            pendingDate = null
                        }
                    }
                }) { Text(stringResource(R.string.date_picker_notifications_enable)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showNotificationDialog = false
                    pendingDate?.let { d ->
                        onPick(d)
                        pendingDate = null
                    }
                }) { Text(stringResource(R.string.date_picker_notifications_not_now)) }
            },
        )
    }
}

@Composable
private fun ManualDateInput(
    day: String,
    month: String,
    year: String,
    error: Boolean,
    onDayChange: (String) -> Unit,
    onMonthChange: (String) -> Unit,
    onYearChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            stringResource(R.string.date_picker_input_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
        // اتجاه التطبيق RTL، لذلك يظهر ترتيب الحقول بصرياً: اليوم، الشهر، السنة.
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ManualDateNumberField(stringResource(R.string.date_picker_day), day, onDayChange, 2, Modifier.weight(0.8f))
            ManualDateNumberField(stringResource(R.string.date_picker_month), month, onMonthChange, 2, Modifier.weight(0.8f))
            ManualDateNumberField(stringResource(R.string.date_picker_year), year, onYearChange, 4, Modifier.weight(1.2f))
        }
        if (error) {
            Spacer(Modifier.height(10.dp))
            Text(
                stringResource(R.string.date_picker_invalid_date),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun ManualDateNumberField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    maxLength: Int,
    modifier: Modifier,
) {
    // === إصلاح الحذف من أي جهة للمؤشر ===
    // في الواجهة العربية (RTL) قد يقع المؤشر عند النقر يمين الأرقام في بداية
    // النص منطقيًا، فلا يحذف زر الحذف شيئًا. الحل: ندير القيمة عبر TextFieldValue
    // مع إبقاء المؤشر دائمًا في نهاية النص، وأي حذف يُطبَّق دائمًا على الرقم الأخير
    // مهما كان موضع المؤشر (مثال "2026": يُحذف 6 ثم 2 ثم 0 ثم 2).
    var fieldValue by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    // مزامنة القيمة الخارجية (مثلًا عند التبديل بين وضعي التقويم والإدخال الكتابي
    // أو بعد تطبيع الأرقام العربية إلى إنجليزية في الأب)
    if (fieldValue.text != value) {
        fieldValue = TextFieldValue(value, TextRange(value.length))
    }
    OutlinedTextField(
        value = fieldValue,
        onValueChange = { newValue ->
            val oldText = fieldValue.text
            val newText = newValue.text
            val result = if (newText.length < oldText.length) {
                // حذف: يُنفَّذ دائمًا من نهاية النص (الرقم الأخير) مهما كان موضع المؤشر
                oldText.dropLast(oldText.length - newText.length)
            } else {
                newText.take(maxLength)
            }
            // إرجاع المؤشر إلى نهاية النص دائمًا حتى يعمل الحذف التالي من النهاية أيضًا
            fieldValue = TextFieldValue(result, TextRange(result.length))
            onValueChange(result)
        },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        textStyle = MaterialTheme.typography.bodyLarge.copy(textAlign = TextAlign.Center),
        modifier = modifier,
    )
}

/** يحوّل الأرقام العربية ٠١٢… والفارسية ۰۱۲… والإنجليزية إلى أرقام إنجليزية موحدة. */
private fun normalizeDateDigits(value: String, maxLength: Int): String = value.mapNotNull { char ->
    when (char) {
        in '0'..'9' -> char
        in '٠'..'٩' -> '0' + (char - '٠')
        in '۰'..'۹' -> '0' + (char - '۰')
        else -> null
    }
}.joinToString("").take(maxLength)

/** إنشاء تاريخ محلي صارم؛ يعيد null للتواريخ غير الصحيحة مثل 31/2. */
private fun parseManualLocalDate(day: String, month: String, year: String): Long? {
    val d = normalizeDateDigits(day, 2).toIntOrNull() ?: return null
    val m = normalizeDateDigits(month, 2).toIntOrNull() ?: return null
    val y = normalizeDateDigits(year, 4).toIntOrNull() ?: return null
    if (y !in 1..9999 || m !in 1..12 || d !in 1..31) return null
    return runCatching {
        Calendar.getInstance().apply {
            isLenient = false
            clear()
            set(y, m - 1, d, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }.getOrNull()
}

/**
 * إنشاء تاريخ هجري صارم من إدخال كتابي (يوم/شهر/سنة هجرية) وتحويله إلى تاريخ
 * ميلادي (بعد تطبيق إزاحة التقويم الهجري)؛ يعيد null للقيم غير الصحيحة.
 * يعمل هذا الإدخال بنفس طريقة وخصائص الإدخال الكتابي للتاريخ الميلادي تمامًا.
 */
private fun parseManualHijriDate(day: String, month: String, year: String, hijriOffset: Int): Long? {
    val d = normalizeDateDigits(day, 2).toIntOrNull() ?: return null
    val m = normalizeDateDigits(month, 2).toIntOrNull() ?: return null
    val y = normalizeDateDigits(year, 4).toIntOrNull() ?: return null
    if (y !in 1..9999 || m !in 1..12 || d !in 1..30) return null
    return runCatching {
        hijriYmdToGregorianMillis(y, m - 1, d, hijriOffset)
    }.getOrNull()
}

/**
 * التحقق مما إذا كانت الإشعارات مفعّلة للتطبيق
 */
private fun areNotificationsEnabled(context: Context): Boolean {
    return androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled()
}

/** يثبت التاريخ المختار عند منتصف الليل بالتوقيت المحلي. */
private fun localDateAtMidnight(millis: Long): Long = Calendar.getInstance().run {
    timeInMillis = millis
    val year = get(Calendar.YEAR)
    val month = get(Calendar.MONTH)
    val day = get(Calendar.DAY_OF_MONTH)
    clear()
    set(year, month, day, 0, 0, 0)
    set(Calendar.MILLISECOND, 0)
    timeInMillis
}
