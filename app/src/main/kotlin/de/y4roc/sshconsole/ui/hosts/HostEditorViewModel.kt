package de.y4roc.sshconsole.ui.hosts

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import de.y4roc.sshconsole.core.data.repository.HostRepository
import de.y4roc.sshconsole.core.data.repository.SshKeyRepository
import de.y4roc.sshconsole.core.model.AuthMethod
import de.y4roc.sshconsole.core.model.Host
import de.y4roc.sshconsole.core.model.SshKey
import de.y4roc.sshconsole.ui.navigation.Routes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HostEditorViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val hostRepository: HostRepository,
        keyRepository: SshKeyRepository,
    ) : ViewModel() {
        private val hostId: Long = savedStateHandle[Routes.ARG_HOST_ID] ?: 0L

        private val form = MutableStateFlow(HostForm())

        val uiState: StateFlow<HostEditorUiState> =
            combine(form, keyRepository.observeKeys()) { current, keys ->
                HostEditorUiState(
                    form = current,
                    keys = keys,
                    isNew = hostId == 0L,
                    canSave =
                        current.hostname.isNotBlank() &&
                            current.username.isNotBlank() &&
                            current.portError == null,
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), HostEditorUiState())

        private val _saved = MutableStateFlow(false)
        val saved: StateFlow<Boolean> = _saved.asStateFlow()

        init {
            if (hostId != 0L) {
                viewModelScope.launch {
                    hostRepository.getHost(hostId)?.let { host -> form.value = HostForm.from(host) }
                }
            }
        }

        fun update(transform: (HostForm) -> HostForm) {
            form.value = transform(form.value)
        }

        fun save() {
            val current = form.value
            if (current.hostname.isBlank() || current.username.isBlank()) return
            viewModelScope.launch {
                hostRepository.save(current.toHost(hostId))
                _saved.value = true
            }
        }

        private companion object {
            const val STOP_TIMEOUT_MS = 5_000L
        }
    }

/** The editor's fields as text, so a half-typed port does not have to be a valid number. */
data class HostForm(
    val label: String = "",
    val hostname: String = "",
    val port: String = Host.DEFAULT_SSH_PORT.toString(),
    val username: String = "",
    val authKeyId: Long? = null,
    val initialCommand: String = "",
) {
    val portError: String?
        get() = if (port.toIntOrNull()?.takeIf { it in 1..65535 } == null) "1–65535" else null

    fun toHost(id: Long) =
        Host(
            id = id,
            label = label.trim(),
            hostname = hostname.trim(),
            port = port.toIntOrNull() ?: Host.DEFAULT_SSH_PORT,
            username = username.trim(),
            auth = authKeyId?.let(AuthMethod::PublicKey) ?: AuthMethod.Password,
            initialCommand = initialCommand.trim().takeIf { it.isNotEmpty() },
        )

    companion object {
        fun from(host: Host) =
            HostForm(
                label = host.label,
                hostname = host.hostname,
                port = host.port.toString(),
                username = host.username,
                authKeyId = (host.auth as? AuthMethod.PublicKey)?.keyId,
                initialCommand = host.initialCommand.orEmpty(),
            )
    }
}

data class HostEditorUiState(
    val form: HostForm = HostForm(),
    val keys: List<SshKey> = emptyList(),
    val isNew: Boolean = true,
    val canSave: Boolean = false,
)
