package de.y4roc.sshconsole.core.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import de.y4roc.sshconsole.core.model.AuthMethod
import de.y4roc.sshconsole.core.model.Host
import de.y4roc.sshconsole.core.model.KnownHost
import de.y4roc.sshconsole.core.model.SshKey
import de.y4roc.sshconsole.core.model.SshKeyType

@Entity(tableName = "hosts")
data class HostEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val hostname: String,
    val port: Int,
    val username: String,
    /** One of [AUTH_PASSWORD], [AUTH_PUBLIC_KEY], [AUTH_KEYBOARD_INTERACTIVE]. */
    val authType: String,
    /** Set only for [AUTH_PUBLIC_KEY]. */
    val authKeyId: Long?,
    val initialCommand: String?,
    val isFavorite: Boolean,
    val lastConnectedAt: Long?,
) {
    fun toModel(): Host =
        Host(
            id = id,
            label = label,
            hostname = hostname,
            port = port,
            username = username,
            auth =
                when (authType) {
                    AUTH_PUBLIC_KEY -> authKeyId?.let { AuthMethod.PublicKey(it) } ?: AuthMethod.Password
                    AUTH_KEYBOARD_INTERACTIVE -> AuthMethod.KeyboardInteractive
                    else -> AuthMethod.Password
                },
            initialCommand = initialCommand,
            isFavorite = isFavorite,
            lastConnectedAt = lastConnectedAt,
        )

    companion object {
        const val AUTH_PASSWORD = "password"
        const val AUTH_PUBLIC_KEY = "publickey"
        const val AUTH_KEYBOARD_INTERACTIVE = "keyboard-interactive"

        fun fromModel(host: Host): HostEntity =
            HostEntity(
                id = host.id,
                label = host.label,
                hostname = host.hostname,
                port = host.port,
                username = host.username,
                authType =
                    when (host.auth) {
                        is AuthMethod.Password -> AUTH_PASSWORD
                        is AuthMethod.PublicKey -> AUTH_PUBLIC_KEY
                        is AuthMethod.KeyboardInteractive -> AUTH_KEYBOARD_INTERACTIVE
                    },
                authKeyId = (host.auth as? AuthMethod.PublicKey)?.keyId,
                initialCommand = host.initialCommand,
                isFavorite = host.isFavorite,
                lastConnectedAt = host.lastConnectedAt,
            )
    }
}

@Entity(tableName = "ssh_keys", indices = [Index(value = ["fingerprintSha256"], unique = true)])
data class SshKeyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    /** [SshKeyType.algorithmName], stored as text so an unknown future algorithm is not lost. */
    val algorithm: String,
    val publicKeyOpenSsh: String,
    val fingerprintSha256: String,
    /** The private key, sealed by `SecretVault`. Never leaves this module in the clear. */
    val encryptedPrivateKey: ByteArray,
    val requiresBiometricUnlock: Boolean,
    val hasPassphrase: Boolean,
    val createdAt: Long,
) {
    fun toModel(): SshKey =
        SshKey(
            id = id,
            label = label,
            type = SshKeyType.fromAlgorithmName(algorithm) ?: SshKeyType.ED25519,
            publicKeyOpenSsh = publicKeyOpenSsh,
            fingerprintSha256 = fingerprintSha256,
            requiresBiometricUnlock = requiresBiometricUnlock,
            hasPassphrase = hasPassphrase,
            createdAt = createdAt,
        )

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SshKeyEntity) return false
        return id == other.id &&
            label == other.label &&
            algorithm == other.algorithm &&
            publicKeyOpenSsh == other.publicKeyOpenSsh &&
            fingerprintSha256 == other.fingerprintSha256 &&
            encryptedPrivateKey.contentEquals(other.encryptedPrivateKey) &&
            requiresBiometricUnlock == other.requiresBiometricUnlock &&
            hasPassphrase == other.hasPassphrase &&
            createdAt == other.createdAt
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + fingerprintSha256.hashCode()
        result = 31 * result + encryptedPrivateKey.contentHashCode()
        return result
    }

    /** Keep the sealed key out of logs and crash reports. */
    override fun toString(): String = "SshKeyEntity(id=$id, label=$label, fingerprint=$fingerprintSha256)"
}

@Entity(
    tableName = "known_hosts",
    indices = [Index(value = ["hostname", "port", "keyType"], unique = true)],
)
data class KnownHostEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val hostname: String,
    val port: Int,
    val keyType: String,
    val publicKeyBase64: String,
    val fingerprintSha256: String,
    val addedAt: Long,
) {
    fun toModel(): KnownHost =
        KnownHost(
            id = id,
            hostname = hostname,
            port = port,
            keyType = keyType,
            publicKeyBase64 = publicKeyBase64,
            fingerprintSha256 = fingerprintSha256,
            addedAt = addedAt,
        )

    companion object {
        fun fromModel(knownHost: KnownHost): KnownHostEntity =
            KnownHostEntity(
                id = knownHost.id,
                hostname = knownHost.hostname,
                port = knownHost.port,
                keyType = knownHost.keyType,
                publicKeyBase64 = knownHost.publicKeyBase64,
                fingerprintSha256 = knownHost.fingerprintSha256,
                addedAt = knownHost.addedAt,
            )
    }
}
