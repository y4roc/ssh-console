package de.y4roc.sshconsole.session

import com.termux.terminal.TerminalTransport
import de.y4roc.sshconsole.core.ssh.SshShellSession
import java.io.InputStream
import java.io.OutputStream

/** Plugs a live SSH shell into the terminal emulator. The whole adapter is this file. */
class SshTerminalTransport(
    private val shell: SshShellSession,
) : TerminalTransport {
    override fun getInputStream(): InputStream = shell.inputStream

    override fun getOutputStream(): OutputStream = shell.outputStream

    override fun resize(
        columns: Int,
        rows: Int,
    ) = shell.resize(columns, rows)

    override fun close() = shell.close()
}
