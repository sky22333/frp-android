package com.sky22333.frpandroid.ui.screen

import com.sky22333.frpandroid.R
import android.content.ClipData
import android.content.ClipboardManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sky22333.frpandroid.data.TlsFileInfo
import com.sky22333.frpandroid.data.TlsFileRole
import com.sky22333.frpandroid.ui.CouiPage
import com.sky22333.frpandroid.ui.isWideWindow
import io.github.suqi8.coui.kmp.basic.BasicComponent
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.DropdownEntry
import io.github.suqi8.coui.kmp.basic.DropdownItem
import io.github.suqi8.coui.kmp.basic.EmptyState
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.IconButton
import io.github.suqi8.coui.kmp.basic.InputView
import io.github.suqi8.coui.kmp.basic.SnackbarHostState
import io.github.suqi8.coui.kmp.basic.TextField
import io.github.suqi8.coui.kmp.basic.ToolbarTextButton
import io.github.suqi8.coui.kmp.basic.TextFieldMode
import io.github.suqi8.coui.kmp.basic.TopTips
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Add
import io.github.suqi8.coui.kmp.icon.extended.Copy
import io.github.suqi8.coui.kmp.icon.extended.Delete
import io.github.suqi8.coui.kmp.icon.extended.File
import io.github.suqi8.coui.kmp.icon.extended.Info
import io.github.suqi8.coui.kmp.icon.extended.Lock
import io.github.suqi8.coui.kmp.icon.extended.More
import io.github.suqi8.coui.kmp.layout.DialogButtonBar
import io.github.suqi8.coui.kmp.layout.DialogButtonBarAction
import io.github.suqi8.coui.kmp.menu.OverlayIconDropdownMenu
import io.github.suqi8.coui.kmp.overlay.OverlayDialog
import io.github.suqi8.coui.kmp.preference.PreferenceCategory
import io.github.suqi8.coui.kmp.preference.PreferenceCategoryDefaults
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlinx.coroutines.launch
import androidx.compose.ui.res.stringResource

@Composable
fun EditorScreen(
    profileId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val viewModel: EditorViewModel = viewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var pendingRole by remember { mutableStateOf<TlsFileRole?>(null) }
    var deleteRole by remember { mutableStateOf<TlsFileRole?>(null) }
    var tlsDialogOpen by remember { mutableStateOf(false) }
    val pathCopiedMessage = stringResource(R.string.editor_tls_path_copied)
    val tlsImportedMessage = stringResource(R.string.editor_tls_imported)
    val tlsOpenFailedMessage = stringResource(R.string.editor_tls_open_failed)
    val tlsDeletedMessage = stringResource(R.string.editor_tls_deleted)
    val tlsDeleteFailedMessage = stringResource(R.string.editor_tls_delete_failed)

    LaunchedEffect(profileId) { viewModel.load(profileId) }
    LaunchedEffect(state.saved) {
        if (state.saved) {
            viewModel.consumeSaved()
            onBack()
        }
    }
    LaunchedEffect(state.feedback) {
        val message = when (state.feedback) {
            EditorFeedback.TlsImported -> tlsImportedMessage
            EditorFeedback.TlsOpenFailed -> tlsOpenFailedMessage
            EditorFeedback.TlsDeleted -> tlsDeletedMessage
            EditorFeedback.TlsDeleteFailed -> tlsDeleteFailedMessage
            else -> null
        }
        if (message != null) {
            viewModel.consumeFeedback()
            snackbarHostState.showSnackbar(message)
        }
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val role = pendingRole
        pendingRole = null
        if (uri == null || role == null) return@rememberLauncherForActivityResult
        val input = runCatching { context.contentResolver.openInputStream(uri) }.getOrNull()
        if (input == null) {
            viewModel.reportTlsOpenFailed()
        } else {
            viewModel.importTls(role, input)
        }
    }

    fun copyPath(file: TlsFileInfo) {
        context.getSystemService(ClipboardManager::class.java)
            .setPrimaryClip(ClipData.newPlainText(file.name, file.path))
        scope.launch { snackbarHostState.showSnackbar(pathCopiedMessage) }
    }

    val feedbackText = when (val feedback = state.feedback) {
        EditorFeedback.Valid -> stringResource(R.string.editor_valid)
        EditorFeedback.NameRequired -> stringResource(R.string.editor_name_required)
        is EditorFeedback.Error -> feedback.message
        else -> null
    }

    CouiPage(
        title = stringResource(
            if (state.profile == null) R.string.editor_new_title else R.string.editor_edit_title,
        ),
        modifier = modifier,
        onBack = onBack,
        wide = isWideWindow(),
        snackbarHostState = snackbarHostState,
        actions = {
            if (state.profile != null) {
                val colors = COUITheme.colorScheme
                IconButton(onClick = { tlsDialogOpen = true }) {
                    Icon(
                        imageVector = COUIIcons.Lock,
                        contentDescription = stringResource(R.string.editor_tls_files),
                        tint = if (state.tlsFiles.isEmpty()) colors.labelSecondary else colors.primary,
                        modifier = Modifier.size(24.dp),
                    )
                }
                ToolbarTextButton(
                    text = stringResource(
                        if (state.active) R.string.editor_save_restart else R.string.editor_save,
                    ),
                    onClick = { viewModel.save(restart = state.active) },
                    enabled = !state.busy,
                )
                if (state.active) {
                    val saveOnlyLabel = stringResource(R.string.editor_save_only)
                    OverlayIconDropdownMenu(
                        enabled = !state.busy,
                        entry = DropdownEntry(
                            items = listOf(
                                DropdownItem(
                                    text = saveOnlyLabel,
                                    onClick = { viewModel.save(restart = false) },
                                ),
                            ),
                        ),
                    ) {
                        Icon(
                            imageVector = COUIIcons.More,
                            contentDescription = stringResource(R.string.action_more),
                            tint = colors.labelPrimary,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
        },
        overlays = {
            if (tlsDialogOpen && state.profile != null) {
                OverlayDialog(
                    show = true,
                    title = stringResource(R.string.editor_tls_files),
                    onDismissRequest = { tlsDialogOpen = false },
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                            for (role in TlsFileRole.entries) {
                                val file = state.tlsFiles.firstOrNull { it.role == role }
                                TlsRoleRow(
                                    role = role,
                                    file = file,
                                    onImport = {
                                        tlsDialogOpen = false
                                        pendingRole = role
                                        filePicker.launch(arrayOf("*/*"))
                                    },
                                    onCopyPath = { file?.let(::copyPath) },
                                    onDelete = {
                                        tlsDialogOpen = false
                                        if (role == TlsFileRole.PrivateKey) deleteRole = role else viewModel.deleteTls(role)
                                    },
                                )
                            }
                        }
                        DialogButtonBar(
                            negative = DialogButtonBarAction(
                                text = stringResource(R.string.action_close),
                                onClick = { tlsDialogOpen = false },
                            ),
                            positive = null,
                        )
                    }
                }
            }
            deleteRole?.let { role ->
                OverlayDialog(
                    show = true,
                    title = stringResource(R.string.editor_tls_delete_private_key),
                    summary = stringResource(R.string.editor_tls_delete_private_key_message),
                    onDismissRequest = { deleteRole = null },
                ) {
                    DialogButtonBar(
                        negative = DialogButtonBarAction(
                            text = stringResource(R.string.action_cancel),
                            onClick = { deleteRole = null },
                        ),
                        positive = null,
                        neutral = DialogButtonBarAction(
                            text = stringResource(R.string.editor_tls_delete),
                            onClick = {
                                deleteRole = null
                                viewModel.deleteTls(role)
                            },
                        ),
                    )
                }
            }
        },
    ) {
        if (state.profile == null) {
            item(key = "missing") {
                EmptyState(
                    title = stringResource(R.string.editor_missing),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(vertical = 32.dp),
                )
            }
        } else {
            item(key = "name") {
                InputView(
                    value = state.name,
                    onValueChange = viewModel::setName,
                    title = stringResource(R.string.editor_name),
                    label = stringResource(R.string.editor_name_hint),
                    showClearButton = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 16.dp),
                )
            }
            item(key = "toml") {
                PreferenceCategory(
                    title = stringResource(R.string.editor_toml),
                    endWidget = {
                        PreferenceCategoryDefaults.TextButton(
                            text = stringResource(R.string.editor_validate),
                            onClick = viewModel::validate,
                        )
                    },
                )
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 16.dp),
                    insideMargin = PaddingValues(16.dp),
                ) {
                    TextField(
                        value = state.toml,
                        onValueChange = viewModel::setToml,
                        modifier = Modifier.fillMaxWidth(),
                        backgroundMode = TextFieldMode.None,
                        label = stringResource(R.string.editor_toml_hint),
                        singleLine = false,
                        minLines = 12,
                        textStyle = COUITheme.textStyles.bodyM.copy(fontFamily = FontFamily.Monospace),
                    )
                }
            }
            if (feedbackText != null) {
                item(key = "feedback") {
                    TopTips(
                        text = feedbackText,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun TlsRoleRow(
    role: TlsFileRole,
    file: TlsFileInfo?,
    onImport: () -> Unit,
    onCopyPath: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = COUITheme.colorScheme
    BasicComponent(
        modifier = modifier,
        title = stringResource(role.labelRes()),
        summary = file?.name ?: stringResource(R.string.editor_tls_not_imported),
        startAction = {
            Icon(
                imageVector = role.icon(),
                contentDescription = null,
                tint = if (file == null) colors.labelSecondary else colors.primary,
                modifier = Modifier.size(24.dp),
            )
        },
        endActions = {
            if (file == null) {
                IconButton(onClick = onImport) {
                    Icon(
                        imageVector = COUIIcons.Add,
                        contentDescription = stringResource(R.string.editor_tls_import),
                        tint = colors.primary,
                        modifier = Modifier.size(24.dp),
                    )
                }
            } else {
                IconButton(onClick = onCopyPath) {
                    Icon(
                        imageVector = COUIIcons.Copy,
                        contentDescription = stringResource(R.string.editor_tls_copy_path),
                        tint = colors.labelSecondary,
                        modifier = Modifier.size(24.dp),
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = COUIIcons.Delete,
                        contentDescription = stringResource(R.string.editor_tls_delete),
                        tint = colors.error,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        },
        insideMargin = PaddingValues(vertical = 10.dp),
        onClick = onImport,
    )
}

private fun TlsFileRole.labelRes() = when (this) {
    TlsFileRole.TrustedCa -> R.string.editor_tls_trusted_ca
    TlsFileRole.Certificate -> R.string.editor_tls_certificate
    TlsFileRole.PrivateKey -> R.string.editor_tls_private_key
}

private fun TlsFileRole.icon() = when (this) {
    TlsFileRole.TrustedCa -> COUIIcons.Info
    TlsFileRole.Certificate -> COUIIcons.File
    TlsFileRole.PrivateKey -> COUIIcons.Lock
}
