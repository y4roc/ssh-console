package com.termux.terminal;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * The byte source and sink a {@link TerminalSession} is driven by.
 *
 * <p>This interface is an addition made by the ssh-console project. Upstream Termux drives its
 * terminal from a local child process through a pty file descriptor; here the same emulator is
 * driven by an arbitrary pair of streams, which lets an SSH channel act as the terminal's other
 * end. Implementations live outside this module (see {@code core:ssh}).
 *
 * <p>All methods may be called from background threads. {@link #close()} must be safe to call more
 * than once and must unblock any thread parked in a read on {@link #getInputStream()}.
 */
public interface TerminalTransport {

    /** Bytes produced by the remote end, to be fed into the emulator. */
    InputStream getInputStream() throws IOException;

    /** Sink for keystrokes and other bytes the user produces. */
    OutputStream getOutputStream() throws IOException;

    /**
     * Inform the remote end that the terminal window changed size.
     *
     * <p>For SSH this maps onto a {@code window-change} channel request. Implementations that
     * cannot signal a resize may ignore the call.
     */
    void resize(int columns, int rows) throws IOException;

    /** Tear the connection down. Called when the session is finished by the user. */
    void close();
}
