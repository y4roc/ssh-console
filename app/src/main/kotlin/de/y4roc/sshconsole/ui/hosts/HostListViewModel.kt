package de.y4roc.sshconsole.ui.hosts

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import de.y4roc.sshconsole.core.data.repository.HostRepository
import de.y4roc.sshconsole.core.data.settings.SettingsRepository
import de.y4roc.sshconsole.core.model.Host
import de.y4roc.sshconsole.core.model.QuickConnect
import de.y4roc.sshconsole.session.SessionManager
import de.y4roc.sshconsole.session.SessionService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HostListViewModel
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val hostRepository: HostRepository,
        private val settingsRepository: SettingsRepository,
        private val sessionManager: SessionManager,
    ) : ViewModel() {
        private val query = MutableStateFlow("")

        val uiState =
            combine(
                hostRepository.observeHosts(),
                query,
                sessionManager.sessions,
                settingsRepository.settings,
            ) { hosts, search, sessions, settings ->
                HostListUiState(
                    hosts = hosts.filter { it.matches(search) },
                    query = search,
                    quickConnectTarget =
                        QuickConnect
                            .parse(search, settings.defaultUsername)
                            .takeIf { search.isNotBlank() && hosts.none { host -> host.matches(search) } },
                    openSessions = sessions.map { OpenSession(it.id, it.host.displayName) },
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), HostListUiState())

        fun onQueryChange(value: String) {
            query.value = value
        }

        /** Opens a session for a saved host and returns its id, or `null` if the host vanished. */
        suspend fun connect(hostId: Long): String? = sessionManager.open(hostId)?.also { startService() }

        /** Opens a session for an address typed into the quick-connect field. */
        fun connect(host: Host): String = sessionManager.open(host).also { startService() }

        fun setFavorite(
            hostId: Long,
            favorite: Boolean,
        ) {
            viewModelScope.launch { hostRepository.setFavorite(hostId, favorite) }
        }

        fun delete(hostId: Long) {
            viewModelScope.launch { hostRepository.delete(hostId) }
        }

        private fun startService() = SessionService.start(context)

        private fun Host.matches(search: String): Boolean {
            if (search.isBlank()) return true
            return label.contains(search, ignoreCase = true) ||
                hostname.contains(search, ignoreCase = true) ||
                username.contains(search, ignoreCase = true)
        }

        private companion object {
            const val STOP_TIMEOUT_MS = 5_000L
        }
    }

data class HostListUiState(
    val hosts: List<Host> = emptyList(),
    val query: String = "",
    /** Set when what the user typed looks like an address rather than a filter. */
    val quickConnectTarget: Host? = null,
    val openSessions: List<OpenSession> = emptyList(),
)

data class OpenSession(
    val id: String,
    val title: String,
)
