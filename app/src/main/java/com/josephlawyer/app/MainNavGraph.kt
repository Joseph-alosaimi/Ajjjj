package com.josephlawyer.app

import android.net.Uri
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.navigation.NavGraphBuilder
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.josephlawyer.app.R
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.josephlawyer.app.office.dashboard.AboutScreen
import com.josephlawyer.app.office.agenda.AgendaScreen
import com.josephlawyer.app.office.alerts.AlertsScreen
import com.josephlawyer.app.office.cases.CaseDetailScreen
import com.josephlawyer.app.office.cases.CasesScreen
import com.josephlawyer.app.office.admin.AdminTasksScreen
import com.josephlawyer.app.library.encyclopedia.AdministrativeLawsHubScreen
import com.josephlawyer.app.office.clients.ClientDetailScreen
import com.josephlawyer.app.office.clients.ClientsScreen
import com.josephlawyer.app.office.files.OfficeFilesScreen
import com.josephlawyer.app.office.dashboard.DashboardScreen
import com.josephlawyer.app.online.aden.AdenCassationDirectoryScreen
import com.josephlawyer.app.online.cassation.CassationDirectoryScreen
import com.josephlawyer.app.online.lawyers.LawyersDirectoryScreen
import com.josephlawyer.app.online.notices.NoticesDirectoryScreen
import com.josephlawyer.app.library.encyclopedia.JudicialRulesScreen
import com.josephlawyer.app.library.alraaya.AlraayaScreen
import com.josephlawyer.app.library.alraaya.AlraayaCategoryScreen
import com.josephlawyer.app.library.alraaya.AlraayaLawDetailScreen
import com.josephlawyer.app.library.sanhoury.SanhouryVolumesScreen
import com.josephlawyer.app.library.taaliq.TaaliqVolumesScreen
import com.josephlawyer.app.library.sanhoury.SanhouryReaderScreen
import com.josephlawyer.app.library.encyclopedia.EncyclopediaScreen
import com.josephlawyer.app.tools.ImportantToolsScreen
import com.josephlawyer.app.tools.date.DateConverterScreen
import com.josephlawyer.app.tools.duration.DurationCalculatorScreen
import com.josephlawyer.app.tools.inheritance.InheritanceCalculatorScreen
import com.josephlawyer.app.tools.zakat.ZakatCalculatorScreen
import com.josephlawyer.app.tools.common.DateToolSavedScreen
import com.josephlawyer.app.library.encyclopedia.LawsScreen
import com.josephlawyer.app.library.encyclopedia.LawsScreenCopy
import com.josephlawyer.app.online.OnlineScreen
import com.josephlawyer.app.office.dashboard.ReportsScreen
import com.josephlawyer.app.office.dashboard.SettingsScreen
import com.josephlawyer.app.office.viewmodel.AppViewModel
import com.josephlawyer.app.tools.inheritance.FaraidViewModel
import com.josephlawyer.app.tools.zakat.ZakatViewModel
import com.josephlawyer.app.online.OnlineViewModel

/**
 * الرسم البياني لوجهات التطبيق — منقول حرفيًا من NavHost داخل [MainApp] ضمن تجزئة
 * الملف. لم يتغيّر أي مسار ولا أي شاشة ولا أي معامل؛ فقط صار الرسم البياني دالة
 * امتداد مستقلة على [NavGraphBuilder] تستقبل ما كانت تلتقطه سابقًا من [MainApp].
 */
internal fun NavGraphBuilder.mainNavGraph(
    navController: NavHostController,
    vm: AppViewModel,
    dark: Boolean,
    onToggleDark: (Boolean) -> Unit,
    dashboardListState: LazyListState,
    casesListState: LazyListState,
    clientsListState: LazyListState,
    agendaListState: LazyListState,
    alertsListState: LazyListState,
    adminTasksListState: LazyListState,
    officeFilesListState: LazyListState,
) {
            // شاشة لوحة التحكم
            composable("dashboard") {
                DashboardScreen(
                    vm,
                    onOpenCase = { navController.navigateSafely("case/$it") },
                    onSeeAlerts = { filter -> navController.navigateSafely("alerts?filter=$filter") },
                    listState = dashboardListState,
                )
            }
            // شاشة القضايا
            composable("cases") {
                CasesScreen(vm, listState = casesListState, onOpenCase = { navController.navigateSafely("case/$it") })
            }
            // شاشة الأجندة
            composable("agenda") {
                AgendaScreen(vm, listState = agendaListState, onOpenCase = { navController.navigateSafely("case/$it") })
            }
            // شاشة الموكلين
            composable("clients") {
                ClientsScreen(vm, listState = clientsListState, onOpenClient = { navController.navigateSafely("client/$it") })
            }
            // شاشة التنبيهات
            composable(
                "alerts?filter={filter}",
                arguments = listOf(navArgument("filter") { type = NavType.StringType; defaultValue = "قادمة" }),
            ) { entry ->
                val initialFilter = entry.arguments?.getString("filter") ?: "قادمة"
                AlertsScreen(vm, listState = alertsListState, onOpenCase = { navController.navigateSafely("case/$it") }, initialFilter = initialFilter)
            }
            composable("alerts") {
                AlertsScreen(vm, listState = alertsListState, onOpenCase = { navController.navigateSafely("case/$it") }, initialFilter = "قادمة")
            }
            // شاشة الأعمال الإدارية
            composable("admin") { AdminTasksScreen(vm, listState = adminTasksListState) }
            composable("office-files") { OfficeFilesScreen(vm, listState = officeFilesListState) }
            // شاشة الموسوعة (القوانين + القواعد القضائية)
            composable("encyclopedia") {
                EncyclopediaScreen(
                    onOpenLaws = { navController.navigateSafely("encyclopedia/civil-laws") },
                    onOpenCommercialLaws = { navController.navigateSafely("encyclopedia/commercial-laws") },
                    onOpenCriminalLaws = { navController.navigateSafely("encyclopedia/criminal-laws") },
                    onOpenLaborLaws = { navController.navigateSafely("encyclopedia/laws-labor") },
                    onOpenJudicialLaws = { navController.navigateSafely("encyclopedia/judicial-laws") },
                    onOpenAdministrativeLaws = { navController.navigateSafely("encyclopedia/administrative-laws") },
                    onOpenJudicialRules = { navController.navigateSafely("encyclopedia/judicial-rules") },
                )
            }
            // شاشة موسوعة الراية (شروح نصوص القوانين المصرية)
            // === حماية النقرات الشبح (Ghost Clicks) — مقصورة على تبويب موسوعة الراية فقط ===
            // جميع النداءات داخل هذا التبويب (الرئيسية، القسم، تفاصيل القانون) تستمر باسلتخدام
            // navigateSafely/popBackStackSafely لمنع حوادث التناقل المرصودة سابقًا (الرجوع
            // السريع من قانون والنقر الفوري يفتح قانونًا خاطئًا). بقية التطبيق يستخدم
            // navigate/popBackStack المباشرة بلا أي حماية إضافية.
            composable("alraaya") {
                AlraayaScreen(
                    onOpenCivil = { navController.navigateSafely("alraaya/civil") },
                    onOpenCriminal = { navController.navigateSafely("alraaya/criminal") },
                    onOpenJudicialRules = { navController.navigateSafely("alraaya/judicial-rules") },
                    onOpenLegalContracts = { navController.navigateSafely("alraaya/legal-contracts") },
                )
            }
            // صفحة القوانين المدنية في موسوعة الراية
            composable("alraaya/civil") {
                AlraayaCategoryScreen(
                    category = "CIVIL",
                    onOpenLaw = { index -> navController.navigateSafely("alraaya/CIVIL/$index") },
                    onBack = { navController.popBackStackSafely() },
                )
            }
            // صفحة القوانين الجنائية في موسوعة الراية
            composable("alraaya/criminal") {
                AlraayaCategoryScreen(
                    category = "CRIMINAL",
                    onOpenLaw = { index -> navController.navigateSafely("alraaya/CRIMINAL/$index") },
                    onBack = { navController.popBackStackSafely() },
                )
            }
            // نسخة صفحة القسم داخل موسوعة الراية لعرض أقسام القواعد القضائية المدنية والجزائية.
            composable("alraaya/judicial-rules") {
                AlraayaCategoryScreen(
                    category = "JUDICIAL_RULES",
                    onOpenLaw = { index -> navController.navigateSafely("alraaya/JUDICIAL_RULES/$index") },
                    onBack = { navController.popBackStackSafely() },
                )
            }
            // صفحة مواد قانون/بطاقات قسم معين في موسوعة الراية
            composable(
                "alraaya/{category}/{lawIndex}",
                arguments = listOf(
                    navArgument("category") { type = NavType.StringType },
                    navArgument("lawIndex") { type = NavType.IntType },
                ),
            ) { entry ->
                val category = entry.arguments?.getString("category") ?: "CIVIL"
                val lawIndex = entry.arguments?.getInt("lawIndex") ?: 0
                AlraayaLawDetailScreen(
                    category = category,
                    lawIndex = lawIndex,
                    onBack = { navController.popBackStackSafely() },
                )
            }
            composable(
                "alraaya/{category}/byname/{lawName}",
                arguments = listOf(
                    navArgument("category") { type = NavType.StringType },
                    navArgument("lawName") { type = NavType.StringType },
                ),
            ) { entry ->
                val category = entry.arguments?.getString("category") ?: "CIVIL"
                val lawName = Uri.decode(entry.arguments?.getString("lawName").orEmpty())
                AlraayaLawDetailScreen(
                    category = category,
                    lawIndex = 0,
                    lawNameOverride = lawName,
                    onBack = { navController.popBackStackSafely() },
                )
            }
            // شاشة موسوعة السنهوري — قائمة المجلدات العشرة
            composable("sanhoury") {
                SanhouryVolumesScreen(
                    onOpenVolume = { volume -> navController.navigateSafely("sanhoury/$volume") },
                )
            }
            // شاشة قراءة مجلد من موسوعة السنهوري
            composable(
                "sanhoury/{volume}",
                arguments = listOf(navArgument("volume") { type = NavType.IntType }),
            ) { entry ->
                val volume = entry.arguments?.getInt("volume") ?: 1
                SanhouryReaderScreen(
                    volume = volume,
                    onBack = { navController.popBackStackSafely() },
                )
            }
            // شاشة تبويب «التعاليق» — قائمة مجلدات التعاليق على الأحكام
            composable("taaliq") {
                TaaliqVolumesScreen(
                    onOpenVolume = { volume -> navController.navigateSafely("taaliq/$volume") },
                )
            }
            // شاشة قراءة مجلد من التعاليق — تُعيد استخدام قارئ السنهوري بمصدر التعاليق
            composable(
                "taaliq/{volume}",
                arguments = listOf(navArgument("volume") { type = NavType.IntType }),
            ) { entry ->
                val volume = entry.arguments?.getInt("volume") ?: 1
                SanhouryReaderScreen(
                    volume = volume,
                    onBack = { navController.popBackStackSafely() },
                    // تُجلب البيانات عبر الإنترنت من مجلد taaliq (مثل السنهوري وباقي
                    // الموسوعات) وتُخزَّن محليًا في الكاش، بدل ملفات assets المحلية.
                    assetDir = "taaliq",
                    filePrefix = "taaliq_vol",
                    sourceKey = "taaliq",
                    // العناوين 1–2 بخط PTBLDHAD، والعناوين 3–9 بخط MANALBLACK.
                    bigHeadingMaxLevel = 2,
                    // نصوص خاصة بالتعاليق بدل نصوص السنهوري أثناء التحميل/الخطأ.
                    titleFallbackRes = R.string.taaliq_reader_title_fallback,
                    loadingTextRes = R.string.taaliq_loading_text,
                    errorTitleRes = R.string.taaliq_error_title,
                )
            }
            // شاشة الخدمات الأونلاين (الصفحة الرئيسية للقسم)
            composable("online") {
                OnlineScreen(
                    onOpenLawyersDirectory = { navController.navigateSafely("online/lawyers") },
                    onOpenNoticesDirectory = { navController.navigateSafely("online/notices") },
                    onOpenCassationDirectory = { navController.navigateSafely("online/cassation") },
                    onOpenAdenCassationDirectory = { navController.navigateSafely("online/cassation-aden") },
                )
            }
            // الصفحة الرئيسية للأدوات الهامة، ومنها تُفتح كل أداة كشاشة مستقلة.
            composable("important-tools") {
                ImportantToolsScreen(
                    onOpenDateConverter = { navController.navigateSafely("important-tools/date-converter") },
                    onOpenDurationCalculator = { navController.navigateSafely("important-tools/duration-calculator") },
                    onOpenInheritanceCalculator = { navController.navigateSafely("important-tools/inheritance") },
                    onOpenZakatCalculator = { navController.navigateSafely("important-tools/zakat") },
                )
            }
            composable("important-tools/date-converter") {
                DateConverterScreen(
                    onBack = { navController.popBackStackSafely() },
                    onOpenSaved = { navController.navigateSafely("important-tools/saved/converter") },
                )
            }
            composable("important-tools/duration-calculator") {
                DurationCalculatorScreen(
                    onBack = { navController.popBackStackSafely() },
                    onOpenSaved = { navController.navigateSafely("important-tools/saved/duration") },
                )
            }
            // أداة حساب المواريث — تحت «حساب المدة» في تبويب الأدوات الهامة
            composable("important-tools/inheritance") {
                InheritanceCalculatorScreen(
                    viewModel = activityViewModel<FaraidViewModel>(),
                    onBack = { navController.popBackStackSafely() },
                )
            }
            // أداة حساب الزكاة — تحت «حساب المواريث» في تبويب الأدوات الهامة
            composable("important-tools/zakat") {
                ZakatCalculatorScreen(
                    viewModel = activityViewModel<ZakatViewModel>(),
                    onBack = { navController.popBackStackSafely() },
                )
            }
            composable(
                "important-tools/saved/{kind}",
                arguments = listOf(navArgument("kind") { type = NavType.StringType }),
            ) { entry ->
                DateToolSavedScreen(
                    kind = entry.arguments?.getString("kind").orEmpty(),
                    onBack = { navController.popBackStackSafely() },
                )
            }
            // دليل المحامين — نقابة المحامين اليمنيين
            composable("online/lawyers") {
                LawyersDirectoryScreen(activityViewModel<OnlineViewModel>(), onBack = { navController.popBackStackSafely() })
            }
            // دليل البلاغات الواردة — نقابة المحامين اليمنيين
            composable("online/notices") {
                NoticesDirectoryScreen(activityViewModel<OnlineViewModel>(), onBack = { navController.popBackStackSafely() })
            }
            // دليل النقض — المحكمة العليا اليمنية
            composable("online/cassation") {
                CassationDirectoryScreen(activityViewModel<OnlineViewModel>(), onBack = { navController.popBackStackSafely() })
            }
            // دليل النقض(عدن) — المحكمة العليا (عدن)
            composable("online/cassation-aden") {
                AdenCassationDirectoryScreen(activityViewModel<OnlineViewModel>(), onBack = { navController.popBackStackSafely() })
            }
            // القوانين المدنية — موسوعة محلية سريعة البحث والفرز
            lawsDestination("encyclopedia/civil-laws") { openName ->
                LawsScreen(
                    vm = activityViewModel<OnlineViewModel>(),
                    onBack = { navController.popBackStackSafely() },
                    screenTitle = stringResource(R.string.nav_laws_civil_screen),
                    headerTitle = stringResource(R.string.nav_laws_civil_header),
                    headerSubtitle = stringResource(R.string.nav_laws_civil_subtitle),
                    loadingText = stringResource(R.string.nav_laws_civil_loading),
                    errorTitle = stringResource(R.string.nav_laws_civil_error),
                    openDocumentName = openName,
                )
            }
            // القوانين التجارية — نفس صفحة القوانين لكن من قاعدة Commercial_laws.json
            lawsDestination("encyclopedia/commercial-laws") { openName ->
                LawsScreen(
                    vm = activityViewModel<OnlineViewModel>(),
                    onBack = { navController.popBackStackSafely() },
                    assetFileName = "Commercial_laws.json",
                    screenTitle = stringResource(R.string.nav_laws_commercial_screen),
                    headerTitle = stringResource(R.string.nav_laws_commercial_header),
                    headerSubtitle = stringResource(R.string.nav_laws_commercial_subtitle),
                    loadingText = stringResource(R.string.nav_laws_commercial_loading),
                    errorTitle = stringResource(R.string.nav_laws_commercial_error),
                    openDocumentName = openName,
                )
            }
            // القوانين الجنائية — نفس صفحة القوانين لكن من قاعدة Criminal_laws.json
            lawsDestination("encyclopedia/criminal-laws") { openName ->
                LawsScreen(
                    vm = activityViewModel<OnlineViewModel>(),
                    onBack = { navController.popBackStackSafely() },
                    assetFileName = "Criminal_laws.json",
                    screenTitle = stringResource(R.string.nav_laws_criminal_screen),
                    headerTitle = stringResource(R.string.nav_laws_criminal_header),
                    headerSubtitle = stringResource(R.string.nav_laws_criminal_subtitle),
                    loadingText = stringResource(R.string.nav_laws_criminal_loading),
                    errorTitle = stringResource(R.string.nav_laws_criminal_error),
                    openDocumentName = openName,
                )
            }
            // قوانين العمل — نصوص عمالية محلية من ملف laws_labor.json
            lawsDestination("encyclopedia/laws-labor") { openName ->
                LawsScreen(
                    vm = activityViewModel<OnlineViewModel>(),
                    onBack = { navController.popBackStackSafely() },
                    assetFileName = "laws_labor.json",
                    screenTitle = stringResource(R.string.nav_laws_labor_screen),
                    headerTitle = stringResource(R.string.nav_laws_labor_header),
                    headerSubtitle = stringResource(R.string.nav_laws_labor_subtitle),
                    loadingText = stringResource(R.string.nav_laws_labor_loading),
                    errorTitle = stringResource(R.string.nav_laws_labor_error),
                    openDocumentName = openName,
                )
            }
            composable("encyclopedia/administrative-laws") {
                AdministrativeLawsHubScreen(
                    onBack = { navController.popBackStackSafely() },
                    onOpenConstitutionalSovereign = { navController.navigateSafely("encyclopedia/administrative-laws/constitutional-sovereign") },
                    onOpenSecurityMilitary = { navController.navigateSafely("encyclopedia/administrative-laws/security-military") },
                    onOpenFinancial = { navController.navigateSafely("encyclopedia/administrative-laws/financial") },
                    onOpenCustomsTax = { navController.navigateSafely("encyclopedia/administrative-laws/customs-tax") },
                    onOpenServiceMedia = { navController.navigateSafely("encyclopedia/administrative-laws/service-media") },
                    onOpenHealthEducation = { navController.navigateSafely("encyclopedia/administrative-laws/health-education") },
                )
            }
            lawsDestination("encyclopedia/administrative-laws/constitutional-sovereign") { openName ->
                LawsScreen(
                    vm = activityViewModel<OnlineViewModel>(),
                    onBack = { navController.popBackStackSafely() },
                    assetFileName = "Administrative_constitutional_sovereign_laws.json",
                    screenTitle = stringResource(R.string.admin_laws_constitutional_title),
                    headerTitle = stringResource(R.string.nav_laws_constitutional_header),
                    headerSubtitle = stringResource(R.string.nav_laws_constitutional_subtitle),
                    loadingText = stringResource(R.string.nav_laws_constitutional_loading),
                    errorTitle = stringResource(R.string.nav_laws_constitutional_error),
                    openDocumentName = openName,
                )
            }
            lawsDestination("encyclopedia/administrative-laws/security-military") { openName ->
                LawsScreen(
                    vm = activityViewModel<OnlineViewModel>(),
                    onBack = { navController.popBackStackSafely() },
                    assetFileName = "Administrative_security_military_laws.json",
                    screenTitle = stringResource(R.string.admin_laws_security_title),
                    headerTitle = stringResource(R.string.nav_laws_security_header),
                    headerSubtitle = stringResource(R.string.nav_laws_security_subtitle),
                    loadingText = stringResource(R.string.nav_laws_security_loading),
                    errorTitle = stringResource(R.string.nav_laws_security_error),
                    openDocumentName = openName,
                )
            }
            lawsDestination("encyclopedia/judicial-laws") { openName ->
                LawsScreen(
                    vm = activityViewModel<OnlineViewModel>(),
                    onBack = { navController.popBackStackSafely() },
                    assetFileName = "Administrative_judicial_laws.json",
                    screenTitle = stringResource(R.string.nav_laws_judicial_screen),
                    headerTitle = stringResource(R.string.nav_laws_judicial_header),
                    headerSubtitle = stringResource(R.string.nav_laws_judicial_subtitle),
                    loadingText = stringResource(R.string.nav_laws_judicial_loading),
                    errorTitle = stringResource(R.string.nav_laws_judicial_error),
                    openDocumentName = openName,
                )
            }
            lawsDestination("encyclopedia/administrative-laws/financial") { openName ->
                LawsScreen(
                    vm = activityViewModel<OnlineViewModel>(),
                    onBack = { navController.popBackStackSafely() },
                    assetFileName = "Administrative_financial_laws.json",
                    screenTitle = stringResource(R.string.nav_laws_financial_screen),
                    headerTitle = stringResource(R.string.nav_laws_financial_header),
                    headerSubtitle = stringResource(R.string.nav_laws_financial_subtitle),
                    loadingText = stringResource(R.string.nav_laws_financial_loading),
                    errorTitle = stringResource(R.string.nav_laws_financial_error),
                    openDocumentName = openName,
                )
            }
            lawsDestination("encyclopedia/administrative-laws/customs-tax") { openName ->
                LawsScreen(
                    vm = activityViewModel<OnlineViewModel>(),
                    onBack = { navController.popBackStackSafely() },
                    assetFileName = "Administrative_customs_tax_laws.json",
                    screenTitle = stringResource(R.string.nav_laws_customs_screen),
                    headerTitle = stringResource(R.string.nav_laws_customs_header),
                    headerSubtitle = stringResource(R.string.nav_laws_customs_subtitle),
                    loadingText = stringResource(R.string.nav_laws_customs_loading),
                    errorTitle = stringResource(R.string.nav_laws_customs_error),
                    openDocumentName = openName,
                )
            }
            lawsDestination("encyclopedia/administrative-laws/service-media") { openName ->
                LawsScreen(
                    vm = activityViewModel<OnlineViewModel>(),
                    onBack = { navController.popBackStackSafely() },
                    assetFileName = "Administrative_service_media_laws.json",
                    screenTitle = stringResource(R.string.nav_laws_services_screen),
                    headerTitle = stringResource(R.string.nav_laws_services_header),
                    headerSubtitle = stringResource(R.string.nav_laws_services_subtitle),
                    loadingText = stringResource(R.string.nav_laws_services_loading),
                    errorTitle = stringResource(R.string.nav_laws_services_error),
                    openDocumentName = openName,
                )
            }
            lawsDestination("encyclopedia/administrative-laws/health-education") { openName ->
                LawsScreen(
                    vm = activityViewModel<OnlineViewModel>(),
                    onBack = { navController.popBackStackSafely() },
                    assetFileName = "Administrative_health_education_laws.json",
                    screenTitle = stringResource(R.string.nav_laws_health_screen),
                    headerTitle = stringResource(R.string.nav_laws_health_header),
                    headerSubtitle = stringResource(R.string.nav_laws_health_subtitle),
                    loadingText = stringResource(R.string.nav_laws_health_loading),
                    errorTitle = stringResource(R.string.nav_laws_health_error),
                    openDocumentName = openName,
                )
            }
            // القواعد القضائية — قاعدة محلية سريعة البحث والفرز
            composable("encyclopedia/judicial-rules") {
                JudicialRulesScreen(activityViewModel<OnlineViewModel>(), onBack = { navController.popBackStackSafely() })
            }
            // العقود القانونية — نُقلت إلى تبويب «موسوعة الراية» بعد صفحة القواعد القضائية.
            lawsDestination("alraaya/legal-contracts") { openName ->
                LawsScreen(
                    vm = activityViewModel<OnlineViewModel>(),
                    onBack = { navController.popBackStackSafely() },
                    assetFileName = "Legal_contracts.json",
                    copy = com.josephlawyer.app.library.encyclopedia.LawsScreenCopy.contracts(),
                    openDocumentName = openName,
                )
            }
            // شاشة اختصار قانون
            composable(LAW_SHORTCUT_KEY) {
                val shortcutVm: com.josephlawyer.app.core.ui.components.shortcut.LawShortcutViewModel = activityViewModel()
                com.josephlawyer.app.core.ui.components.shortcut.LawShortcutScreen(
                    viewModel = shortcutVm,
                    onNavigateToLaw = { route -> navController.navigateSafely(route) },
                )
            }
            // شاشة التقارير
            composable("reports") { ReportsScreen(vm) }
            // شاشة الإعدادات
            composable("settings") { SettingsScreen(vm, dark, onToggleDark) }
            // شاشة حول التطبيق
            composable("about") { AboutScreen() }
            // ===== المكتبة والملاحظات داخل المكدس الرئيسي (إصلاح 2.1) =====
            composable("library-hub") {
                com.josephlawyer.app.library.LibraryHubScreen(
                    onOpenQuran = { navController.navigateSafely(EXTERNAL_QURAN_ROUTE) },
                    onOpenHadith = { navController.navigateSafely(EXTERNAL_HADITH_ROUTE) },
                    onOpenEncyclopedia = { navController.navigateSafely("encyclopedia") },
                    onOpenAlraaya = { navController.navigateSafely("alraaya") },
                    onOpenSanhoury = { navController.navigateSafely("sanhoury") },
                    onOpenTaaliq = { navController.navigateSafely("taaliq") },
                )
            }
            composable(EXTERNAL_QURAN_ROUTE) {
                com.josephlawyer.app.library.AppRoot(
                    initialSection = com.josephlawyer.app.library.Section.Quran,
                    onExit = { navController.popBackStackSafely() },
                )
            }
            composable(EXTERNAL_HADITH_ROUTE) {
                com.josephlawyer.app.library.AppRoot(
                    initialSection = com.josephlawyer.app.library.Section.Hadith,
                    onExit = { navController.popBackStackSafely() },
                )
            }
            composable(EXTERNAL_NOTES_ROUTE) {
                val notesVm: com.josephlawyer.app.office.notes.ui.notes.NotesViewModel = viewModel()
                androidx.compose.runtime.LaunchedEffect(Unit) {
                    notesVm.refreshDatesAndNotification()
                }
                com.josephlawyer.app.office.notes.ui.notes.NotesScreen(
                    viewModel = notesVm,
                    onBack = { navController.popBackStackSafely() },
                )
            }

            // شاشة تفاصيل القضية (مع معرف القضية كمعامل)
            composable(
                "case/{caseId}",
                arguments = listOf(navArgument("caseId") { type = NavType.LongType }),
            ) { entry ->
                val id = entry.arguments?.getLong("caseId") ?: 0L
                CaseDetailScreen(vm, id, onBack = { navController.popBackStackSafely() }, onOpenClient = { navController.navigateSafely("client/$it") })
            }
            // شاشة تفاصيل الموكل (مع معرف الموكل كمعامل)
            composable(
                "client/{clientId}",
                arguments = listOf(navArgument("clientId") { type = NavType.LongType }),
            ) { entry ->
                val id = entry.arguments?.getLong("clientId") ?: 0L
                ClientDetailScreen(vm, id, onBack = { navController.popBackStackSafely() }, onOpenCase = { navController.navigateSafely("case/$it") })
            }
            // نقطة دخول الشطرنج عبر التنقل
            composable("chess") {
                val context = LocalContext.current
                LaunchedEffect(Unit) {
                    context.startActivity(android.content.Intent(context, org.petero.droidfish.DroidFish::class.java))
                    navController.popBackStack()
                }
            }
}

private fun NavGraphBuilder.lawsDestination(
    routeBase: String,
    content: @Composable (String?) -> Unit,
) {
    val args = listOf(navArgument("open") { type = NavType.StringType; defaultValue = "" })
    composable(route = routeBase, arguments = args) { entry ->
        val raw = entry.arguments?.getString("open").orEmpty()
        val name = raw.takeIf { it.isNotBlank() }?.let { Uri.decode(it) }
        content(name)
    }
    composable(route = "$routeBase?open={open}", arguments = args) { entry ->
        val raw = entry.arguments?.getString("open").orEmpty()
        val name = raw.takeIf { it.isNotBlank() }?.let { Uri.decode(it) }
        content(name)
    }
}
