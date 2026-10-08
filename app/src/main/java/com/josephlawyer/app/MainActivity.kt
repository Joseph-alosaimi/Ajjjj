package com.josephlawyer.app

/**
 * MainActivity - النشاط الرئيسي للتطبيق
 * 
 * هذا الملف يمثل نقطة الدخول الرئيسية لتطبيق مكتب المحامي.
 * يتضمن:
 * - إعداد واجهة المستخدم الرئيسية مع شريط التنقل السفلي
 * - إدارة التنقل بين الشاشات المختلفة باستخدام Navigation Compose
 * - دعم الوضع الداكن والفاتح
 * - دعم اتجاه RTL للغة العربية
 * 
 * الشاشات المتاحة:
 * - لوحة التحكم (Dashboard)
 * - القضايا (Cases)
 * - أجندة الجلسات (Agenda)
 * - الموكلين (Clients)
 * - التنبيهات (Alerts)
 * - التقارير (Reports)
 * - الإعدادات (Settings)
 * - حول التطبيق (About)
 */

/**
 * ===================== تجزئة MainActivity =====================
 * كان هذا الملف يتجاوز 1280 سطرًا ويجمع النشاط والواجهة الرئيسية وكل وجهات
 * التنقّل ومساعداته. قُسّم إلى ملفات متخصصة داخل الحزمة نفسها بلا أي تغيير
 * في السلوك أو الشاشات أو المسارات:
 *   • MainActivity.kt   — النشاط الرئيسي فقط (دورة الحياة والأذونات والثيم).
 *   • MainApp.kt        — الهيكل الرئيسي: الأشرطة والقوائم والحوارات.
 *   • MainNavGraph.kt   — كل وجهات NavHost في دالة امتداد واحدة.
 *   • MainNavigation.kt — التبويبات والمسارات وأدوات التنقّل الآمن.
 */

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.josephlawyer.app.R
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.josephlawyer.app.library.encyclopedia.EncyclopediaReaderSettings
import com.josephlawyer.app.core.ui.theme.AjnedhAppTheme

/**
 * النشاط الرئيسي للتطبيق
 * يُنشأ عند بدء تشغيل التطبيق ويقوم بإعداد واجهة المستخدم
 */
class MainActivity : ComponentActivity() {

    /**
     * طلب فتح قائمة التنبيهات قادم من إشعار (تتغير قيمته مع كل إشعار جديد
     * ليُعاد تشغيل LaunchedEffect حتى لو كان التطبيق مفتوحًا بالفعل على التنبيهات)
     */
    private val openAlertsRequest = mutableStateOf(0L)
    private val openNotesRequest = mutableStateOf(0L)

    /**
     * إصلاح 18: بدل طلب الأذونات دفعةً عند الإقلاع، يُعرض حوار توضيحي (rationale)
     * لإذن الإشعارات أولًا، ولا يُطلب الإذن من النظام إلا بموافقة المستخدم.
     * إذن التخزين (أندرويد 9 وأقل) يُطلب وقت التصدير فقط (انظر Exporter.share).
     */
    private val showNotificationRationale = mutableStateOf(false)

    private fun notificationPermissionMissing(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

    private fun rationalePrefs() = getSharedPreferences("permission_rationale", Context.MODE_PRIVATE)

    private fun launchNotificationPermissionRequest() {
        ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1001)
    }

    @Deprecated("Deprecated in Java")
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 1001 && grantResults.any { it == PackageManager.PERMISSION_GRANTED }) {
            // بعد منح إذن الإشعارات: إظهار الإشعار الدائم للملاحظات إن كان مفعّلًا (كان يُتجاهل لغياب الإذن)
            runCatching {
                com.josephlawyer.app.office.notes.notification.OngoingNotificationHelper.showOrUpdateNotification(this)
                com.josephlawyer.app.office.notes.notification.OngoingNotificationHelper.scheduleDailyMidnightAlarm(this)
            }
        }
    }

    /** قراءة طلب فتح التنبيهات من Intent الإشعار (عند الإقلاع أو والتطبيق مفتوح) */
    private fun consumeNotificationIntent(intent: android.content.Intent?) {
        if (intent?.getBooleanExtra("open_alerts", false) == true) {
            openAlertsRequest.value = System.currentTimeMillis()
            // منع إعادة المعالجة عند إعادة إنشاء النشاط (تدوير الشاشة)
            intent.removeExtra("open_alerts")
        }
        if (intent?.getBooleanExtra("open_notes", false) == true) {
            openNotesRequest.value = System.currentTimeMillis()
            intent.removeExtra("open_notes")
        }
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(com.josephlawyer.app.core.util.SessionLocale.wrap(newBase))
    }

    override fun onDestroy() {
        if (isFinishing) {
            com.josephlawyer.app.library.encyclopedia.EncyclopediaReaderSettings.reset()
        }
        super.onDestroy()
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        // التطبيق مفتوح بالفعل ووصل Intent جديد من إشعار (بفضل FLAG_ACTIVITY_SINGLE_TOP)
        consumeNotificationIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        // بوابة التعاليق تُحدّث فورًا: عند حلول الخامسة مساء يوم التحقق الدوري
        // (كل يومين) تظهر الملفات كغير محمّلة إلى أن ينجح الفحص، بلا حذف للكاش.
        com.josephlawyer.app.core.data.local.RemoteAssets.prepareTaaliqVerificationState(this)
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            // تأخير قصير يحافظ على سرعة رسم الواجهة؛ الفحص نفسه لا يعمل قبل موعده
            // ولا يعمل دون شبكة، وعند نجاحه يعيد فتح الكاش الموجود فورًا.
            kotlinx.coroutines.delay(1500)
            com.josephlawyer.app.core.data.local.RemoteAssets.verifyTaaliqSourcesIfOnline(this@MainActivity)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // تفعيل عرض حواف الشاشة الكاملة (للأندرويد 15+)
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // إصلاح 18: إذن الإشعارات يُطلب بعد شاشة توضيح (مرة واحدة) بدل الطلب الصامت عند الإقلاع
        if (notificationPermissionMissing() && !rationalePrefs().getBoolean("notifications_shown", false)) {
            showNotificationRationale.value = true
        }
        // إظهار الإشعار المثبت على شريط الإشعارات بمجرد فتح التطبيق دون اشتراط فتح صفحة الملاحظات
        runCatching {
            com.josephlawyer.app.office.notes.notification.OngoingNotificationHelper.createNotificationChannel(this)
            com.josephlawyer.app.office.notes.notification.OngoingNotificationHelper.showOrUpdateNotification(this)
            com.josephlawyer.app.office.notes.notification.OngoingNotificationHelper.scheduleDailyMidnightAlarm(this)
        }
        // ضمان جدولة النسخة الاحتياطية اليومية حتى في أول تشغيل للتطبيق.
        com.josephlawyer.app.core.util.AutomaticBackupManager.scheduleNext(this)
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            val custom = com.josephlawyer.app.core.data.LawyerSettings.getEncyclopediaSourceUrlOnce(this@MainActivity)
            com.josephlawyer.app.core.data.local.RemoteAssets.setCustomReleaseBase(custom)
        }
        // معالجة الفتح من إشعار (التطبيق كان مغلقًا)
        consumeNotificationIntent(intent)
        // ضبط لون شريط الحالة على الأسود وأيقوناته بيضاء
        window.statusBarColor = Color.BLACK
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
        }
        setContent {
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            // قراءة الوضع الداكن المحفوظ من DataStore
            val savedDark by com.josephlawyer.app.core.data.LawyerSettings.getDarkMode(context).collectAsStateWithLifecycle(initialValue = false)
            // حالة الوضع الداكن - محفوظة عبر تدوير الشاشة ومزامنة مع DataStore
            var dark by rememberSaveable { mutableStateOf(false) }
            // مزامنة القيمة المحفوظة عند تحميلها من DataStore
            LaunchedEffect(savedDark) { dark = savedDark }
            // اتجاه الواجهة يأتي من لغة النظام: العربية RTL والإنجليزية LTR.
            AjnedhAppTheme(darkTheme = dark) {
                MainApp(
                    dark = dark,
                    onToggleDark = {
                        dark = it
                        scope.launch { com.josephlawyer.app.core.data.LawyerSettings.saveDarkMode(context, it) }
                    },
                    openAlertsRequest = openAlertsRequest.value,
                    openNotesRequest = openNotesRequest.value,
                )
                // إصلاح 18: شاشة توضيح سبب طلب إذن الإشعارات قبل نافذة النظام
                if (showNotificationRationale.value) {
                    androidx.compose.material3.AlertDialog(
                        onDismissRequest = {
                            showNotificationRationale.value = false
                            rationalePrefs().edit().putBoolean("notifications_shown", true).apply()
                        },
                        title = { androidx.compose.material3.Text(stringResource(R.string.permission_notifications_rationale_title)) },
                        text = { androidx.compose.material3.Text(stringResource(R.string.permission_notifications_rationale_message)) },
                        confirmButton = {
                            androidx.compose.material3.TextButton(onClick = {
                                showNotificationRationale.value = false
                                rationalePrefs().edit().putBoolean("notifications_shown", true).apply()
                                launchNotificationPermissionRequest()
                            }) { androidx.compose.material3.Text(stringResource(R.string.permission_rationale_allow)) }
                        },
                        dismissButton = {
                            androidx.compose.material3.TextButton(onClick = {
                                showNotificationRationale.value = false
                                rationalePrefs().edit().putBoolean("notifications_shown", true).apply()
                            }) { androidx.compose.material3.Text(stringResource(R.string.permission_rationale_later)) }
                        },
                    )
                }
            }
        }
    }

    /**
     * إصلاح 18: أُزيل الطلب الجماعي للأذونات عند بدء التشغيل.
     * - إذن الإشعارات (أندرويد 13+): يُطلب بعد حوار توضيحي أعلاه، أو وقت الاستخدام
     *   (اختيار تاريخ تنبيه في DatePickerField / شاشة الملاحظات).
     * - إذن الكتابة للتخزين (أندرويد 9 وأقل): يُطلب وقت التصدير فقط في Exporter.share.
     */
}
