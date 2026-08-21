package de.y4roc.sshconsole.core.ssh

import com.google.common.truth.Truth.assertThat
import net.schmizz.sshj.common.Buffer
import org.junit.Test
import java.util.Base64

class OpenSshKeysTest {
    private val parser = SshKeyParser()

    @Test
    fun `wire format matches the base64 blob in the public key file`() {
        val publicKeyFile = KeyFixtures.publicKey("ed25519_plain")
        val expectedBlob = publicKeyFile.split(' ')[1]

        val parsed = parser.parse(KeyFixtures.privateKey("ed25519_plain"))
        val actualBlob = Base64.getEncoder().encodeToString(OpenSshKeys.wireFormat(parsed.keyPair.public))

        assertThat(actualBlob).isEqualTo(expectedBlob)
    }

    @Test
    fun `authorized keys line omits the trailing space when there is no comment`() {
        val parsed = parser.parse(KeyFixtures.privateKey("ed25519_plain"))

        val line = OpenSshKeys.authorizedKeysLine(parsed.keyPair.public, comment = "")

        assertThat(line.split(' ')).hasSize(2)
    }

    @Test
    fun `fingerprints a host key given only its wire format`() {
        // This is the path host key verification takes: the server sends bytes, not a key file.
        val publicKeyFile = KeyFixtures.publicKey("rsa_plain")
        val blob = Base64.getDecoder().decode(publicKeyFile.split(' ')[1])

        assertThat(OpenSshKeys.fingerprintSha256(blob)).isEqualTo(KeyFixtures.expectedFingerprint("rsa_plain"))
    }

    @Test
    fun `wire format starts with the algorithm name`() {
        val parsed = parser.parse(KeyFixtures.privateKey("ecdsa_plain"))

        val buffer = Buffer.PlainBuffer(OpenSshKeys.wireFormat(parsed.keyPair.public))

        assertThat(buffer.readString()).isEqualTo("ecdsa-sha2-nistp256")
    }
}
