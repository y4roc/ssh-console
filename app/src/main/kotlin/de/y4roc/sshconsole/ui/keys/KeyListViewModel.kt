package de.y4roc.sshconsole.ui.keys

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import de.y4roc.sshconsole.R
import de.y4roc.sshconsole.core.data.repository.DuplicateKeyException
import de.y4roc.sshconsole.core.data.repository.SshKeyRepository
import de.y4roc.sshconsole.core.model.SshKey
import de.y4roc.sshconsole.core.ssh.PassphraseRequiredException
import de.y4roc.sshconsole.core.ssh.SshKeyGenerator
import de.y4roc.sshconsole.core.ssh.SshKeyParser
import de.y4roc.sshconsole.core.ssh.SupportedGeneratedType
import de.y4roc.sshconsole.core.ssh.UnsupportedKeyException
import de.y4roc.sshconsole.core.ssh.WrongPassphraseException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class KeyListViewModel
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val repository: SshKeyRepository,
        private val parser: SshKeyParser,
        private val generator: SshKeyGenerator,
    ) : ViewModel() {
        val keys: StateFlow<List<SshKey>> =
            repository
                .observeKeys()
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

        val biometricsAvailable: Boolean get() = repository.canUseBiometrics()

        private val _importState = MutableStateFlow<KeyImportState>(KeyImportState.Idle)
        val importState: StateFlow<KeyImportState> = _importState.asStateFlow()

        private val _message = MutableStateFlow<String?>(null)
        val message: StateFlow<String?> = _message.asStateFlow()

        /** Reads a key file the user picked with the system file picker. */
        fun startImportFromFile(uri: Uri) {
            viewModelScope.launch {
                val content =
                    withContext(Dispatchers.IO) {
                        runCatching {
                            context.contentResolver
                                .openInputStream(uri)
                                ?.bufferedReader()
                                ?.readText()
                        }.getOrNull()
                    }
                if (content.isNullOrBlank()) {
                    _message.value = context.getString(R.string.keys_import_unreadable)
                    return@launch
                }
                beginImport(content, suggestedLabel = displayNameOf(uri))
            }
        }

        /** Starts an import from text the user pasted. */
        fun startImportFromText(text: String) {
            beginImport(text, suggestedLabel = "")
        }

        fun cancelImport() {
            _importState.value = KeyImportState.Idle
        }

        fun dismissMessage() {
            _message.value = null
        }

        private fun beginImport(
            privateKeyText: String,
            suggestedLabel: String,
        ) {
            viewModelScope.launch {
                val needsPassphrase =
                    withContext(Dispatchers.Default) {
                        runCatching { parser.requiresPassphrase(privateKeyText) }
                    }
                needsPassphrase.fold(
                    onSuccess = { encrypted ->
                        _importState.value =
                            KeyImportState.Collecting(
                                privateKeyText = privateKeyText,
                                label = suggestedLabel.ifBlank { DEFAULT_LABEL },
                                needsPassphrase = encrypted,
                            )
                    },
                    onFailure = { error -> _message.value = error.userMessage() },
                )
            }
        }

        /** Parses, seals and stores the key currently being imported. */
        fun completeImport(
            label: String,
            passphrase: CharArray?,
            requireBiometric: Boolean,
        ) {
            val current = _importState.value as? KeyImportState.Collecting ?: return
            _importState.value = current.copy(working = true, error = null)

            viewModelScope.launch {
                try {
                    val parsed =
                        withContext(Dispatchers.Default) {
                            parser.parse(current.privateKeyText, passphrase)
                        }
                    repository.store(
                        label = label.ifBlank { DEFAULT_LABEL },
                        type = parsed.type,
                        publicKeyOpenSsh = "${parsed.publicKeyOpenSsh} $label".trim(),
                        fingerprintSha256 = parsed.fingerprintSha256,
                        privateKeyBytes = current.privateKeyText.toByteArray(),
                        hasPassphrase = parsed.isEncrypted,
                        requireBiometricUnlock = requireBiometric,
                        now = System.currentTimeMillis(),
                    )
                    _importState.value = KeyImportState.Idle
                    _message.value = context.getString(R.string.keys_import_done)
                } catch (e: Exception) {
                    _importState.value = current.copy(working = false, error = e.userMessage())
                } finally {
                    passphrase?.fill(' ')
                }
            }
        }

        fun generate(
            type: SupportedGeneratedType,
            label: String,
            requireBiometric: Boolean,
        ) {
            viewModelScope.launch {
                try {
                    val generated = withContext(Dispatchers.Default) { generator.generate(type, label) }
                    repository.store(
                        label = label.ifBlank { DEFAULT_LABEL },
                        type = generated.type,
                        publicKeyOpenSsh = generated.publicKeyOpenSsh,
                        fingerprintSha256 = generated.fingerprintSha256,
                        privateKeyBytes = generated.privateKeyOpenSsh.toByteArray(),
                        hasPassphrase = false,
                        requireBiometricUnlock = requireBiometric,
                        now = System.currentTimeMillis(),
                    )
                    _message.value = context.getString(R.string.keys_generate_done)
                } catch (e: Exception) {
                    _message.value = e.userMessage()
                }
            }
        }

        fun delete(id: Long) {
            viewModelScope.launch { repository.delete(id) }
        }

        private fun displayNameOf(uri: Uri): String =
            context.contentResolver
                .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0).orEmpty() else ""
                }.orEmpty()

        private fun Throwable.userMessage(): String =
            when (this) {
                is PassphraseRequiredException -> context.getString(R.string.keys_error_passphrase_required)
                is WrongPassphraseException -> context.getString(R.string.keys_error_wrong_passphrase)
                is UnsupportedKeyException -> context.getString(R.string.keys_error_unsupported)
                is DuplicateKeyException -> context.getString(R.string.keys_error_duplicate, existingLabel)
                else -> message ?: context.getString(R.string.keys_error_generic)
            }

        private companion object {
            const val STOP_TIMEOUT_MS = 5_000L
            const val DEFAULT_LABEL = "SSH key"
        }
    }

/** Where an in-progress import stands. */
sealed interface KeyImportState {
    data object Idle : KeyImportState

    /**
     * The file has been read and is waiting on a label, a passphrase if it is encrypted, and the
     * biometric choice.
     */
    data class Collecting(
        val privateKeyText: String,
        val label: String,
        val needsPassphrase: Boolean,
        val working: Boolean = false,
        val error: String? = null,
    ) : KeyImportState
}
