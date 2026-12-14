@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.sky22333.frpandroid.ui.screen

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sky22333.frpandroid.R
import com.sky22333.frpandroid.data.AppGraph
import com.sky22333.frpandroid.frp.FrpProfile
import com.sky22333.frpandroid.frp.FrpType
import com.sky22333.frpandroid.frp.TomlValidator
import com.sky22333.frpandroid.ui.component.AnchorMenu
import com.sky22333.frpandroid.ui.component.EmptyState
import com.sky22333.frpandroid.ui.component.FrpDialog
import com.sky22333.frpandroid.ui.component.ProfileTypeGlyph
import com.sky22333.frpandroid.ui.component.Spacing
import com.sky22333.frpandroid.ui.component.segmentedRowColors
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
    modifier: Modifier = Modifier,
    onEditProfile: (String) -> Unit,
) {
    val context = LocalContext.current
    val repository = remember(context) { AppGraph.repository(context) }
    val profiles by repository.profiles.collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val validator = remember { TomlValidator() }

    var menuOpen by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<FrpProfile?>(null) }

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
            } ?: return@launch
            val type = validator.suggestType(toml) ?: FrpType.Client
            val id = UUID.randomUUID().toString()
            repository.upsertProfile(
                FrpProfile(
                    id = id,
                    name = uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.') ?: "imported",
                    type = type,
                    toml = toml,
                    autoStart = false,
                    updatedAt = System.currentTimeMillis(),
                ),
            )
            onEditProfile(id)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        MediumFlexibleTopAppBar(
            title = { Text(stringResource(R.string.profiles_title)) },
            subtitle = if (profiles.isEmpty()) {
                null
            } else {
                { Text(pluralStringResource(R.plurals.profiles_summary, profiles.size, profiles.size)) }
            },
            scrollBehavior = scrollBehavior,
        )

        Box(modifier = Modifier.fillMaxSize()) {
            if (profiles.isEmpty()) {
                EmptyState(
                    icon = Icons.Rounded.Inbox,
                    title = stringResource(R.string.profiles_empty_title),
                    body = stringResource(R.string.profiles_empty_body),
                    modifier = Modifier.padding(horizontal = Spacing.Screen),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .nestedScroll(scrollBehavior.nestedScrollConnection),
                    contentPadding = PaddingValues(
                        start = Spacing.Screen,
                        end = Spacing.Screen,
                        top = Spacing.CardGap,
                        bottom = Spacing.FloatingClearance,
                    ),
                    // 2dp 缝隙让每行的圆角露出来，0 间距会退化成一整块灰面。
                    verticalArrangement = Arrangement.spacedBy(Spacing.SegmentGap),
                ) {
                    itemsIndexed(
                        items = profiles,
                        key = { _, profile -> profile.id },
                        contentType = { _, _ -> "profile" },
                    ) { index, profile ->
                        ProfileRow(
                            profile = profile,
                            index = index,
                            count = profiles.size,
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

            if (menuOpen) {
                // 点空白收起菜单，避免误触底下的行。
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { menuOpen = false },
                )
            }

            FloatingActionButtonMenu(
                expanded = menuOpen,
                button = {
                    ToggleFloatingActionButton(
                        checked = menuOpen,
                        onCheckedChange = { menuOpen = it },
                    ) {
                        Icon(
                            imageVector = if (checkedProgress < 0.5f) Icons.Rounded.Add else Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.profiles_new),
                        )
                    }
                },
                // 组件自带 16dp 安全边距，补足到统一净空；导航栏不再由页面容器统一避让，这里自己让开。
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(bottom = Spacing.FloatingClearance - 16.dp),
                // 右对齐：三项宽度不同，左对齐会露出参差的圆角右缘。
                horizontalAlignment = Alignment.End,
            ) {
                FloatingActionButtonMenuItem(
                    onClick = {
                        menuOpen = false
                        createProfile(FrpType.Client)
                    },
                    text = { MenuLabel(R.string.profiles_new_frpc) },
                    icon = {
                        MenuGlyph(
                            icon = Icons.Rounded.Router,
                            container = MaterialTheme.colorScheme.primaryContainer,
                            content = MaterialTheme.colorScheme.primary,
                        )
                    },
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                )
                FloatingActionButtonMenuItem(
                    onClick = {
                        menuOpen = false
                        createProfile(FrpType.Server)
                    },
                    text = { MenuLabel(R.string.profiles_new_frps) },
                    icon = {
                        MenuGlyph(
                            icon = Icons.Rounded.Dns,
                            // 与 frpc 同色，类型由图标区分。
                            container = MaterialTheme.colorScheme.primaryContainer,
                            content = MaterialTheme.colorScheme.primary,
                        )
                    },
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                )
                FloatingActionButtonMenuItem(
                    onClick = {
                        menuOpen = false
                        importLauncher.launch(arrayOf("text/*", "application/toml", "application/octet-stream"))
                    },
                    text = { MenuLabel(R.string.profiles_import) },
                    icon = {
                        MenuGlyph(
                            icon = Icons.Rounded.FileOpen,
                            container = MaterialTheme.colorScheme.surfaceContainerHighest,
                            content = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                )
            }
        }
    }

    pendingDelete?.let { profile ->
        FrpDialog(
            onDismissRequest = { pendingDelete = null },
            title = stringResource(R.string.profiles_delete),
            text = stringResource(R.string.profiles_delete_message, profile.name),
            confirmLabel = stringResource(R.string.profiles_delete),
            onConfirm = {
                pendingDelete = null
                scope.launch { repository.deleteProfile(profile.id) }
            },
            dismissLabel = stringResource(R.string.action_cancel),
            destructive = true,
        )
    }
}

/** 菜单项图标徽标：28dp 圆底 + 18dp 图标。 */
@Composable
private fun MenuGlyph(
    icon: ImageVector,
    container: Color,
    content: Color,
) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .background(container, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = content,
            modifier = Modifier.size(18.dp),
        )
    }
}

/** 菜单项文案：M3 规定用 label large。 */
@Composable
private fun MenuLabel(@StringRes resId: Int) {
    Text(
        text = stringResource(resId),
        style = MaterialTheme.typography.labelLargeEmphasized,
    )
}

@Composable
private fun ProfileRow(
    profile: FrpProfile,
    index: Int,
    count: Int,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    onAutoStartChange: (Boolean) -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }

    SegmentedListItem(
        onClick = onClick,
        shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
        colors = segmentedRowColors(),
        // 类型由行首图标表达，副标题只留会变的信息（自启）。
        supportingContent = {
            Text(
                text = stringResource(
                    if (profile.autoStart) R.string.profiles_auto_start else R.string.profiles_manual_start,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        leadingContent = {
            ProfileTypeGlyph(type = profile.type, active = false)
        },
        trailingContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.CardGap),
            ) {
                Switch(
                    checked = profile.autoStart,
                    onCheckedChange = onAutoStartChange,
                )
                AnchorMenu(
                    expanded = menuOpen,
                    onDismiss = { menuOpen = false },
                    trigger = {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = stringResource(R.string.action_more),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                ) {
                    DropdownMenuItem(
                        onClick = {
                            menuOpen = false
                            onClick()
                        },
                        text = { Text(stringResource(R.string.profiles_edit)) },
                        leadingIcon = {
                            Icon(imageVector = Icons.Rounded.Edit, contentDescription = null)
                        },
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        onClick = {
                            menuOpen = false
                            onDelete()
                        },
                        text = { Text(stringResource(R.string.profiles_delete)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                            )
                        },
                    )
                }
            }
        },
    ) {
        Text(
            text = profile.name,
            style = MaterialTheme.typography.titleMediumEmphasized,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
