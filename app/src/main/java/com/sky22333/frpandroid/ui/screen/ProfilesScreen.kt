package com.sky22333.frpandroid.ui.screen

import android.net.Uri
import com.sky22333.frpandroid.R
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sky22333.frpandroid.data.AppGraph
import com.sky22333.frpandroid.frp.FrpProfile
import com.sky22333.frpandroid.frp.FrpType
import com.sky22333.frpandroid.frp.TomlValidator
import com.sky22333.frpandroid.ui.CouiTabPage
import com.sky22333.frpandroid.ui.ProfileTypeIcon
import com.sky22333.frpandroid.ui.isWideWindow
import com.sky22333.frpandroid.ui.label
import io.github.suqi8.coui.kmp.basic.BasicComponent
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.CardListGroup
import io.github.suqi8.coui.kmp.basic.DropdownEntry
import io.github.suqi8.coui.kmp.basic.DropdownItem
import io.github.suqi8.coui.kmp.basic.EmptyState
import io.github.suqi8.coui.kmp.basic.FloatingActionButton
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.SnackbarHostState
import io.github.suqi8.coui.kmp.basic.Switch
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Add
import io.github.suqi8.coui.kmp.icon.extended.Import
import io.github.suqi8.coui.kmp.icon.extended.More
import io.github.suqi8.coui.kmp.layout.DialogButtonBar
import io.github.suqi8.coui.kmp.layout.DialogButtonBarAction
import io.github.suqi8.coui.kmp.menu.OverlayIconDropdownMenu
import io.github.suqi8.coui.kmp.overlay.OverlayBottomSheet
import io.github.suqi8.coui.kmp.overlay.OverlayDialog
import io.github.suqi8.coui.kmp.preference.PreferenceCategory
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.utils.COUILayoutGrid
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

private const val CLIENT_TEMPLATE = """serverAddr = "127.0.0.1"
serverPort = 7000

[[proxies]]
name = "ssh"
type = "tcp"
localIP = "127.0.0.1"
localPort = 22
remotePort = 6000
"""

private const val SERVER_TEMPLATE = """bindPort = 7000
"""

@Composable
fun ProfilesScreen(
    bottomBar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    onEditProfile: (String) -> Unit,
) {
    val context = LocalContext.current
    val repository = remember(context) { AppGraph.repository(context) }
    val profiles by repository.profiles.collectAsStateWithLifecycle(initialValue = emptyList())
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val validator = remember { TomlValidator() }

    var actionsSheetOpen by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<FrpProfile?>(null) }
    val importFailedMessage = stringResource(R.string.profiles_import_failed)
    val importedNameFallback = stringResource(R.string.profiles_imported_name)

    fun createProfile(type: FrpType) {
        val id = UUID.randomUUID().toString()
        val profile = FrpProfile(
            id = id,
            name = if (type == FrpType.Client) "frpc" else "frps",
            type = type,
            toml = if (type == FrpType.Client) CLIENT_TEMPLATE else SERVER_TEMPLATE,
            autoStart = false,
            updatedAt = System.currentTimeMillis(),
        )
        scope.launch {
            repository.upsertProfile(profile)
            onEditProfile(id)
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val toml = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }.getOrNull()
            }
            if (toml == null) {
                snackbarHostState.showSnackbar(importFailedMessage)
                return@launch
            }
            val type = validator.suggestType(toml) ?: FrpType.Client
            val id = UUID.randomUUID().toString()
            repository.upsertProfile(
                FrpProfile(
                    id = id,
                    name = uri.displayName(importedNameFallback),
                    type = type,
                    toml = toml,
                    autoStart = false,
                    updatedAt = System.currentTimeMillis(),
                ),
            )
            onEditProfile(id)
        }
    }

    CouiTabPage(
        title = stringResource(R.string.profiles_title),
        modifier = modifier,
        subtitle = if (profiles.isEmpty()) {
            ""
        } else {
            pluralStringResource(R.plurals.profiles_summary, profiles.size, profiles.size)
        },
        wide = isWideWindow(),
        snackbarHostState = snackbarHostState,
        bottomBar = bottomBar,
        floatingActionButton = {
            // A plain FAB opening a COUI bottom sheet: unlike the speed dial it dims and dismisses on
            // an outside tap, and the three actions get full-width rows with icons and labels.
            FloatingActionButton(onClick = { actionsSheetOpen = true }) {
                Icon(
                    imageVector = COUIIcons.Add,
                    contentDescription = stringResource(R.string.profiles_new),
                )
            }
        },
        overlays = {
            // The sheet stays composed while it animates out; `show` drives the transition.
            OverlayBottomSheet(
                show = actionsSheetOpen,
                onDismissRequest = { actionsSheetOpen = false },
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(bottom = 56.dp)) {
                    PreferenceCategory(title = stringResource(R.string.profiles_new))
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                    ) {
                        CardListGroup {
                            item {
                                BasicComponent(
                                    title = stringResource(R.string.profiles_new_frpc),
                                    summary = stringResource(R.string.profiles_new_frpc_hint),
                                    startAction = { ProfileTypeIcon(type = FrpType.Client) },
                                    onClick = {
                                        actionsSheetOpen = false
                                        createProfile(FrpType.Client)
                                    },
                                )
                            }
                            item {
                                BasicComponent(
                                    title = stringResource(R.string.profiles_new_frps),
                                    summary = stringResource(R.string.profiles_new_frps_hint),
                                    startAction = { ProfileTypeIcon(type = FrpType.Server) },
                                    onClick = {
                                        actionsSheetOpen = false
                                        createProfile(FrpType.Server)
                                    },
                                )
                            }
                            item {
                                BasicComponent(
                                    title = stringResource(R.string.profiles_import),
                                    summary = stringResource(R.string.profiles_import_hint),
                                    startAction = {
                                        Icon(
                                            imageVector = COUIIcons.Import,
                                            contentDescription = null,
                                            tint = COUITheme.colorScheme.primary,
                                            modifier = Modifier.size(24.dp),
                                        )
                                    },
                                    onClick = {
                                        actionsSheetOpen = false
                                        importLauncher.launch(arrayOf("text/*", "application/toml", "application/octet-stream"))
                                    },
                                )
                            }
                        }
                    }
                }
            }
            pendingDelete?.let { profile ->
                OverlayDialog(
                    show = true,
                    title = stringResource(R.string.profiles_delete_title),
                    summary = stringResource(R.string.profiles_delete_message, profile.name),
                    onDismissRequest = { pendingDelete = null },
                ) {
                    DialogButtonBar(
                        negative = DialogButtonBarAction(
                            text = stringResource(R.string.action_cancel),
                            onClick = { pendingDelete = null },
                        ),
                        positive = null,
                        neutral = DialogButtonBarAction(
                            text = stringResource(R.string.profiles_delete),
                            onClick = {
                                pendingDelete = null
                                scope.launch { repository.deleteProfile(profile.id) }
                            },
                        ),
                    )
                }
            }
        },
    ) {
        if (profiles.isEmpty()) {
            item(key = "empty") {
                EmptyState(
                    title = stringResource(R.string.profiles_empty_title),
                    subtitle = stringResource(R.string.profiles_empty_body),
                    actionText = stringResource(R.string.profiles_new),
                    onActionClick = { actionsSheetOpen = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(vertical = 32.dp),
                )
            }
        } else {
            item(key = "profiles") {
                PreferenceCategory(title = stringResource(R.string.profiles_section_list))
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 16.dp),
                ) {
                    CardListGroup {
                        profiles.forEach { profile ->
                            item(key = profile.id) {
                                ProfileRow(
                                    profile = profile,
                                    onClick = { onEditProfile(profile.id) },
                                    onDelete = { pendingDelete = profile },
                                    onAutoStartChange = { enabled ->
                                        scope.launch {
                                            repository.upsertProfile(profile.copy(autoStart = enabled))
                                        }
                                    },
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
private fun ProfileRow(
    profile: FrpProfile,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    onAutoStartChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = COUITheme.colorScheme
    val editLabel = stringResource(R.string.profiles_edit)
    val deleteLabel = stringResource(R.string.profiles_delete)

    BasicComponent(
        modifier = modifier,
        title = profile.name,
        summary = buildString {
            append(profile.type.label())
            append(" · ")
            append(
                stringResource(
                    if (profile.autoStart) R.string.profiles_auto_start else R.string.profiles_manual_start,
                ),
            )
        },
        startAction = {
            ProfileTypeIcon(type = profile.type, tint = colors.primary)
        },
        endActions = {
            Switch(
                checked = profile.autoStart,
                onCheckedChange = onAutoStartChange,
            )
            Spacer(Modifier.width(COUILayoutGrid.ColumnGap))
            OverlayIconDropdownMenu(
                entry = DropdownEntry(
                    items = listOf(
                        DropdownItem(text = editLabel, onClick = onClick),
                        DropdownItem(text = deleteLabel, alert = true, onClick = onDelete),
                    ),
                ),
            ) {
                Icon(
                    imageVector = COUIIcons.More,
                    contentDescription = stringResource(R.string.action_more),
                    tint = colors.labelSecondary,
                    modifier = Modifier.size(24.dp),
                )
            }
        },
        onClick = onClick,
    )
}

/** The imported profile name: the file name without its extension, or the localized fallback. */
private fun Uri.displayName(fallback: String): String {
    val segment = lastPathSegment ?: return fallback
    val name = segment.substringAfterLast('/').substringBeforeLast('.')
    return name.ifBlank { fallback }
}
