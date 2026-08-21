# Architecture

A map of the codebase, aimed at answering "where does my change go?".

## Modules

```
        ┌──────────────────────────────────────────┐
        │                  :app                    │
        │  Compose UI · view models · SessionService│
        └───────┬──────────────┬───────────────┬───┘
                │              │               │
        ┌───────▼──────┐ ┌─────▼──────┐ ┌──────▼─────┐
        │  :core:data  │ │ :core:ssh  │ │ :terminal  │
        │ Room ·       │ │ sshj ·     │ │ vendored   │
        │ Keystore     │ │ key files  │ │ Termux     │
        └───────┬──────┘ └─────┬──────┘ └────────────┘
                │              │
             ┌──▼──────────────▼──┐
             │    :core:model     │
             │  data types + ports│
             └────────────────────┘
```

`:core:data` and `:core:ssh` do not know about each other. They meet at the interfaces
in `core/model/Ports.kt`:

- **`HostKeyStore`** — the app's `known_hosts`. Implemented by `KnownHostRepository`,
  used by `TofuHostKeyVerifier`.
- **`PrivateKeyStore`** — access to sealed key material. Implemented by
  `SshKeyRepository`, used by `SshjClient` during authentication.
- **`HostKeyConfirmer`** — the user's decision about a host key. Implemented by the UI,
  called from inside the handshake.

Hilt binds them in `core/data/di/PortsModule.kt` and `app/di/AppModule.kt`.

`:core:ssh` is a plain JVM module on purpose: it touches no Android API, so its tests —
including one that runs a real SSH server in the same JVM — are ordinary unit tests.

## How a connection happens

Worth reading once; most changes touch some part of this path.

1. **The user taps a host.** `HostListViewModel.connect` asks `SessionManager` to open a
   session and gets an id back immediately, then navigates to `terminal/{id}`.

2. **`SessionManager.open` creates the session up front.** A `TerminalSession` (the
   patched Termux one) and a `TerminalSessionHandle` exist before anything is connected,
   which is why "Connecting to …" can be printed into the terminal's own scrollback
   rather than into a spinner. `SessionService` is started so Android keeps the process.

3. **Credentials are gathered before the handshake.** `resolveCredentials` looks at the
   host's `AuthMethod`. A password or a passphrase-protected key parks the coroutine on a
   `CompletableDeferred` and publishes a `SessionState.Needs…`; the dialog in
   `SessionPrompts.kt` completes it. A key without a passphrase asks nothing.

4. **`SshjClient.connect` runs the handshake.** `TofuHostKeyVerifier` looks the host key
   up in `HostKeyStore`; anything unknown or changed goes back to the UI through
   `HostKeyConfirmer` — from the transport thread, so the suspending call is bridged with
   `runBlocking`. Authentication with a key goes through
   `PrivateKeyStore.withPrivateKey`, which is where a biometric prompt appears if the key
   requires one, and where the decrypted bytes are wiped afterwards.

5. **A shell is started with a pty** (`xterm-256color`), the initial command is written if
   the host has one, and an `SshShellSession` — two streams plus `resize` — comes back.

6. **The session is attached.** `SshTerminalTransport` adapts it to the terminal's
   `TerminalTransport`, and `TerminalSession.attachTransport` starts the reader and writer
   threads. From here bytes flow: reader thread → `ByteQueue` → main thread →
   `TerminalEmulator.append` → `TerminalView.onScreenUpdated`.

## Where private key material exists

Only in two places, and briefly:

- Inside `SecretVault.open` and the callback it hands the bytes to. `useThenWipe`
  overwrites the array when the callback returns.
- Inside `SshKeyParser.parse` while sshj builds the `KeyPair`.

It is never in a domain model (`SshKey` deliberately has no private field), never in a
view model, never in a log. Keep it that way.

## The terminal

`terminal/` is Termux's emulator and view, vendored rather than depended on because
upstream's `TerminalSession` is `final` and hard-wired to a local subprocess. Our version
keeps every method signature `TerminalView` uses, so the view itself is unmodified
upstream code. Details and the sync procedure are in [THIRD_PARTY.md](THIRD_PARTY.md).

The one thing worth knowing when working on the terminal screen: the emulator does not
redraw on its own. `TerminalSessionHandle.onScreenUpdated` is set by the composable while
the view is on screen, and `SessionManager` calls it from `onTextChanged`.

## Sessions and the service

`SessionManager` is a `@Singleton` holding every open session. View models read from it
but never own a session, so leaving the terminal screen, rotating, or backgrounding the
app changes nothing. `SessionService` is a foreground service whose only job is keeping
the process alive while sessions exist; it stops itself when the last one closes.

## Adding something

- **A new setting** → `AppSettings`, `SettingsRepository`, then `SettingsScreen`.
- **A new host field** → `Host`, `HostEntity` (plus a Room migration), `HostForm`,
  `HostEditorScreen`.
- **A new key format** → `SshKeyParser`; sshj probably already reads it, so this is often
  just widening `detectFormat` and adding a fixture.
- **A new terminal key** → `ExtraKeysRow`, using `KeyHandler.getCode` so the escape
  sequence respects the emulator's cursor and keypad modes.
