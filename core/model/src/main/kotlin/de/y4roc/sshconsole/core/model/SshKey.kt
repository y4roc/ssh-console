package de.y4roc.sshconsole.core.model

/**
 * A stored key pair, as seen by the UI.
 *
 * The private key material is deliberately **not** part of this model. It stays encrypted at rest
 * and is only decrypted inside the SSH layer for the duration of a connection attempt, so that no
 * screen, view model or log statement can ever hold it by accident.
 */
data class SshKey(
    val id: Long = 0,
    val label: String,
    val type: SshKeyType,
    /** The public key in `authorized_keys` form: `<algorithm> <base64> <comment>`. */
    val publicKeyOpenSsh: String,
    /** `SHA256:<base64>`, the format OpenSSH prints. */
    val fingerprintSha256: String,
    /** Whether decrypting this key requires a biometric or device-credential prompt. */
    val requiresBiometricUnlock: Boolean = false,
    /** Whether the stored private key is itself passphrase-protected. */
    val hasPassphrase: Boolean = false,
    val createdAt: Long = 0,
)

/** Key algorithms the app can store and generate. */
enum class SshKeyType(
    val algorithmName: String,
    val displayName: String,
) {
    ED25519("ssh-ed25519", "Ed25519"),
    ECDSA_NISTP256("ecdsa-sha2-nistp256", "ECDSA P-256"),
    ECDSA_NISTP384("ecdsa-sha2-nistp384", "ECDSA P-384"),
    ECDSA_NISTP521("ecdsa-sha2-nistp521", "ECDSA P-521"),
    RSA("ssh-rsa", "RSA"),
    ;

    companion object {
        /** Maps an OpenSSH algorithm name such as `ssh-ed25519` onto a type, or `null` if unknown. */
        fun fromAlgorithmName(name: String): SshKeyType? = entries.firstOrNull { it.algorithmName == name }
    }
}
