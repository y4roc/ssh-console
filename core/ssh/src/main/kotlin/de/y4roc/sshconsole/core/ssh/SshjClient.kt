package de.y4roc.sshconsole.core.ssh

import de.y4roc.sshconsole.core.model.Host
import de.y4roc.sshconsole.core.model.HostKeyConfirmer
import de.y4roc.sshconsole.core.model.HostKeyStore
import de.y4roc.sshconsole.core.model.PrivateKeyStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.schmizz.sshj.DefaultConfig
import net.schmizz.sshj.SSHClient
import net.schmizz.sshj.connection.channel.direct.Session
import net.schmizz.sshj.transport.TransportException
import net.schmizz.sshj.transport.verification.HostKeyVerifier
import net.schmizz.sshj.userauth.UserAuthException
import net.schmizz.sshj.userauth.keyprovider.KeyPairWrapper
import net.schmizz.sshj.userauth.method.AuthKeyboardInteractive
import net.schmizz.sshj.userauth.method.PasswordResponseProvider
import net.schmizz.sshj.userauth.password.PasswordUtils
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/** [SshClient] on top of sshj. */
@Singleton
class SshjClient
    @Inject
    constructor(
        private val hostKeyStore: HostKeyStore,
        private val privateKeyStore: PrivateKeyStore,
        private val keyParser: SshKeyParser,
    ) : SshClient {
        override suspend fun connect(
            host: Host,
            credentials: SshCredentials,
            confirmer: HostKeyConfirmer,
            columns: Int,
            rows: Int,
            keepAliveSeconds: Int,
        ): SshShellSession =
            withContext(Dispatchers.IO) {
                SshSecurity.install()

                val ssh = SSHClient(DefaultConfig())
                try {
                    ssh.connectTimeout = CONNECT_TIMEOUT_MS
                    ssh.timeout = SOCKET_TIMEOUT_MS
                    ssh.addHostKeyVerifier(TofuHostKeyVerifier(hostKeyStore, confirmer) as HostKeyVerifier)
                    ssh.connect(host.hostname, host.port)

                    if (keepAliveSeconds > 0) {
                        ssh.connection.keepAlive.keepAliveInterval = keepAliveSeconds
                    }

                    authenticate(ssh, host, credentials)
                    startShell(ssh, host, columns, rows)
                } catch (e: Throwable) {
                    runCatching { ssh.disconnect() }
                    throw e.asDomainException(host)
                }
            }

        private suspend fun authenticate(
            ssh: SSHClient,
            host: Host,
            credentials: SshCredentials,
        ) {
            when (credentials) {
                is SshCredentials.Password ->
                    ssh.authPassword(host.username, PasswordUtils.createOneOff(credentials.password))

                is SshCredentials.KeyboardInteractive ->
                    ssh.auth(
                        host.username,
                        AuthKeyboardInteractive(
                            PasswordResponseProvider(
                                PasswordUtils.createOneOff(credentials.responses.firstOrNull() ?: CharArray(0)),
                            ),
                        ),
                    )

                is SshCredentials.PrivateKey ->
                    privateKeyStore.withPrivateKey(
                        keyId = credentials.keyId,
                        reason = "Connect to ${host.displayName}",
                    ) { privateKeyBytes ->
                        val parsed = keyParser.parse(privateKeyBytes.decodeToString(), credentials.passphrase)
                        ssh.authPublickey(host.username, KeyPairWrapper(parsed.keyPair))
                    }
            }
        }

        private fun startShell(
            ssh: SSHClient,
            host: Host,
            columns: Int,
            rows: Int,
        ): SshShellSession {
            val session = ssh.startSession()
            session.allocatePTY(TERM, columns, rows, 0, 0, emptyMap())
            val shell = session.startShell()

            host.initialCommand?.takeIf { it.isNotBlank() }?.let { command ->
                shell.outputStream.write("$command\n".toByteArray())
                shell.outputStream.flush()
            }

            return SshjShellSession(ssh, session, shell)
        }

        private fun Throwable.asDomainException(host: Host): Throwable =
            when (this) {
                is HostKeyRejectedException, is SshAuthenticationException, is SshConnectionException -> this
                is UserAuthException ->
                    SshAuthenticationException(
                        "${host.username}@${host.hostname} was rejected: ${message ?: "authentication failed"}",
                        this,
                    )

                is TransportException, is IOException ->
                    SshConnectionException(
                        message ?: "Could not reach ${host.hostname}:${host.port}",
                        this,
                    )

                else -> SshConnectionException(message ?: "Connection failed", this)
            }

        private companion object {
            const val TERM = "xterm-256color"
            const val CONNECT_TIMEOUT_MS = 15_000
            const val SOCKET_TIMEOUT_MS = 0 // No read timeout: an idle shell is normal.
        }
    }

private class SshjShellSession(
    private val ssh: SSHClient,
    private val session: Session,
    private val shell: Session.Shell,
) : SshShellSession {
    private val closed = AtomicBoolean(false)

    override val inputStream: InputStream get() = shell.inputStream

    override val outputStream: OutputStream get() = shell.outputStream

    override val isOpen: Boolean
        get() = !closed.get() && ssh.isConnected

    override fun resize(
        columns: Int,
        rows: Int,
    ) {
        if (!isOpen) return
        // A closed channel throws here; the terminal resizing during teardown is not an error.
        runCatching { shell.changeWindowDimensions(columns, rows, 0, 0) }
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        runCatching { session.close() }
        runCatching { ssh.disconnect() }
        runCatching { ssh.close() }
    }
}
