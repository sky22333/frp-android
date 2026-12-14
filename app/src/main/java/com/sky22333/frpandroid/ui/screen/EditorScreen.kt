@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.sky22333.frpandroid.ui.screen

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EnhancedEncryption
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sky22333.frpandroid.R
import com.sky22333.frpandroid.data.AppGraph
import com.sky22333.frpandroid.data.TlsFileInfo
import com.sky22333.frpandroid.data.TlsFileRole
import com.sky22333.frpandroid.frp.FrpProfile
import com.sky22333.frpandroid.frp.FrpResult
import com.sky22333.frpandroid.ui.component.AnchorMenu
import com.sky22333.frpandroid.ui.component.ErrorLine
import com.sky22333.frpandroid.ui.component.FrpDialog
import com.sky22333.frpandroid.ui.component.FrpTextField
import com.sky22333.frpandroid.ui.component.SectionHeader
import com.sky22333.frpandroid.ui.component.Spacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.InputStream

data class EditorUiState(
    val profile: FrpProfile? = null,
    val name: String = "",
    val toml: String = "",
    val message: String? = null,
    val isError: Boolean = false,
    val busy: Boolean = false,
    val tlsFiles: List<TlsFileInfo> = emptyList(),
    val saved: Boolean = false,
    /** 实例正在运行：此时保存会走 reload，"仅保存"才是有意义的第二选项。 */
    val active: Boolean = false,
)

class EditorViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = AppGraph.repository(application)
    private val mutableState = MutableStateFlow(EditorUiState())
    val state: StateFlow<EditorUiState> = mutableState

    fun load(profileId: String) {
        if (mutableState.value.profile != null) return
        viewModelScope.launch {
            val profile = withContext(Dispatchers.IO) { repository.getProfile(profileId) }
            val tlsFiles = withContext(Dispatchers.IO) { profile?.let { repository.getTlsFiles(it.id) }.orEmpty() }
            val active = withContext(Dispatchers.IO) { repository.isProfileActive(profileId) }
            mutableState.update {
                it.copy(
                    profile = profile,
                    name = profile?.name.orEmpty(),
                    toml = profile?.toml.orEmpty(),
                    tlsFiles = tlsFiles,
                    active = active,
                )
            }
        }
    }

    fun setName(value: String) = mutableState.update { it.copy(name = value) }

    fun setToml(value: String) = mutableState.update { it.copy(toml = value) }

    fun validate() {
        val result = repository.validateToml(mutableState.value.toml)
        mutableState.update {
            it.copy(
                message = if (result.isSuccess) {
                    string(R.string.editor_valid)
                } else {
                    result.message
                },
                isError = !result.isSuccess,
            )
        }
    }

    fun save(restart: Boolean) {
        val current = mutableState.value
        val profile = current.profile ?: return
        if (current.name.isBlank()) {
            mutableState.update { it.copy(message = string(R.string.editor_name_required), isError = true) }
            return
        }
        mutableState.update { it.copy(busy = true) }
        viewModelScope.launch {
            val updated = profile.copy(name = current.name.trim(), toml = current.toml)
            val result: FrpResult = if (restart) {
                repository.saveAndRestart(updated)
            } else {
                val validation = repository.validateToml(updated.toml)
                if (validation.isSuccess) {
                    repository.upsertProfile(updated)
                    FrpResult(code = null, message = "")
                } else {
                    validation
                }
            }
            mutableState.update {
                it.copy(
                    busy = false,
                    profile = updated,
                    message = result.message.takeIf(String::isNotBlank),
                    isError = !result.isSuccess,
                    saved = result.isSuccess,
                )
            }
        }
    }

    fun consumeSaved() = mutableState.update { it.copy(saved = false) }

    fun importTls(role: TlsFileRole, input: InputStream) {
        val profile = mutableState.value.profile ?: return
        viewModelScope.launch {
            val imported = withContext(Dispatchers.IO) {
                runCatching { repository.importTlsFile(profile.id, role, input) }.isSuccess
            }
            mutableState.update {
                it.copy(
                    message = string(if (imported) R.string.editor_tls_imported else R.string.editor_tls_open_failed),
                    isError = !imported,
                    tlsFiles = repository.getTlsFiles(profile.id),
                )
            }
        }
    }

    fun deleteTls(role: TlsFileRole) {
        val profile = mutableState.value.profile ?: return
        viewModelScope.launch {
            val deleted = withContext(Dispatchers.IO) { repository.deleteTlsFile(profile.id, role) }
            mutableState.update {
                it.copy(
                    message = string(if (deleted) R.string.editor_tls_deleted else R.string.editor_tls_delete_failed),
                    isError = !deleted,
                    tlsFiles = repository.getTlsFiles(profile.id),
                )
            }
        }
    }

    private fun string(resId: Int): String = getApplication<Application>().getString(resId)
}

@Composable
fun EditorScreen(
    profileId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val viewModel: EditorViewModel = viewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()

    var pendingRole by remember { mutableStateOf<TlsFileRole?>(null) }
    var deleteRole by remember { mutableStateOf<TlsFileRole?>(null) }
    var tlsDialogOpen by remember { mutableStateOf(false) }

    LaunchedEffect(profileId) { viewModel.load(profileId) }
    LaunchedEffect(state.saved) {
        if (state.saved) {
            viewModel.consumeSaved()
            onBack()
        }
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val role = pendingRole
        pendingRole = null
        if (uri == null || role == null) return@rememberLauncherForActivityResult
        val input = runCatching { context.contentResolver.openInputStream(uri) }.getOrNull()
        if (input == null) {
            Toast.makeText(context, R.string.editor_tls_open_failed, Toast.LENGTH_SHORT).show()
        } else {
            viewModel.importTls(role, input)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            // 底部同时避开导航栏与键盘，取两者较大值；页面容器不再统一避让导航栏。
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)),
    ) {
        TopAppBar(
            title = {
                Text(
                    stringResource(
                        if (state.profile == null) R.string.editor_new_title else R.string.editor_edit_title,
                    ),
                )
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.navigate_back),
                    )
                }
            },
            actions = {
                if (state.profile != null) {
                    IconButton(onClick = { tlsDialogOpen = true }) {
                        Icon(
                            imageVector = Icons.Rounded.EnhancedEncryption,
                            contentDescription = stringResource(R.string.editor_tls_files),
                            // 已导入任一文件时点亮，TC 一眼能看出这行配置带了证书。
                            tint = if (state.tlsFiles.isEmpty()) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                        )
                    }
                    SaveActions(
                        active = state.active,
                        busy = state.busy,
                        onSave = { viewModel.save(restart = false) },
                        onSaveAndRestart = { viewModel.save(restart = true) },
                    )
                }
            },
        )

        if (state.profile == null) {
            Text(
                text = stringResource(R.string.editor_missing),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(Spacing.Screen),
            )
        } else {
            EditorForm(
                modifier = Modifier.weight(1f),
                state = state,
                onNameChange = viewModel::setName,
                onTomlChange = viewModel::setToml,
                onValidate = viewModel::validate,
            )
        }

        if (tlsDialogOpen && state.profile != null) {
            TlsDialog(
                files = state.tlsFiles,
                onImport = { role ->
                    tlsDialogOpen = false
                    pendingRole = role
                    filePicker.launch(arrayOf("*/*"))
                },
                onCopyPath = { file ->
                    context.getSystemService(ClipboardManager::class.java)
                        .setPrimaryClip(ClipData.newPlainText(file.name, file.path))
                    Toast.makeText(context, R.string.editor_tls_path_copied, Toast.LENGTH_SHORT).show()
                },
                onDelete = { role ->
                    tlsDialogOpen = false
                    if (role == TlsFileRole.PrivateKey) deleteRole = role else viewModel.deleteTls(role)
                },
                onDismiss = { tlsDialogOpen = false },
            )
        }
    }

    deleteRole?.let { role ->
        FrpDialog(
            onDismissRequest = { deleteRole = null },
            title = stringResource(R.string.editor_tls_delete_private_key),
            text = stringResource(R.string.editor_tls_delete_private_key_message),
            confirmLabel = stringResource(R.string.editor_tls_delete),
            onConfirm = {
                deleteRole = null
                viewModel.deleteTls(role)
            },
            dismissLabel = stringResource(R.string.action_cancel),
            destructive = true,
        )
    }
}

@Composable
private fun EditorForm(
    state: EditorUiState,
    onNameChange: (String) -> Unit,
    onTomlChange: (String) -> Unit,
    onValidate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.Screen),
    ) {
        FrpTextField(
            value = state.name,
            onValueChange = onNameChange,
            label = stringResource(R.string.editor_name),
            modifier = Modifier.padding(top = Spacing.CardGap),
        )

        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionHeader(
                text = stringResource(R.string.editor_toml),
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onValidate) {
                Text(stringResource(R.string.editor_validate))
            }
        }

        FrpTextField(
            value = state.toml,
            onValueChange = onTomlChange,
            singleLine = false,
            minLines = 12,
            monospace = true,
        )

        state.message?.let { message ->
            Column(modifier = Modifier.padding(top = Spacing.CardGap)) {
                if (state.isError) {
                    ErrorLine(text = message)
                } else {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        // 底部已无操作条，只给内容留呼吸空间。
        Spacer(Modifier.height(Spacing.SectionGap))    }
}

/** 应用栏主操作：动作名本身是信息，两个图标无法互相区分，所以用文字；运行中时"仅保存"降为溢出项。 */
@Composable
private fun SaveActions(
    active: Boolean,
    busy: Boolean,
    onSave: () -> Unit,
    onSaveAndRestart: () -> Unit,
) {
    // 按 active 重建：实例状态一变就丢弃上次的菜单展开态，避免切回来时菜单自己弹开。
    var menuOpen by remember(active) { mutableStateOf(false) }

    TextButton(
        onClick = if (active) onSaveAndRestart else onSave,
        enabled = !busy,
    ) {
        Text(
            text = stringResource(if (active) R.string.editor_save_restart else R.string.editor_save),
            maxLines = 1,
        )
    }

    if (active) {
        AnchorMenu(
            expanded = menuOpen,
            onDismiss = { menuOpen = false },
            trigger = {
                IconButton(onClick = { menuOpen = true }, enabled = !busy) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.action_more),
                    )
                }
            },
        ) {
            DropdownMenuItem(
                onClick = {
                    menuOpen = false
                    onSave()
                },
                text = { Text(stringResource(R.string.editor_save_only)) },
            )
        }
    }
}

/** TLS 管理：页面只留应用栏一个锁图标，三个角色的导入、复制路径、删除都收进这个对话框。 */
@Composable
private fun TlsDialog(
    files: List<TlsFileInfo>,
    onImport: (TlsFileRole) -> Unit,
    onCopyPath: (TlsFileInfo) -> Unit,
    onDelete: (TlsFileRole) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        title = { Text(stringResource(R.string.editor_tls_files)) },
        text = {
            Column {
                for (role in TlsFileRole.entries) {
                    val file = files.firstOrNull { it.role == role }
                    TlsRoleRow(
                        role = role,
                        file = file,
                        onImport = { onImport(role) },
                        onCopyPath = { file?.let(onCopyPath) },
                        onDelete = { onDelete(role) },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        },
    )
}

/** 一行一个角色：点击行导入/替换，行尾只放该状态的可用动作。 */
@Composable
private fun TlsRoleRow(
    role: TlsFileRole,
    file: TlsFileInfo?,
    onImport: () -> Unit,
    onCopyPath: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onImport)
            .padding(vertical = Spacing.CardGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = role.icon(),
            contentDescription = null,
            tint = if (file == null) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.primary
            },
            modifier = Modifier.size(20.dp),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = Spacing.Inner),
        ) {
            Text(text = stringResource(role.labelRes()), style = MaterialTheme.typography.bodyLarge)
            Text(
                text = file?.name ?: stringResource(R.string.editor_tls_not_imported),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (file == null) {
            IconButton(onClick = onImport) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.editor_tls_import),
                )
            }
        } else {
            IconButton(onClick = onCopyPath) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = stringResource(R.string.editor_tls_copy_path),
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = stringResource(R.string.editor_tls_delete),
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

private fun TlsFileRole.labelRes(): Int = when (this) {
    TlsFileRole.TrustedCa -> R.string.editor_tls_trusted_ca
    TlsFileRole.Certificate -> R.string.editor_tls_certificate
    TlsFileRole.PrivateKey -> R.string.editor_tls_private_key
}

private fun TlsFileRole.icon() = when (this) {
    TlsFileRole.TrustedCa -> Icons.Rounded.VerifiedUser
    TlsFileRole.Certificate -> Icons.Rounded.Description
    TlsFileRole.PrivateKey -> Icons.Rounded.Key
}
