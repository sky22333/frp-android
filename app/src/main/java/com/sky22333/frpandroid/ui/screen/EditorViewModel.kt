package com.sky22333.frpandroid.ui.screen

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sky22333.frpandroid.data.AppGraph
import com.sky22333.frpandroid.data.TlsFileInfo
import com.sky22333.frpandroid.data.TlsFileRole
import com.sky22333.frpandroid.frp.FrpProfile
import com.sky22333.frpandroid.frp.FrpResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.InputStream

sealed interface EditorFeedback {
    data object Valid : EditorFeedback
    data object NameRequired : EditorFeedback
    data class Error(val message: String) : EditorFeedback
    data object TlsImported : EditorFeedback
    data object TlsOpenFailed : EditorFeedback
    data object TlsDeleted : EditorFeedback
    data object TlsDeleteFailed : EditorFeedback
}

data class EditorUiState(
    val profile: FrpProfile? = null,
    val name: String = "",
    val toml: String = "",
    val feedback: EditorFeedback? = null,
    val busy: Boolean = false,
    val tlsFiles: List<TlsFileInfo> = emptyList(),
    val saved: Boolean = false,
    val active: Boolean = false,
)

class EditorViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = AppGraph.repository(application)
    private val mutableState = MutableStateFlow(EditorUiState())
    val state: StateFlow<EditorUiState> = mutableState
    private var loadedId: String? = null

    fun load(profileId: String) {
        if (loadedId == profileId) return
        loadedId = profileId
        viewModelScope.launch {
            val (profile, tlsFiles, active) = withContext(Dispatchers.IO) {
                val profile = repository.getProfile(profileId)
                Triple(
                    profile,
                    profile?.let { repository.getTlsFiles(it.id) }.orEmpty(),
                    repository.isProfileActive(profileId),
                )
            }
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
                feedback = if (result.isSuccess) EditorFeedback.Valid else EditorFeedback.Error(result.message),
            )
        }
    }

    fun save(restart: Boolean) {
        val current = mutableState.value
        val profile = current.profile ?: return
        if (current.name.isBlank()) {
            mutableState.update { it.copy(feedback = EditorFeedback.NameRequired) }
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
                    feedback = if (result.isSuccess) null else EditorFeedback.Error(result.message),
                    saved = result.isSuccess,
                )
            }
        }
    }

    fun consumeSaved() = mutableState.update { it.copy(saved = false) }

    fun consumeFeedback() = mutableState.update { it.copy(feedback = null) }

    fun reportTlsOpenFailed() = mutableState.update { it.copy(feedback = EditorFeedback.TlsOpenFailed) }

    fun importTls(role: TlsFileRole, input: InputStream) {
        val profile = mutableState.value.profile ?: return
        viewModelScope.launch {
            val (imported, tlsFiles) = withContext(Dispatchers.IO) {
                val imported = runCatching { repository.importTlsFile(profile.id, role, input) }.isSuccess
                imported to repository.getTlsFiles(profile.id)
            }
            mutableState.update {
                it.copy(
                    feedback = if (imported) EditorFeedback.TlsImported else EditorFeedback.TlsOpenFailed,
                    tlsFiles = tlsFiles,
                )
            }
        }
    }

    fun deleteTls(role: TlsFileRole) {
        val profile = mutableState.value.profile ?: return
        viewModelScope.launch {
            val (deleted, tlsFiles) = withContext(Dispatchers.IO) {
                repository.deleteTlsFile(profile.id, role) to repository.getTlsFiles(profile.id)
            }
            mutableState.update {
                it.copy(
                    feedback = if (deleted) EditorFeedback.TlsDeleted else EditorFeedback.TlsDeleteFailed,
                    tlsFiles = tlsFiles,
                )
            }
        }
    }
}
