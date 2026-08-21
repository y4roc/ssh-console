package de.y4roc.sshconsole.core.ssh

/**
 * Everything needed to authenticate, resolved by the UI *before* the connection starts.
 *
 * Gathering secrets up front — rather than through callbacks during the handshake — keeps the
 * connection code free of UI plumbing and means the sensitive values exist for a bounded time.
 * Callers should wipe the arrays once the connection attempt is over.
 */
sealed interface SshCredentials {
    /** Password authentication. */
    data class Password(
        val password: CharArray,
    ) : SshCredentials {
        override fun equals(other: Any?): Boolean =
            this === other || (other is Password && password.contentEquals(other.password))

        override fun hashCode(): Int = password.contentHashCode()

        override fun toString(): String = "Password(***)"
    }

    /**
     * Public key authentication with a stored key.
     *
     * @param passphrase required only when the stored key file is itself encrypted.
     */
    data class PrivateKey(
        val keyId: Long,
        val passphrase: CharArray?,
    ) : SshCredentials {
        override fun equals(other: Any?): Boolean =
            this === other ||
                (other is PrivateKey && keyId == other.keyId && passphrase.contentEqualsNullable(other.passphrase))

        override fun hashCode(): Int = 31 * keyId.hashCode() + (passphrase?.contentHashCode() ?: 0)

        override fun toString(): String =
            "PrivateKey(keyId=$keyId, passphrase=${if (passphrase == null) "none" else "***"})"

        private companion object {
            fun CharArray?.contentEqualsNullable(other: CharArray?): Boolean =
                when {
                    this == null -> other == null
                    other == null -> false
                    else -> contentEquals(other)
                }
        }
    }

    /** Server-driven `keyboard-interactive`; [responses] answers the prompts in order. */
    data class KeyboardInteractive(
        val responses: List<CharArray>,
    ) : SshCredentials
}
