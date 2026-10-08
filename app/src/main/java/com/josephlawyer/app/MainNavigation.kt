package com.josephlawyer.app

import androidx.activity.ComponentActivity
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.josephlawyer.app.R
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable

/**
 * نموذج بيانات لعنصر التنقل في الشريط السفلي
 * @param route مسار التنقل
 * @param label التسمية المعروضة
 * @param icon الأيقونة
 */
internal data class Tab(val route: String, val label: String, val icon: ImageVector)

/**
 * قائمة عناصر التنقل في الشريط السفلي.
 * دالة composable (بدل قيمة ثابتة) لأن تسميات التبويبات تُقرأ من strings.xml
 * عبر stringResource() الذي يتطلب سياق @Composable — تمهيدًا لدعم العربية والإنجليزية.
 */
@Composable
internal fun rememberTabs(): List<Tab> = listOf(
    Tab("dashboard", stringResource(R.string.tab_dashboard), Icons.Default.Dashboard),
    Tab("cases", stringResource(R.string.tab_cases), Icons.Default.Gavel),
    Tab("clients", stringResource(R.string.tab_clients), Icons.Default.Group),
    Tab("agenda", stringResource(R.string.tab_agenda), Icons.Default.CalendarMonth),
    Tab("alerts", stringResource(R.string.tab_alerts), Icons.Default.Notifications),
    Tab("admin", stringResource(R.string.tab_admin), Icons.Default.Assignment),
    Tab("office-files", stringResource(R.string.tab_office_files), Icons.Default.Folder),
    Tab("important-tools", stringResource(R.string.tab_important_tools), Icons.Default.Calculate),
    Tab("encyclopedia", stringResource(R.string.tab_encyclopedia), Icons.Default.MenuBook),
    Tab("alraaya", stringResource(R.string.tab_alraaya), Icons.Default.Balance),
    Tab("sanhoury", stringResource(R.string.tab_sanhoury), Icons.Default.AutoStories),
    Tab("taaliq", stringResource(R.string.tab_taaliq), Icons.Default.RateReview),
    Tab("online", stringResource(R.string.tab_online), Icons.Default.Public),
    Tab("chess", stringResource(R.string.tab_chess), Icons.Default.SportsEsports),
)

/**
 * === أزرار الشريط السفلي ذات القوائم المنبثقة ===
 *
 * مفتاحان داخليان (ليسا مساري تنقّل) يمثّلان زري «المكتب» و«المكتبة».
 * النقر على أيٍ منهما يفتح قائمة عمودية فوقه مباشرةً بنفس عرضه، تضمّ التبويبات
 * المنقولة إليه بالترتيب أدناه. وجهات التنقل والشاشات نفسها لم تتغير إطلاقًا.
 */
internal const val OFFICE_GROUP_KEY = "group-office"
internal const val LIBRARY_GROUP_KEY = "group-library"
internal const val LAW_SHORTCUT_KEY = "law-shortcut"

/**
 * === مسارات الصفحات المدموجة داخل NavHost الرئيسي (إصلاح 2.1) ===
 * - «القرآن الكريم» و«الأحاديث النبوية» في قائمة زر «المكتبة».
 * - «الملاحظات» في قائمة زر «المكتب».
 * تُفتح كوجهات Compose داخل المكدس الموحّد (مع الإبقاء على أنشطة library/notes
 * للتشغيل المستقل إن لزم لاحقًا).
 */
// مسارات داخل NavHost الرئيسي (بدل أنشطة منفصلة) لتوحيد مكدس الرجوع والحالة
internal const val EXTERNAL_QURAN_ROUTE = "library/quran"
internal const val EXTERNAL_HADITH_ROUTE = "library/hadith"
internal const val EXTERNAL_NOTES_ROUTE = "notes"

/** صفحات قائمة زر «المكتب» بالترتيب المطلوب */
internal val OFFICE_GROUP_ROUTES = listOf(
    "dashboard", "cases", "clients", "agenda", "alerts", "admin", "office-files",
)

/** صفحات قائمة زر «المكتبة» بالترتيب المطلوب */
internal val LIBRARY_GROUP_ROUTES = listOf(
    "encyclopedia", "alraaya", "sanhoury", "taaliq",
)

/**
 * زر أيقونة للتنقل في الشريط العلوي
 * 
 * @param icon الأيقونة المعروضة
 * @param selected هل الزر محدد حالياً
 * @param onClick دالة النقر
 */
@Composable
internal fun IconButtonNav(icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    androidx.compose.material3.IconButton(onClick = onClick) {
        Icon(icon, contentDescription = null, tint = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onPrimary)
    }
}

/**
 * === حماية النقرات الشبح (Ghost Clicks) — مقصورة على تبويب موسوعة الراية فقط ===
 *
 * المشكلة المرصودة أصلًا: عند الرجوع بسرعة من شاشة فرعية (مثل قائمة قوانين قسم في
 * موسوعة الراية) والنقر فورًا على الشاشة التي ظهرت، قد يصل نقر المستخدم فعليًا
 * إلى معالج النقر (onClick) الخاص بالشاشة القديمة التي بدأت مغادرتها بالفعل
 * (وليس الشاشة الجديدة الظاهرة)، فيُنفَّذ تنقّل خاطئ بناءً على بيانات الشاشة
 * القديمة (كفتح قانون معيّن بحسب ترتيبه في قائمة قديمة) فوق الشاشة الجديدة.
 * السبب: قد يستغرق تفريغ الشاشة القديمة من الذاكرة وإعادة رسم الشاشة الجديدة
 * جزءًا من الإطار (frame) التالي، فإذا وصلت نقرة المستخدم قبل اكتمال ذلك، تُعالَج
 * وكأنها لا تزال موجّهة للشاشة القديمة.
 *
 * الحل (موصى به رسميًا من Google لمعالجة هذه الفئة من الأخطاء بالضبط): قبل تنفيذ
 * أي navigate() أو popBackStack()، نتحقق أن دورة حياة الوجهة الحالية
 * (currentBackStackEntry) في حالة RESUMED فعلاً. أي نقرة شبح تصل من شاشة تجري
 * مغادرتها بالفعل تجد أن دورة حياتها ليست RESUMED، فتُتجاهل تلقائيًا دون أي أثر.
 *
 * === توحيد الحماية (إصلاح 2.3) ===
 * تُستخدم navigateSafely/popBackStackSafely في كل تنقّل داخل NavHost الرئيسي
 * (ما عدا آلية navigateTab للتبويبات السفلية التي تحتاج popBackStack(route) خاصًا).
 * ذلك يمنع النقرات الشبح والضغطات المتكررة أثناء انتقال الشاشات.
 */

/**
 * ViewModel مربوط بـ Activity (مشترك بين الوجهات) مع إنشاء كسول عند أول استدعاء
 * من شاشة تحتاجّه (إصلاح 7.2).
 */
@Composable
internal inline fun <reified VM : ViewModel> activityViewModel(): VM {
    val activity = LocalContext.current as ComponentActivity
    return viewModel(viewModelStoreOwner = activity)
}

internal fun NavHostController.isCurrentEntryResumed(): Boolean =
    currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED

/** تنقّل آمن: يتجاهل النقرات الشبح إن لم تكن الوجهة الحالية RESUMED. */
internal fun NavHostController.navigateSafely(route: String) {
    if (!isCurrentEntryResumed()) return
    navigate(route) {
        // يمنع تكديس نسخ مكررة لنفس الوجهة عند النقر المتكرر
        launchSingleTop = true
    }
}

/** رجوع آمن: يتجاهل ضغطات الرجوع الشبح أثناء انتقال سابق لم يكتمل. */
internal fun NavHostController.popBackStackSafely() {
    if (isCurrentEntryResumed()) popBackStack()
}

/**
 * دالة مساعدة للتنقل بين المسارات (التبويبات السفلية والشاشات الفرعية).
 *
 * @param route المسار المستهدف
 * @param bottomTab هل هذا تنقل بين عناصر الشريط السفلي
 *
 * === آلية التنقل بين التبويبات (النمط الرسمي المعتمد من Google) ===
 * عند التنقل بين تبويبات الشريط السفلي:
 * - popUpTo(startDestination) مع saveState = true: يعود للوجهة الجذرية مع *حفظ*
 *   حالة الشاشة المغادَرة (موضع التمرير والمدخلات) بدل تدميرها وإعادة بنائها.
 * - launchSingleTop = true: يمنع إنشاء نسخة ثانية من الوجهة نفسها.
 * - restoreState = true: يستعيد الحالة المحفوظة للتبويب المستهدف إن وُجدت.
 * كما لا يحدث الاستدعاء أصلاً إن كان المستخدم في التبويب نفسه (يُفحص في onClick)،
 * مما يمنع الوميض وإعادة التحميل عند الضغط على التبويب الحالي.
 *
 * ملاحظة: هذه الدالة لا تستخدم حماية النقرات الشبح (isCurrentEntryResumed) عمدًا؛
 * انظر شرح السبب في التعليق أعلى isCurrentEntryResumed.
 */
internal fun NavHostController.navigateTab(route: String, bottomTab: Boolean) {
    if (bottomTab) {
        // === إصلاح: العودة إلى التبويب إن كان موجودًا بالفعل في مكدس الرجوع ===
        // مثال المشكلة: المستخدم في "الرئيسية" ثم يفتح "الإعدادات" (تُدفع فوق المكدس)،
        // ثم ينقر تبويب "الرئيسية". الرئيسية هي الوجهة الجذرية الموجودة أصلاً في قاع
        // المكدس، فكان launchSingleTop يعتبرها "موجودة" ولا يُكمل الانتقال، فيبقى المستخدم
        // عالقًا في شاشة الإعدادات. الحل: نُزيل الشاشات المدفوعة فوق الوجهة ونعود إليها مباشرة.
        //
        // popBackStack(route, false): يُخرج كل ما فوق الوجهة المستهدفة ويعود إليها دون
        // إعادة إنشائها، ويُرجع true إن كانت الوجهة موجودة فعلاً في المكدس.
        val poppedToExisting = popBackStack(route, false)
        if (!poppedToExisting) {
            // التبويب غير موجود في المكدس — ننتقل إليه مع حفظ/استعادة حالة التبويبات
            navigate(route) {
                popUpTo(graph.startDestinationId) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    } else {
        // للتنقل إلى شاشات فرعية (الإعدادات، التقارير، حول المكتب):
        // يُدفع المسار فوق المكدس الحالي دون مسحه، بحيث يعيد زر الرجوع
        // المستخدم إلى الشاشة التي كان فيها بالضبط، وليس إلى الرئيسية.
        //
        // === إصلاح التنقل الدائري بين الشاشات الفرعية (الإعدادات ↔ التقارير ↔ حول) ===
        // كانت كل نقرة تدفع نسخة جديدة فوق المكدس، فيتكدس (إعدادات ← تقارير ← إعدادات ←
        // تقارير) ويعيد زر الرجوع المستخدم عبر كل هذه النسخ. الحل المتبع:
        // 1) إن كانت الوجهة موجودة أصلًا في المكدس: نعود إليها (popBackStack) بدل تكرارها.
        // 2) إن كانت الشاشة الحالية شاشة فرعية شقيقة: نستبدلها بالجديدة (popUpTo inclusive)
        //    فتبقى شاشة فرعية واحدة فقط فوق الصفحة الأصلية، ويعود الرجوع إليها مباشرة.
        // 3) غير ذلك: تُدفع الشاشة فوق الصفحة الحالية كما كان.
        if (currentDestination?.route == route) return
        if (popBackStack(route, false)) return
        val currentRoute = currentDestination?.route
        navigate(route) {
            if (currentRoute != null && currentRoute in SIBLING_SUB_SCREENS) {
                popUpTo(currentRoute) { inclusive = true }
            }
            launchSingleTop = true
        }
    }
}

/** الشاشات الفرعية الشقيقة التي يُستبدل بعضها ببعض بدل تكديسها. */
internal val SIBLING_SUB_SCREENS = setOf("reports", "settings", "about")
