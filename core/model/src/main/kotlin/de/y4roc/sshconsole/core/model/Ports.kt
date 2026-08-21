package de.y4roc.sshconsole.core.model

/**
 * Storage of accepted host keys, i.e. the app's `known_hosts`.
 *
 * Declared next to the domain model so the SSH engine can verify host keys without depending on
 * the persistence module, and the persistence module can implement it without knowing about SSH.
 */
interface HostKeyStore {
    suspend fun find(
        hostname: String,
        port: Int,
        keyType: String,
    ): KnownHost?

    /**
     * Every key stored for this host, one per algorithm.
     *
     * Used to tell the server which host key algorithms we already trust, so it presents the key
     * we know instead of another one that would look like a first-time connection.
     */
    suspend fun findAll(
        hostname: String,
        port: Int,
    ): List<KnownHost>

    suspend fun save(knownHost: KnownHost)

    suspend fun delete(
        hostname: String,
        port: Int,
        keyType: String,
    )
}

/**
 * Access to sealed private key material.
 *
 * The bytes are only ever handed to a short-lived callback so that callers cannot hold on to
 * them; the implementation overwrites them once [block] returns.
 */
interface PrivateKeyStore {
    /**
     * Decrypts the private key for [keyId] — prompting for biometrics if the key requires it —
     * and passes the OpenSSH-formatted bytes to [block].
     *
     * @param reason shown in the biometric prompt, e.g. "Connect to prod-web".
     */
    suspend fun <T> withPrivateKey(
        keyId: Long,
        reason: String,
        block: (ByteArray) -> T,
    ): T
}

/**
 * The decision the user makes when a host presents a key the app has not accepted yet.
 *
 * Implemented by the UI; called from the SSH handshake, which blocks until it returns.
 */
fun interface HostKeyConfirmer {
    /** `true` to accept the key and store it, `false` to abort the connection. */
    suspend fun confirm(prompt: HostKeyPrompt): Boolean
}
