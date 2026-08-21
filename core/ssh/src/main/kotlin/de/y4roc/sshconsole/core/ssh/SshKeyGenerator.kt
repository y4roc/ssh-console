package de.y4roc.sshconsole.core.ssh

import de.y4roc.sshconsole.core.model.SshKeyType
import net.i2p.crypto.eddsa.EdDSAPrivateKey
import net.i2p.crypto.eddsa.EdDSAPublicKey
import net.i2p.crypto.eddsa.spec.EdDSANamedCurveTable
import net.i2p.crypto.eddsa.spec.EdDSAPrivateKeySpec
import net.i2p.crypto.eddsa.spec.EdDSAPublicKeySpec
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.SecureRandom
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Creates key pairs on the device.
 *
 * Ed25519 is the default: short, fast, and the modern OpenSSH recommendation. RSA is offered for
 * servers old enough not to accept anything else, at 4096 bits since a shorter RSA key is not
 * worth generating today.
 */
@Singleton
class SshKeyGenerator
    @Inject
    constructor() {
        /**
         * @param comment goes into the public key line, where OpenSSH users expect to find something
         *   identifying — the app puts the key's label there.
         * @return the generated pair together with its serialised `openssh-key-v1` private key.
         */
        fun generate(
            type: SupportedGeneratedType,
            comment: String,
        ): GeneratedKey {
            SshSecurity.install()
            val keyPair =
                when (type) {
                    SupportedGeneratedType.ED25519 -> generateEd25519()
                    SupportedGeneratedType.RSA_4096 -> generateRsa(RSA_KEY_SIZE)
                }
            return GeneratedKey(
                type = type.modelType,
                privateKeyOpenSsh = OpenSshPrivateKeyWriter.write(keyPair, comment),
                publicKeyOpenSsh = OpenSshKeys.authorizedKeysLine(keyPair.public, comment),
                fingerprintSha256 = OpenSshKeys.fingerprintSha256(keyPair.public),
            )
        }

        private fun generateEd25519(): KeyPair {
            // Built from a seed with the net.i2p.crypto provider rather than through a JCE
            // KeyPairGenerator, because that is the Ed25519 implementation sshj itself recognises.
            val parameterSpec = EdDSANamedCurveTable.getByName(EdDSANamedCurveTable.ED_25519)
            val seed = ByteArray(ED25519_SEED_SIZE).also { SecureRandom().nextBytes(it) }
            val privateSpec = EdDSAPrivateKeySpec(seed, parameterSpec)
            val privateKey = EdDSAPrivateKey(privateSpec)
            val publicKey = EdDSAPublicKey(EdDSAPublicKeySpec(privateSpec.a, parameterSpec))
            return KeyPair(publicKey, privateKey)
        }

        private fun generateRsa(bits: Int): KeyPair =
            KeyPairGenerator.getInstance("RSA").apply { initialize(bits, SecureRandom()) }.generateKeyPair()

        private companion object {
            const val ED25519_SEED_SIZE = 32
            const val RSA_KEY_SIZE = 4096
        }
    }

/** The algorithms the app can generate — a deliberately short list of good defaults. */
enum class SupportedGeneratedType(
    val modelType: SshKeyType,
) {
    ED25519(SshKeyType.ED25519),
    RSA_4096(SshKeyType.RSA),
}

/** A freshly generated key, still in memory and not yet stored. */
data class GeneratedKey(
    val type: SshKeyType,
    /** PEM text in `openssh-key-v1` form; wipe or seal it promptly. */
    val privateKeyOpenSsh: String,
    val publicKeyOpenSsh: String,
    val fingerprintSha256: String,
)
