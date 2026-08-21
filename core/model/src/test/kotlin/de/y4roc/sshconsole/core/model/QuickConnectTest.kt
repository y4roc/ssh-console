package de.y4roc.sshconsole.core.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class QuickConnectTest {
    @Test
    fun `parses user host and port`() {
        val host = QuickConnect.parse("deploy@example.com:2222")

        assertThat(host).isNotNull()
        assertThat(host!!.username).isEqualTo("deploy")
        assertThat(host.hostname).isEqualTo("example.com")
        assertThat(host.port).isEqualTo(2222)
    }

    @Test
    fun `defaults to port 22`() {
        assertThat(QuickConnect.parse("deploy@example.com")?.port).isEqualTo(22)
    }

    @Test
    fun `falls back to the default user for a bare host name`() {
        val host = QuickConnect.parse("example.com", defaultUsername = "thomas")

        assertThat(host?.username).isEqualTo("thomas")
        assertThat(host?.hostname).isEqualTo("example.com")
    }

    @Test
    fun `rejects a bare host name with no default user`() {
        assertThat(QuickConnect.parse("example.com")).isNull()
    }

    @Test
    fun `accepts an ssh scheme`() {
        val host = QuickConnect.parse("ssh://deploy@example.com:2022")

        assertThat(host?.username).isEqualTo("deploy")
        assertThat(host?.port).isEqualTo(2022)
    }

    @Test
    fun `treats a bare IPv6 literal as a host name`() {
        val host = QuickConnect.parse("deploy@fe80::1")

        assertThat(host?.hostname).isEqualTo("fe80::1")
        assertThat(host?.port).isEqualTo(22)
    }

    @Test
    fun `parses a bracketed IPv6 literal with a port`() {
        val host = QuickConnect.parse("deploy@[fe80::1]:2222")

        assertThat(host?.hostname).isEqualTo("fe80::1")
        assertThat(host?.port).isEqualTo(2222)
    }

    @Test
    fun `rejects an out-of-range port`() {
        assertThat(QuickConnect.parse("deploy@example.com:70000")).isNull()
        assertThat(QuickConnect.parse("deploy@example.com:0")).isNull()
    }

    @Test
    fun `rejects blank input`() {
        assertThat(QuickConnect.parse("   ")).isNull()
        assertThat(QuickConnect.parse("")).isNull()
    }

    @Test
    fun `ignores surrounding whitespace`() {
        assertThat(QuickConnect.parse("  deploy@example.com  ")?.hostname).isEqualTo("example.com")
    }
}
