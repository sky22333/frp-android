package com.sky22333.frpandroid.ui.screen

import com.sky22333.frpandroid.R
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sky22333.frpandroid.data.AppGraph
import com.sky22333.frpandroid.data.FrpSettings
import com.sky22333.frpandroid.frp.FrpInstanceStatus
import com.sky22333.frpandroid.frp.FrpProfile
import com.sky22333.frpandroid.frp.FrpRuntimeState
import com.sky22333.frpandroid.runtime.FrpForegroundService
import com.sky22333.frpandroid.runtime.FrpRuntimePermissions
import com.sky22333.frpandroid.ui.CouiTabPage
import com.sky22333.frpandroid.ui.ProfileTypeIcon
import com.sky22333.frpandroid.ui.isWideWindow
import com.sky22333.frpandroid.ui.label
import io.github.suqi8.coui.kmp.basic.BasicComponent
import io.github.suqi8.coui.kmp.basic.Button
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.CardListGroup
import io.github.suqi8.coui.kmp.basic.CircularProgressIndicator
import io.github.suqi8.coui.kmp.basic.EmptyState
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.IconButton
import io.github.suqi8.coui.kmp.basic.SnackbarHostState
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TopTips
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Close
import io.github.suqi8.coui.kmp.icon.extended.Play
import io.github.suqi8.coui.kmp.icon.extended.Refresh
import io.github.suqi8.coui.kmp.preference.PreferenceCategory
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.utils.COUILayoutGrid
import kotlinx.coroutines.launch
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource

@Composable
fun DashboardScreen(
    bottomBar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    onCreateProfile: () -> Unit,
    onOpenProfile: (String) -> Unit,
) {
    val context = LocalContext.current
    val repository = remember(context) { AppGraph.repository(context) }
    val profiles by repository.profiles.collectAsStateWithLifecycle(initialValue = emptyList())
    val states by repository.runtimeStates.collectAsStateWithLifecycle(initialValue = emptyList())
    val settings by repository.settings.collectAsStateWithLifecycle(initialValue = FrpSettings())
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val stateById = remember(states) { states.associateBy(FrpRuntimeState::id) }
    val runningCount = profiles.count { stateById[it.id]?.state == FrpInstanceStatus.Running }
    val restoredMessage = stringResource(R.string.settings_pending_start_restored)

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

    CouiTabPage(
        title = stringResource(R.string.dashboard_title),
        modifier = modifier,
        subtitle = if (runningCount > 0) {
            pluralStringResource(R.plurals.dashboard_summary_active, runningCount, runningCount)
        } else {
            stringResource(R.string.dashboard_summary_idle)
        },
        wide = isWideWindow(),
        snackbarHostState = snackbarHostState,
        bottomBar = bottomBar,
    ) {
        if (settings.pendingStart) {
            item(key = "pending") {
                TopTips(
                    title = stringResource(R.string.settings_pending_start),
                    text = stringResource(R.string.settings_pending_start_hint),
                    actionText = stringResource(R.string.action_restore),
                    onAction = {
                        FrpForegroundService.restoreDesired(context)
                        scope.launch {
                            repository.setPendingStart(false)
                            snackbarHostState.showSnackbar(restoredMessage)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 16.dp),
                )
            }
        }

        if (profiles.isEmpty()) {
            item(key = "empty") {
                EmptyState(
                    title = stringResource(R.string.dashboard_empty_title),
                    subtitle = stringResource(R.string.dashboard_empty_body),
                    actionText = stringResource(R.string.dashboard_create),
                    onActionClick = onCreateProfile,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(vertical = 32.dp),
                )
            }
        } else {
            item(key = "hero") {
                HeroStatusCard(
                    runningCount = runningCount,
                    total = profiles.size,
                    onStopAll = { FrpForegroundService.stopAll(context) },
                )
            }
            item(key = "instances") {
                PreferenceCategory(title = stringResource(R.string.dashboard_section_instances))
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 16.dp),
                ) {
                    CardListGroup {
                        profiles.forEach { profile ->
                            val runtime = stateById[profile.id]
                            item(key = profile.id) {
                                InstanceRow(
                                    profile = profile,
                                    state = runtime?.state ?: FrpInstanceStatus.Stopped,
                                    lastError = runtime?.lastError,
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
        }
    }
}

@Composable
private fun HeroStatusCard(
    runningCount: Int,
    total: Int,
    onStopAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = COUITheme.colorScheme
    val ratio = if (total == 0) 0f else runningCount.toFloat() / total
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 16.dp),
        insideMargin = PaddingValues(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.size(72.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    progress = ratio,
                    size = 64.dp,
                    strokeWidth = 6.dp,
                )
                Text(
                    text = runningCount.toString(),
                    style = COUITheme.textStyles.displayXS,
                    color = colors.labelPrimary,
                )
            }
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.dashboard_hero_label),
                    style = COUITheme.textStyles.headlineXS,
                    color = colors.labelPrimary,
                )
                Spacer(Modifier.size(4.dp))
                Text(
                    text = pluralStringResource(R.plurals.dashboard_hero_total, total, total),
                    style = COUITheme.textStyles.bodyS,
                    color = colors.labelSecondary,
                )
                if (runningCount > 0) {
                    Spacer(Modifier.size(12.dp))
                    Button(onClick = onStopAll) {
                        Text(
                            text = stringResource(R.string.dashboard_stop_all),
                            style = COUITheme.textStyles.buttonM,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InstanceRow(
    profile: FrpProfile,
    state: FrpInstanceStatus,
    lastError: String?,
    onOpen: () -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onRestart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = COUITheme.colorScheme
    val active = state == FrpInstanceStatus.Running || state == FrpInstanceStatus.Stopping
    val summary = buildString {
        append(profile.type.label())
        append(" · ")
        append(state.label())
        if (state == FrpInstanceStatus.Failed && !lastError.isNullOrBlank()) {
            append("\n")
            append(lastError)
        }
    }

    BasicComponent(
        modifier = modifier,
        title = profile.name,
        summary = summary,
        startAction = {
            ProfileTypeIcon(
                type = profile.type,
                tint = if (active) colors.primary else colors.labelSecondary,
            )
        },
        endActions = {
            if (active) {
                IconButton(onClick = onRestart) {
                    Icon(
                        imageVector = COUIIcons.Refresh,
                        contentDescription = stringResource(R.string.dashboard_restart),
                        tint = colors.labelSecondary,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Spacer(Modifier.width(COUILayoutGrid.ColumnGap))
                IconButton(onClick = onStop) {
                    Icon(
                        imageVector = COUIIcons.Close,
                        contentDescription = stringResource(R.string.dashboard_stop),
                        tint = colors.error,
                        modifier = Modifier.size(24.dp),
                    )
                }
            } else {
                IconButton(onClick = onStart) {
                    Icon(
                        imageVector = COUIIcons.Play,
                        contentDescription = stringResource(R.string.dashboard_start),
                        tint = colors.primary,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        },
        onClick = onOpen,
    )
}
