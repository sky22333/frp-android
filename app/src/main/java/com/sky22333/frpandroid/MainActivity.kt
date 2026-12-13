package com.sky22333.frpandroid

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.sky22333.frpandroid.runtime.FrpForegroundService
import com.sky22333.frpandroid.ui.FrpAndroidTheme
import com.sky22333.frpandroid.ui.screen.DashboardScreen
import com.sky22333.frpandroid.ui.screen.EditorScreen
import com.sky22333.frpandroid.ui.screen.LogsScreen
import com.sky22333.frpandroid.ui.screen.ProfilesScreen
import com.sky22333.frpandroid.ui.screen.SettingsScreen

class MainActivity : ComponentActivity() {
    private val startDestination = mutableStateOf<String?>(null)

    override fun attachBaseContext(newBase: Context) {
        val languageMode = LocaleController.readLanguageMode(newBase)
        super.attachBaseContext(LocaleController.wrap(newBase, languageMode))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startDestination.value = intent?.getStringExtra(FrpForegroundService.EXTRA_START_DESTINATION)
        setContent {
            // 颜色完全交给系统动态取色，主题不再依赖任何设置项，也就不需要订阅配置。
            FrpAndroidTheme {
                ApplySystemBars()
                FrpApp(
                    startDestination = startDestination.value,
                    onDestinationConsumed = { startDestination.value = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        startDestination.value = intent.getStringExtra(FrpForegroundService.EXTRA_START_DESTINATION)
    }
}

@Composable
private fun ApplySystemBars() {
    val view = LocalView.current
    // 系统栏跟随页面底色（surface），避免栏体与内容出现一条色差。
    val backgroundArgb = MaterialTheme.colorScheme.surface.toArgb()
    val darkMode = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    SideEffect {
        if (!view.isInEditMode) {
            view.context.findActivity()?.let { activity ->
                activity.enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(backgroundArgb, backgroundArgb) { darkMode },
                    navigationBarStyle = SystemBarStyle.auto(backgroundArgb, backgroundArgb) { darkMode },
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    activity.window.isNavigationBarContrastEnforced = false
                }
            }
        }
    }
}

private tailrec fun Context.findActivity(): ComponentActivity? =
    when (this) {
        is ComponentActivity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

@Composable
private fun FrpApp(
    startDestination: String?,
    onDestinationConsumed: () -> Unit,
) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val showBottomBar = Screen.topLevel.any { it.route == currentRoute }

    // 深链入口只消费一次：消费后清空，避免返回时又被拉回日志页。
    LaunchedEffect(startDestination) {
        if (startDestination == null) return@LaunchedEffect
        if (startDestination == FrpForegroundService.DESTINATION_LOGS) {
            navController.navigate(Screen.Logs.route) { launchSingleTop = true }
        }
        onDestinationConsumed()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = { if (showBottomBar) FrpNavigationBar(navController) },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Dashboard.route,
            modifier = Modifier
                .fillMaxSize()
                // padding 只缩小布局，不裁剪绘制：不加 clip，列表滚动内容会画到导航栏下面，
                // 设置页最后一行就被导航栏压住半截。
                .padding(bottom = padding.calculateBottomPadding())
                .clipToBounds(),
            // fade-through：旧屏 90ms 淡出，新屏延后 90ms 用 210ms 淡入并轻微上浮，
            // 两屏不重叠，合计 300ms 对齐 M3 的 medium2 时长。
            enterTransition = { fadeThroughIn() },
            exitTransition = { fadeThroughOut() },
            popEnterTransition = { fadeThroughIn() },
            popExitTransition = { fadeThroughOut() },
        ) {
            frpGraph(navController)
        }
    }
}

private fun NavGraphBuilder.frpGraph(navController: NavHostController) {
    composable(Screen.Dashboard.route) {
        DashboardScreen(
            onCreateProfile = { navController.navigate(Screen.Profiles.route) },
            onOpenProfile = { id -> navController.navigate("editor/$id") },
        )
    }
    composable(Screen.Profiles.route) {
        ProfilesScreen(onEditProfile = { id -> navController.navigate("editor/$id") })
    }
    composable(Screen.Logs.route) {
        LogsScreen()
    }
    composable(Screen.Settings.route) {
        val context = LocalContext.current
        SettingsScreen(onLanguageChanged = { context.findActivity()?.recreate() })
    }
    composable("editor/{profileId}") { backStackEntry ->
        EditorScreen(
            profileId = backStackEntry.arguments?.getString("profileId").orEmpty(),
            onBack = { navController.popBackStack() },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FrpNavigationBar(navController: NavHostController) {
    val backStack by navController.currentBackStackEntryAsState()
    val currentDestination = backStack?.destination
    // M3E 短导航栏：图标与文字同排，选中项由官方指示器做形状与位置动效。
    ShortNavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        Screen.topLevel.forEach { screen ->
            ShortNavigationBarItem(
                selected = currentDestination?.hierarchy?.any { it.route == screen.route } == true,
                onClick = {
                    navController.navigate(screen.route) {
                        popUpTo(Screen.Dashboard.route) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                icon = { Icon(screen.icon, contentDescription = null) },
                label = { Text(stringResource(screen.labelRes)) },
            )
        }
    }
}

/** fade-through 节奏：退出 90ms、随后进入 210ms，合计 300ms（medium2）。 */
private const val FadeOutDuration = 90
private const val FadeInDuration = 210

private fun fadeThroughIn(): EnterTransition =
    fadeIn(tween(FadeInDuration, delayMillis = FadeOutDuration)) +
        slideInVertically(tween(FadeInDuration, delayMillis = FadeOutDuration)) { it / 32 }

private fun fadeThroughOut(): ExitTransition = fadeOut(tween(FadeOutDuration))

private sealed class Screen(
    val route: String,
    val labelRes: Int,
    val icon: ImageVector,
) {
    data object Dashboard : Screen("dashboard", R.string.nav_dashboard, Icons.Rounded.Dashboard)
    data object Profiles : Screen("profiles", R.string.nav_profiles, Icons.Rounded.Tune)
    data object Logs : Screen("logs", R.string.nav_logs, Icons.AutoMirrored.Rounded.Article)
    data object Settings : Screen("settings", R.string.nav_settings, Icons.Rounded.Settings)

    companion object {
        val topLevel = listOf(Dashboard, Profiles, Logs, Settings)
    }
}
