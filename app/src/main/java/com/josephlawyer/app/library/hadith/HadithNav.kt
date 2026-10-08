package com.josephlawyer.app.library.hadith

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.josephlawyer.app.R
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.josephlawyer.app.library.hadith.ui.screens.BookScreen
import com.josephlawyer.app.library.hadith.ui.screens.FavoritesScreen
import com.josephlawyer.app.library.hadith.ui.screens.GlobalSearchScreen
import com.josephlawyer.app.library.hadith.ui.screens.HadithDetailScreen
import com.josephlawyer.app.library.hadith.ui.screens.HadithsScreen
import com.josephlawyer.app.library.hadith.ui.screens.HomeScreen
import com.josephlawyer.app.library.hadith.ui.screens.SettingsScreen
import com.josephlawyer.app.library.hadith.viewmodel.HadithViewModel
import androidx.compose.runtime.setValue

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun HadithMainApp(viewModel: HadithViewModel, onClose: () -> Unit) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.events.collect { snackbarHostState.showSnackbar(it) }
    }

    BackHandler(onBack = {
        if (navController.previousBackStackEntry != null) navController.popBackStack() else onClose()
    })

    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route.orEmpty()

    // عنوان ديناميكي بحسب المسار الحالي، مثل صفحة حساب المواريث
    val topTitle = when {
        currentRoute.startsWith("book/") -> stringResource(R.string.hadith_books_title)
        currentRoute.startsWith("hadiths/") -> stringResource(R.string.hadith_chapters_title)
        currentRoute.startsWith("detail/") -> stringResource(R.string.hadith_text_title)
        currentRoute == "search" -> stringResource(R.string.hadith_search_title)
        currentRoute == "favorites" -> stringResource(R.string.hadith_favorites_title)
        currentRoute == "settings" -> stringResource(R.string.hadith_settings_title)
        else -> stringResource(R.string.hadith_title)
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        // === ضبط رسائل التوست (Snackbar) ضمن حدود الشاشة ===
        // navigationBarsPadding يمنع رسائل التنبيه من الظهور خلف/تحت شريط التنقل
        // السفلي للهاتف، فتبقى دائمًا بين حدود شريط الإشعارات وشريط التنقل.
        snackbarHost = { SnackbarHost(snackbarHostState, modifier = Modifier.navigationBarsPadding()) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        topTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = {
                        if (navController.previousBackStackEntry != null) navController.popBackStack() else onClose()
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.hadith_cd_back))
                    }
                },
                actions = {
                    IconButton(onClick = { navController.navigate("favorites") { launchSingleTop = true } }) {
                        Icon(Icons.Filled.Bookmark, contentDescription = stringResource(R.string.hadith_cd_favorites))
                    }
                    IconButton(onClick = { navController.navigate("search") { launchSingleTop = true } }) {
                        Icon(Icons.Outlined.Search, contentDescription = stringResource(R.string.hadith_cd_search))
                    }
                    IconButton(onClick = { navController.navigate("settings") { launchSingleTop = true } }) {
                        Icon(Icons.Outlined.Settings, contentDescription = stringResource(R.string.hadith_cd_settings))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "home",
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
        ) {
            composable("home") {
                HomeScreen(
                    viewModel = viewModel,
                    onBookClick = { navController.navigate("book/$it") },
                    onSearchClick = { navController.navigate("search") },
                    onFavoritesClick = { navController.navigate("favorites") },
                    onSettingsClick = { navController.navigate("settings") },
                    onBack = onClose,
                )
            }
            composable("search") {
                GlobalSearchScreen(
                    viewModel = viewModel,
                    onHadithClick = { bookKey, hadithId -> navController.navigate("detail/$bookKey/$hadithId") },
                    onBack = { navController.popBackStack() },
                )
            }
            composable("favorites") {
                FavoritesScreen(
                    viewModel = viewModel,
                    onFavoriteClick = { bookKey, hadithId -> navController.navigate("detail/$bookKey/$hadithId") },
                    onBack = { navController.popBackStack() },
                )
            }
            composable("settings") {
                SettingsScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                )
            }
            composable("book/{bookKey}") { entry ->
                val bookKey = entry.arguments?.getString("bookKey").orEmpty()
                BookScreen(
                    bookKey = bookKey,
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onChapterClick = { chapterId -> navController.navigate("hadiths/$bookKey/$chapterId") },
                    onHadithClick = { hadithId -> navController.navigate("detail/$bookKey/$hadithId") },
                )
            }
            composable("hadiths/{bookKey}/{chapterId}") { entry ->
                val bookKey = entry.arguments?.getString("bookKey").orEmpty()
                val chapterId = entry.arguments?.getString("chapterId")?.toIntOrNull() ?: 0
                HadithsScreen(
                    bookKey = bookKey,
                    chapterId = chapterId,
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onHadithClick = { hadithId -> navController.navigate("detail/$bookKey/$hadithId") },
                )
            }
            composable("detail/{bookKey}/{hadithId}") { entry ->
                val bookKey = entry.arguments?.getString("bookKey").orEmpty()
                HadithDetailScreen(
                    bookKey = bookKey,
                    hadithId = entry.arguments?.getString("hadithId")?.toIntOrNull() ?: 0,
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onOpenHadith = { id ->
                        navController.navigate("detail/$bookKey/$id") { launchSingleTop = true }
                    },
                    onOpenChapters = { navController.navigate("book/$bookKey") { launchSingleTop = true } },
                )
            }
        }
    }
}
