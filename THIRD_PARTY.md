# Third-party code

## Termux terminal emulator and view — `terminal/`

The `:terminal` module is vendored source code from the
[Termux](https://github.com/termux/termux-app) project.

| | |
| --- | --- |
| Upstream | https://github.com/termux/termux-app |
| Version | `v0.118.3` (commit `5b657c6adf4304e5198951ce815fe0205dcac29c`) |
| Modules taken | `terminal-emulator`, `terminal-view` |
| License | GPL-3.0-only — the same license this project is released under |
| Copyright | Fredrik Fornwall and the Termux contributors |

### Why it is vendored rather than depended on

Termux publishes these modules to JitPack, but the published artifacts cannot drive a
terminal over SSH. `com.termux.terminal.TerminalSession` is `final` and hard-wires the
terminal to a **local child process** spawned through JNI (`JNI.createSubprocess`), and
`TerminalView.attachSession()` accepts only that concrete class. There is no seam to
supply bytes from a network connection.

Vendoring also removes all native code from the build, which keeps the APK
reproducible and free of prebuilt binaries — a requirement for F-Droid.

### Modifications

Everything under `terminal/src/main/java/com/termux/view/` and all of
`com/termux/terminal/` **except** the two entries below is byte-identical to upstream,
so it stays diffable when syncing with a newer Termux release.

1. **Removed** `com/termux/terminal/JNI.java` and `src/main/jni/` (`Android.mk`,
   `termux.c`) — the local-subprocess implementation, unused here.
2. **Rewrote** `com/termux/terminal/TerminalSession.java` to be driven by a
   `TerminalTransport` instead of a pty file descriptor. The public methods
   `TerminalView` depends on (`write`, `writeCodePoint`, `getEmulator`, `updateSize`,
   `reset`, `updateTerminalSessionClient`, and the clipboard/bell callbacks) keep their
   original signatures, which is why the view needed no changes at all. Process-specific
   members (`getPid`, `getCwd`, `getExitStatus`, `mShellPid`) were dropped, and
   `attachTransport` / `emitLocalMessage` were added so a session can exist — and print
   connection status into its own scrollback — before the connection is up.
3. **Added** `com/termux/terminal/TerminalTransport.java`, the byte source/sink
   interface implemented by the SSH layer in `:core:ssh`.

### Syncing with a newer Termux release

```sh
git clone --depth 1 --branch <tag> https://github.com/termux/termux-app.git
# Copy everything except JNI.java and TerminalSession.java, then re-apply
# modification 2 above if TerminalView's use of the session changed.
```
