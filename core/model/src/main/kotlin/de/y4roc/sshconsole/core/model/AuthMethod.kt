package de.y4roc.sshconsole.core.model

/** How a [Host] authenticates. */
sealed interface AuthMethod {
    /** Ask for a password when connecting. Nothing is stored on the device. */
    data object Password : AuthMethod

    /** Authenticate with a stored key pair. */
    data class PublicKey(
        val keyId: Long,
    ) : AuthMethod

    /** Server-driven `keyboard-interactive`, e.g. for one-time passwords. */
    data object KeyboardInteractive : AuthMethod
}
