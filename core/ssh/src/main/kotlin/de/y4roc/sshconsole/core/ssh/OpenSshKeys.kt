package de.y4roc.sshconsole.core.ssh

import de.y4roc.sshconsole.core.model.SshKeyType
import net.schmizz.sshj.common.Buffer
import net.schmizz.sshj.common.KeyType
import java.security.MessageDigest
import java.security.PublicKey
import java.util.Base64

/** Encoding of public keys in the shapes OpenSSH uses, and the fingerprints people compare. */
object OpenSshKeys {
    private const val FINGERPRINT_PREFIX = "SHA256:"

    /** The SSH wire encoding of [publicKey]: the bytes that sit base64-encoded in `authorized_keys`. */
    fun wireFormat(publicKey: PublicKey): ByteArray {
        val keyType = KeyType.fromKey(publicKey)
        require(keyType != KeyType.UNKNOWN) { "Unsupported public key algorithm: ${publicKey.algorithm}" }
        val buffer = Buffer.PlainBuffer()
        keyType.putPubKeyIntoBuffer(publicKey, buffer)
        return buffer.compactData
    }

    /** One `authorized_keys` line: `<algorithm> <base64> <comment>`, without a trailing newline. */
    fun authorizedKeysLine(
        publicKey: PublicKey,
        comment: String,
    ): String {
        val algorithm = KeyType.fromKey(publicKey).toString()
        val encoded = Base64.getEncoder().encodeToString(wireFormat(publicKey))
        return if (comment.isBlank()) "$algorithm $encoded" else "$algorithm $encoded $comment"
    }

    /** `SHA256:<unpadded base64>` — the fingerprint format OpenSSH prints since version 6.8. */
    fun fingerprintSha256(publicKey: PublicKey): String = fingerprintSha256(wireFormat(publicKey))

    /** [fingerprintSha256] for a key already in wire format, e.g. one received from a server. */
    fun fingerprintSha256(wireFormat: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(wireFormat)
        return FINGERPRINT_PREFIX + Base64.getEncoder().withoutPadding().encodeToString(digest)
    }

    /** Maps a public key onto the app's key type, or `null` for an algorithm the app does not model. */
    fun typeOf(publicKey: PublicKey): SshKeyType? = SshKeyType.fromAlgorithmName(KeyType.fromKey(publicKey).toString())
}
