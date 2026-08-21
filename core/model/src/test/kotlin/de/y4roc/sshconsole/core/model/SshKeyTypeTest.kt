package de.y4roc.sshconsole.core.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SshKeyTypeTest {
    @Test
    fun `maps OpenSSH algorithm names onto types`() {
        assertThat(SshKeyType.fromAlgorithmName("ssh-ed25519")).isEqualTo(SshKeyType.ED25519)
        assertThat(SshKeyType.fromAlgorithmName("ecdsa-sha2-nistp384")).isEqualTo(SshKeyType.ECDSA_NISTP384)
        assertThat(SshKeyType.fromAlgorithmName("ssh-rsa")).isEqualTo(SshKeyType.RSA)
    }

    @Test
    fun `returns null for an algorithm the app does not model`() {
        assertThat(SshKeyType.fromAlgorithmName("ssh-dss")).isNull()
    }
}
