package com.sky22333.frpandroid.ui

import com.sky22333.frpandroid.R
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.sky22333.frpandroid.runtime.FrpForegroundService
import com.sky22333.frpandroid.ui.screen.DashboardScreen
import com.sky22333.frpandroid.ui.screen.EditorScreen
import com.sky22333.frpandroid.ui.screen.LogsScreen
import com.sky22333.frpandroid.ui.screen.ProfilesScreen
import com.sky22333.frpandroid.ui.screen.SettingsScreen
import io.github.suqi8.coui.kmp.basic.FloatingNavigationBar
import io.github.suqi8.coui.kmp.basic.FloatingNavigationBarItem
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Folder
import io.github.suqi8.coui.kmp.icon.extended.FolderFill
import io.github.suqi8.coui.kmp.icon.extended.GridView
import io.github.suqi8.coui.kmp.icon.extended.GridViewFill
import io.github.suqi8.coui.kmp.icon.extended.Notes
import io.github.suqi8.coui.kmp.icon.extended.NotesFill
import io.github.suqi8.coui.kmp.icon.extended.Settings
import io.github.suqi8.coui.kmp.icon.extended.SettingsFill
import io.github.suqi8.coui.kmp.nav.core.NavDisplay
import io.github.suqi8.coui.kmp.nav.core.NavKey
import io.github.suqi8.coui.kmp.nav.core.rememberNavBackStack
import io.github.suqi8.coui.kmp.nav.transition.NavSwipeDirection
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.theme.ColorSchemeMode
import io.github.suqi8.coui.kmp.theme.ThemeController
import kotlinx.serialization.Serializable
import androidx.compose.ui.res.stringResource

@Serializable
sealed interface Route : NavKey {
    @Serializable data object Dashboard : Route
    @Serializable data object Profiles : Route
    @Serializable data object Logs : Route
    @Serializable data object Settings : Route
    @Serializable data class Editor(val profileId: String) : Route
}

@Composable
fun FrpAndroidTheme(content: @Composable () -> Unit) {
    val controller = remember { ThemeController(ColorSchemeMode.System) }
    COUITheme(controller = controller, content = content)
}

@Composable
fun FrpApp(
    startDestination: String?,
    onDestinationConsumed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val backStack = rememberNavBackStack<Route>(Route.Dashboard)
    val context = LocalContext.current

    fun switchTab(route: Route) {
        if (backStack.lastOrNull() != route) {
            backStack.clear()
            backStack.add(route)
        }
    }

    LaunchedEffect(startDestination) {
        if (startDestination == null) return@LaunchedEffect
        if (startDestination == FrpForegroundService.DESTINATION_LOGS) {
            switchTab(Route.Logs)
        }
        onDestinationConsumed()
    }

    NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        modifier = modifier,
    ) {
        entry<Route.Dashboard> {
            DashboardScreen(
                bottomBar = { FrpNavigationBar(selected = Route.Dashboard, onSelect = { switchTab(it) }) },
                onCreateProfile = { switchTab(Route.Profiles) },
                onOpenProfile = { id -> backStack.add(Route.Editor(id)) },
            )
        }
        entry<Route.Profiles> {
            ProfilesScreen(
                bottomBar = { FrpNavigationBar(selected = Route.Profiles, onSelect = { switchTab(it) }) },
                onEditProfile = { id -> backStack.add(Route.Editor(id)) },
            )
        }
        entry<Route.Logs> {
            LogsScreen(
                bottomBar = { FrpNavigationBar(selected = Route.Logs, onSelect = { switchTab(it) }) },
            )
        }
        entry<Route.Settings> {
            SettingsScreen(
                bottomBar = { FrpNavigationBar(selected = Route.Settings, onSelect = { switchTab(it) }) },
                onLanguageChanged = { context.findActivity()?.recreate() },
            )
        }
        entry<Route.Editor>(swipeDismiss = NavSwipeDirection.LeftToRight) { route ->
            EditorScreen(
                profileId = route.profileId,
                onBack = { backStack.removeLastOrNull() },
            )
        }
    }
}

@Composable
private fun FrpNavigationBar(
    selected: Route,
    onSelect: (Route) -> Unit,
    modifier: Modifier = Modifier,
) {
    FloatingNavigationBar(modifier = modifier) {
        FloatingNavigationBarItem(
            selected = selected == Route.Dashboard,
            onClick = { onSelect(Route.Dashboard) },
            icon = COUIIcons.GridView,
            selectedIcon = COUIIcons.GridViewFill,
            label = stringResource(R.string.nav_dashboard),
        )
        FloatingNavigationBarItem(
            selected = selected == Route.Profiles,
            onClick = { onSelect(Route.Profiles) },
            icon = COUIIcons.Folder,
            selectedIcon = COUIIcons.FolderFill,
            label = stringResource(R.string.nav_profiles),
        )
        FloatingNavigationBarItem(
            selected = selected == Route.Logs,
            onClick = { onSelect(Route.Logs) },
            icon = COUIIcons.Notes,
            selectedIcon = COUIIcons.NotesFill,
            label = stringResource(R.string.nav_logs),
        )
        FloatingNavigationBarItem(
            selected = selected == Route.Settings,
            onClick = { onSelect(Route.Settings) },
            icon = COUIIcons.Settings,
            selectedIcon = COUIIcons.SettingsFill,
            label = stringResource(R.string.nav_settings),
        )
    }
}
