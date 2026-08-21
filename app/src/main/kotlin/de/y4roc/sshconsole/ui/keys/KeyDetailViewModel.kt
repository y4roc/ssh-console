package de.y4roc.sshconsole.ui.keys

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import de.y4roc.sshconsole.core.data.repository.HostRepository
import de.y4roc.sshconsole.core.data.repository.SshKeyRepository
import de.y4roc.sshconsole.core.model.SshKey
import de.y4roc.sshconsole.ui.navigation.Routes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class KeyDetailViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val keyRepository: SshKeyRepository,
        private val hostRepository: HostRepository,
    ) : ViewModel() {
        private val keyId: Long = savedStateHandle[Routes.ARG_KEY_ID] ?: 0L

        private val _state = MutableStateFlow(KeyDetailUiState())
        val state: StateFlow<KeyDetailUiState> = _state.asStateFlow()

        init {
            viewModelScope.launch {
                _state.value =
                    KeyDetailUiState(
                        key = keyRepository.getKey(keyId),
                        hostsUsingKey = hostRepository.countHostsUsingKey(keyId),
                        loading = false,
                    )
            }
        }

        fun rename(label: String) {
            viewModelScope.launch {
                keyRepository.rename(keyId, label)
                _state.value = _state.value.copy(key = _state.value.key?.copy(label = label))
            }
        }

        fun delete(onDeleted: () -> Unit) {
            viewModelScope.launch {
                keyRepository.delete(keyId)
                onDeleted()
            }
        }
    }

data class KeyDetailUiState(
    val key: SshKey? = null,
    /** Shown before deleting: those hosts fall back to password authentication. */
    val hostsUsingKey: Int = 0,
    val loading: Boolean = true,
)
