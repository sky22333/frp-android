@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.sky22333.frpandroid.ui.screen

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sky22333.frpandroid.R
import com.sky22333.frpandroid.data.AppGraph
import com.sky22333.frpandroid.data.FrpSettings
import com.sky22333.frpandroid.frp.FrpInstanceStatus
import com.sky22333.frpandroid.frp.FrpProfile
import com.sky22333.frpandroid.frp.FrpRuntimeState
import com.sky22333.frpandroid.runtime.FrpForegroundService
import com.sky22333.frpandroid.runtime.FrpRuntimePermissions
import com.sky22333.frpandroid.ui.FrpMotion
import com.sky22333.frpandroid.ui.component.EmptyState
import com.sky22333.frpandroid.ui.component.ProfileTypeGlyph
import com.sky22333.frpandroid.ui.component.Spacing
import com.sky22333.frpandroid.ui.component.StatusLine
import kotlinx.coroutines.launch

/** 仪表环直径：92dp 的内圆刚好容下 headlineLarge 的数字，不贴环。 */
private val GaugeSize = 92.dp

@Composable
fun DashboardScreen(
    modifier: Modifier = Modifier,
    onCreateProfile: () -> Unit,
    onOpenProfile: (String) -> Unit,
) {
    val context = LocalContext.current
    val repository = remember(context) { AppGraph.repository(context) }
    val profiles by repository.profiles.collectAsStateWithLifecycle(initialValue = emptyList())
    val states by repository.runtimeStates.collectAsStateWithLifecycle(initialValue = emptyList())
    val settings by repository.settings.collectAsStateWithLifecycle(initialValue = FrpSettings())
    val scope = rememberCoroutineScope()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    val stateById = remember(states) { states.associateBy(FrpRuntimeState::id) }
    val runningCount = profiles.count { stateById[it.id]?.state == FrpInstanceStatus.Running }

    var pendingStartId by remember { mutableStateOf<String?>(null) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { granted ->
        val id = pendingStartId
        pendingStartId = null
        if (id != null && granted.values.all { it }) {
            FrpForegroundService.startProfile(context, id)
        }
    }

    fun startProfile(id: String) {
        val missing = FrpRuntimePermissions.missingPermissions(context)
        if (missing.isEmpty()) {
            FrpForegroundService.startProfile(context, id)
        } else {
            pendingStartId = id
            permissionLauncher.launch(missing)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        MediumFlexibleTopAppBar(
            title = { Text(stringResource(R.string.dashboard_title)) },
            subtitle = {
                Text(
                    if (runningCount > 0) {
                        stringResource(R.string.dashboard_summary_active, runningCount)
                    } else {
                        stringResource(R.string.dashboard_summary_idle)
                    },
                )
            },
            scrollBehavior = scrollBehavior,
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(
                start = Spacing.Screen,
                end = Spacing.Screen,
                top = Spacing.CardGap,
                // 首页没有浮层（FAB/工具栏都在别的页），不需要给底部让净空。
                bottom = Spacing.SectionGap,
            ),
            verticalArrangement = Arrangement.spacedBy(Spacing.CardGap),
        ) {
            if (settings.pendingStart) {
                item(key = "pending", contentType = "banner") {
                    PendingRecoveryCard(onRestore = {
                        FrpForegroundService.restoreDesired(context)
                        scope.launch { repository.setPendingStart(false) }
                    })
                }
            }

            if (profiles.isEmpty()) {
                item(key = "empty", contentType = "empty") {
                    EmptyState(
                        icon = Icons.Rounded.Inbox,
                        title = stringResource(R.string.dashboard_empty_title),
                        body = stringResource(R.string.dashboard_empty_body),
                        action = {
                            Button(onClick = onCreateProfile) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(Spacing.CardGap))
                                Text(stringResource(R.string.dashboard_create))
                            }
                        },
                    )
                }
            } else {
                item(key = "hero", contentType = "hero") {
                    HeroStatusCard(
                        runningCount = runningCount,
                        total = profiles.size,
                        onStopAll = { FrpForegroundService.stopAll(context) },
                    )
                }
                items(items = profiles, key = FrpProfile::id, contentType = { "instance" }) { profile ->
                    InstanceCard(
                        profile = profile,
                        state = stateById[profile.id]?.state ?: FrpInstanceStatus.Stopped,
                        lastError = stateById[profile.id]?.lastError,
                        onOpen = { onOpenProfile(profile.id) },
                        onStart = { startProfile(profile.id) },
                        onStop = { FrpForegroundService.stopProfile(context, profile.id) },
                        onRestart = { FrpForegroundService.restartProfile(context, profile.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun PendingRecoveryCard(
    onRestore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing.CardPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Inner),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.settings_pending_start),
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.settings_pending_start_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            Button(onClick = onRestore) {
                Text(stringResource(R.string.action_restore))
            }
        }
    }
}

/**
 * 页面唯一的英雄位：一个仪表环 + 一个主操作。
 *
 * 之前是 displayMedium 的大数字配一行小字，数字没有刻度参照，只能靠字号喊；
 * 环形进度把"几个在跑 / 一共几个"叠在同一个图形里，环的角度就是比例。
 *
 * 容器色固定为中性面 + 1dp 描边，不再随状态刷成整块彩色：一整块 primaryContainer
 * 是全页最大的色面，壁纸取色一变就是一大块紫/绿/黄，压过内容。强调色只落在
 * 6dp 的环和主按钮上，一处就够。
 */
@Composable
private fun HeroStatusCard(
    runningCount: Int,
    total: Int,
    onStopAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val active = runningCount > 0
    val content = MaterialTheme.colorScheme.onSurface
    val progress by animateFloatAsState(
        targetValue = if (total == 0) 0f else runningCount.toFloat() / total,
        animationSpec = FrpMotion.spatial(),
        label = "heroProgress",
    )

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        // 容器色用 surfaceContainerLow，不用 Highest：Highest 是 surface 阶梯里最深的一档，
        // 放在页面最上方就是一块比正文、比导航栏都重的色块，壁纸取色一深就格外突兀。
        // 这里让 hero 成为最浅的一层面，层级交给 1dp 描边和更大的半径。
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing.CardPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Screen),
        ) {
            Box(
                modifier = Modifier.size(GaugeSize),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxSize(),
                    color = if (active) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                    trackColor = content.copy(alpha = 0.12f),
                    strokeWidth = 6.dp,
                    strokeCap = StrokeCap.Round,
                )
                Text(
                    text = runningCount.toString(),
                    style = MaterialTheme.typography.headlineLarge,
                    color = content,
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.dashboard_hero_label),
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = content,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = pluralStringResource(R.plurals.dashboard_hero_total, total, total),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (active) {
                    Spacer(Modifier.height(Spacing.CardGap))
                    Button(onClick = onStopAll) {
                        Text(stringResource(R.string.dashboard_stop_all))
                    }
                }
            }
        }
    }
}

@Composable
private fun InstanceCard(
    profile: FrpProfile,
    state: FrpInstanceStatus,
    lastError: String?,
    onOpen: () -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onRestart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val active = state == FrpInstanceStatus.Running || state == FrpInstanceStatus.Stopping

    Card(
        onClick = onOpen,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (active) {
                MaterialTheme.colorScheme.surfaceContainerHigh
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing.CardPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Inner),
        ) {
            ProfileTypeGlyph(type = profile.type, active = active)

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = profile.name,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                StatusLine(status = state)
                if (!lastError.isNullOrBlank() && state == FrpInstanceStatus.Failed) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = lastError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // 右侧固定两个 40dp 视觉位：重启是中性图标、停止是 error 容器的实心圆。
            // 之前停止是一个裸的红方块（Stop 图标本身是实心方），在一行圆角里非常突兀。
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (active) {
                    IconButton(onClick = onRestart) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = stringResource(R.string.dashboard_restart),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            // 线性图标比实心方块"轻"，放到 24dp 才和右侧的停止按钮等重。
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    FilledTonalIconButton(
                        onClick = onStop,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Stop,
                            contentDescription = stringResource(R.string.dashboard_stop),
                            // 实心方块在 40dp 圆里天生比线性图标重，缩到 16dp 才和
                            // 旁边的 RestartAlt 视觉重量持平；色用 error 而不是
                            // onErrorContainer，深栗色落在淡粉上会发脏。
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                } else {
                    FilledTonalIconButton(onClick = onStart) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(R.string.dashboard_start),
                        )
                    }
                }
            }
        }
    }
}
