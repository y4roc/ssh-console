package de.y4roc.sshconsole.ui.terminal

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import de.y4roc.sshconsole.core.data.settings.SettingsRepository
import de.y4roc.sshconsole.session.SessionManager
import de.y4roc.sshconsole.session.SessionState
import de.y4roc.sshconsole.session.TerminalSessionHandle
import de.y4roc.sshconsole.ui.navigation.Routes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class TerminalViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val sessionManager: SessionManager,
        private val settingsRepository: SettingsRepository,
    ) : ViewModel() {
        private val sessionId: String = checkNotNull(savedStateHandle[Routes.ARG_SESSION_ID])

        val handle: TerminalSessionHandle? = sessionManager.session(sessionId)

        val state: StateFlow<SessionState> =
            handle?.state
                ?: MutableStateFlow(SessionState.Disconnected(null))

        val title: StateFlow<String> = handle?.title ?: MutableStateFlow("")

        val fontSizeSp: StateFlow<Int> =
            settingsRepository.settings
                .map { it.terminalFontSizeSp }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), DEFAULT_FONT_SIZE)

        fun answerPassword(password: CharArray?) {
            (state.value as? SessionState.NeedsPassword)?.answer?.complete(password)
        }

        fun answerPassphrase(passphrase: CharArray?) {
            (state.value as? SessionState.NeedsPassphrase)?.answer?.complete(passphrase)
        }

        fun answerHostKey(accepted: Boolean) {
            (state.value as? SessionState.NeedsHostKeyDecision)?.answer?.complete(accepted)
        }

        fun retry() = sessionManager.retry(sessionId)

        fun disconnect() = sessionManager.close(sessionId)

        /** Pinch-to-zoom: persisted so the size the user settled on survives the session. */
        fun setFontSize(sizeSp: Int) {
            viewModelScope.launch { settingsRepository.setTerminalFontSize(sizeSp) }
        }

        private companion object {
            const val STOP_TIMEOUT_MS = 5_000L
            const val DEFAULT_FONT_SIZE = 13
        }
    }
