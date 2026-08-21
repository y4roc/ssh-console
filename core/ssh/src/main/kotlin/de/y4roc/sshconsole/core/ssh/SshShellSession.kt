package de.y4roc.sshconsole.core.ssh

import java.io.InputStream
import java.io.OutputStream

/**
 * A live interactive shell on a remote host.
 *
 * Deliberately shaped like a pair of streams plus a resize call, which is all a terminal emulator
 * needs — the app adapts it to the terminal's transport interface without either side knowing
 * about the other.
 */
interface SshShellSession {
    /** Bytes coming back from the remote shell. */
    val inputStream: InputStream

    /** Keystrokes going to the remote shell. */
    val outputStream: OutputStream

    val isOpen: Boolean

    /** Tells the remote pty that the window changed size, so `htop` and friends redraw correctly. */
    fun resize(
        columns: Int,
        rows: Int,
    )

    /** Closes the shell, the channel and the connection. Safe to call more than once. */
    fun close()
}

/** Any failure while establishing or running a connection, with a message fit to show a user. */
class SshConnectionException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

/** The server rejected the credentials. */
class SshAuthenticationException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

/** The user declined to trust the host key, so the connection was abandoned. */
class HostKeyRejectedException : Exception("The host key was not accepted")
