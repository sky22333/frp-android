@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.sky22333.frpandroid.ui.screen

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sky22333.frpandroid.R
import com.sky22333.frpandroid.data.AppGraph
import com.sky22333.frpandroid.data.FrpSettings
import com.sky22333.frpandroid.frp.LanguageMode
import com.sky22333.frpandroid.ui.component.AnchorMenu
import com.sky22333.frpandroid.ui.component.SectionHeader
import com.sky22333.frpandroid.ui.component.Spacing
import com.sky22333.frpandroid.ui.component.segmentedRowColors
import kotlinx.coroutines.launch

private val RetentionOptions = listOf(1, 3, 7, 30, 90)

// 每个分段组的行数：分段形状靠 index/count 计算首尾圆角，行数与下面实际的行一一对应。
private const val BackgroundRows = 6
private const val AppearanceRows = 1
private const val LogRows = 1
private const val AboutRows = 2

@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    onLanguageChanged: () -> Unit,
) {
    val context = LocalContext.current
    val repository = remember(context) { AppGraph.repository(context) }
    val settings by repository.settings.collectAsStateWithLifecycle(initialValue = FrpSettings())
    val scope = rememberCoroutineScope()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    var kernelVersion by remember { mutableStateOf<String?>(null) }
    var retentionOpen by remember { mutableStateOf(false) }

    val batteryIgnored = remember {
        context.getSystemService(PowerManager::class.java)
            .isIgnoringBatteryOptimizations(context.packageName)
    }
    val appVersion = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull().orEmpty()
    }

    Column(modifier = modifier.fillMaxSize()) {
        // 与其他顶层页一致：应用栏固定在滚动容器外，靠 scrollBehavior 折叠。
        LargeFlexibleTopAppBar(
            title = { Text(stringResource(R.string.settings_title)) },
            scrollBehavior = scrollBehavior,
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(bottom = Spacing.SectionGap),
        ) {
            item(key = "background", contentType = "group") {
                SettingsGroup(stringResource(R.string.settings_section_background)) {
                    SettingsRow(
                        index = 0, count = BackgroundRows,
                        title = stringResource(R.string.settings_boot_start),
                        subtitle = stringResource(R.string.settings_boot_start_hint),
                        trailing = {
                            Switch(
                                checked = settings.bootStartEnabled,
                                onCheckedChange = { enabled ->
                                    scope.launch { repository.setBootStartEnabled(enabled) }
                                },
                            )
                        },
                    )
                    SettingsRow(
                        index = 1, count = BackgroundRows,
                        title = stringResource(R.string.settings_network_reconnect),
                        trailing = {
                            Switch(
                                checked = settings.networkReconnectEnabled,
                                onCheckedChange = { enabled ->
                                    scope.launch { repository.setNetworkReconnectEnabled(enabled) }
                                },
                            )
                        },
                    )
                    SettingsRow(
                        index = 2, count = BackgroundRows,
                        title = stringResource(R.string.settings_auto_retry),
                        trailing = {
                            Switch(
                                checked = settings.autoRetryEnabled,
                                onCheckedChange = { enabled ->
                                    scope.launch { repository.setAutoRetryEnabled(enabled) }
                                },
                            )
                        },
                    )
                    SettingsRow(
                        index = 3, count = BackgroundRows,
                        title = stringResource(R.string.settings_screen_off_keep_alive),
                        subtitle = stringResource(R.string.settings_screen_off_keep_alive_hint),
                        trailing = {
                            Switch(
                                checked = settings.screenOffKeepAliveEnabled,
                                onCheckedChange = { enabled ->
                                    scope.launch { repository.setScreenOffKeepAliveEnabled(enabled) }
                                },
                            )
                        },
                    )
                    SettingsRow(
                        index = 4, count = BackgroundRows,
                        title = stringResource(R.string.settings_notifications),
                        onClick = { context.openNotificationSettings() },
                    )
                    SettingsRow(
                        index = 5, count = BackgroundRows,
                        title = stringResource(R.string.settings_battery),
                        subtitle = stringResource(
                            if (batteryIgnored) {
                                R.string.settings_battery_allowed
                            } else {
                                R.string.settings_battery_restricted
                            },
                        ),
                        onClick = { context.requestIgnoreBatteryOptimization() },
                    )
                }
            }

            item(key = "appearance", contentType = "group") {
                // 配色不再提供选项：颜色一律跟随系统动态取色（壁纸），这里只剩语言。
                SettingsGroup(stringResource(R.string.settings_section_general)) {
                    SettingsBlock(index = 0, count = AppearanceRows) {
                        LanguageRow(
                            mode = settings.languageMode,
                            onSelect = { mode ->
                                scope.launch {
                                    repository.setLanguageMode(mode)
                                    onLanguageChanged()
                                }
                            },
                        )
                    }
                }
            }

            item(key = "logs", contentType = "group") {
                SettingsGroup(stringResource(R.string.settings_section_logs)) {
                    SettingsRow(
                        index = 0, count = LogRows,
                        title = stringResource(R.string.settings_log_retention),
                        subtitle = pluralStringResource(
                            R.plurals.settings_log_retention_days,
                            settings.logRetentionDays,
                            settings.logRetentionDays,
                        ),
                        onClick = { retentionOpen = true },
                        // 菜单锚在这个 chevron 上：从行的右端弹出，而不是从行左上角盖住下一行。
                        trailing = {
                            AnchorMenu(
                                expanded = retentionOpen,
                                onDismiss = { retentionOpen = false },
                                trigger = {
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                },
                            ) {
                                // for 循环而不是 forEachIndexed：菜单项需要在 Composable
                                // 作用域内构建（要读 theme 的 shape/color）。
                                for (index in RetentionOptions.indices) {
                                    val days = RetentionOptions[index]
                                    val label = pluralStringResource(
                                        R.plurals.settings_log_retention_days,
                                        days,
                                        days,
                                    )
                                    val selected = days == settings.logRetentionDays
                                    DropdownMenuItem(
                                        onClick = {
                                            retentionOpen = false
                                            scope.launch { repository.setLogRetentionDays(days) }
                                        },
                                        text = { Text(label) },
                                        trailingIcon = if (selected) {
                                            {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                        } else {
                                            null
                                        },
                                    )
                                }
                            }
                        },
                    )
                }
            }

            item(key = "about", contentType = "group") {
                SettingsGroup(stringResource(R.string.settings_section_about)) {
                    SettingsRow(
                        index = 0, count = AboutRows,
                        title = stringResource(R.string.settings_kernel_version),
                        subtitle = kernelVersion ?: stringResource(R.string.settings_kernel_version_hint),
                        onClick = {
                            scope.launch {
                                val version = repository.kernelVersion()
                                if (version.isNotBlank()) kernelVersion = version
                            }
                        },
                    )
                    SettingsRow(
                        index = 1, count = AboutRows,
                        title = stringResource(R.string.settings_app_version),
                        subtitle = appVersion,
                    )
                }
            }
        }
    }
}

/**
 * 分组：标题与行共用同一条左边距。行本身是 M3E 分段列表项，
 * 首尾自动圆角，因此不再需要 Card 容器和手画分隔线。
 */
@Composable
private fun SettingsGroup(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.Screen),
    ) {
        SectionHeader(text = title)
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.SegmentGap),
            content = content,
        )
    }
}

/** 文本行：标题 +（可选）副标题 +（可选）尾部控件；有 onClick 时自动补一个 chevron。 */
@Composable
private fun SettingsRow(
    index: Int,
    count: Int,
    title: String,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    val supporting: (@Composable () -> Unit)? = if (subtitle.isNullOrBlank()) {
        null
    } else {
        { Text(text = subtitle, style = MaterialTheme.typography.bodySmall) }
    }
    val resolvedTrailing = trailing ?: if (onClick != null) {
        {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else {
        null
    }
    val shapes = ListItemDefaults.segmentedShapes(index = index, count = count)

    if (onClick != null) {
        SegmentedListItem(
            onClick = onClick,
            shapes = shapes,
            supportingContent = supporting,
            trailingContent = resolvedTrailing,
            colors = segmentedRowColors(),
        ) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
        }
    } else {
        SegmentedListItem(
            shapes = shapes,
            supportingContent = supporting,
            trailingContent = resolvedTrailing,
            colors = segmentedRowColors(),
        ) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

/** 自定义内容行：语言切换这类整块控件，内容自己决定内部布局。 */
@Composable
private fun SettingsBlock(
    index: Int,
    count: Int,
    content: @Composable () -> Unit,
) {
    SegmentedListItem(
        shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
        colors = segmentedRowColors(),
        // content 槽是 RowScope：不显式撑满，内部控件会被压成 wrap content 的宽度。
        content = {
            Box(modifier = Modifier.fillMaxWidth()) { content() }
        },
    )
}


@Composable
private fun LanguageRow(
    mode: LanguageMode,
    onSelect: (LanguageMode) -> Unit,
) {
    val labels = listOf(
        stringResource(R.string.settings_language_system),
        stringResource(R.string.settings_language_chinese),
        stringResource(R.string.settings_language_english),
    )
    val options = remember(labels) {
        listOf(
            LanguageMode.System to labels[0],
            LanguageMode.Chinese to labels[1],
            LanguageMode.English to labels[2],
        )
    }
    Column(modifier = Modifier.padding(vertical = Spacing.CardGap)) {
        Text(
            text = stringResource(R.string.settings_language),
            style = MaterialTheme.typography.bodyLarge,
        )
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = Spacing.CardGap),
        ) {
            options.forEachIndexed { index, (value, label) ->
                SegmentedButton(
                    selected = mode == value,
                    onClick = { onSelect(value) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                    icon = {},
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** API 26 起才有按应用的通知设置页，低版本回落到应用详情。 */
private fun Context.openNotificationSettings() {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            .setData("package:$packageName".toUri())
    }
    runCatching { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

private fun Context.requestIgnoreBatteryOptimization() {
    val direct = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
        .setData("package:$packageName".toUri())
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { startActivity(direct) }.onFailure {
        val fallback = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { startActivity(fallback) }
    }
}
