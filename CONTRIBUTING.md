# Contributing

Thanks for looking. The aim of this project is to be easy to join, so if anything below
is unclear or wrong, that is a bug worth reporting.

## Getting set up

You need **JDK 21** and the **Android SDK** (API 37 platform, build-tools 37). Android
Studio installs both; from the command line, `sdkmanager "platforms;android-37.0"
"build-tools;37.0.0"` and a `local.properties` with `sdk.dir=/path/to/sdk`.

```sh
./gradlew assembleDebug
```

Before you push, run what CI runs:

```sh
./gradlew spotlessCheck test testDebugUnitTest :app:lintDebug assembleDebug
```

`./gradlew spotlessApply` fixes formatting for you. Lint is set to fail the build on
errors, so a green local run means a green CI run.

## Where things live

| Module | What belongs there |
| --- | --- |
| `core/model` | Plain data types and the interfaces the layers talk through. No Android, no libraries. |
| `core/data` | Room database, DataStore settings, and the Android Keystore encryption. |
| `core/ssh` | Everything SSH: connecting, key parsing and generation, host key verification. A plain JVM module, so its tests are fast. |
| `terminal` | Vendored Termux emulator and view. **Do not edit** — see below. |
| `app` | Compose UI, view models, the foreground session service, dependency wiring. |

[ARCHITECTURE.md](ARCHITECTURE.md) explains how a connection actually flows through
these, which is the fastest way to find where a change belongs.

### The `terminal/` module is special

It is upstream Termux source kept as close to byte-identical as possible so it can be
re-synced with a newer Termux release. Only `TerminalSession.java` and
`TerminalTransport.java` are ours. If you genuinely need to change something else there,
say why in [THIRD_PARTY.md](THIRD_PARTY.md) in the same pull request.

## House rules

**Security first, because of what this app holds.** A private key must never be written
anywhere unencrypted, logged, put in a `toString()`, sent off the device, or held in
memory longer than a connection attempt needs. `SshKeyRepository.withPrivateKey` hands
the bytes to a callback and wipes them afterwards — use it rather than adding a getter.
If a change makes key material easier to reach, it needs a very good reason.

**All user-visible text goes through `strings.xml`.** The UI is English; translations
are welcome as `values-xx` folders and need nothing else from you.

**Comments explain why, not what.** The code says what it does. A comment earns its
place by recording a decision, a constraint, or a trap.

**Tests where they can catch something real.** Key parsing, fingerprints, the encrypted
blob format and the connection path all have tests; new logic in those areas should too.
Fixtures under `core/ssh/src/test/resources/keys` were produced by real `ssh-keygen`, and
new ones should be as well — testing a parser against your own writer proves little.

## Pull requests

- Branch off `main`, one topic per pull request.
- Commit messages: a short imperative subject, then a body explaining *why* if it is not
  obvious. Conventional Commits prefixes (`feat:`, `fix:`, `docs:`, `test:`, `build:`)
  are used but not enforced.
- Fill in the pull request template — especially how you tested it. "Ran it on a Pixel
  and connected to my server" is worth more than a passing CI run.
- Small pull requests get reviewed faster than large ones. If a change is going to be
  big, open an issue first so the approach can be agreed before you write it.

## Testing on a real device

Some things only fail on hardware — the soft keyboard, biometric prompts, the foreground
service. Before pushing anything that touches those:

1. `./gradlew installDebug` with a device connected.
2. Import a key, and connect to a real host.
3. Check the host key prompt appears once and not again on the second connection.
4. Run `vim` or `htop` to confirm full-screen redraw, resize, and colours.
5. Press `Ctrl` then `C` from the extra-keys row and confirm the shell interrupts.
6. Switch to another app and back; the session should still be alive.

## Reporting bugs

Use the issue templates. For connection problems, the SSH server and key type matter a
lot — please include them. **Never paste a private key into an issue**, not even one you
think is unimportant.
