package de.y4roc.sshconsole.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import de.y4roc.sshconsole.core.data.settings.AppSettings
import de.y4roc.sshconsole.core.data.settings.SettingsRepository
import de.y4roc.sshconsole.core.data.settings.ThemePreference
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel
    @Inject
    constructor(
        private val repository: SettingsRepository,
    ) : ViewModel() {
        val settings: StateFlow<AppSettings> =
            repository.settings
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), AppSettings())

        fun setTheme(theme: ThemePreference) = update { repository.setTheme(theme) }

        fun setFontSize(sizeSp: Int) = update { repository.setTerminalFontSize(sizeSp) }

        fun setKeepAlive(seconds: Int) = update { repository.setKeepAliveSeconds(seconds) }

        fun setBlockScreenshots(enabled: Boolean) = update { repository.setBlockScreenshots(enabled) }

        fun setDefaultUsername(username: String) = update { repository.setDefaultUsername(username) }

        private fun update(block: suspend () -> Unit) {
            viewModelScope.launch { block() }
        }

        private companion object {
            const val STOP_TIMEOUT_MS = 5_000L
        }
    }
