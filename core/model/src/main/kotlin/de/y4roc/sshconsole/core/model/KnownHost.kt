package de.y4roc.sshconsole.core.model

/**
 * A host key the user has accepted, i.e. one line of what OpenSSH keeps in `~/.ssh/known_hosts`.
 *
 * A host may legitimately present several keys (one per algorithm), so [hostname] and [port]
 * are not unique on their own — the identity is the triple with [keyType].
 */
data class KnownHost(
    val id: Long = 0,
    val hostname: String,
    val port: Int,
    /** OpenSSH algorithm name of the host key, e.g. `ssh-ed25519`. */
    val keyType: String,
    /** Base64 of the wire-format public key, as it appears in `known_hosts`. */
    val publicKeyBase64: String,
    /** `SHA256:<base64>`, shown to the user when they are asked to trust the host. */
    val fingerprintSha256: String,
    val addedAt: Long = 0,
)
