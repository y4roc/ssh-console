package de.y4roc.sshconsole.core.model

/**
 * A decision the user has to make about a host key before a connection can continue.
 *
 * The SSH layer suspends the handshake and emits one of these; the UI shows it and answers.
 */
sealed interface HostKeyPrompt {

    val hostname: String
    val port: Int
    val keyType: String
    val fingerprintSha256: String

    /** First time we see this host. Accepting stores the key (trust on first use). */
    data class Unknown(
        override val hostname: String,
        override val port: Int,
        override val keyType: String,
        override val fingerprintSha256: String,
    ) : HostKeyPrompt

    /**
     * The host presented a different key than the one stored.
     *
     * This is what a man-in-the-middle looks like, so the UI must treat it as an alarm rather
     * than a yes/no question, and accepting has to replace the stored key explicitly.
     */
    data class Changed(
        override val hostname: String,
        override val port: Int,
        override val keyType: String,
        override val fingerprintSha256: String,
        val storedFingerprintSha256: String,
    ) : HostKeyPrompt
}
