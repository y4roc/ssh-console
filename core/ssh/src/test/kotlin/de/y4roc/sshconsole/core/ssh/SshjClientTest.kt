package de.y4roc.sshconsole.core.ssh

import com.google.common.truth.Truth.assertThat
import de.y4roc.sshconsole.core.model.Host
import de.y4roc.sshconsole.core.model.HostKeyConfirmer
import de.y4roc.sshconsole.core.model.HostKeyPrompt
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Test
import java.io.InputStream

/**
 * End-to-end connection tests against [TestSshServer].
 *
 * Together these cover the path a user takes — a key is generated, stored in our format, read
 * back, offered to a server, and a shell comes up with a pty on it — plus the ways it should fail.
 */
class SshjClientTest {
    private val generator = SshKeyGenerator()
    private val parser = SshKeyParser()

    private val acceptAll = HostKeyConfirmer { true }
    private val rejectAll = HostKeyConfirmer { false }

    @Test
    fun `connects with a generated key and exchanges bytes over the shell`() =
        runBlocking {
            val key = GeneratedTestKey()

            TestSshServer(authorizedKey = key.publicKey).start().use { server ->
                val fixture = fixtureFor(server, key)

                fixture.connect(acceptAll).use { session ->
                    assertThat(session.isOpen).isTrue()
                    assertThat(session.readUntil("ready")).contains("ready")

                    session.outputStream.write("echo-me\n".toByteArray())
                    session.outputStream.flush()

                    assertThat(session.readUntil("echo-me")).contains("echo-me")
                }

                // The pty request has to reach the server, or full-screen programs would not redraw.
                assertThat(server.lastPtyModes).isNotNull()
            }
        }

    @Test
    fun `stores the host key on first connection`() =
        runBlocking {
            val key = GeneratedTestKey()

            TestSshServer(authorizedKey = key.publicKey).start().use { server ->
                val fixture = fixtureFor(server, key)
                val recorder = PromptRecorder(answer = true)

                fixture.connect(recorder).close()

                assertThat(recorder.prompt).isInstanceOf(HostKeyPrompt.Unknown::class.java)
                assertThat(fixture.hostKeyStore.stored).hasSize(1)
                with(fixture.hostKeyStore.stored.single()) {
                    assertThat(hostname).isEqualTo(LOOPBACK)
                    assertThat(port).isEqualTo(server.port)
                    assertThat(fingerprintSha256).isEqualTo(recorder.prompt?.fingerprintSha256)
                }
            }
        }

    @Test
    fun `warns instead of connecting when the stored host key does not match`() =
        runBlocking {
            val key = GeneratedTestKey()

            TestSshServer(authorizedKey = key.publicKey).start().use { server ->
                val fixture = fixtureFor(server, key)

                // Trust the server once so the real algorithm and fingerprint are on record, then
                // corrupt the stored fingerprint the way a swapped server would look.
                fixture.connect(acceptAll).close()
                val genuine = fixture.hostKeyStore.stored.single()
                fixture.hostKeyStore.replace(genuine.copy(publicKeyBase64 = OTHER_KEY_BLOB))

                val recorder = PromptRecorder(answer = false)
                val result = fixture.attemptConnect(recorder)

                assertThat(result.isFailure).isTrue()
                assertThat(recorder.prompt).isInstanceOf(HostKeyPrompt.Changed::class.java)
                val changed = recorder.prompt as HostKeyPrompt.Changed
                assertThat(changed.keyType).isEqualTo(genuine.keyType)
                assertThat(changed.fingerprintSha256).isEqualTo(genuine.fingerprintSha256)
                assertThat(changed.storedFingerprintSha256).isEqualTo(genuine.fingerprintSha256)
                // Declining must leave the stored entry alone rather than overwriting it.
                assertThat(
                    fixture.hostKeyStore.stored
                        .single()
                        .publicKeyBase64,
                ).isEqualTo(OTHER_KEY_BLOB)
            }
        }

    @Test
    fun `aborts and stores nothing when the user declines the host key`() =
        runBlocking {
            val key = GeneratedTestKey()

            TestSshServer(authorizedKey = key.publicKey).start().use { server ->
                val fixture = fixtureFor(server, key)

                val result = fixture.attemptConnect(rejectAll)

                assertThat(result.isFailure).isTrue()
                assertThat(fixture.hostKeyStore.stored).isEmpty()
            }
        }

    @Test
    fun `rejects a key the server does not authorise`() =
        runBlocking {
            val authorized = GeneratedTestKey()
            val unauthorized = GeneratedTestKey()

            TestSshServer(authorizedKey = authorized.publicKey).start().use { server ->
                val fixture = fixtureFor(server, unauthorized)

                val result = fixture.attemptConnect(acceptAll)

                assertThat(result.exceptionOrNull()).isInstanceOf(SshAuthenticationException::class.java)
            }
        }

    @Test
    fun `connects with a password`() =
        runBlocking {
            TestSshServer(password = PASSWORD).start().use { server ->
                val fixture = Fixture(server.port, SingleKeyStore(""), InMemoryHostKeyStore(), parser)

                val session = fixture.connect(acceptAll, SshCredentials.Password(PASSWORD.toCharArray()))

                session.use { assertThat(it.readUntil("ready")).contains("ready") }
            }
        }

    @Test
    fun `rejects a wrong password`() =
        runBlocking {
            TestSshServer(password = PASSWORD).start().use { server ->
                val fixture = Fixture(server.port, SingleKeyStore(""), InMemoryHostKeyStore(), parser)

                val result = fixture.attemptConnect(acceptAll, SshCredentials.Password("wrong".toCharArray()))

                assertThat(result.exceptionOrNull()).isInstanceOf(SshAuthenticationException::class.java)
            }
        }

    @Test
    fun `sends the initial command to the shell`() =
        runBlocking {
            val key = GeneratedTestKey()

            TestSshServer(authorizedKey = key.publicKey).start().use { server ->
                val fixture = fixtureFor(server, key).copy(initialCommand = "tmux attach")

                // The echo shell sends it straight back, which proves it reached the remote end.
                fixture.connect(acceptAll).use { assertThat(it.readUntil("tmux attach")).contains("tmux attach") }
            }
        }

    private fun fixtureFor(
        server: TestSshServer,
        key: GeneratedTestKey,
        hostKeyStore: InMemoryHostKeyStore = InMemoryHostKeyStore(),
    ) = Fixture(server.port, SingleKeyStore(key.privateKeyPem), hostKeyStore, parser)

    /** A freshly generated key together with the parsed public half the test server authorises. */
    private inner class GeneratedTestKey {
        private val generated = generator.generate(SupportedGeneratedType.ED25519, comment = "test")
        val privateKeyPem: String = generated.privateKeyOpenSsh
        val publicKey = parser.parse(privateKeyPem).keyPair.public
    }

    /** Records the prompt the verifier raised, then answers it the same way every time. */
    private class PromptRecorder(
        private val answer: Boolean,
    ) : HostKeyConfirmer {
        var prompt: HostKeyPrompt? = null
            private set

        override suspend fun confirm(prompt: HostKeyPrompt): Boolean {
            this.prompt = prompt
            return answer
        }
    }

    /** A client wired to one server, so each test states only what it varies. */
    private data class Fixture(
        val port: Int,
        val privateKeyStore: SingleKeyStore,
        val hostKeyStore: InMemoryHostKeyStore,
        val parser: SshKeyParser,
        val initialCommand: String? = null,
    ) {
        private val client get() = SshjClient(hostKeyStore, privateKeyStore, parser)

        private val host get() =
            Host(
                hostname = LOOPBACK,
                port = port,
                username = "tester",
                initialCommand = initialCommand,
            )

        suspend fun connect(
            confirmer: HostKeyConfirmer,
            credentials: SshCredentials = SshCredentials.PrivateKey(keyId = 1, passphrase = null),
        ): SshShellSession = client.connect(host, credentials, confirmer, COLUMNS, ROWS, keepAliveSeconds = 0)

        suspend fun attemptConnect(
            confirmer: HostKeyConfirmer,
            credentials: SshCredentials = SshCredentials.PrivateKey(keyId = 1, passphrase = null),
        ): Result<SshShellSession> = runCatching { connect(confirmer, credentials) }
    }

    private companion object {
        const val LOOPBACK = "127.0.0.1"
        const val PASSWORD = "hunter2"
        const val COLUMNS = 120
        const val ROWS = 40
        const val READ_TIMEOUT_MS = 10_000L

        /** Any well-formed key blob that is not the server's, to stand in for a swapped host key. */
        const val OTHER_KEY_BLOB = "AAAAC3NzaC1lZDI1NTE5AAAAIGm5vdCB0aGUgc2VydmVycyBrZXkgYXQgYWxs"

        inline fun <T> SshShellSession.use(block: (SshShellSession) -> T): T =
            try {
                block(this)
            } finally {
                close()
            }

        /** Reads until [marker] shows up, so tests do not race the server's first write. */
        fun SshShellSession.readUntil(marker: String): String =
            runBlocking {
                withTimeout(READ_TIMEOUT_MS) { inputStream.readUntil(marker) }
            }

        fun InputStream.readUntil(marker: String): String {
            val received = StringBuilder()
            val buffer = ByteArray(256)
            while (!received.contains(marker)) {
                val read = read(buffer)
                if (read <= 0) break
                received.append(String(buffer, 0, read))
            }
            return received.toString()
        }
    }
}
