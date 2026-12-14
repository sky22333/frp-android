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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.sky22333.frpandroid.runtime.FrpForegroundService
import com.sky22333.frpandroid.ui.FrpAndroidTheme
import com.sky22333.frpandroid.ui.FrpMotion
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

/** 系统栏透明。纱罩由 enableEdgeToEdge 打开，必须在其后关；导航栏底色一并清空（setter 已废弃，但对三键仍生效）。 */
@Suppress("DEPRECATION")
@Composable
private fun ApplySystemBars() {
    val view = LocalView.current
    if (view.isInEditMode) return
    val activity = remember(view) { view.context.findActivity() } ?: return
    val darkMode = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    // 只在暗色切换时重设。
    DisposableEffect(activity, darkMode) {
        activity.enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(TRANSPARENT_BAR, TRANSPARENT_BAR) { darkMode },
            navigationBarStyle = SystemBarStyle.auto(TRANSPARENT_BAR, TRANSPARENT_BAR) { darkMode },
        )
        activity.window.apply {
            navigationBarColor = TRANSPARENT_BAR
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                isNavigationBarContrastEnforced = false
            }
        }
        onDispose { }
    }
}

private const val TRANSPARENT_BAR = 0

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

    val navBar = remember { NavBarScrollState() }
    val hideThreshold = with(LocalDensity.current) { 12.dp.toPx() }
    val showThreshold = with(LocalDensity.current) { 8.dp.toPx() }
    val hideOnScroll = remember(navBar, hideThreshold, showThreshold) {
        object : NestedScrollConnection {
            // consumed 非 0 才切换；不过滤 source，快扫的位移多半在 fling 里。
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (consumed.y != 0f) navBar.onScroll(consumed.y, hideThreshold, showThreshold)
                return Offset.Zero
            }
        }
    }

    // 换页复位，避免在下一页看到收起中的胶囊。
    LaunchedEffect(currentRoute) { navBar.reset() }

    // 深链只消费一次。
    LaunchedEffect(startDestination) {
        if (startDestination == null) return@LaunchedEffect
        if (startDestination == FrpForegroundService.DESTINATION_LOGS) {
            navController.navigate(Screen.Logs.route) { launchSingleTop = true }
        }
        onDestinationConsumed()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            NavHost(
                navController = navController,
                startDestination = Screen.Dashboard.route,
                modifier = Modifier
                    .fillMaxSize()
                    // 铺到屏幕底，从导航键后面穿过。
                    .clipToBounds()
                    .nestedScroll(hideOnScroll),
                enterTransition = { fadeThroughIn() },
                exitTransition = { fadeThroughOut() },
                popEnterTransition = { fadeThroughIn() },
                popExitTransition = { fadeThroughOut() },
            ) {
                frpGraph(navController)
            }
        }

        AnimatedVisibility(
            visible = showBottomBar && navBar.visible,
            // 浮层，不占布局。
            enter = slideInVertically(animationSpec = FrpMotion.spatial()) { it } + fadeIn(),
            exit = slideOutVertically(animationSpec = FrpMotion.spatial()) { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            FrpNavigationBar(navController)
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
    // DrawScope 读不到 MaterialTheme。
    val outline = MaterialTheme.colorScheme.outlineVariant

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            // 16dp：再贴近会被配置页 FAB 压住上缘。
            .padding(bottom = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        HorizontalFloatingToolbar(
            expanded = true,
            // 半透明并抬一档底色，否则与页面同色只剩阴影。
            colors = FloatingToolbarDefaults.standardFloatingToolbarColors(
                toolbarContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.80f),
                toolbarContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
            // 补 hairline，内容经过时边界不糊。
            modifier = Modifier.drawWithContent {
                drawContent()
                drawRoundRect(
                    color = outline,
                    topLeft = Offset(0.5f, 0.5f),
                    size = Size(size.width - 1f, size.height - 1f),
                    cornerRadius = CornerRadius(size.height / 2f),
                    style = Stroke(1.dp.toPx()),
                )
            },
        ) {
            Screen.topLevel.forEach { screen ->
                NavPill(
                    icon = screen.icon,
                    label = stringResource(screen.labelRes),
                    selected = currentDestination?.hierarchy?.any { it.route == screen.route } == true,
                    onClick = {
                        navController.navigate(screen.route) {
                            popUpTo(Screen.Dashboard.route) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun NavPill(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val container by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = FrpMotion.effects(),
        label = "navContainer",
    )
    val content by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = FrpMotion.effects(),
        label = "navContent",
    )
    val iconSize by animateDpAsState(
        targetValue = if (selected) 24.dp else 21.dp,
        animationSpec = FrpMotion.spatial(),
        label = "navIconSize",
    )
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(NavPillSize)
            .background(container, CircleShape),
    ) {
        Icon(icon, contentDescription = label, tint = content, modifier = Modifier.size(iconSize))
    }
}

private val NavPillSize = 40.dp

/** fade-through 节奏，合计 300ms。 */
private const val FadeOutDuration = 90
private const val FadeInDuration = 210

private fun fadeThroughIn(): EnterTransition =
    fadeIn(tween(FadeInDuration, delayMillis = FadeOutDuration)) +
        slideInVertically(tween(FadeInDuration, delayMillis = FadeOutDuration)) { it / 32 }

private fun fadeThroughOut(): ExitTransition = fadeOut(tween(FadeOutDuration))

/** 净位移累积 + 双向滞回：单帧反向不清零，快扫也能到阈值；收起 12dp、展开 8dp。 */
private class NavBarScrollState {
    var visible by mutableStateOf(true)
        private set

    private var travel = 0f

    fun onScroll(deltaY: Float, hideThreshold: Float, showThreshold: Float) {
        if (visible) {
            travel = (travel + deltaY).coerceIn(-hideThreshold, 0f)
            if (travel <= -hideThreshold) {
                travel = 0f
                visible = false
            }
        } else {
            travel = (travel + deltaY).coerceIn(0f, showThreshold)
            if (travel >= showThreshold) {
                travel = 0f
                visible = true
            }
        }
    }

    fun reset() {
        travel = 0f
        visible = true
    }
}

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
