package com.sky22333.frpandroid.ui.screen

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sky22333.frpandroid.R
import com.sky22333.frpandroid.data.AppGraph
import com.sky22333.frpandroid.data.FrpSettings
import com.sky22333.frpandroid.frp.LanguageMode
import com.sky22333.frpandroid.runtime.FrpForegroundService
import com.sky22333.frpandroid.ui.CouiTabPage
import com.sky22333.frpandroid.ui.isWideWindow
import io.github.suqi8.coui.kmp.basic.BasicComponent
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.CardListGroup
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.SnackbarHostState
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Alarm
import io.github.suqi8.coui.kmp.icon.extended.File
import io.github.suqi8.coui.kmp.icon.extended.Info
import io.github.suqi8.coui.kmp.icon.extended.Link
import io.github.suqi8.coui.kmp.icon.extended.Messages
import io.github.suqi8.coui.kmp.icon.extended.Refresh
import io.github.suqi8.coui.kmp.icon.extended.Redo
import io.github.suqi8.coui.kmp.icon.extended.Stopwatch
import io.github.suqi8.coui.kmp.icon.extended.Translate
import io.github.suqi8.coui.kmp.preference.ArrowPreference
import io.github.suqi8.coui.kmp.preference.OverlayDropdownPreference
import io.github.suqi8.coui.kmp.preference.PreferenceCategory
import io.github.suqi8.coui.kmp.preference.SwitchPreference
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlinx.coroutines.launch

private val RetentionOptions = listOf(1, 3, 7, 30, 90)
private const val ProjectUrl = "https://github.com/sky22333/frp-android"

@Composable
fun SettingsScreen(
    bottomBar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    onLanguageChanged: () -> Unit,
) {
    val context = LocalContext.current
    val repository = remember(context) { AppGraph.repository(context) }
    val settings by repository.settings.collectAsStateWithLifecycle(initialValue = FrpSettings())
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val colors = COUITheme.colorScheme

    var kernelVersion by remember { mutableStateOf<String?>(null) }
    var kernelLoading by remember { mutableStateOf(false) }
    var batteryIgnored by remember { mutableStateOf(context.isIgnoringBatteryOptimizations()) }
    // The battery-optimization page is a separate system screen; refresh the state on return.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        batteryIgnored = context.isIgnoringBatteryOptimizations()
    }

    val restoredMessage = stringResource(R.string.settings_pending_start_restored)
    val languageLabels = LanguageMode.entries.map { it.label() }
    val retentionLabels = RetentionOptions.map { days ->
        pluralStringResource(R.plurals.settings_log_retention_days, days, days)
    }
    val retentionIndex = RetentionOptions.indexOf(settings.logRetentionDays).takeIf { it >= 0 } ?: 2

    CouiTabPage(
        title = stringResource(R.string.settings_title),
        modifier = modifier,
        wide = isWideWindow(),
        snackbarHostState = snackbarHostState,
        bottomBar = bottomBar,
    ) {
        item(key = "background") {
            PreferenceCategory(title = stringResource(R.string.settings_section_background))
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 16.dp),
            ) {
                CardListGroup {
                    item {
                        SwitchPreference(
                            title = stringResource(R.string.settings_boot_start),
                            summary = stringResource(R.string.settings_boot_start_hint),
                            checked = settings.bootStartEnabled,
                            onCheckedChange = { enabled ->
                                scope.launch { repository.setBootStartEnabled(enabled) }
                            },
                            startAction = { SettingIcon(COUIIcons.Alarm, colors.primary) },
                        )
                    }
                    item {
                        SwitchPreference(
                            title = stringResource(R.string.settings_network_reconnect),
                            summary = stringResource(R.string.settings_network_reconnect_hint),
                            checked = settings.networkReconnectEnabled,
                            onCheckedChange = { enabled ->
                                scope.launch { repository.setNetworkReconnectEnabled(enabled) }
                            },
                            startAction = { SettingIcon(COUIIcons.Refresh, colors.primary) },
                        )
                    }
                    item {
                        SwitchPreference(
                            title = stringResource(R.string.settings_auto_retry),
                            summary = stringResource(R.string.settings_auto_retry_hint),
                            checked = settings.autoRetryEnabled,
                            onCheckedChange = { enabled ->
                                scope.launch { repository.setAutoRetryEnabled(enabled) }
                            },
                            startAction = { SettingIcon(COUIIcons.Redo, colors.primary) },
                        )
                    }
                    item {
                        SwitchPreference(
                            title = stringResource(R.string.settings_screen_off_keep_alive),
                            summary = stringResource(R.string.settings_screen_off_keep_alive_hint),
                            checked = settings.screenOffKeepAliveEnabled,
                            onCheckedChange = { enabled ->
                                scope.launch { repository.setScreenOffKeepAliveEnabled(enabled) }
                            },
                            startAction = { SettingIcon(COUIIcons.Stopwatch, colors.primary) },
                        )
                    }
                    if (settings.pendingStart) {
                        item {
                            BasicComponent(
                                title = stringResource(R.string.settings_pending_start),
                                summary = stringResource(R.string.settings_pending_start_hint),
                                startAction = { SettingIcon(COUIIcons.Refresh, colors.primary) },
                                onClick = {
                                    FrpForegroundService.restoreDesired(context)
                                    scope.launch {
                                        repository.setPendingStart(false)
                                        snackbarHostState.showSnackbar(restoredMessage)
                                    }
                                },
                            )
                        }
                    }
                    item {
                        ArrowPreference(
                            title = stringResource(R.string.settings_notifications),
                            summary = stringResource(R.string.settings_notifications_hint),
                            startAction = { SettingIcon(COUIIcons.Messages, colors.primary) },
                            onClick = { context.openNotificationSettings() },
                        )
                    }
                    item {
                        ArrowPreference(
                            title = stringResource(R.string.settings_battery),
                            summary = stringResource(
                                if (batteryIgnored) {
                                    R.string.settings_battery_allowed
                                } else {
                                    R.string.settings_battery_restricted
                                },
                            ),
                            startAction = { SettingIcon(COUIIcons.Stopwatch, colors.primary) },
                            onClick = { context.requestIgnoreBatteryOptimization() },
                        )
                    }
                }
            }
        }

        item(key = "general") {
            PreferenceCategory(title = stringResource(R.string.settings_section_general))
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 16.dp),
            ) {
                CardListGroup {
                    item {
                        OverlayDropdownPreference(
                            title = stringResource(R.string.settings_language),
                            summary = stringResource(R.string.settings_language_hint),
                            items = languageLabels,
                            selectedIndex = settings.languageMode.ordinal,
                            startAction = { SettingIcon(COUIIcons.Translate, colors.primary) },
                            onSelectedIndexChange = { index ->
                                val mode = LanguageMode.entries[index]
                                scope.launch {
                                    repository.setLanguageMode(mode)
                                    onLanguageChanged()
                                }
                            },
                        )
                    }
                    item {
                        OverlayDropdownPreference(
                            title = stringResource(R.string.settings_log_retention),
                            summary = stringResource(R.string.settings_log_retention_hint),
                            items = retentionLabels,
                            selectedIndex = retentionIndex,
                            startAction = { SettingIcon(COUIIcons.File, colors.primary) },
                            onSelectedIndexChange = { index ->
                                scope.launch { repository.setLogRetentionDays(RetentionOptions[index]) }
                            },
                        )
                    }
                }
            }
        }

        item(key = "about") {
            PreferenceCategory(title = stringResource(R.string.settings_section_about))
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 16.dp),
            ) {
                CardListGroup {
                    item {
                        BasicComponent(
                            title = stringResource(R.string.settings_kernel_version),
                            summary = when {
                                kernelLoading -> stringResource(R.string.settings_kernel_loading)
                                kernelVersion != null -> kernelVersion
                                else -> stringResource(R.string.settings_kernel_version_hint)
                            },
                            startAction = { SettingIcon(COUIIcons.Info, colors.primary) },
                            onClick = {
                                if (!kernelLoading) {
                                    scope.launch {
                                        kernelLoading = true
                                        val version = repository.kernelVersion()
                                        kernelVersion = version.takeIf { it.isNotBlank() }
                                        kernelLoading = false
                                    }
                                }
                            },
                        )
                    }
                    item {
                        ArrowPreference(
                            title = stringResource(R.string.settings_project_page),
                            summary = stringResource(R.string.settings_project_page_hint),
                            startAction = { SettingIcon(COUIIcons.Link, colors.primary) },
                            onClick = { context.openProjectPage() },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingIcon(icon: ImageVector, tint: Color) {
    Icon(
        imageVector = icon,
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(24.dp),
    )
}

@Composable
private fun LanguageMode.label(): String = stringResource(
    when (this) {
        LanguageMode.System -> R.string.settings_language_system
        LanguageMode.Chinese -> R.string.settings_language_chinese
        LanguageMode.English -> R.string.settings_language_english
    },
)

private fun Context.isIgnoringBatteryOptimizations(): Boolean =
    getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)

/** API 26 起才有按应用的通知设置页。 */
private fun Context.openNotificationSettings() {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            .setData("package:$packageName".toUri())
    }
    startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

private fun Context.openProjectPage() {
    val intent = Intent(Intent.ACTION_VIEW, ProjectUrl.toUri())
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    startActivity(intent)
}

private fun Context.requestIgnoreBatteryOptimization() {
    val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
        .setData("package:$packageName".toUri())
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        startActivity(intent)
    } catch (_: Exception) {
        // Some ROMs do not expose the per-app request; fall back to the global list.
        val fallback = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(fallback)
    }
}
