package com.termux.terminal;

import android.annotation.SuppressLint;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * A terminal session: a {@link TerminalEmulator} coupled to a {@link TerminalTransport}.
 *
 * <p>MODIFIED BY ssh-console. Upstream Termux spawns a local child process on a pty via JNI in
 * {@code initializeEmulator} and is {@code final}, which makes it impossible to drive the emulator
 * from a network connection. This version keeps the exact public surface {@link
 * com.termux.view.TerminalView} depends on ({@code write}, {@code writeCodePoint}, {@code
 * getEmulator}, {@code updateSize}, {@code reset} and the clipboard callbacks) so the view is
 * unmodified upstream code, but takes its bytes from a transport instead of a subprocess.
 *
 * <p>A session may be created before its transport exists: the emulator is set up as soon as the
 * view reports its size, {@link #emitLocalMessage(String)} can print local status text into the
 * screen, and {@link #attachTransport(TerminalTransport)} starts the I/O threads once the
 * connection is up. All emulation and all client callbacks happen on the main thread.
 */
public final class TerminalSession extends TerminalOutput {

    private static final int MSG_NEW_INPUT = 1;
    private static final int MSG_SESSION_FINISHED = 4;

    private static final String LOG_TAG = "TerminalSession";

    private static final int IO_BUFFER_SIZE = 4096;
    private static final int DEFAULT_COLUMNS = 80;
    private static final int DEFAULT_ROWS = 24;

    public final String mHandle = UUID.randomUUID().toString();

    TerminalEmulator mEmulator;

    /**
     * A queue written to from the transport reader thread, and read by the main thread to be
     * processed by the terminal emulator.
     */
    final ByteQueue mProcessToTerminalIOQueue = new ByteQueue(IO_BUFFER_SIZE);
    /**
     * A queue written to from the main thread due to user interaction, and read by the writer
     * thread which forwards it to the transport's output stream.
     */
    final ByteQueue mTerminalToProcessIOQueue = new ByteQueue(IO_BUFFER_SIZE);
    /** Buffer to translate code points into utf8 before writing to mTerminalToProcessIOQueue. */
    private final byte[] mUtf8InputBuffer = new byte[5];

    /** Local status text emitted before the emulator existed, replayed once it does. */
    private final List<byte[]> mPendingLocalOutput = new ArrayList<>();

    /** Callback which gets notified when a session finishes or changes title. */
    TerminalSessionClient mClient;

    /** Set by the application for user identification of session, not by terminal. */
    public String mSessionName;

    final Handler mMainThreadHandler = new MainThreadHandler(Looper.getMainLooper());

    private final Integer mTranscriptRows;

    private volatile TerminalTransport mTransport;
    private volatile boolean mFinished;

    /** Last size reported by the view, so a transport attached later can be sized correctly. */
    private int mColumns = DEFAULT_COLUMNS;
    private int mRows = DEFAULT_ROWS;

    public TerminalSession(Integer transcriptRows, TerminalSessionClient client) {
        this.mTranscriptRows = transcriptRows;
        this.mClient = client;
    }

    /**
     * @param client The {@link TerminalSessionClient} interface implementation to allow
     *               for communication between {@link TerminalSession} and its client.
     */
    public void updateTerminalSessionClient(TerminalSessionClient client) {
        mClient = client;

        if (mEmulator != null) {
            mEmulator.updateTerminalSessionClient(client);
        }
    }

    /** Inform the transport of the new size and reflow or initialize the emulator. */
    public void updateSize(int columns, int rows, int cellWidthPixels, int cellHeightPixels) {
        mColumns = columns;
        mRows = rows;
        if (mEmulator == null) {
            initializeEmulator(columns, rows, cellWidthPixels, cellHeightPixels);
        } else {
            resizeTransport(columns, rows);
            mEmulator.resize(columns, rows, cellWidthPixels, cellHeightPixels);
        }
    }

    /** The terminal title as set through escape sequences or null if none set. */
    public String getTitle() {
        return (mEmulator == null) ? null : mEmulator.getTitle();
    }

    /**
     * Set the terminal emulator's window size and start terminal emulation.
     *
     * @param columns The number of columns in the terminal window.
     * @param rows    The number of rows in the terminal window.
     */
    public void initializeEmulator(int columns, int rows, int cellWidthPixels, int cellHeightPixels) {
        mColumns = columns;
        mRows = rows;
        mEmulator = new TerminalEmulator(this, columns, rows, cellWidthPixels, cellHeightPixels, mTranscriptRows, mClient);

        if (!mPendingLocalOutput.isEmpty()) {
            for (byte[] pending : mPendingLocalOutput) {
                mEmulator.append(pending, pending.length);
            }
            mPendingLocalOutput.clear();
            notifyScreenUpdate();
        }

        resizeTransport(columns, rows);
        // Drain anything the reader thread queued up before the emulator existed.
        mMainThreadHandler.sendEmptyMessage(MSG_NEW_INPUT);
    }

    /**
     * Attach the byte source and sink to drive this session, and start pumping I/O.
     *
     * <p>Safe to call before or after the view has sized the session. Calling it twice replaces
     * nothing — a session owns exactly one transport for its lifetime.
     */
    public void attachTransport(TerminalTransport transport) {
        if (mTransport != null) {
            throw new IllegalStateException("A transport is already attached to this session");
        }
        if (mFinished) {
            transport.close();
            return;
        }
        mTransport = transport;
        resizeTransport(mColumns, mRows);
        startReaderThread(transport);
        startWriterThread(transport);
    }

    private void startReaderThread(final TerminalTransport transport) {
        new Thread("TerminalSessionReader[" + mHandle + "]") {
            @Override
            public void run() {
                String reason = null;
                try {
                    InputStream in = transport.getInputStream();
                    final byte[] buffer = new byte[IO_BUFFER_SIZE];
                    while (true) {
                        int read = in.read(buffer);
                        if (read == -1) break;
                        if (read == 0) continue;
                        if (!mProcessToTerminalIOQueue.write(buffer, 0, read)) return;
                        mMainThreadHandler.sendEmptyMessage(MSG_NEW_INPUT);
                    }
                } catch (IOException e) {
                    reason = e.getMessage();
                } catch (Exception e) {
                    Logger.logStackTraceWithMessage(mClient, LOG_TAG, "Transport reader failed", e);
                    reason = e.getMessage();
                }
                mMainThreadHandler.sendMessage(mMainThreadHandler.obtainMessage(MSG_SESSION_FINISHED, reason));
            }
        }.start();
    }

    private void startWriterThread(final TerminalTransport transport) {
        new Thread("TerminalSessionWriter[" + mHandle + "]") {
            @Override
            public void run() {
                final byte[] buffer = new byte[IO_BUFFER_SIZE];
                try {
                    OutputStream out = transport.getOutputStream();
                    while (true) {
                        int bytesToWrite = mTerminalToProcessIOQueue.read(buffer, true);
                        if (bytesToWrite == -1) return;
                        out.write(buffer, 0, bytesToWrite);
                        out.flush();
                    }
                } catch (IOException e) {
                    // The connection went away; the reader thread reports the session end.
                }
            }
        }.start();
    }

    private void resizeTransport(int columns, int rows) {
        TerminalTransport transport = mTransport;
        if (transport == null) return;
        try {
            transport.resize(columns, rows);
        } catch (IOException e) {
            Logger.logStackTraceWithMessage(mClient, LOG_TAG, "Failed to signal terminal resize", e);
        }
    }

    /**
     * Print text into the terminal locally, without sending anything to the remote end.
     *
     * <p>Used for connection status ("Connecting to …", "Connection closed"), which belongs in the
     * scrollback where the user is already looking rather than in a toast.
     */
    public void emitLocalMessage(String text) {
        final byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        mMainThreadHandler.post(() -> {
            if (mEmulator == null) {
                mPendingLocalOutput.add(bytes);
                return;
            }
            mEmulator.append(bytes, bytes.length);
            notifyScreenUpdate();
        });
    }

    /** Write data to the remote end. */
    @Override
    public void write(byte[] data, int offset, int count) {
        if (!mFinished) mTerminalToProcessIOQueue.write(data, offset, count);
    }

    /** Write the Unicode code point to the terminal encoded in UTF-8. */
    public void writeCodePoint(boolean prependEscape, int codePoint) {
        if (codePoint > 1114111 || (codePoint >= 0xD800 && codePoint <= 0xDFFF)) {
            // 1114111 (= 2**16 + 1024**2 - 1) is the highest code point, [0xD800,0xDFFF] is the surrogate range.
            throw new IllegalArgumentException("Invalid code point: " + codePoint);
        }

        int bufferPosition = 0;
        if (prependEscape) mUtf8InputBuffer[bufferPosition++] = 27;

        if (codePoint <= /* 7 bits */0b1111111) {
            mUtf8InputBuffer[bufferPosition++] = (byte) codePoint;
        } else if (codePoint <= /* 11 bits */0b11111111111) {
            /* 110xxxxx leading byte with leading 5 bits */
            mUtf8InputBuffer[bufferPosition++] = (byte) (0b11000000 | (codePoint >> 6));
            /* 10xxxxxx continuation byte with following 6 bits */
            mUtf8InputBuffer[bufferPosition++] = (byte) (0b10000000 | (codePoint & 0b111111));
        } else if (codePoint <= /* 16 bits */0b1111111111111111) {
            /* 1110xxxx leading byte with leading 4 bits */
            mUtf8InputBuffer[bufferPosition++] = (byte) (0b11100000 | (codePoint >> 12));
            /* 10xxxxxx continuation byte with following 6 bits */
            mUtf8InputBuffer[bufferPosition++] = (byte) (0b10000000 | ((codePoint >> 6) & 0b111111));
            /* 10xxxxxx continuation byte with following 6 bits */
            mUtf8InputBuffer[bufferPosition++] = (byte) (0b10000000 | (codePoint & 0b111111));
        } else { /* We have checked codePoint <= 1114111 above, so we have max 21 bits = 0b111111111111111111111 */
            /* 11110xxx leading byte with leading 3 bits */
            mUtf8InputBuffer[bufferPosition++] = (byte) (0b11110000 | (codePoint >> 18));
            /* 10xxxxxx continuation byte with following 6 bits */
            mUtf8InputBuffer[bufferPosition++] = (byte) (0b10000000 | ((codePoint >> 12) & 0b111111));
            /* 10xxxxxx continuation byte with following 6 bits */
            mUtf8InputBuffer[bufferPosition++] = (byte) (0b10000000 | ((codePoint >> 6) & 0b111111));
            /* 10xxxxxx continuation byte with following 6 bits */
            mUtf8InputBuffer[bufferPosition++] = (byte) (0b10000000 | (codePoint & 0b111111));
        }
        write(mUtf8InputBuffer, 0, bufferPosition);
    }

    public TerminalEmulator getEmulator() {
        return mEmulator;
    }

    /** Notify the {@link #mClient} that the screen has changed. */
    protected void notifyScreenUpdate() {
        mClient.onTextChanged(this);
    }

    /** Reset state for terminal emulator state. */
    public void reset() {
        mEmulator.reset();
        notifyScreenUpdate();
    }

    /** Finish this terminal session by tearing the connection down. */
    public void finishIfRunning() {
        if (isRunning()) {
            mMainThreadHandler.sendMessage(mMainThreadHandler.obtainMessage(MSG_SESSION_FINISHED, (String) null));
        }
    }

    /** Cleanup resources when the connection ends. */
    void cleanupResources() {
        mFinished = true;
        mTerminalToProcessIOQueue.close();
        mProcessToTerminalIOQueue.close();

        TerminalTransport transport = mTransport;
        if (transport != null) {
            transport.close();
        }
    }

    @Override
    public void titleChanged(String oldTitle, String newTitle) {
        mClient.onTitleChanged(this);
    }

    public boolean isRunning() {
        return !mFinished;
    }

    @Override
    public void onCopyTextToClipboard(String text) {
        mClient.onCopyTextToClipboard(this, text);
    }

    @Override
    public void onPasteTextFromClipboard() {
        mClient.onPasteTextFromClipboard(this);
    }

    @Override
    public void onBell() {
        mClient.onBell(this);
    }

    @Override
    public void onColorsChanged() {
        mClient.onColorsChanged(this);
    }

    @SuppressLint("HandlerLeak")
    class MainThreadHandler extends Handler {

        final byte[] mReceiveBuffer = new byte[IO_BUFFER_SIZE];

        MainThreadHandler(Looper looper) {
            super(looper);
        }

        @Override
        public void handleMessage(Message msg) {
            if (mEmulator != null) {
                int bytesRead = mProcessToTerminalIOQueue.read(mReceiveBuffer, false);
                if (bytesRead > 0) {
                    mEmulator.append(mReceiveBuffer, bytesRead);
                    notifyScreenUpdate();
                }
            }

            if (msg.what == MSG_SESSION_FINISHED) {
                if (mFinished) return;

                String reason = (String) msg.obj;
                cleanupResources();

                if (mEmulator != null) {
                    String description = (reason == null || reason.isEmpty())
                        ? "\r\n[Connection closed]"
                        : "\r\n[Connection closed: " + reason + "]";
                    byte[] bytesToWrite = description.getBytes(StandardCharsets.UTF_8);
                    mEmulator.append(bytesToWrite, bytesToWrite.length);
                    notifyScreenUpdate();
                }

                mClient.onSessionFinished(TerminalSession.this);
            }
        }
    }
}
