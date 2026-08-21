package de.y4roc.sshconsole.session

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.core.content.getSystemService
import com.termux.terminal.TerminalSession
import dagger.hilt.android.qualifiers.ApplicationContext
import de.y4roc.sshconsole.core.data.repository.HostRepository
import de.y4roc.sshconsole.core.data.repository.SshKeyRepository
import de.y4roc.sshconsole.core.data.settings.SettingsRepository
import de.y4roc.sshconsole.core.model.AuthMethod
import de.y4roc.sshconsole.core.model.Host
import de.y4roc.sshconsole.core.model.HostKeyConfirmer
import de.y4roc.sshconsole.core.ssh.HostKeyRejectedException
import de.y4roc.sshconsole.core.ssh.SshAuthenticationException
import de.y4roc.sshconsole.core.ssh.SshClient
import de.y4roc.sshconsole.core.ssh.SshCredentials
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Owns every open terminal session for the whole process.
 *
 * Sessions live here rather than in a view model so that leaving the terminal screen — or the app
 * — does not kill the shell; [SessionService] keeps the process alive while any session is open.
 */
@Singleton
class SessionManager
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val sshClient: SshClient,
        private val hostRepository: HostRepository,
        private val keyRepository: SshKeyRepository,
        private val settingsRepository: SettingsRepository,
    ) {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

        private val _sessions = MutableStateFlow<List<TerminalSessionHandle>>(emptyList())
        val sessions: StateFlow<List<TerminalSessionHandle>> = _sessions.asStateFlow()

        /** Called when the first session opens and when the last one closes, to run the service. */
        var onSessionCountChanged: ((Int) -> Unit)? = null

        fun session(id: String): TerminalSessionHandle? = _sessions.value.firstOrNull { it.id == id }

        /**
         * Opens a session for a saved host.
         *
         * Returns the new session id straight away; the connection is established in the background.
         */
        suspend fun open(hostId: Long): String? {
            val host = hostRepository.getHost(hostId) ?: return null
            return open(host)
        }

        /** Opens a session for a host that may not be saved, which is what quick-connect produces. */
        fun open(host: Host): String {
            val id = UUID.randomUUID().toString()
            val terminal = TerminalSession(TRANSCRIPT_ROWS, SessionClient(id))
            val handle = TerminalSessionHandle(id, host, terminal)

            _sessions.value = _sessions.value + handle
            onSessionCountChanged?.invoke(_sessions.value.size)

            handle.connectJob = scope.launch { connect(handle) }
            return id
        }

        fun close(id: String) {
            val handle = session(id) ?: return
            handle.tearDown()
            _sessions.value = _sessions.value - handle
            onSessionCountChanged?.invoke(_sessions.value.size)
        }

        fun closeAll() {
            _sessions.value.forEach { it.tearDown() }
            _sessions.value = emptyList()
            onSessionCountChanged?.invoke(0)
        }

        /** Reconnects a session that failed or was disconnected, reusing the same terminal history. */
        fun retry(id: String) {
            val handle = session(id) ?: return
            if (handle.isConnected) return
            handle.updateState(SessionState.Connecting)
            handle.connectJob = scope.launch { connect(handle) }
        }

        private suspend fun connect(handle: TerminalSessionHandle) {
            val settings = settingsRepository.settings.first()
            handle.terminal.emitLocalMessage("Connecting to ${handle.host.address}…\r\n")

            var attempt = 0
            while (attempt < MAX_AUTH_ATTEMPTS) {
                val credentials = resolveCredentials(handle, retry = attempt > 0)
                if (credentials == null) {
                    handle.updateState(SessionState.Failed("Cancelled"))
                    handle.terminal.emitLocalMessage("\r\n[Cancelled]\r\n")
                    return
                }

                try {
                    val shell =
                        sshClient.connect(
                            host = handle.host,
                            credentials = credentials,
                            confirmer = hostKeyConfirmer(handle),
                            columns = currentColumns(handle),
                            rows = currentRows(handle),
                            keepAliveSeconds = settings.keepAliveSeconds,
                        )
                    handle.attach(shell)
                    if (handle.host.id != 0L) {
                        hostRepository.markConnected(handle.host.id, System.currentTimeMillis())
                    }
                    return
                } catch (e: SshAuthenticationException) {
                    attempt++
                    if (attempt >= MAX_AUTH_ATTEMPTS) {
                        fail(handle, e.message ?: "Authentication failed")
                        return
                    }
                    handle.terminal.emitLocalMessage("Permission denied, please try again.\r\n")
                } catch (e: HostKeyRejectedException) {
                    fail(handle, "Host key not accepted")
                    return
                } catch (e: Exception) {
                    fail(handle, e.message ?: "Connection failed")
                    return
                } finally {
                    credentials.wipe()
                }
            }
        }

        private fun fail(
            handle: TerminalSessionHandle,
            message: String,
        ) {
            handle.updateState(SessionState.Failed(message))
            handle.terminal.emitLocalMessage("\r\n[$message]\r\n")
        }

        /**
         * Collects whatever secret the chosen authentication method needs, asking the user only when
         * there is something to ask: a key without a passphrase connects with no interaction at all.
         */
        private suspend fun resolveCredentials(
            handle: TerminalSessionHandle,
            retry: Boolean,
        ): SshCredentials? =
            when (val auth = handle.host.auth) {
                is AuthMethod.Password -> {
                    val answer = CompletableDeferred<CharArray?>()
                    handle.updateState(SessionState.NeedsPassword(answer, retry))
                    answer.await()?.let(SshCredentials::Password)
                }

                is AuthMethod.KeyboardInteractive -> {
                    val answer = CompletableDeferred<CharArray?>()
                    handle.updateState(SessionState.NeedsPassword(answer, retry))
                    answer.await()?.let { SshCredentials.KeyboardInteractive(listOf(it)) }
                }

                is AuthMethod.PublicKey -> {
                    val key = keyRepository.getKey(auth.keyId)
                    when {
                        key == null -> null
                        key.hasPassphrase -> {
                            val answer = CompletableDeferred<CharArray?>()
                            handle.updateState(SessionState.NeedsPassphrase(key.label, answer, retry))
                            answer.await()?.let { SshCredentials.PrivateKey(auth.keyId, it) }
                        }

                        else -> SshCredentials.PrivateKey(auth.keyId, passphrase = null)
                    }
                }
            }?.also { handle.updateState(SessionState.Connecting) }

        private fun hostKeyConfirmer(handle: TerminalSessionHandle) =
            HostKeyConfirmer { prompt ->
                val answer = CompletableDeferred<Boolean>()
                handle.updateState(SessionState.NeedsHostKeyDecision(prompt, answer))
                val accepted = answer.await()
                handle.updateState(SessionState.Connecting)
                accepted
            }

        private fun currentColumns(handle: TerminalSessionHandle): Int =
            handle.terminal.emulator?.mColumns ?: DEFAULT_COLUMNS

        private fun currentRows(handle: TerminalSessionHandle): Int = handle.terminal.emulator?.mRows ?: DEFAULT_ROWS

        private fun SshCredentials.wipe() {
            when (this) {
                is SshCredentials.Password -> password.fill(' ')
                is SshCredentials.PrivateKey -> passphrase?.fill(' ')
                is SshCredentials.KeyboardInteractive -> responses.forEach { it.fill(' ') }
            }
        }

        /** Bridges the vendored terminal's callbacks onto the handle and the system clipboard. */
        private inner class SessionClient(
            private val sessionId: String,
        ) : TerminalLogClient() {
            override fun onTextChanged(changedSession: TerminalSession?) {
                session(sessionId)?.onScreenUpdated?.invoke()
            }

            override fun onTitleChanged(changedSession: TerminalSession?) {
                session(sessionId)?.updateTitle(changedSession?.title)
            }

            override fun onSessionFinished(finishedSession: TerminalSession?) {
                val handle = session(sessionId) ?: return
                if (handle.state.value !is SessionState.Failed) {
                    handle.updateState(SessionState.Disconnected(null))
                }
            }

            override fun onCopyTextToClipboard(
                session: TerminalSession?,
                text: String?,
            ) {
                if (text.isNullOrEmpty()) return
                context
                    .getSystemService<ClipboardManager>()
                    ?.setPrimaryClip(ClipData.newPlainText("ssh-console", text))
            }

            override fun onPasteTextFromClipboard(session: TerminalSession?) {
                val clip = context.getSystemService<ClipboardManager>()?.primaryClip ?: return
                val text = clip.getItemAt(0)?.coerceToText(context)?.toString() ?: return
                session?.write(text)
            }

            override fun onBell(session: TerminalSession?) {
                val vibrator = context.getSystemService<Vibrator>() ?: return
                if (!vibrator.hasVibrator()) return
                vibrator.vibrate(VibrationEffect.createOneShot(BELL_VIBRATION_MS, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        }

        private companion object {
            const val TRANSCRIPT_ROWS = 5_000
            const val DEFAULT_COLUMNS = 80
            const val DEFAULT_ROWS = 24
            const val MAX_AUTH_ATTEMPTS = 3
            const val BELL_VIBRATION_MS = 50L
        }
    }
