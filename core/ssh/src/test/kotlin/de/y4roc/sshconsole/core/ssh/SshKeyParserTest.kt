package de.y4roc.sshconsole.core.ssh

import com.google.common.truth.Truth.assertThat
import de.y4roc.sshconsole.core.model.SshKeyType
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/** Every format a user might import, parsed and checked against what `ssh-keygen` reported. */
@RunWith(Parameterized::class)
class SshKeyParserFormatTest(
    private val fixture: String,
    private val expectedType: SshKeyType,
) {
    private val parser = SshKeyParser()

    @Test
    fun `parses the key and derives the public half`() {
        val parsed = parser.parse(KeyFixtures.privateKey(fixture))

        assertThat(parsed.type).isEqualTo(expectedType)
        assertThat(parsed.isEncrypted).isFalse()
        // ssh-keygen writes "<algorithm> <base64> <comment>"; the comment is not part of the key.
        assertThat(parsed.publicKeyOpenSsh).isEqualTo(KeyFixtures.publicKey(fixture).substringBeforeLast(' '))
    }

    @Test
    fun `computes the same fingerprint as ssh-keygen`() {
        val parsed = parser.parse(KeyFixtures.privateKey(fixture))

        assertThat(parsed.fingerprintSha256).isEqualTo(KeyFixtures.expectedFingerprint(fixture))
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun fixtures(): List<Array<Any>> =
            listOf(
                arrayOf("ed25519_plain", SshKeyType.ED25519),
                arrayOf("ecdsa_plain", SshKeyType.ECDSA_NISTP256),
                arrayOf("rsa_plain", SshKeyType.RSA),
                arrayOf("rsa_pem", SshKeyType.RSA),
                arrayOf("rsa_pkcs8", SshKeyType.RSA),
            )
    }
}

class SshKeyParserPassphraseTest {
    private val parser = SshKeyParser()

    @Test
    fun `reports that an encrypted key needs a passphrase`() {
        assertThat(parser.requiresPassphrase(KeyFixtures.privateKey("ed25519_encrypted"))).isTrue()
    }

    @Test
    fun `reports that a plain key does not need a passphrase`() {
        assertThat(parser.requiresPassphrase(KeyFixtures.privateKey("ed25519_plain"))).isFalse()
    }

    @Test
    fun `parses an encrypted key with the right passphrase`() {
        val parsed =
            parser.parse(
                KeyFixtures.privateKey("ed25519_encrypted"),
                KeyFixtures.ENCRYPTED_PASSPHRASE.toCharArray(),
            )

        assertThat(parsed.isEncrypted).isTrue()
        assertThat(parsed.fingerprintSha256).isEqualTo(KeyFixtures.expectedFingerprint("ed25519_encrypted"))
    }

    @Test(expected = PassphraseRequiredException::class)
    fun `fails without a passphrase`() {
        parser.parse(KeyFixtures.privateKey("ed25519_encrypted"))
    }

    @Test(expected = WrongPassphraseException::class)
    fun `fails with the wrong passphrase`() {
        parser.parse(KeyFixtures.privateKey("ed25519_encrypted"), "not it".toCharArray())
    }

    @Test(expected = UnsupportedKeyException::class)
    fun `rejects something that is not a key`() {
        parser.parse("hello, this is not a key at all")
    }

    @Test(expected = UnsupportedKeyException::class)
    fun `rejects a public key offered as a private one`() {
        parser.parse(KeyFixtures.publicKey("ed25519_plain"))
    }
}
