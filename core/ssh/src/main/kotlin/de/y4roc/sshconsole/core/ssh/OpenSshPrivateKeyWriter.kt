package de.y4roc.sshconsole.core.ssh

import net.i2p.crypto.eddsa.EdDSAPrivateKey
import net.i2p.crypto.eddsa.EdDSAPublicKey
import net.schmizz.sshj.common.Buffer
import java.security.KeyPair
import java.security.SecureRandom
import java.security.interfaces.RSAPrivateCrtKey
import java.util.Base64

/**
 * Serialises a key pair into an unencrypted `openssh-key-v1` file.
 *
 * Keys generated in the app are written in exactly the format `ssh-keygen` produces, so they parse
 * through the same code path as imported keys, and a future export feature has nothing left to do.
 * The container is unencrypted because the file never leaves the device in this form — it is sealed
 * by the Android Keystore before it is stored (see `SecretVault`).
 *
 * Format reference: OpenSSH `PROTOCOL.key`.
 */
object OpenSshPrivateKeyWriter {
    private const val AUTH_MAGIC = "openssh-key-v1"
    private const val NONE = "none"
    private const val BLOCK_SIZE = 8
    private const val PEM_LINE_LENGTH = 70
    private const val BEGIN = "-----BEGIN OPENSSH PRIVATE KEY-----"
    private const val END = "-----END OPENSSH PRIVATE KEY-----"

    private val random = SecureRandom()

    /** @return the PEM text, newline-terminated, ready to be stored or written to a file. */
    fun write(
        keyPair: KeyPair,
        comment: String,
    ): String {
        val publicKeyBlob = OpenSshKeys.wireFormat(keyPair.public)
        val privateSection = privateSection(keyPair, publicKeyBlob, comment)

        val container = Buffer.PlainBuffer()
        container.putRawBytes(AUTH_MAGIC.toByteArray(Charsets.US_ASCII))
        container.putByte(0)
        container.putString(NONE) // ciphername
        container.putString(NONE) // kdfname
        container.putString(ByteArray(0)) // kdfoptions
        container.putUInt32(1) // number of keys
        container.putString(publicKeyBlob)
        container.putString(privateSection)

        return armor(container.compactData)
    }

    private fun privateSection(
        keyPair: KeyPair,
        publicKeyBlob: ByteArray,
        comment: String,
    ): ByteArray {
        // The two check integers must match after decryption; they are how OpenSSH detects a
        // wrong passphrase. They are random even for an unencrypted key, as ssh-keygen does.
        val checkInt = random.nextInt().toLong() and 0xFFFFFFFFL

        val section = Buffer.PlainBuffer()
        section.putUInt32(checkInt)
        section.putUInt32(checkInt)
        putPrivateKey(section, keyPair, publicKeyBlob)
        section.putString(comment)

        // Pad with 1, 2, 3 … up to the cipher block size.
        var padding = 1
        while (section.available() % BLOCK_SIZE != 0) {
            section.putByte(padding.toByte())
            padding++
        }
        return section.compactData
    }

    private fun putPrivateKey(
        buffer: Buffer.PlainBuffer,
        keyPair: KeyPair,
        publicKeyBlob: ByteArray,
    ) {
        when (val privateKey = keyPair.private) {
            is EdDSAPrivateKey -> {
                val publicBytes = (keyPair.public as EdDSAPublicKey).abyte
                buffer.putString("ssh-ed25519")
                buffer.putString(publicBytes)
                // OpenSSH stores the 32-byte seed followed by the 32-byte public key.
                buffer.putString(privateKey.seed + publicBytes)
            }

            is RSAPrivateCrtKey -> {
                buffer.putString("ssh-rsa")
                buffer.putMPInt(privateKey.modulus)
                buffer.putMPInt(privateKey.publicExponent)
                buffer.putMPInt(privateKey.privateExponent)
                buffer.putMPInt(privateKey.crtCoefficient) // iqmp = q^-1 mod p
                buffer.putMPInt(privateKey.primeP)
                buffer.putMPInt(privateKey.primeQ)
            }

            else -> throw UnsupportedKeyException(
                "Cannot write a private key of type ${privateKey.algorithm} (blob size ${publicKeyBlob.size})",
            )
        }
    }

    private fun armor(der: ByteArray): String {
        val encoded = Base64.getEncoder().encodeToString(der)
        return buildString {
            appendLine(BEGIN)
            encoded.chunked(PEM_LINE_LENGTH).forEach { appendLine(it) }
            appendLine(END)
        }
    }
}
