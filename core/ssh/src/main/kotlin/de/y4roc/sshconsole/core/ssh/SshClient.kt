package de.y4roc.sshconsole.core.ssh

import de.y4roc.sshconsole.core.model.Host
import de.y4roc.sshconsole.core.model.HostKeyConfirmer

/** Opens interactive shells. One implementation today ([SshjClient]); the interface keeps it swappable. */
interface SshClient {

    /**
     * Connects, authenticates and starts a login shell.
     *
     * @param confirmer consulted when the host presents a key the app has not accepted yet.
     * @param columns initial terminal width; the real size follows as soon as the view is measured.
     * @throws HostKeyRejectedException if the user declined the host key.
     * @throws SshAuthenticationException if the credentials were rejected.
     * @throws SshConnectionException for everything else — unreachable host, timeout, protocol error.
     */
    @Suppress("LongParameterList")
    suspend fun connect(
        host: Host,
        credentials: SshCredentials,
        confirmer: HostKeyConfirmer,
        columns: Int,
        rows: Int,
        keepAliveSeconds: Int,
    ): SshShellSession
}
