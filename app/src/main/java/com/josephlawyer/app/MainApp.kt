package com.josephlawyer.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.LocalLibrary
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.josephlawyer.app.R
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.josephlawyer.app.office.cases.CaseFormDialog
import com.josephlawyer.app.library.encyclopedia.AlternativeViewPositionStore
import com.josephlawyer.app.library.encyclopedia.EncyclopediaReaderSettings
import com.josephlawyer.app.library.encyclopedia.EncyclopediaReadingTheme
import com.josephlawyer.app.core.ui.components.BottomBarGroupMenu
import com.josephlawyer.app.core.ui.components.BottomTab
import com.josephlawyer.app.core.ui.components.ScrollableBottomBar
import com.josephlawyer.app.office.viewmodel.AppViewModel
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/**
 * المكون الرئيسي للتطبيق
 * يتضمن شريط العنوان العلوي، شريط التنقل السفلي، وإدارة التنقل
 * 
 * @param dark حالة الوضع الداكن
 * @param onToggleDark دالة تبديل الوضع الداكن
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainApp(dark: Boolean, onToggleDark: (Boolean) -> Unit, openAlertsRequest: Long = 0L, openNotesRequest: Long = 0L) {
    // تسميات التبويبات تُقرأ من strings.xml (تمهيدًا لدعم العربية والإنجليزية)
    val tabs = rememberTabs()
    // متحكم التنقل
    val navController = rememberNavController()
    // حالة تمرير الشريط السفلي تعيش طوال عمر MainApp ولا تُنشأ من جديد عند
    // إخفاء الشريط في صفحات الأدوات/الأونلاين الفرعية.
    val bottomBarListState = rememberLazyListState()
    // حالات القوائم مرفوعة إلى الجذر حتى لا يفقد موضع التمرير عند فتح
    // تفاصيل قضية/موكل ثم الرجوع. تُصفَّر فقط عند الانتقال إلى تبويب آخر.
    val dashboardListState = rememberLazyListState()
    val casesListState = rememberLazyListState()
    val clientsListState = rememberLazyListState()
    val agendaListState = rememberLazyListState()
    val alertsListState = rememberLazyListState()
    val adminTasksListState = rememberLazyListState()
    val officeFilesListState = rememberLazyListState()
    val context = LocalContext.current
    
    // === فتح قائمة التنبيهات مباشرةً عند النقر على إشعار ===
    // تتغير قيمة openAlertsRequest مع كل نقرة إشعار فيُنفّذ التنقل حتى لو كان التطبيق مفتوحًا
    LaunchedEffect(openAlertsRequest) {
        if (openAlertsRequest > 0L) {
            navController.navigateTab("alerts", true)
        }
    }
    LaunchedEffect(openNotesRequest) {
        if (openNotesRequest > 0L) {
            navController.navigate(EXTERNAL_NOTES_ROUTE) { launchSingleTop = true }
        }
    }
    // ViewModel الرئيسي — يبقى في الجذر لأنه يغذي أغلب تبويبات المكتب
    val vm: AppViewModel = viewModel()
    // Online/Faraid/Zakat تُنشأ كسولًا عند فتح مساراتها فقط (إصلاح 7.2)
    // مستضيف Snackbar للرسائل المؤقتة
    val snackbarHost = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val clients by vm.clients.collectAsStateWithLifecycle()
    // حالة عرض نافذة إضافة قضية جديدة
    var showAddCase by remember { mutableStateOf(false) }

    // مراقبة رسائل Snackbar من ViewModel
    val snackMsg by vm.snackbar.collectAsStateWithLifecycle()
    LaunchedEffect(snackMsg) {
        snackMsg?.let { message ->
            // مدة موحدة قصيرة لرسائل الحفظ/التعديل في القضايا والتنبيهات والمهام
            // والموكلين: ثانيتان فقط ثم تُغلق تلقائيًا.
            val displayJob = launch {
                snackbarHost.showSnackbar(message, duration = SnackbarDuration.Indefinite)
            }
            kotlinx.coroutines.delay(2_000L)
            snackbarHost.currentSnackbarData?.dismiss()
            displayJob.join()
            vm.consumeSnackbar()
        }
    }

    // حساب عدد التنبيهات المستحقة (القادمة فقط، ضمن نافذة الجلسات القادمة - 7 أيام)
    // يبدأ العد من منتصف الليل الحالي (بداية اليوم) حتى تُحسب تنبيهات نفس اليوم أيضًا
    // لا يتم عد التنبيهات السابقة (التي تاريخها قبل بداية اليوم الحالي)
    val now = System.currentTimeMillis()
    val startOfToday = remember(now) {
        val cal = java.util.Calendar.getInstance()
        cal.timeInMillis = now
        cal.set(java.util.Calendar.HOUR_OF_DAY, 0)
        cal.set(java.util.Calendar.MINUTE, 0)
        cal.set(java.util.Calendar.SECOND, 0)
        cal.set(java.util.Calendar.MILLISECOND, 0)
        cal.timeInMillis
    }
    val dueCount by vm.dueAlertsCount(startOfToday, now + 7L * 86_400_000L).collectAsStateWithLifecycle(initialValue = 0)

    // عدد الأعمال الإدارية غير المنجزة (لشارة تبويب الأعمال الإدارية)
    val pendingAdminCount by vm.pendingAdminTasksCount().collectAsStateWithLifecycle(initialValue = 0)
    val notesDb = remember { com.josephlawyer.app.office.notes.data.local.NotesDatabase.getDatabase(context) }
    val pendingNotesCount by notesDb.noteDao().getIncompleteNotesCount().collectAsStateWithLifecycle(initialValue = 0)

    // مراقبة المسار الحالي للتنقل
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    // بعض الوجهات لها معاملات اختيارية مثل alerts?filter={filter}. نستخدم المسار الجذري
    // لإظهار شريط العنوان/التنقل وتحديد التبويب كما لو كان الانتقال إلى alerts عاديًا.
    val currentRootRoute = currentRoute?.substringBefore("?")

    // إصلاح 7.3: لا نُصفِّر موضع التمرير قسرًا عند مغادرة التبويب.
    // حفظ/استعادة الحالة تتم عبر navigateTab (saveState/restoreState) + rememberLazyListState.

    // تحديد ما إذا كان يجب إظهار أشرطة التنقل
    val showBars = currentRootRoute in (tabs.map { it.route } + "reports" + "settings" + "about" + LAW_SHORTCUT_KEY + "library-hub")

    // === حالة القوائم المنبثقة لأزرار «المكتب» و«المكتبة» ===
    // expandedGroup: مفتاح الزر الذي قائمته مفتوحة حاليًا (null = لا قائمة مفتوحة).
    // groupAnchors: حدود كل زر مجمّع لرسم القائمة فوقه مباشرةً وبنفس عرضه.
    var expandedGroup by remember { mutableStateOf<String?>(null) }
    val groupAnchors = remember { mutableStateMapOf<String, Rect>() }

    // إغلاق القائمة المنبثقة أولًا، ثم خروج بنقرتين مع توست قصير من الصفحة الرئيسية.
    var lastExitBackAt by remember { mutableStateOf(0L) }
    BackHandler(enabled = expandedGroup != null || currentRootRoute == "dashboard") {
        when {
            expandedGroup != null -> expandedGroup = null
            currentRootRoute == "dashboard" -> {
                val now = System.currentTimeMillis()
                if (now - lastExitBackAt <= 2000L) {
                    EncyclopediaReaderSettings.reset()
                    (context as? android.app.Activity)?.finish()
                } else {
                    lastExitBackAt = now
                    android.widget.Toast.makeText(context, "انقر مرة أخرى للخروج من التطبيق", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // بناء عناصر القوائم من نفس قائمة التبويبات الأصلية (نفس التسميات والأيقونات والمسارات)
    val tabByRoute = remember(tabs) { tabs.associateBy { it.route } }
    fun badgeFor(route: String): Int = when (route) {
        "alerts" -> dueCount
        "admin" -> pendingAdminCount
        EXTERNAL_NOTES_ROUTE -> pendingNotesCount
        else -> 0
    }
    fun groupItems(routes: List<String>): List<BottomTab> = routes.mapNotNull { route ->
        tabByRoute[route]?.let {
            BottomTab(route = it.route, label = it.label, icon = it.icon, badgeCount = badgeFor(it.route))
        }
    }
    // صفحة «الملاحظات» المدموجة — قبل صفحة الملفات مباشرة في قائمة المكتب
    val officeItems = groupItems(OFFICE_GROUP_ROUTES.filterNot { it == "office-files" }) + BottomTab(
        route = EXTERNAL_NOTES_ROUTE,
        label = stringResource(R.string.tab_notes),
        icon = Icons.Default.EditNote,
        badgeCount = pendingNotesCount,
    ) + groupItems(listOf("office-files"))
    // صفحتا «القرآن الكريم» و«الأحاديث النبوية» المدموجتان — في أول قائمة المكتبة قبل
    // تبويب الموسوعة، والأحاديث أسفل القرآن الكريم مباشرة.
    val libraryItems = listOf(
        BottomTab(
            route = "library-hub",
            label = stringResource(R.string.tab_library),
            icon = Icons.Default.LocalLibrary,
        ),
        BottomTab(
            route = EXTERNAL_QURAN_ROUTE,
            label = stringResource(R.string.tab_quran),
            icon = Icons.Default.Mosque,
        ),
        BottomTab(
            route = EXTERNAL_HADITH_ROUTE,
            label = stringResource(R.string.tab_hadith),
            icon = Icons.Default.AutoStories,
        ),
    ) + groupItems(LIBRARY_GROUP_ROUTES)

    // أزرار الشريط السفلي بعد التجميع: المكتب ← المكتبة ← أدوات هامة ← أونلاين.
    // شارة زر «المكتب» تجمع عددي التنبيهات والأعمال الإدارية حتى تبقى ظاهرة والقائمة مغلقة،
    // وتظهر كل شارة منفصلةً على عنصرها داخل القائمة عند فتحها.
    val bottomTabs = listOfNotNull(
        BottomTab(
            route = OFFICE_GROUP_KEY,
            label = stringResource(R.string.tab_office),
            icon = Icons.Default.Business,
            badgeCount = officeItems.sumOf { it.badgeCount },
            childRoutes = OFFICE_GROUP_ROUTES,
        ),
        BottomTab(
            route = LIBRARY_GROUP_KEY,
            label = stringResource(R.string.tab_library),
            icon = Icons.Default.LocalLibrary,
            childRoutes = LIBRARY_GROUP_ROUTES,
        ),
        BottomTab(
            route = LAW_SHORTCUT_KEY,
            label = stringResource(R.string.tab_law_shortcut),
            icon = Icons.Default.Bookmark,
        ),
        tabByRoute["important-tools"]?.let { BottomTab(it.route, it.label, it.icon) },
        tabByRoute["online"]?.let { BottomTab(it.route, it.label, it.icon) },
        tabByRoute["chess"]?.let { BottomTab(it.route, it.label, it.icon) },
    )

    // أي تغيّر في الصفحة المعروضة (أو إخفاء أشرطة التنقل) يغلق القائمة المنبثقة.
    LaunchedEffect(currentRootRoute, showBars) { expandedGroup = null }
    // تحديد عنوان الشاشة الحالية
    // عنوان الشريط العلوي: يطابق الجذر أو أعمق مسار معروف (إصلاح 2.4)
    val fullRoute = currentRoute ?: ""
    val title = when {
        fullRoute == "dashboard" || fullRoute.startsWith("dashboard?") -> stringResource(R.string.main_title_dashboard)
        fullRoute == "cases" || fullRoute.startsWith("case/") -> stringResource(R.string.tab_cases)
        fullRoute == "agenda" || fullRoute.startsWith("agenda") -> stringResource(R.string.tab_agenda)
        fullRoute == "clients" || fullRoute.startsWith("client/") -> stringResource(R.string.tab_clients)
        fullRoute.startsWith("alerts") -> stringResource(R.string.tab_alerts)
        fullRoute == "reports" -> stringResource(R.string.main_title_reports)
        fullRoute == "admin" -> stringResource(R.string.main_title_admin)
        fullRoute == "office-files" -> stringResource(R.string.main_title_office_files)
        fullRoute.startsWith("encyclopedia") -> stringResource(R.string.tab_encyclopedia)
        fullRoute.startsWith("alraaya") -> stringResource(R.string.main_title_alraaya)
        fullRoute.startsWith("sanhoury") -> stringResource(R.string.main_title_sanhoury)
        fullRoute.startsWith("taaliq") -> stringResource(R.string.main_title_taaliq)
        fullRoute.startsWith("online") -> stringResource(R.string.main_title_online)
        fullRoute == "chess" -> stringResource(R.string.tab_chess)
        fullRoute.startsWith("important-tools") -> stringResource(R.string.main_title_tools)
        fullRoute == "settings" -> stringResource(R.string.main_title_settings)
        fullRoute == "about" -> stringResource(R.string.main_title_about)
        fullRoute == "library-hub" -> stringResource(R.string.tab_library)
        fullRoute == EXTERNAL_QURAN_ROUTE -> stringResource(R.string.tab_quran)
        fullRoute == EXTERNAL_HADITH_ROUTE -> stringResource(R.string.tab_hadith)
        fullRoute == EXTERNAL_NOTES_ROUTE -> stringResource(R.string.tab_notes)
        fullRoute == LAW_SHORTCUT_KEY -> stringResource(R.string.tab_law_shortcut)
        else -> stringResource(R.string.main_default_title)
    }

    // الهيكل الرئيسي للتطبيق — داخل حاوية تسمح برسم القوائم المنبثقة فوق كامل الشاشة
    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        // كل شريط عنوان يعالج حواف النظام بنفسه. منع Scaffold الخارجي من إضافة
        // مساحة بيضاء أعلى الشاشات الفرعية ذات شريط العنوان المستقل.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        // يضع Scaffold الرسالة تلقائيًا فوق شريط التنقل السفلي. إزالة حشوة شريط
        // النظام الإضافية تمنع دفعها إلى منتصف الشاشة، مع هامش صغير فوق التبويبات.
        snackbarHost = {
            val hostModifier = if (showBars) {
                // شريط التطبيق السفلي يحجز مساحة أزرار النظام بالفعل.
                Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            } else {
                // في صفحات التفاصيل لا يوجد شريط تطبيق سفلي؛ نرفع الرسالة فوق أزرار النظام.
                Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 4.dp)
            }
            SnackbarHost(snackbarHost, modifier = hostModifier)
        },
        // شريط العنوان العلوي
        topBar = {
            if (showBars) {
                // الشاشات الفرعية (التقارير، الإعدادات، حول التطبيق) تُدفع فوق المكدس
                // لذا تحتاج زر رجوع صريح يعيد المستخدم للشاشة التي كان فيها
                val isSubScreen = currentRootRoute in listOf("reports", "settings", "about")
                TopAppBar(
                    title = { Text(title) },
                    navigationIcon = {
                        if (isSubScreen) {
                            IconButtonNav(Icons.AutoMirrored.Filled.ArrowBack, false) { navController.popBackStackSafely() }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        titleContentColor = MaterialTheme.colorScheme.onPrimary,
                        actionIconContentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    // أزرار الإجراءات في الشريط العلوي
                    actions = {
                        if (currentRootRoute == "settings") {
                            IconButtonNav(Icons.Default.Assessment, false) { navController.navigateTab("reports", false) }
                            IconButtonNav(Icons.Default.Info, false) { navController.navigateTab("about", false) }
                        } else if (currentRootRoute == "reports") {
                            IconButtonNav(Icons.Default.Settings, false) { navController.navigateTab("settings", false) }
                        } else if (!isSubScreen) {
                            IconButtonNav(Icons.Default.Assessment, false) { navController.navigateTab("reports", false) }
                            IconButtonNav(Icons.Default.Settings, false) { navController.navigateTab("settings", false) }
                        }
                    },
                )
            }
        },
        // شريط التنقل السفلي
        bottomBar = {
            if (showBars) {
                ScrollableBottomBar(
                    tabs = bottomTabs,
                    currentRoute = currentRootRoute,
                    listState = bottomBarListState,
                    expandedRoute = expandedGroup,
                    // حدود أزرار القوائم تُستخدم لإرساء المنبثق فوقها بنفس عرضها
                    onAnchorBounds = { key, bounds ->
                        if (groupAnchors[key] != bounds) groupAnchors[key] = bounds
                    },
                    onSelect = { route ->
                        if (route == "chess") {
                            expandedGroup = null
                            context.startActivity(android.content.Intent(context, org.petero.droidfish.DroidFish::class.java))
                        } else if (route == OFFICE_GROUP_KEY || route == LIBRARY_GROUP_KEY) {
                            // نقرة أولى: تفتح القائمة. نقرة ثانية والمتوسع مفتوح: الرئيسية/المكتبة.
                            if (expandedGroup == route) {
                                expandedGroup = null
                                if (route == OFFICE_GROUP_KEY) {
                                    navController.navigateTab("dashboard", true)
                                } else {
                                    navController.navigateSafely("library-hub")
                                }
                            } else {
                                expandedGroup = route
                            }
                        } else {
                            expandedGroup = null
                            if (route != currentRootRoute) navController.navigateTab(route, true)
                        }
                    },
                )
            }
        },
        // زر الإضافة العائم (يظهر فقط في شاشة القضايا)
        floatingActionButton = {
            if (currentRootRoute == "cases") {
                ExtendedFloatingActionButton(
                    onClick = {
                        if (clients.isEmpty()) {
                            scope.launch {
                                snackbarHost.showSnackbar(context.getString(R.string.main_add_client_first))
                            }
                        } else {
                            showAddCase = true
                        }
                    },
                    containerColor = MaterialTheme.colorScheme.secondary,
                    icon = { Icon(Icons.Default.Gavel, contentDescription = null) },
                    text = { Text(stringResource(R.string.main_new_case)) },
                )
            }
        },
    ) { innerPadding ->
        // إعدادات قراءة الموسوعتين تُطبّق على مساراتهما فقط، وتبقى في الذاكرة حتى الخروج.
        val encyclopediaReadingEnabled = currentRootRoute?.startsWith("encyclopedia") == true || currentRootRoute?.startsWith("alraaya") == true
        EncyclopediaReadingTheme(enabled = encyclopediaReadingEnabled) {
        // إصلاح 3.7: على الشاشات الواسعة (الأجهزة اللوحية/القابلة للطي) يُوسَّط المحتوى
        // ويُحدّ عرضه بـ840dp حتى تبقى القوائم والنماذج مقروءة بدل التمدد الكامل.
        Box(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
        Box(modifier = Modifier.fillMaxSize().widthIn(max = 840.dp)) {
        // مضيف التنقل بين الشاشات
        NavHost(
            navController = navController,
            startDestination = "dashboard",
        ) {
            // === تجزئة الملف ===
            // كل وجهات التطبيق (نحو ٦٠ وجهة) نُقلت كما هي إلى MainNavGraph.kt
            // في دالة امتداد واحدة على NavGraphBuilder، بلا أي تغيير في المسارات
            // أو الشاشات أو معاملاتها.
            mainNavGraph(
                navController = navController,
                vm = vm,
                dark = dark,
                onToggleDark = onToggleDark,
                dashboardListState = dashboardListState,
                casesListState = casesListState,
                clientsListState = clientsListState,
                agendaListState = agendaListState,
                alertsListState = alertsListState,
                adminTasksListState = adminTasksListState,
                officeFilesListState = officeFilesListState,
            )
        }
        }
        }
        }
    }

        // === القائمة العمودية المنبثقة فوق زر «المكتب» / «المكتبة» ===
        // تُرسم فوق الـ Scaffold بأكمله حتى لا يقصّها ارتفاع شريط التنقل السفلي.
        val currentGroup = expandedGroup
        val expandedItems = when (currentGroup) {
            OFFICE_GROUP_KEY -> officeItems
            LIBRARY_GROUP_KEY -> libraryItems
            else -> emptyList()
        }
        if (showBars && currentGroup != null && expandedItems.isNotEmpty()) {
            // زر الرجوع يُعالَج في BackHandler الجذري (إصلاح 2.5) — يغلق القائمة دون تأكيد خروج.
            BottomBarGroupMenu(
                items = expandedItems,
                currentRoute = currentRootRoute,
                anchorBounds = groupAnchors[currentGroup],
                onSelect = { route ->
                    expandedGroup = null
                    when (route) {
                        // القرآن / الأحاديث / الملاحظات داخل NavHost الرئيسي (إصلاح 2.1)
                        EXTERNAL_QURAN_ROUTE, EXTERNAL_HADITH_ROUTE, EXTERNAL_NOTES_ROUTE, "library-hub" -> {
                            if (fullRoute != route) navController.navigateSafely(route)
                        }
                        else -> if (route != currentRootRoute) navController.navigateTab(route, true)
                    }
                },
                onDismiss = { expandedGroup = null },
            )
        }
    }


    // نافذة إضافة قضية جديدة
    if (showAddCase) {
        CaseFormDialog(null, clients, vm, onDismiss = { showAddCase = false }, onSave = { vm.saveCase(it) })
    }
}
