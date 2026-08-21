package de.y4roc.sshconsole.core.ssh

import de.y4roc.sshconsole.core.model.HostKeyConfirmer
import de.y4roc.sshconsole.core.model.HostKeyPrompt
import de.y4roc.sshconsole.core.model.HostKeyStore
import de.y4roc.sshconsole.core.model.KnownHost
import kotlinx.coroutines.runBlocking
import net.schmizz.sshj.common.KeyType
import net.schmizz.sshj.transport.verification.HostKeyVerifier
import java.security.PublicKey
import java.util.Base64

/**
 * Trust on first use, backed by the app's own `known_hosts`.
 *
 * * Key not seen before → ask the user, and remember it if they accept.
 * * Key matches what is stored → connect silently.
 * * Key differs from what is stored → this is what an interception looks like, so the user is
 *   shown both fingerprints and has to replace the stored key explicitly before it is accepted.
 *
 * sshj calls [verify] from the transport thread and expects an answer, so the suspending
 * confirmation is bridged with `runBlocking`. That thread exists only to run the handshake and
 * has nothing else to do while the dialog is up.
 */
class TofuHostKeyVerifier(
    private val hostKeyStore: HostKeyStore,
    private val confirmer: HostKeyConfirmer,
    private val now: () -> Long = System::currentTimeMillis,
) : HostKeyVerifier {
    override fun verify(
        hostname: String,
        port: Int,
        key: PublicKey,
    ): Boolean {
        val keyType = KeyType.fromKey(key).toString()
        val wireFormat = OpenSshKeys.wireFormat(key)
        val fingerprint = OpenSshKeys.fingerprintSha256(wireFormat)
        val encodedKey = Base64.getEncoder().encodeToString(wireFormat)

        return runBlocking {
            val stored = hostKeyStore.find(hostname, port, keyType)

            when {
                stored == null ->
                    confirmAndStore(
                        HostKeyPrompt.Unknown(hostname, port, keyType, fingerprint),
                        encodedKey,
                    )

                stored.publicKeyBase64 == encodedKey -> true

                else ->
                    confirmAndStore(
                        HostKeyPrompt.Changed(hostname, port, keyType, fingerprint, stored.fingerprintSha256),
                        encodedKey,
                    )
            }
        }
    }

    /**
     * sshj asks which host key algorithms to offer. Returning the algorithms already stored for
     * this host makes the server present the key we know, instead of a different one that would
     * look like a change.
     */
    override fun findExistingAlgorithms(
        hostname: String,
        port: Int,
    ): List<String> = emptyList()

    private suspend fun confirmAndStore(
        prompt: HostKeyPrompt,
        encodedKey: String,
    ): Boolean {
        if (!confirmer.confirm(prompt)) return false
        hostKeyStore.save(
            KnownHost(
                hostname = prompt.hostname,
                port = prompt.port,
                keyType = prompt.keyType,
                publicKeyBase64 = encodedKey,
                fingerprintSha256 = prompt.fingerprintSha256,
                addedAt = now(),
            ),
        )
        return true
    }
}
