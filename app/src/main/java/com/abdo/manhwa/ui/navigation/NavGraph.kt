package com.abdo.manhwa.ui.navigation

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.ComponentActivity
import com.abdo.manhwa.companion.CompanionScreen
import com.abdo.manhwa.companion.CompanionViewModel
import com.abdo.manhwa.companion.CustomizeScreen
import android.net.Uri
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideOutVertically
import com.abdo.manhwa.ui.home.HomeScreen
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.abdo.manhwa.util.CrashLog
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import com.abdo.manhwa.ui.theme.Appearance
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.abdo.manhwa.data.datastore.SettingsDataStore
import com.abdo.manhwa.data.repository.MangaRepository
import com.abdo.manhwa.download.DownloadCenter
import com.abdo.manhwa.util.findActivity
import com.abdo.manhwa.ui.addmanga.AddMangaScreen
import com.abdo.manhwa.ui.addmanga.AddMangaViewModel
import com.abdo.manhwa.ui.browser.BrowserScreen
import com.abdo.manhwa.ui.common.AppViewModelFactory
import com.abdo.manhwa.ui.detail.DetailScreen
import com.abdo.manhwa.ui.detail.DetailViewModel
import com.abdo.manhwa.ui.downloads.DownloadsScreen
import com.abdo.manhwa.ui.library.LibraryScreen
import com.abdo.manhwa.ui.library.LibraryViewModel
import com.abdo.manhwa.ui.reader.ReaderScreen
import com.abdo.manhwa.ui.reader.ReaderViewModel
import com.abdo.manhwa.ui.splash.SplashScreen

private const val BROWSER_ROUTE = "browser"
private const val DOWNLOADS_ROUTE = "downloads"
private const val HOME_ROUTE = "home"
private const val COMPANION_ROUTE = "companion"
private const val CUSTOMIZE_ROUTE = "companion/customize"
private const val LIBRARY_PATTERN = "library?favorites={favorites}"

/** الرسم البياني الرئيسي للتنقل بين كل شاشات التطبيق، بدعم كامل لاتجاه RTL */
@Composable
fun AbdoManhwaNavHost(
    repository: MangaRepository,
    settingsDataStore: SettingsDataStore
) {
    // مركز التحميل يحتاج النشاط الحالي لاستضافة صفحة الفحص المخفية عند تحميل الفصول
    val hostContext = LocalContext.current
    DisposableEffect(Unit) {
        DownloadCenter.init(hostContext.applicationContext)
        DownloadCenter.setHost(hostContext.findActivity())
        onDispose { DownloadCenter.setHost(null) }
    }

    // تسجيل آخر انهيار ليظهر عند الفتح التالي
    remember { CrashLog.install(hostContext); true }
    var lastCrash by remember { mutableStateOf(CrashLog.read(hostContext)) }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        lastCrash?.let { crashText ->
            AlertDialog(
                onDismissRequest = {
                    CrashLog.clear(hostContext)
                    lastCrash = null
                },
                title = { Text("توقّف التطبيق في المرة السابقة") },
                text = {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        Text("انسخ هذا النص وأرسله للمطوّر لإصلاح المشكلة:", style = MaterialTheme.typography.bodySmall)
                        Text(crashText.take(2500), style = MaterialTheme.typography.labelSmall)
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        val cm = hostContext.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("abdo-crash", crashText))
                        Toast.makeText(hostContext, "تم نسخ التقرير", Toast.LENGTH_SHORT).show()
                    }) { Text("نسخ") }
                },
                dismissButton = {
                    TextButton(onClick = {
                        CrashLog.clear(hostContext)
                        lastCrash = null
                    }) { Text("إغلاق") }
                }
            )
        }
        val navController = rememberNavController()

        androidx.compose.foundation.layout.Box {
        com.abdo.manhwa.ui.common.AnimatedBackdrop(androidx.compose.ui.Modifier.matchParentSize())
        NavHost(
            navController = navController,
            startDestination = HOME_ROUTE,
            // الصفحة الجديدة تصعد وتظهر بتدرج (تتوقف عند إيقاف الحركة)
            enterTransition = { if (Appearance.motion == 0) fadeIn(tween(0)) else fadeIn(tween(350)) + slideInVertically(tween(380)) { it / 24 } + scaleIn(tween(380), initialScale = 0.98f) },
            exitTransition = { fadeOut(tween(if (Appearance.motion == 0) 0 else 200)) },
            popEnterTransition = { fadeIn(tween(if (Appearance.motion == 0) 0 else 300)) },
            popExitTransition = { if (Appearance.motion == 0) fadeOut(tween(0)) else fadeOut(tween(250)) + slideOutVertically(tween(300)) { it / 24 } }
        ) {

            composable(Screen.Splash.route) {
                SplashScreen(onFinished = {
                    navController.navigate(HOME_ROUTE) {
                        popUpTo(Screen.Splash.route) { inclusive = true }
                    }
                })
            }

            composable(HOME_ROUTE) {
                val vm: LibraryViewModel = viewModel(
                    factory = AppViewModelFactory(repository, settingsDataStore) { repo, _ -> LibraryViewModel(repo) }
                )
                HomeScreen(
                    viewModel = vm,
                    onOpenDetail = { navController.navigate(Screen.Detail.createRoute(it)) },
                    onContinueReading = { m, c -> navController.navigate(Screen.Reader.createRoute(m, c)) },
                    onLibrary = { fav -> navController.navigate("library?favorites=$fav") },
                    onAddManga = { navController.navigate(Screen.AddManga.createRoute()) },
                    onDownloads = { navController.navigate(DOWNLOADS_ROUTE) },
                    onBrowser = { navController.navigate(BROWSER_ROUTE) },
                    onAppearance = { navController.navigate("appearance") },
                    onCompanion = { navController.navigate(COMPANION_ROUTE) }
                )
            }

            composable(
                route = LIBRARY_PATTERN,
                arguments = listOf(navArgument("favorites") { type = NavType.BoolType; defaultValue = false })
            ) { entry ->
                val vm: LibraryViewModel = viewModel(
                    factory = AppViewModelFactory(repository, settingsDataStore) { repo, _ -> LibraryViewModel(repo) }
                )
                LibraryScreen(
                    onHome = { navController.popBackStack(HOME_ROUTE, inclusive = false) },
                    startFavorites = entry.arguments?.getBoolean("favorites") == true,
                    onCompanion = { navController.navigate(COMPANION_ROUTE) },
                    onAppearance = { navController.navigate("appearance") },
                    viewModel = vm,
                    onOpenDetail = { mangaId -> navController.navigate(Screen.Detail.createRoute(mangaId)) },
                    onContinueReading = { mangaId, chapterId ->
                        navController.navigate(Screen.Reader.createRoute(mangaId, chapterId))
                    },
                    onAddManga = { navController.navigate(Screen.AddManga.createRoute()) },
                    onEditManga = { mangaId -> navController.navigate(Screen.AddManga.createRoute(mangaId)) },
                    onOpenBrowser = { navController.navigate(BROWSER_ROUTE) },
                    onOpenDownloads = { navController.navigate(DOWNLOADS_ROUTE) }
                )
            }

            // نموذج واحد على مستوى النشاط، فيتشارك التخصيص والدردشة نفس الشخصية
            composable(COMPANION_ROUTE) {
                val vm: CompanionViewModel = viewModel(viewModelStoreOwner = hostContext.findActivity() as ComponentActivity)
                CompanionScreen(
                    viewModel = vm,
                    onBack = { navController.popBackStack() },
                    onCustomize = { navController.navigate(CUSTOMIZE_ROUTE) }
                )
            }

            composable(CUSTOMIZE_ROUTE) {
                val vm: CompanionViewModel = viewModel(viewModelStoreOwner = hostContext.findActivity() as ComponentActivity)
                CustomizeScreen(viewModel = vm, onBack = { navController.popBackStack() })
            }

            composable("appearance") {
                com.abdo.manhwa.ui.appearance.AppearanceScreen(onBack = { navController.popBackStack() })
            }

            composable(DOWNLOADS_ROUTE) {
                DownloadsScreen(
                    repository = repository,
                    onBack = { navController.popBackStack() },
                    onOpenDetail = { mangaId -> navController.navigate(Screen.Detail.createRoute(mangaId)) }
                )
            }

            composable(
                route = "$BROWSER_ROUTE?url={url}",
                arguments = listOf(navArgument("url") { type = NavType.StringType; nullable = true; defaultValue = null })
            ) { backStackEntry ->
                BrowserScreen(
                    onBack = { navController.popBackStack() },
                    initialUrl = backStackEntry.arguments?.getString("url")
                )
            }

            composable(
                route = Screen.AddManga.route,
                arguments = listOf(navArgument("mangaId") { type = NavType.LongType; defaultValue = -1L })
            ) { backStackEntry ->
                val mangaId = backStackEntry.arguments?.getLong("mangaId") ?: -1L
                val vm: AddMangaViewModel = viewModel(
                    factory = AppViewModelFactory(repository, settingsDataStore) { repo, _ -> AddMangaViewModel(repo) }
                )
                AddMangaScreen(
                    viewModel = vm,
                    existingMangaId = if (mangaId > 0) mangaId else null,
                    onDone = {
                        navController.popBackStack(HOME_ROUTE, inclusive = false)
                    },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(
                route = Screen.Detail.route,
                arguments = listOf(navArgument("mangaId") { type = NavType.LongType })
            ) { backStackEntry ->
                val mangaId = backStackEntry.arguments?.getLong("mangaId") ?: -1L
                val vm: DetailViewModel = viewModel(
                    factory = AppViewModelFactory(repository, settingsDataStore) { repo, _ -> DetailViewModel(repo) }
                )
                DetailScreen(
                    viewModel = vm,
                    mangaId = mangaId,
                    onBack = { navController.popBackStack() },
                    onOpenChapter = { chapterId ->
                        navController.navigate(Screen.Reader.createRoute(mangaId, chapterId))
                    },
                    onEdit = { navController.navigate(Screen.AddManga.createRoute(mangaId)) },
                    onAddChapters = { navController.navigate(Screen.AddManga.createRoute(mangaId)) },
                    onOpenSource = { url -> navController.navigate("$BROWSER_ROUTE?url=" + Uri.encode(url)) },
                    onLibrary = { navController.navigate("library?favorites=false") },
                    onCompanion = { navController.navigate(COMPANION_ROUTE) }
                )
            }

            composable(
                route = Screen.Reader.route,
                arguments = listOf(
                    navArgument("mangaId") { type = NavType.LongType },
                    navArgument("chapterId") { type = NavType.LongType }
                )
            ) { backStackEntry ->
                val mangaId = backStackEntry.arguments?.getLong("mangaId") ?: -1L
                val chapterId = backStackEntry.arguments?.getLong("chapterId") ?: -1L
                val vm: ReaderViewModel = viewModel(
                    factory = AppViewModelFactory(repository, settingsDataStore) { repo, settings -> ReaderViewModel(repo, settings) }
                )
                ReaderScreen(
                    viewModel = vm,
                    mangaId = mangaId,
                    chapterId = chapterId,
                    onBack = { navController.popBackStack() },
                    onOpenLibrary = { navController.navigate("library?favorites=false") { popUpTo(HOME_ROUTE) } },
                    onOpenDetail = { navController.navigate(Screen.Detail.createRoute(mangaId)) { popUpTo(HOME_ROUTE) } },
                    onOpenDownloads = { navController.navigate(DOWNLOADS_ROUTE) },
                    onNavigateToChapter = { newChapterId ->
                        navController.navigate(Screen.Reader.createRoute(mangaId, newChapterId)) {
                            popUpTo(Screen.Reader.route) { inclusive = true }
                        }
                    }
                )
            }
        }
        }
    }
}
