package de.y4roc.sshconsole.core.ssh

import org.apache.sshd.common.channel.PtyMode
import org.apache.sshd.server.Environment
import org.apache.sshd.server.SshServer
import org.apache.sshd.server.channel.ChannelSession
import org.apache.sshd.server.command.Command
import org.apache.sshd.server.keyprovider.SimpleGeneratorHostKeyProvider
import org.apache.sshd.server.shell.ShellFactory
import java.io.InputStream
import java.io.OutputStream
import java.security.PublicKey
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/**
 * A real SSH server, in this JVM, on a random port.
 *
 * The point is to exercise the whole chain — key generation, storage format, sshj configuration,
 * host key verification, PTY allocation — against something that speaks the actual protocol,
 * rather than mocking the part most likely to be wrong.
 */
class TestSshServer(
    private val authorizedKey: PublicKey? = null,
    private val password: String? = null,
) : AutoCloseable {
    private val authorizedEncoded: ByteArray? = authorizedKey?.encoded

    private val server: SshServer =
        SshServer.setUpDefaultServer().apply {
            host = "127.0.0.1"
            port = 0
            keyPairProvider = SimpleGeneratorHostKeyProvider()
            shellFactory = ShellFactory { EchoShell() }

            publickeyAuthenticator =
                org.apache.sshd.server.auth.pubkey.PublickeyAuthenticator { _, key, _ ->
                    // Compared by X.509 encoding, not by equals: the client builds its key with the
                    // net.i2p Ed25519 provider and MINA rebuilds it from the wire with its own, so the
                    // two objects are never equal even when they represent the same key.
                    authorizedEncoded != null && key.encoded.contentEquals(authorizedEncoded)
                }
            passwordAuthenticator =
                org.apache.sshd.server.auth.password.PasswordAuthenticator { _, offered, _ ->
                    password != null && offered == password
                }
        }

    val port: Int get() = server.port

    /** Set once the client requests a pty, so tests can assert the terminal was actually allocated. */
    @Volatile
    var lastPtyModes: Map<PtyMode, Int>? = null
        private set

    fun start(): TestSshServer {
        server.start()
        return this
    }

    override fun close() {
        server.stop(true)
    }

    /** Echoes everything typed straight back, which is enough to prove bytes flow both ways. */
    private inner class EchoShell : Command {
        private lateinit var input: InputStream
        private lateinit var output: OutputStream
        private var exitCallback: org.apache.sshd.server.ExitCallback? = null
        private val finished = CountDownLatch(1)

        override fun setInputStream(inputStream: InputStream) {
            input = inputStream
        }

        override fun setOutputStream(outputStream: OutputStream) {
            output = outputStream
        }

        override fun setErrorStream(errorStream: OutputStream) = Unit

        override fun setExitCallback(callback: org.apache.sshd.server.ExitCallback) {
            exitCallback = callback
        }

        override fun start(
            channel: ChannelSession,
            env: Environment,
        ) {
            lastPtyModes = env.ptyModes
            output.write("ready\r\n".toByteArray())
            output.flush()
            thread(name = "test-echo-shell") {
                val buffer = ByteArray(1024)
                try {
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        output.flush()
                    }
                } catch (e: Exception) {
                    // The client hung up; nothing to do.
                } finally {
                    exitCallback?.onExit(0)
                    finished.countDown()
                }
            }
        }

        override fun destroy(channel: ChannelSession) {
            finished.await(1, TimeUnit.SECONDS)
        }
    }
}
