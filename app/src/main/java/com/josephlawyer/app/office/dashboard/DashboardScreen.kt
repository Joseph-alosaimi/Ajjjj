package com.josephlawyer.app.office.dashboard
import android.graphics.BitmapFactory
import android.icu.util.IslamicCalendar
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.runtime.rememberCoroutineScope
import com.josephlawyer.app.core.data.CaseStatusKey
import com.josephlawyer.app.core.util.Exporter
import com.josephlawyer.app.core.util.formatCaseNumber
import com.josephlawyer.app.core.util.formatDate
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josephlawyer.app.R
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.josephlawyer.app.core.data.LawyerSettings
import com.josephlawyer.app.core.data.Session
import com.josephlawyer.app.core.ui.components.statusColor
import com.josephlawyer.app.core.util.daysUntil
import com.josephlawyer.app.core.util.toArabicNumerals
import com.josephlawyer.app.core.util.NotificationHelper
import com.josephlawyer.app.office.viewmodel.AppViewModel
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import com.josephlawyer.app.core.util.AppClock
import com.josephlawyer.app.office.components.InputFieldLabel

private data class SessionDisplay(
    val session: Session,
    val displayDate: Long,
    val isNextDate: Boolean,
)

/**
 * تنسيق التاريخ الميلادي بالعربية مع رقم الشهر بين قوسين
 */
private fun formatGregorianDate(millis: Long): String {
    val sdf = SimpleDateFormat("EEEE، dd MMMM(M) yyyy", Locale("ar"))
    return sdf.format(Date(millis)) + " م"
}

/**
 * تنسيق الوقت الحالي من طابع زمني محدد (ساعة ودقيقة فقط بدون ثوانٍ)
 */
private fun formatCurrentTime(millis: Long): String {
    val sdf = SimpleDateFormat("hh:mm a", Locale("ar"))
    return sdf.format(Date(millis))
}

/**
 * تنسيق التاريخ الهجري مع إزاحة الأيام
 *
 * يُستخدم تقويم أم القرى (ISLAMIC_UMALQURA) بدلاً من التقويم الحسابي المدني الافتراضي
 * (ISLAMIC_CIVIL)، لأن الأخير يعتمد حسابًا رياضيًا ثابتًا (تناوب 30/29 يومًا) لا علاقة له
 * برؤية الهلال الفعلية، مما يجعله يختلف عادة بيوم أو يومين عن التقويم الرسمي المعلن في
 * الدول العربية. تقويم أم القرى أقرب بكثير للتاريخ الهجري المعتمد رسميًا.
 */
private fun formatHijriDate(millis: Long, dayOffset: Int): String {
    val cal = IslamicCalendar()
    cal.timeZone = android.icu.util.TimeZone.getTimeZone(java.util.TimeZone.getDefault().id)
    cal.setCalculationType(IslamicCalendar.CalculationType.ISLAMIC_UMALQURA)
    cal.timeInMillis = millis
    if (dayOffset != 0) {
        cal.add(IslamicCalendar.DATE, dayOffset)
    }
    val day = cal.get(IslamicCalendar.DAY_OF_MONTH).toString().toArabicNumerals()
    val year = cal.get(IslamicCalendar.YEAR).toString().toArabicNumerals()
    val monthIndex = cal.get(IslamicCalendar.MONTH)
    val hijriMonths = arrayOf(
        "محرم", "صفر", "ربيع الأول", "ربيع الآخر",
        "جمادى الأولى", "جمادى الآخرة", "رجب", "شعبان",
        "رمضان", "شوال", "ذو القعدة", "ذو الحجة"
    )
    val month = hijriMonths.getOrElse(monthIndex) { "" }
    val monthNum = (monthIndex + 1).toString().toArabicNumerals()
    return "$day $month($monthNum) $year هـ"
}

@Composable
fun DashboardScreen(
    vm: AppViewModel,
    onOpenCase: (Long) -> Unit,
    onSeeAlerts: (String) -> Unit,
    // === إصلاح (جزء أول): فقدان موضع التمرير عند فتح جلسة من «قضايا الأسبوع» والرجوع ===
    // بخلاف شاشات القضايا/الموكلين/الأجندة/التنبيهات/الأعمال الإدارية التي تستقبل
    // listState محفوظًا خارج NavHost (في MainActivity)، كانت هذه الشاشة تُنشئ
    // حالة تمرير داخلية بمعزل تمامًا (state = rememberLazyListState() ضمنيًا في
    // LazyColumn). عند فتح جلسة (navigate("case/$it")) تُزال الشاشة من التركيب
    // (composition) بالكامل؛ وعند الرجوع إليها (popBackStack) تُعاد بناؤها من
    // الصفر فتُنشئ حالة تمرير جديدة تبدأ من الأعلى. الحل: استقبال listState محفوظ
    // من المستدعي (بنفس نمط الشاشات الأخرى تمامًا) بدل إنشائه داخليًا، فيبقى محفوظًا
    // في MainActivity طوال عمر شجرة التنقل.
    //
    // هذا الإصلاح ضروري لكنه لم يكن كافيًا بمفرده — انظر الجزء الثاني (الأهم) في
    // شرح upcomingSessions/upcomingNextDates أدناه، حيث كان السبب الجذري الحقيقي
    // لتكرار المشكلة "أغلب الأوقات" هو إعادة إنشاء Flow البيانات نفسها من الصفر
    // عند كل تركيب للشاشة، لا نقص listState وحده.
    listState: LazyListState = rememberLazyListState(),
) {
    val context = LocalContext.current
    val cases by vm.cases.collectAsStateWithLifecycle()
    val clients by vm.clients.collectAsStateWithLifecycle()
    val alerts by vm.alerts.collectAsStateWithLifecycle()
    val officeFiles by vm.officeFiles.collectAsStateWithLifecycle()

    // === إصلاح البحث الخطي O(n) المتكرر داخل كل عنصر من قوائم اليوم/الأسبوع/الشهر ===
    // خريطتان تُبنيان مرة واحدة فقط بدل بحث firstOrNull الخطي المتكرر لكل عنصر
    // في القوائم الثلاث المعروضة (اليوم، الأسبوع، الشهر) — انظر تقرير الأداء.
    val caseById = remember(cases) { cases.associateBy { it.id } }
    val clientById = remember(clients) { clients.associateBy { it.id } }

    // === حالة تفعيل الإشعارات ===
    // تُفحص عند فتح الشاشة وكلما عاد التطبيق للمقدمة (مثلاً بعد العودة من شاشة الإعدادات)
    // حتى يختفي التحذير فور تفعيل المستخدم للإشعارات دون الحاجة لإعادة تشغيل التطبيق.
    val lifecycleOwner = LocalLifecycleOwner.current
    var notificationsEnabled by remember { mutableStateOf(NotificationHelper.areNotificationsEnabled(context)) }
    // إذن المنبهات الدقيقة (SCHEDULE_EXACT_ALARM) — مرفوض افتراضيًا على أندرويد 14+
    // للتطبيقات المثبتة حديثًا. دونه تصل التنبيهات بمنبهات غير دقيقة (قد تتأخر قليلاً).
    var exactAlarmsEnabled by remember { mutableStateOf(NotificationHelper.canScheduleExactAlarms(context)) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationsEnabled = NotificationHelper.areNotificationsEnabled(context)
                val exactNow = NotificationHelper.canScheduleExactAlarms(context)
                // \u0625\u0630\u0627 \u0645\u064e\u0646\u062d \u0627\u0644\u0645\u0633\u062a\u062e\u062f\u0645 \u0625\u0630\u0646 \u0627\u0644\u0645\u0646\u0628\u0647\u0627\u062a \u0627\u0644\u062f\u0642\u064a\u0642\u0629 \u0644\u0644\u062a\u0648 (\u0639\u0627\u062f \u0645\u0646 \u0627\u0644\u0625\u0639\u062f\u0627\u062f\u0627\u062a)\u060c
                // \u062a\u064f\u0639\u0627\u062f \u062c\u062f\u0648\u0644\u0629 \u0643\u0644 \u0627\u0644\u062a\u0646\u0628\u064a\u0647\u0627\u062a \u0644\u062a\u0631\u0642\u064a\u0629 \u0627\u0644\u0645\u0646\u0628\u0647\u0627\u062a \u063a\u064a\u0631 \u0627\u0644\u062f\u0642\u064a\u0642\u0629 \u0625\u0644\u0649 \u062f\u0642\u064a\u0642\u0629.
                if (exactNow && !exactAlarmsEnabled) {
                    vm.rescheduleAllNotificationsSilently()
                }
                exactAlarmsEnabled = exactNow
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // الوقت الحالي (بدقّة الدقيقة) من الساعة المشتركة AppClock — مؤقّت واحد لكل
    // التطبيق بدل مؤقّت مستقل لكل شاشة، ويتوقّف تلقائيًا عند عدم وجود مشترك.
    val now by com.josephlawyer.app.core.util.rememberMinuteTick()
    // === إصلاح فقدان موضع التمرير: القراءة الآن من StateFlow ثابتة في الـ ViewModel ===
    // (انظر شرح الإصلاح الكامل في AppViewModel.upcomingWeekSessions/upcomingWeekNextDates)
    // بدل إنشاء Flow محلي جديد بـ remember(now, week) عند كل تركيب للشاشة — وهو ما
    // كان يُصفّر القائمة إلى فراغ لحظيًا عند الرجوع من تفاصيل قضية فيُفقِد موضع التمرير.
    val todaySessions by vm.todaySessions.collectAsStateWithLifecycle()
    val todayNextDates by vm.todayNextDates.collectAsStateWithLifecycle()
    val upcomingSessions by vm.upcomingWeekSessions.collectAsStateWithLifecycle()
    val upcomingNextDates by vm.upcomingWeekNextDates.collectAsStateWithLifecycle()
    val upcomingMonthSessions by vm.upcomingMonthSessions.collectAsStateWithLifecycle()
    val upcomingMonthNextDates by vm.upcomingMonthNextDates.collectAsStateWithLifecycle()

    val lawyerName by LawyerSettings.getLawyerName(context).collectAsStateWithLifecycle(initialValue = "")
    val lawyerPhone by LawyerSettings.getLawyerPhone(context).collectAsStateWithLifecycle(initialValue = "")
    var editLawyer by remember { mutableStateOf(false) }
    var tempName by remember { mutableStateOf(lawyerName) }
    var tempPhone by remember { mutableStateOf(lawyerPhone) }
    // مسودة غير محفوظة: إذا أُغلقت نافذة بيانات المحامي بالخطأ قبل الحفظ، تبقى القيم
    // المدخلة محفوظة في tempName/tempPhone وتظهر مجددًا عند إعادة الفتح
    // (لا يُعاد تعيينها من القيم المخزّنة إلا إذا لم توجد مسودة معلّقة)
    var lawyerDraftPending by remember { mutableStateOf(false) }

    // === شعار مكتب المحامي (يظهر أعلى ملفات PDF بدل شعار التطبيق) ===
    val logoPath by LawyerSettings.getLawyerLogoPath(context).collectAsStateWithLifecycle(initialValue = "")
    val logoUpdated by LawyerSettings.getLawyerLogoUpdated(context).collectAsStateWithLifecycle(initialValue = 0L)
    // صورة اختِيرت للتو ولم تُحفظ بعد / علم طلب حذف الشعار عند الحفظ.
    var tempLogoUri by remember { mutableStateOf<Uri?>(null) }
    var tempLogoRemoved by remember { mutableStateOf(false) }
    // نافذة تأكيد حذف الشعار — تظهر قبل تنفيذ الحذف فعليًا.
    var confirmLogoDelete by remember { mutableStateOf(false) }
    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            tempLogoUri = uri
            tempLogoRemoved = false
        }
    }
    // شعار المكتب المحفوظ للعرض في بطاقة بيانات المحامي.
    val savedLogo = rememberLogoBitmap(context, logoPath, logoUpdated, null, false)

    // إحصائيات المكتب حساسة؛ تبدأ مخفية وتُعاد إلى حالة الإخفاء عند التنقل لشاشة أخرى والرجوع.
    var officeStatsVisible by remember { mutableStateOf(false) }

    // إزاحة التاريخ الهجري (للتوافق مع الميلادي) - محفوظة في DataStore.
    //
    // === منع الوميض عند التنقل بين التبويبات (بدون حجز الخيط الرئيسي) ===
    // تُقرأ القيمة المحفوظة مرة واحدة فقط عند أول دخول للشاشة، لكن بشكل غير متزامن
    // (LaunchedEffect) بدل runBlocking الذي كان يحجز الخيط الرئيسي وقد يتسبب في
    // تجميد الواجهة أو ANR إذا تأخر القرص. علم hijriOffsetLoaded يضمن أن القراءة
    // تحدث مرة واحدة فقط لكل دخول للشاشة (تمامًا كما كان الهدف الأصلي)، وبعدها تبقى
    // القيمة محفوظة في rememberSaveable فلا يُعاد تحميلها ولا يظهر أي وميض عند
    // التنقل بين التبويبات أو تدوير الشاشة.
    var hijriOffset by rememberSaveable { mutableStateOf(0) }
    var hijriOffsetLoaded by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!hijriOffsetLoaded) {
            hijriOffset = runCatching { LawyerSettings.getHijriOffsetOnce(context) }.getOrDefault(0)
            hijriOffsetLoaded = true
        }
    }

    val pdfScope = rememberCoroutineScope()

    // === قوالب نصوص PDF/Toast — تُقرأ هنا (سياق @Composable) وتُستخدم لاحقًا داخل ===
    // === pdfScope.launch { ... } لأن stringResource() لا يُستدعى إلا من composable ===
    val dashDash = stringResource(R.string.common_dash_placeholder)
    val pdfSessionTitleUpcoming = stringResource(R.string.dashboard_pdf_session_title_upcoming)
    val pdfSessionTitleRegular = stringResource(R.string.dashboard_pdf_session_title_regular)
    val pdfCaseLabelTemplate = stringResource(R.string.dashboard_pdf_case_label)
    val pdfClientLabelTemplate = stringResource(R.string.dashboard_pdf_client_label)
    val pdfCourtLabelTemplate = stringResource(R.string.dashboard_pdf_court_label)
    val pdfPurposeLabelTemplate = stringResource(R.string.dashboard_pdf_purpose_label)
    val pdfDecisionLabelTemplate = stringResource(R.string.dashboard_pdf_decision_label)
    val pdfReportTitle = stringResource(R.string.dashboard_pdf_report_title)
    val pdfFileName = stringResource(R.string.dashboard_pdf_file_name)
    val todayPdfReportTitle = stringResource(R.string.dashboard_today_pdf_report_title)
    val todayPdfFileName = stringResource(R.string.dashboard_today_pdf_file_name)
    val monthPdfReportTitle = stringResource(R.string.dashboard_month_pdf_report_title)
    val monthPdfFileName = stringResource(R.string.dashboard_month_pdf_file_name)
    val exportFailedToast = stringResource(R.string.common_export_failed_toast)

    val todayUpcoming = remember(todaySessions, todayNextDates) {
        (
            todaySessions.map { SessionDisplay(it, it.date, false) } +
                todayNextDates.map { SessionDisplay(it, it.nextDate, true) }
        ).sortedBy { it.displayDate }.distinctBy { it.session.id to it.displayDate }
    }
    val upcomingSessionItems = upcomingSessions.map { SessionDisplay(it, it.date, false) }
    val upcomingNextDateItems = upcomingNextDates.map { SessionDisplay(it, it.nextDate, true) }

    val upcoming = remember(upcomingSessionItems, upcomingNextDateItems) {
        (upcomingSessionItems + upcomingNextDateItems).sortedBy { it.displayDate }.distinctBy { it.session.id to it.displayDate }
    }
    val monthUpcoming = remember(upcomingMonthSessions, upcomingMonthNextDates) {
        (
            upcomingMonthSessions.map { SessionDisplay(it, it.date, false) } +
                upcomingMonthNextDates.map { SessionDisplay(it, it.nextDate, true) }
        ).sortedBy { it.displayDate }.distinctBy { it.session.id to it.displayDate }
    }

    fun exportSessions(items: List<SessionDisplay>, fileName: String, reportTitle: String) {
        pdfScope.launch {
            try {
                val sections = items.map { item ->
                    val session = item.session
                    val linkedCase = caseById[session.caseId]
                    val clientName = linkedCase?.let { linked -> clientById[linked.clientId]?.name } ?: dashDash
                    val caseLabel = linkedCase?.let { formatCaseNumber(it.caseNumber, it.caseYear) + " - " + it.title } ?: dashDash
                    val dateLabel = formatDate(item.displayDate)
                    val titlePrefix = if (item.isNextDate) pdfSessionTitleUpcoming else pdfSessionTitleRegular
                    "$titlePrefix - $dateLabel" to listOf(
                        pdfCaseLabelTemplate.format(caseLabel),
                        pdfClientLabelTemplate.format(clientName),
                        pdfCourtLabelTemplate.format(session.court.ifEmpty { linkedCase?.court.orEmpty() }),
                        pdfPurposeLabelTemplate.format(session.purpose.ifEmpty { dashDash }),
                        pdfDecisionLabelTemplate.format(session.decision.ifEmpty { dashDash }),
                    )
                }
                val file = Exporter.buildPdf(context, fileName, reportTitle, sections, lawyerName, lawyerPhone)
                Exporter.share(context, file, "application/pdf")
            } catch (_: Exception) {
                android.widget.Toast.makeText(context, exportFailedToast, android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }

    val activeCases = cases.count { CaseStatusKey.matches(CaseStatusKey.PENDING, it.status) }
    val upcomingAlertsCount = alerts.count { !it.done && it.date >= now - 86_400_000L }
    val overdueAlertsCount = alerts.count { !it.done && it.date < now - 86_400_000L }

    // التاريخ والوقت الحالي — يُعاد حسابهما كل دقيقة عند تحديث now
    val currentTime = remember(now) { formatCurrentTime(now) }
    val gregorianDate = remember(now) { formatGregorianDate(now) }
    val hijriDate = remember(now, hijriOffset) { formatHijriDate(now, hijriOffset) }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // === تحذير: الإشعارات غير مفعّلة ===
        // يظهر فقط عندما تكون إشعارات التطبيق معطّلة من إعدادات النظام،
        // لأن التنبيهات حينها لن تظهر إطلاقًا رغم جدولتها. يتضمن زرًا لفتح الإعدادات وتفعيلها.
        if (!notificationsEnabled) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.NotificationsOff, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Spacer(Modifier.size(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.dashboard_notifications_disabled_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
                                Text(stringResource(R.string.dashboard_notifications_disabled_message), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f))
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = { NotificationHelper.openNotificationSettings(context) },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(8.dp))
                            Text(stringResource(R.string.dashboard_notifications_enable_now), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // === تحذير: إذن المنبهات الدقيقة غير ممنوح (أندرويد 14+) ===
        // دون هذا الإذن تُجدول التنبيهات بمنبهات غير دقيقة قد تتأخر دقائق في وضع
        // توفير الطاقة. يُعرض التحذير فقط إذا كانت الإشعارات مفعّلة (لتجنب تكدّس التحذيرات).
        if (notificationsEnabled && !exactAlarmsEnabled) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Spacer(Modifier.size(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.dashboard_exact_alarms_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                                Text(stringResource(R.string.dashboard_exact_alarms_message), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f))
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = { NotificationHelper.openExactAlarmSettings(context) },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary, contentColor = MaterialTheme.colorScheme.onSecondary),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(8.dp))
                            Text(stringResource(R.string.dashboard_exact_alarms_enable), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // === بطاقة الترويسة الرئيسية ===
        item {
            Surface(
                color = MaterialTheme.colorScheme.primary,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(12.dp)) {
                    // في RTL يقع زر العين في الطرف الأيسر، فوق مربع الموكلين.
                    Row(verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.dashboard_stats_title), color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(2.dp))
                            Text(stringResource(R.string.dashboard_stats_subtitle), color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f), style = MaterialTheme.typography.bodySmall)
                        }
                        IconButton(onClick = { officeStatsVisible = !officeStatsVisible }) {
                            Icon(
                                if (officeStatsVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                contentDescription = if (officeStatsVisible) stringResource(R.string.dashboard_hide_stats_cd) else stringResource(R.string.dashboard_show_stats_cd),
                                tint = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    val hiddenValue = "•••"
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MiniStat(stringResource(R.string.dashboard_stat_cases), if (officeStatsVisible) cases.size.toString() else hiddenValue, Modifier.weight(1f))
                        MiniStat(stringResource(R.string.dashboard_stat_active), if (officeStatsVisible) activeCases.toString() else hiddenValue, Modifier.weight(1f))
                        MiniStat(stringResource(R.string.dashboard_stat_clients), if (officeStatsVisible) clients.size.toString() else hiddenValue, Modifier.weight(1f))
                        MiniStat(stringResource(R.string.dashboard_stat_files), if (officeStatsVisible) officeFiles.size.toString() else hiddenValue, Modifier.weight(1f))
                    }
                }
            }
        }

        // === بطاقة التاريخ والوقت ===
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(Modifier.padding(16.dp)) {
                    // الوقت الحالي
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.size(8.dp))
                        Text(currentTime, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }

                    Spacer(Modifier.height(12.dp))

                    // التاريخ الميلادي
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Event, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.size(6.dp))
                        Text(stringResource(R.string.dashboard_gregorian_label), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.size(6.dp))
                        Text(gregorianDate, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    }

                    Spacer(Modifier.height(8.dp))

                    // التاريخ الهجري
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.size(6.dp))
                        Text(stringResource(R.string.dashboard_hijri_label), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.size(6.dp))
                        Text(hijriDate, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    }

                    Spacer(Modifier.height(12.dp))

                    // أزرار تعديل التاريخ الهجري
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(stringResource(R.string.dashboard_hijri_adjust_label), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.size(8.dp))
                        listOf(-2, -1, 0, 1, 2).forEach { offset ->
                            val isSelected = hijriOffset == offset
                            FilledTonalButton(
                                onClick = {
                                    hijriOffset = offset
                                    CoroutineScope(Dispatchers.IO).launch {
                                        LawyerSettings.saveHijriOffset(context, offset)
                                    }
                                },
                                modifier = Modifier
                                    .padding(horizontal = 2.dp)
                                    .height(25.dp)
                                    // عرض مضاعف (كان 20dp فعليًا ~32dp مع الحشوة) لتسهيل النقر
                                    .defaultMinSize(minWidth = 40.dp),
                                colors = if (isSelected)
                                    androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                else
                                    androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            ) {
                                Text(
                                    if (offset > 0) "+${offset.toString().toArabicNumerals()}" else offset.toString().toArabicNumerals(),
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 12.sp,
                                    lineHeight = 12.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // === بطاقة بيانات المحامي ===
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // شعار المكتب المحفوظ يحل محل أيقونة الشخص يمين عبارة «بيانات المحامي»،
                        // مقصوصًا داخل إطار مربع (دون تشويه أو تمديد) ومُصغّرًا تلقائيًا
                        // بالحجم المناسب لموضع الأيقونة. عند عدم وجود شعار محفوظ تبقى
                        // أيقونة الشخص الأصلية كما هي.
                        val headerLogo = savedLogo
                        if (headerLogo != null) {
                            Image(
                                bitmap = headerLogo.asImageBitmap(),
                                contentDescription = stringResource(R.string.dashboard_lawyer_logo_cd),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color.White),
                            )
                        } else {
                            Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                        Spacer(Modifier.size(8.dp))
                        Text(stringResource(R.string.dashboard_lawyer_info_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        IconButton(onClick = {
                            // لا تُستبدل المسودة غير المحفوظة بالقيم المخزّنة إن وُجدت
                            if (!lawyerDraftPending) {
                                tempName = lawyerName
                                tempPhone = lawyerPhone
                            }
                            // إعادة ضبط مسودة الشعار عند فتح النافذة
                            tempLogoUri = null
                            tempLogoRemoved = false
                            editLawyer = true
                        }) {
                            Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.common_edit), tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    if (lawyerName.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.size(4.dp))
                            Text(lawyerName, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    if (lawyerPhone.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.size(4.dp))
                            Text(lawyerPhone, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    if (lawyerName.isBlank() && lawyerPhone.isBlank()) {
                        Text(stringResource(R.string.dashboard_lawyer_info_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // === بطاقات الإحصائيات ===
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                StatCard(
                    label = stringResource(R.string.dashboard_alerts_upcoming),
                    value = upcomingAlertsCount.toString().toArabicNumerals(),
                    icon = Icons.Default.NotificationsActive,
                    tint = Color(0xFFC0392B),
                    modifier = Modifier.weight(1f),
                    onClick = { onSeeAlerts("قادمة") },
                )
                StatCard(
                    label = stringResource(R.string.dashboard_alerts_overdue),
                    value = overdueAlertsCount.toString().toArabicNumerals(),
                    icon = Icons.Default.NotificationsOff,
                    tint = Color(0xFFE67E22),
                    modifier = Modifier.weight(1f),
                    onClick = { onSeeAlerts("فائتة") },
                )
                StatCard(
                    label = stringResource(R.string.dashboard_week_sessions),
                    value = (todayUpcoming.size + upcoming.size).toString().toArabicNumerals(),
                    icon = Icons.Default.Event,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // === جلسات اليوم ثم جلسات بقية الأسبوع ===
        item {
            Row(modifier = Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Today, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.dashboard_today_sessions_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                IconButton(onClick = { exportSessions(todayUpcoming, todayPdfFileName, todayPdfReportTitle) }) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = stringResource(R.string.dashboard_export_today_pdf_cd), tint = MaterialTheme.colorScheme.tertiary)
                }
            }
        }
        if (todayUpcoming.isEmpty()) {
            item {
                Text(stringResource(R.string.dashboard_no_sessions_today), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            items(todayUpcoming, key = { "today-${it.session.id}-${it.displayDate}" }) { item ->
                val linkedCase = caseById[item.session.caseId]
                val linkedClient = linkedCase?.let { linked -> clientById[linked.clientId] }
                DashboardSessionCard(item, linkedCase, linkedClient, onOpenCase)
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Event, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.dashboard_upcoming_sessions_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                IconButton(onClick = { exportSessions(upcoming, pdfFileName, pdfReportTitle) }) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = stringResource(R.string.dashboard_export_week_pdf_cd), tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
        if (upcoming.isEmpty()) {
            item {
                Text(stringResource(R.string.dashboard_no_sessions_this_week), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            items(upcoming, key = { "week-${it.session.id}-${it.displayDate}" }) { item ->
                val linkedCase = caseById[item.session.caseId]
                val linkedClient = linkedCase?.let { linked -> clientById[linked.clientId] }
                DashboardSessionCard(item, linkedCase, linkedClient, onOpenCase, zeroDaysAsTomorrow = true)
            }
        }

        // === جلسات بقية الشهر؛ استعلامها يبدأ بعد نهاية الأسبوع لمنع أي تكرار ===
        item {
            Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.dashboard_upcoming_month_sessions_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                IconButton(onClick = { exportSessions(monthUpcoming, monthPdfFileName, monthPdfReportTitle) }) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = stringResource(R.string.dashboard_export_month_pdf_cd), tint = MaterialTheme.colorScheme.secondary)
                }
            }
        }
        if (monthUpcoming.isEmpty()) {
            item {
                Text(stringResource(R.string.dashboard_no_sessions_this_month), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            items(monthUpcoming, key = { "month-${it.session.id}-${it.displayDate}" }) { item ->
                val linkedCase = caseById[item.session.caseId]
                val linkedClient = linkedCase?.let { linked -> clientById[linked.clientId] }
                DashboardSessionCard(item, linkedCase, linkedClient, onOpenCase)
            }
        }
        item { Spacer(Modifier.height(60.dp)) }
    }

    if (editLawyer) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = {
                // إغلاق بالخطأ (نقر خارج النافذة/رجوع): تُعلّم المسودة كمعلّقة لتبقى عند إعادة الفتح
                lawyerDraftPending = true
                editLawyer = false
            },
            title = { Text(stringResource(R.string.dashboard_lawyer_info_title)) },
            text = {
                val dialogLogo = rememberLogoBitmap(context, logoPath, logoUpdated, tempLogoUri, tempLogoRemoved)
                Column {
                    OutlinedTextField(
                        value = tempName,
                        onValueChange = { tempName = it },
                        label = { com.josephlawyer.app.office.components.InputFieldLabel(stringResource(R.string.common_name_label)) },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = tempPhone,
                        onValueChange = { tempPhone = it },
                        label = { com.josephlawyer.app.office.components.InputFieldLabel(stringResource(R.string.common_phone_label)) },
                        leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(16.dp))
                    // === شعار المكتب — يظهر أعلى ملفات PDF بدل شعار التطبيق ===
                    Text(
                        stringResource(R.string.dashboard_lawyer_logo_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (dialogLogo != null) Color.White
                                    else MaterialTheme.colorScheme.surfaceVariant,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (dialogLogo != null) {
                                // عرض الشعار مقصوصًا داخل الإطار المربع (ContentScale.Crop)
                                // دون تشويه أو تغيير أبعاد الصورة الأصلية المحفوظة نفسها.
                                Image(
                                    bitmap = dialogLogo.asImageBitmap(),
                                    contentDescription = stringResource(R.string.dashboard_lawyer_logo_cd),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(12.dp)),
                                )
                            } else {
                                Icon(
                                    Icons.Default.Image,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                        }
                        Spacer(Modifier.size(12.dp))
                        Column(Modifier.weight(1f)) {
                            OutlinedButton(
                                onClick = { logoPicker.launch("image/*") },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(6.dp))
                                Text(
                                    stringResource(
                                        if (dialogLogo != null) R.string.dashboard_lawyer_logo_change
                                        else R.string.dashboard_lawyer_logo_choose,
                                    ),
                                )
                            }
                            if (dialogLogo != null) {
                                androidx.compose.material3.TextButton(
                                    // لا يُنفّذ الحذف مباشرةً؛ تُفتح نافذة تأكيد أولًا.
                                    onClick = { confirmLogoDelete = true },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.size(6.dp))
                                    Text(stringResource(R.string.dashboard_lawyer_logo_remove), color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    val nameToSave = tempName.trim()
                    val phoneToSave = tempPhone.trim()
                    val logoToSave = tempLogoUri
                    val removeLogo = tempLogoRemoved
                    CoroutineScope(Dispatchers.IO).launch {
                        LawyerSettings.saveLawyerInfo(context, nameToSave, phoneToSave)
                        when {
                            logoToSave != null -> runCatching { LawyerSettings.saveLawyerLogo(context, logoToSave) }
                            removeLogo -> LawyerSettings.clearLawyerLogo(context)
                        }
                    }
                    lawyerDraftPending = false // تم الحفظ — لا مسودة معلّقة
                    editLawyer = false
                }) { Text(stringResource(R.string.common_save)) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = {
                    // إلغاء صريح: تُحفظ المسودة أيضًا تحسّبًا للإغلاق غير المقصود
                    lawyerDraftPending = true
                    editLawyer = false
                }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }

    // === نافذة تأكيد حذف شعار المكتب ===
    // تظهر فوق نافذة بيانات المحامي عند الضغط على «حذف الشعار»، ولا يُعلّم
    // الشعار للحذف إلا بعد تأكيد صريح من المستخدم.
    if (confirmLogoDelete) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmLogoDelete = false },
            title = { Text(stringResource(R.string.dashboard_lawyer_logo_remove_confirm_title)) },
            text = { Text(stringResource(R.string.dashboard_lawyer_logo_remove_confirm_message)) },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    tempLogoUri = null
                    tempLogoRemoved = true
                    confirmLogoDelete = false
                }) { Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { confirmLogoDelete = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }
}

@Composable
private fun DashboardSessionCard(
    item: SessionDisplay,
    linkedCase: com.josephlawyer.app.core.data.CaseEntity?,
    linkedClient: com.josephlawyer.app.core.data.Client?,
    onOpenCase: (Long) -> Unit,
    zeroDaysAsTomorrow: Boolean = false,
) {
    val session = item.session
    val dash = stringResource(R.string.common_dash_placeholder)
    val detailValue = if (item.isNextDate) {
        stringResource(R.string.dashboard_decision_value, session.decision.ifBlank { dash })
    } else {
        session.purpose.ifBlank { dash }
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        onClick = { onOpenCase(session.caseId) },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            val days = daysUntil(item.displayDate)
            val caseTint = statusColor(linkedCase?.status ?: "")
            Box(
                modifier = Modifier.size(50.dp).background(
                    if (item.isNextDate) MaterialTheme.colorScheme.secondary.copy(alpha = 0.15f) else caseTint.copy(alpha = 0.15f),
                    RoundedCornerShape(12.dp),
                ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (item.isNextDate) Icons.Default.Schedule else Icons.Default.Gavel,
                    contentDescription = null,
                    tint = if (item.isNextDate) MaterialTheme.colorScheme.secondary else caseTint,
                )
            }
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Text(linkedCase?.title ?: stringResource(R.string.dashboard_case_fallback_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                linkedClient?.let { client ->
                    Text(stringResource(R.string.dashboard_client_label, client.name), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                }
                val number = linkedCase?.let { formatCaseNumber(it.caseNumber, it.caseYear) }.orEmpty()
                Text(
                    listOf(number.takeIf { it.isNotBlank() }, detailValue).filterNotNull().joinToString(" • ") +
                        if (item.isNextDate) stringResource(R.string.dashboard_alert_suffix) else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    formatDate(item.displayDate) + when {
                        days <= 0L && zeroDaysAsTomorrow -> stringResource(R.string.dashboard_tomorrow_suffix)
                        days == 0L -> stringResource(R.string.dashboard_today_suffix)
                        days in 1..7 -> stringResource(R.string.dashboard_days_remaining_suffix, days.toString().toArabicNumerals())
                        else -> ""
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (item.isNextDate) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                )
            }
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = MaterialTheme.colorScheme.outline)
        }
    }
}

/**
 * تحميل صورة شعار المكتب (Bitmap) خارج الخيط الرئيسي:
 * - [removed] = true → لا صورة (طلب حذف معلّق).
 * - [overrideUri] موجود → الصورة المختارة حديثًا (قبل الحفظ).
 * - وإلا → ملف الشعار المحفوظ من [logoPath].
 * [logoUpdated] يُدرَج كمفتاح لإعادة القراءة عند تغيّر الشعار.
 */
@Composable
private fun rememberLogoBitmap(
    context: android.content.Context,
    logoPath: String,
    logoUpdated: Long,
    overrideUri: Uri?,
    removed: Boolean,
): android.graphics.Bitmap? {
    return produceState<android.graphics.Bitmap?>(
        initialValue = null,
        logoPath, logoUpdated, overrideUri, removed,
    ) {
        value = withContext(Dispatchers.IO) {
            try {
                when {
                    removed -> null
                    overrideUri != null ->
                        context.contentResolver.openInputStream(overrideUri)?.use {
                            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply {
                                inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
                                inScaled = false
                            })
                        }
                    logoPath.isNotBlank() && File(logoPath).exists() ->
                        BitmapFactory.decodeFile(
                            logoPath,
                            BitmapFactory.Options().apply {
                                inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
                                inScaled = false
                            },
                        )
                    else -> null
                }
            } catch (_: Exception) {
                null
            }
        }
    }.value
}

@Composable
private fun MiniStat(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(color = Color.White.copy(alpha = 0.14f), shape = RoundedCornerShape(14.dp), modifier = modifier) {
        Column(Modifier.padding(12.dp)) {
            Text(value, color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(label, color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, icon: ImageVector, tint: Color, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val content: @Composable () -> Unit = {
        Column(Modifier.padding(12.dp)) {
            Box(
                modifier = Modifier.size(36.dp).background(tint.copy(alpha = 0.15f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) { Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp)) }
            Spacer(Modifier.height(8.dp))
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    if (onClick != null) {
        Card(
            modifier = modifier,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            onClick = onClick,
        ) { content() }
    } else {
        // لا نستخدم enabled = false حتى لا تظهر بطاقة "جلسات الأسبوع" باهتة/رمادية؛
        // تبقى خلفيتها ونصوصها بنفس تنسيق البطاقات المجاورة مع اختلاف أيقونة التقويم فقط.
        Card(
            modifier = modifier,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) { content() }
    }
}
