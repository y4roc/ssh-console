package de.y4roc.sshconsole.core.ssh

import de.y4roc.sshconsole.core.model.HostKeyStore
import de.y4roc.sshconsole.core.model.KnownHost
import de.y4roc.sshconsole.core.model.PrivateKeyStore

/** In-memory `known_hosts`, so tests can assert what trust-on-first-use actually stored. */
class InMemoryHostKeyStore(
    initial: List<KnownHost> = emptyList(),
) : HostKeyStore {
    private val entries = initial.toMutableList()

    val stored: List<KnownHost> get() = entries.toList()

    override suspend fun find(
        hostname: String,
        port: Int,
        keyType: String,
    ): KnownHost? = entries.firstOrNull { it.matches(hostname, port, keyType) }

    override suspend fun findAll(
        hostname: String,
        port: Int,
    ): List<KnownHost> = entries.filter { it.hostname == hostname && it.port == port }

    override suspend fun save(knownHost: KnownHost) {
        delete(knownHost.hostname, knownHost.port, knownHost.keyType)
        entries += knownHost
    }

    override suspend fun delete(
        hostname: String,
        port: Int,
        keyType: String,
    ) {
        entries.removeAll { it.matches(hostname, port, keyType) }
    }

    /** Overwrites an entry in place, standing in for a host that starts presenting another key. */
    fun replace(knownHost: KnownHost) {
        entries.replaceAll { existing ->
            if (existing.matches(knownHost.hostname, knownHost.port, knownHost.keyType)) knownHost else existing
        }
    }

    private fun KnownHost.matches(
        hostname: String,
        port: Int,
        keyType: String,
    ): Boolean = this.hostname == hostname && this.port == port && this.keyType == keyType
}

/** Hands out a single key, standing in for the Keystore-backed repository. */
class SingleKeyStore(
    private val privateKeyPem: String,
) : PrivateKeyStore {
    override suspend fun <T> withPrivateKey(
        keyId: Long,
        reason: String,
        block: (ByteArray) -> T,
    ): T = block(privateKeyPem.toByteArray())
}
