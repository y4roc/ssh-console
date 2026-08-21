package de.y4roc.sshconsole.core.ssh

import com.google.common.truth.Truth.assertThat
import de.y4roc.sshconsole.core.model.SshKeyType
import org.junit.Test

/**
 * Generation and the `openssh-key-v1` writer, tested together by round-tripping.
 *
 * If the writer produced a malformed container the parser would not read it back, and if it wrote
 * the wrong private scalar the fingerprint of the re-read key would not match — which is what
 * makes this a real check of both rather than of one against itself.
 */
class SshKeyGeneratorTest {
    private val generator = SshKeyGenerator()
    private val parser = SshKeyParser()

    @Test
    fun `generates an ed25519 key that parses back identically`() {
        val generated = generator.generate(SupportedGeneratedType.ED25519, comment = "phone")

        assertThat(generated.type).isEqualTo(SshKeyType.ED25519)
        assertThat(generated.publicKeyOpenSsh).startsWith("ssh-ed25519 ")
        assertThat(generated.publicKeyOpenSsh).endsWith(" phone")
        assertThat(generated.privateKeyOpenSsh).startsWith("-----BEGIN OPENSSH PRIVATE KEY-----")

        val reparsed = parser.parse(generated.privateKeyOpenSsh)
        assertThat(reparsed.type).isEqualTo(SshKeyType.ED25519)
        assertThat(reparsed.fingerprintSha256).isEqualTo(generated.fingerprintSha256)
        assertThat(reparsed.isEncrypted).isFalse()
    }

    @Test
    fun `generates an rsa key that parses back identically`() {
        val generated = generator.generate(SupportedGeneratedType.RSA_4096, comment = "phone")

        assertThat(generated.type).isEqualTo(SshKeyType.RSA)
        assertThat(generated.publicKeyOpenSsh).startsWith("ssh-rsa ")

        val reparsed = parser.parse(generated.privateKeyOpenSsh)
        assertThat(reparsed.type).isEqualTo(SshKeyType.RSA)
        assertThat(reparsed.fingerprintSha256).isEqualTo(generated.fingerprintSha256)
    }

    @Test
    fun `generates a different key every time`() {
        val first = generator.generate(SupportedGeneratedType.ED25519, comment = "a")
        val second = generator.generate(SupportedGeneratedType.ED25519, comment = "a")

        assertThat(first.fingerprintSha256).isNotEqualTo(second.fingerprintSha256)
    }

    @Test
    fun `fingerprints follow the OpenSSH SHA256 format`() {
        val generated = generator.generate(SupportedGeneratedType.ED25519, comment = "")

        assertThat(generated.fingerprintSha256).startsWith("SHA256:")
        // 32 raw bytes, base64 without padding.
        assertThat(generated.fingerprintSha256.removePrefix("SHA256:")).hasLength(43)
    }
}
