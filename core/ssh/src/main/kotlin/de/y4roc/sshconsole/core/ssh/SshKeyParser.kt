package de.y4roc.sshconsole.core.ssh

import de.y4roc.sshconsole.core.model.SshKeyType
import net.schmizz.sshj.DefaultConfig
import net.schmizz.sshj.common.Factory
import net.schmizz.sshj.userauth.keyprovider.FileKeyProvider
import net.schmizz.sshj.userauth.keyprovider.KeyFormat
import net.schmizz.sshj.userauth.keyprovider.KeyProviderUtil
import net.schmizz.sshj.userauth.password.PasswordFinder
import net.schmizz.sshj.userauth.password.Resource
import java.io.StringReader
import java.security.KeyPair
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Reads private key files in the formats people actually have lying around: the modern
 * `BEGIN OPENSSH PRIVATE KEY` container, PKCS#8, the older PEM/PKCS#5 files, and PuTTY's `.ppk`.
 *
 * Parsing is delegated to sshj, which already knows all of them; this class adds the two things
 * the app needs on top — telling "wrong passphrase" apart from "no passphrase given", and
 * deriving the public key, fingerprint and algorithm for the key list.
 */
@Singleton
class SshKeyParser
    @Inject
    constructor() {
        private val config by lazy {
            SshSecurity.install()
            DefaultConfig()
        }

        /**
         * Parses [privateKeyText].
         *
         * @param passphrase `null` if the user has not been asked for one yet.
         * @throws PassphraseRequiredException if the file is encrypted and [passphrase] is `null`.
         * @throws WrongPassphraseException if [passphrase] does not decrypt the file.
         * @throws UnsupportedKeyException if the file is not a key the app can use.
         */
        fun parse(
            privateKeyText: String,
            passphrase: CharArray? = null,
        ): ParsedKey {
            val format = detectFormat(privateKeyText)
            val provider = createProvider(format)

            val attempts = TrackingPasswordFinder(passphrase)
            provider.init(StringReader(privateKeyText), attempts)

            val keyPair =
                try {
                    KeyPair(provider.public, provider.private)
                } catch (e: Exception) {
                    throw translateFailure(e, passphrase, attempts)
                }

            val publicKey = keyPair.public ?: throw UnsupportedKeyException("The file contains no public key")
            val type =
                OpenSshKeys.typeOf(publicKey)
                    ?: throw UnsupportedKeyException("Unsupported key algorithm: ${publicKey.algorithm}")

            return ParsedKey(
                keyPair = keyPair,
                type = type,
                publicKeyOpenSsh = OpenSshKeys.authorizedKeysLine(publicKey, comment = ""),
                fingerprintSha256 = OpenSshKeys.fingerprintSha256(publicKey),
                isEncrypted = attempts.wasAsked,
            )
        }

        /** Whether [privateKeyText] needs a passphrase, without decrypting it. */
        fun requiresPassphrase(privateKeyText: String): Boolean =
            try {
                parse(privateKeyText, passphrase = null)
                false
            } catch (e: PassphraseRequiredException) {
                true
            }

        private fun detectFormat(privateKeyText: String): KeyFormat =
            try {
                KeyProviderUtil.detectKeyFileFormat(StringReader(privateKeyText), false)
            } catch (e: Exception) {
                throw UnsupportedKeyException("This does not look like a private key file", e)
            }

        private fun createProvider(format: KeyFormat): FileKeyProvider {
            if (format == KeyFormat.Unknown) throw UnsupportedKeyException("Unrecognised private key format")
            return Factory.Named.Util.create(config.fileKeyProviderFactories, format.toString())
                ?: throw UnsupportedKeyException("Unsupported private key format: $format")
        }

        private fun translateFailure(
            cause: Exception,
            passphrase: CharArray?,
            attempts: TrackingPasswordFinder,
        ): Exception =
            when {
                attempts.wasAsked && passphrase == null -> PassphraseRequiredException()
                attempts.wasAsked -> WrongPassphraseException(cause)
                else -> UnsupportedKeyException(cause.message ?: "Could not read the private key", cause)
            }

        /**
         * Feeds the passphrase to sshj and records whether it was asked for at all.
         *
         * sshj only consults the finder for encrypted files, so "was asked" is exactly "is encrypted",
         * and refusing to retry turns a wrong passphrase into a single clean failure instead of a loop.
         */
        private class TrackingPasswordFinder(
            private val passphrase: CharArray?,
        ) : PasswordFinder {
            var wasAsked = false
                private set

            override fun reqPassword(resource: Resource<*>?): CharArray? {
                wasAsked = true
                return passphrase?.copyOf()
            }

            override fun shouldRetry(resource: Resource<*>?): Boolean = false
        }
    }

/** A successfully read key pair plus everything the app stores alongside it. */
data class ParsedKey(
    val keyPair: KeyPair,
    val type: SshKeyType,
    /** `<algorithm> <base64>`, ready to be shown or copied into `authorized_keys`. */
    val publicKeyOpenSsh: String,
    val fingerprintSha256: String,
    /** Whether the source file was passphrase-protected. */
    val isEncrypted: Boolean,
)

/** The key file is encrypted and no passphrase was supplied. */
class PassphraseRequiredException : Exception("This key is protected by a passphrase")

/** The supplied passphrase did not decrypt the key file. */
class WrongPassphraseException(
    cause: Throwable? = null,
) : Exception("Wrong passphrase", cause)

/** The file is not a key, or uses an algorithm the app cannot handle. */
class UnsupportedKeyException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)
