package de.y4roc.sshconsole.core.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class HostTest {
    @Test
    fun `address omits the default port`() {
        val host = Host(hostname = "example.com", username = "deploy")

        assertThat(host.address).isEqualTo("deploy@example.com")
    }

    @Test
    fun `address includes a non-default port`() {
        val host = Host(hostname = "example.com", port = 2222, username = "deploy")

        assertThat(host.address).isEqualTo("deploy@example.com:2222")
    }

    @Test
    fun `display name falls back to the address when there is no label`() {
        val host = Host(hostname = "example.com", username = "deploy")

        assertThat(host.displayName).isEqualTo("deploy@example.com")
    }

    @Test
    fun `display name uses the label when set`() {
        val host = Host(label = "Production", hostname = "example.com", username = "deploy")

        assertThat(host.displayName).isEqualTo("Production")
    }
}
