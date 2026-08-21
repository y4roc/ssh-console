# SSH Console

An SSH terminal for Android, built around two things: **key files that are actually
pleasant to use**, and a terminal you can operate with your thumbs.

Free software under the GPL-3.0. No accounts, no telemetry, no network access beyond
the hosts you connect to yourself.

> **Status: early.** The app builds, connects, and works — but it has not been through a
> release yet. Expect rough edges, and please report them.

## What it does

**Keys**
- Import the key files you already have: `BEGIN OPENSSH PRIVATE KEY`, PKCS#8, older PEM,
  and PuTTY `.ppk` — from the system file picker or the clipboard, passphrase-protected
  or not.
- Generate Ed25519 or RSA-4096 keys on the device, and copy or share the public key
  ready to paste into `authorized_keys`.
- Every private key is encrypted with an AES-256-GCM key held in the Android Keystore,
  which cannot leave the device. Per key, you can require a fingerprint or the screen
  lock before it is used.

**Terminal**
- The Termux terminal emulator, so `vim`, `htop`, `tmux` and 256 colours behave.
- An extra-keys row above the keyboard: `Esc`, sticky `Ctrl` and `Alt`, `Tab`, arrows,
  `Home`/`End`/`PgUp`/`PgDn`, the F-keys, and the punctuation phone keyboards bury.
- Pinch to change the font size, long-press to select and copy, paste from the toolbar.
- Sessions survive switching apps — a foreground service keeps them connected — and
  several can be open at once.

**Connecting**
- Quick connect: type `user@host:port` and go, without saving anything.
- Saved hosts with favourites, a name of your choosing, and an optional command to run
  on login (`tmux attach`, for instance).
- Host keys are verified trust-on-first-use, with the SHA-256 fingerprint shown as
  OpenSSH prints it. A key that *changed* is a warning, not a yes/no question.

Not there yet: SFTP, port forwarding, agent forwarding, snippets. See the issues.

## Building

You need JDK 21 and the Android SDK. Everything else the Gradle wrapper fetches.

```sh
git clone https://github.com/y4roc/ssh-console.git
cd ssh-console
./gradlew assembleDebug
# app/build/outputs/apk/debug/app-debug.apk
```

To run the checks CI runs:

```sh
./gradlew spotlessCheck test testDebugUnitTest :app:lintDebug assembleDebug
```

The SSH tests start a real SSH server inside the JVM, so they exercise the actual
protocol without needing a device or a server of your own.

## Contributing

Contributions are very welcome — this project exists to be worked on by more than one
person. Start with [CONTRIBUTING.md](CONTRIBUTING.md) for the module map and the
workflow, and [ARCHITECTURE.md](ARCHITECTURE.md) for how the pieces fit together.
Issues labelled `good first issue` are a good place to land.

Found a security problem? Please read [SECURITY.md](SECURITY.md) first — report it
privately rather than in a public issue.

## Licence and credits

GPL-3.0-only. See [LICENSE](LICENSE).

The terminal emulator and view under `terminal/` are vendored from
[Termux](https://github.com/termux/termux-app) (GPL-3.0), with the local-subprocess
plumbing replaced so the emulator can be driven by an SSH channel. Provenance and the
exact modifications are in [THIRD_PARTY.md](THIRD_PARTY.md).

SSH is spoken by [sshj](https://github.com/hierynomus/sshj).
