@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.sky22333.frpandroid.ui.screen

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
            .imePadding(),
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
                onImportRole = { role ->
                    pendingRole = role
                    filePicker.launch(arrayOf("*/*"))
                },
                onCopyPath = { file ->
                    context.getSystemService(ClipboardManager::class.java)
                        .setPrimaryClip(ClipData.newPlainText(file.name, file.path))
                    Toast.makeText(context, R.string.editor_tls_path_copied, Toast.LENGTH_SHORT).show()
                },
                onDelete = { role ->
                    if (role == TlsFileRole.PrivateKey) deleteRole = role else viewModel.deleteTls(role)
                },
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
    onImportRole: (TlsFileRole) -> Unit,
    onCopyPath: (TlsFileInfo) -> Unit,
    onDelete: (TlsFileRole) -> Unit,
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

        SectionHeader(text = stringResource(R.string.editor_tls_files))

        TlsCard(
            files = state.tlsFiles,
            onImportRole = onImportRole,
            onCopyPath = onCopyPath,
            onDelete = onDelete,
        )

        // 底部操作条已固定，这里只留呼吸空间。
        Spacer(Modifier.height(Spacing.SectionGap))
    }
}

/** 应用栏主操作：动作名本身是信息，两个图标无法互相区分，所以用文字；运行中时"仅保存"降为溢出项。 */
@Composable
private fun SaveActions(
    active: Boolean,
    busy: Boolean,
    onSave: () -> Unit,
    onSaveAndRestart: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }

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

@Composable
private fun TlsCard(
    files: List<TlsFileInfo>,
    onImportRole: (TlsFileRole) -> Unit,
    onCopyPath: (TlsFileInfo) -> Unit,
    onDelete: (TlsFileRole) -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(modifier = Modifier.padding(Spacing.CardPadding)) {
            if (files.isEmpty()) {
                Text(
                    text = stringResource(R.string.editor_tls_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                files.forEachIndexed { index, file ->
                    TlsRow(file = file, onCopy = { onCopyPath(file) }, onDelete = { onDelete(file.role) })
                    if (index != files.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = Spacing.CardGap),
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                    }
                }
            }

            AnchorMenu(
                expanded = menuOpen,
                onDismiss = { menuOpen = false },
                modifier = Modifier.padding(top = Spacing.CardGap),
                trigger = {
                    OutlinedButton(onClick = { menuOpen = true }) {
                        Icon(
                            imageVector = Icons.Rounded.FileOpen,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.editor_tls_import),
                            modifier = Modifier.padding(start = Spacing.CardGap),
                        )
                    }
                },
            ) {
                // 角色选择放进菜单，贴着按钮弹出。
                for (role in TlsFileRole.entries) {
                    DropdownMenuItem(
                        onClick = {
                            menuOpen = false
                            onImportRole(role)
                        },
                        text = { Text(stringResource(role.labelRes())) },
                        leadingIcon = { Icon(role.icon(), contentDescription = null) },
                    )
                }
            }
        }
    }
}

@Composable
private fun TlsRow(
    file: TlsFileInfo,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.CardGap),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = stringResource(file.role.labelRes()), style = MaterialTheme.typography.titleSmallEmphasized)
            Text(
                text = file.name,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onCopy) {
            Icon(Icons.Rounded.ContentCopy, contentDescription = stringResource(R.string.editor_tls_copy_path))
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.editor_tls_delete))
        }
    }
}

private fun TlsFileRole.labelRes(): Int = when (this) {
    TlsFileRole.TrustedCa -> R.string.editor_tls_trusted_ca
    TlsFileRole.Certificate -> R.string.editor_tls_certificate
    TlsFileRole.PrivateKey -> R.string.editor_tls_private_key
}

private fun TlsFileRole.icon() = when (this) {
    TlsFileRole.TrustedCa -> Icons.Rounded.Check
    TlsFileRole.Certificate -> Icons.Rounded.ContentCopy
    TlsFileRole.PrivateKey -> Icons.Rounded.Close
}
