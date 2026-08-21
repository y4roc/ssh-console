package de.y4roc.sshconsole.session

import com.termux.terminal.TerminalSession
import de.y4roc.sshconsole.core.model.Host
import de.y4roc.sshconsole.core.ssh.SshShellSession
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * One open tab: a terminal emulator, the connection behind it, and where that connection stands.
 *
 * The handle outlives every screen — it is owned by [SessionManager] and kept alive by the
 * foreground service — so switching away from the terminal, or rotating the device, does not
 * disturb the shell.
 */
class TerminalSessionHandle(
    val id: String,
    val host: Host,
    val terminal: TerminalSession,
) {
    private val _state = MutableStateFlow<SessionState>(SessionState.Connecting)
    val state: StateFlow<SessionState> = _state.asStateFlow()

    private val _title = MutableStateFlow(host.displayName)

    /** The title the remote shell set through an escape sequence, falling back to the host name. */
    val title: StateFlow<String> = _title.asStateFlow()

    /**
     * Set by the terminal view while it is on screen: the emulator only redraws when something
     * tells it to, and the session is what knows that new bytes arrived.
     */
    var onScreenUpdated: (() -> Unit)? = null

    internal var connectJob: Job? = null
    private var shell: SshShellSession? = null

    internal fun updateState(state: SessionState) {
        _state.value = state
    }

    internal fun updateTitle(title: String?) {
        _title.value = title?.takeIf { it.isNotBlank() } ?: host.displayName
    }

    internal fun attach(shell: SshShellSession) {
        this.shell = shell
        terminal.attachTransport(SshTerminalTransport(shell))
        _state.value = SessionState.Connected
    }

    /** Writes text as if the user had typed it — used by the extra-keys row and paste. */
    fun send(text: String) {
        terminal.write(text)
    }

    val isConnected: Boolean
        get() = _state.value is SessionState.Connected

    internal fun tearDown() {
        connectJob?.cancel()
        terminal.finishIfRunning()
        shell?.close()
        shell = null
    }
}
