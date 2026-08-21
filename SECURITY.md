# Security policy

This app holds SSH private keys and opens shells on other people's servers, so security
reports are taken seriously and handled before features.

## Reporting a vulnerability

**Please do not open a public issue.** Use GitHub's private reporting:

> https://github.com/y4roc/ssh-console/security/advisories/new

Tell us what you found, how to reproduce it, and what an attacker could do with it. A
proof of concept helps but is not required. You will get an acknowledgement, and credit
in the release notes unless you would rather not be named.

## What is in scope

- Anything that exposes private key material — on disk, in memory dumps, in logs, in
  backups, through `adb`, or to another app on the device.
- Weaknesses in host key verification, including ways to make a changed key look
  unchanged or to skip the prompt.
- Weaknesses in the SSH connection itself: downgrade, weak algorithm selection, or
  accepting a connection that should have failed.
- Ways for another app on the device to read the database, the settings, or a live
  session.

## Design decisions worth knowing

These are deliberate, so they are not vulnerabilities in themselves — but a way *around*
them is.

- **Private keys are encrypted at rest with an AES-256-GCM key in the Android Keystore.**
  The key cannot be exported; on devices with StrongBox or a TEE it never reaches the
  application processor in the clear. A stolen database file alone is not enough.
- **Keys marked as biometric-protected use a second Keystore key created with
  `setUserAuthenticationRequired(true)` and a zero timeout**, so each use needs its own
  prompt, and enrolling a new fingerprint invalidates the key.
- **Backup and device transfer are disabled** (`allowBackup=false` plus explicit
  extraction rules). Key material is not copied off the device by the system, and a
  restored database would be undecryptable anyway.
- **Host keys are trust-on-first-use.** An unknown host is a question; a *changed* host
  key is a warning that requires explicitly replacing the stored key. The app also tells
  the server which algorithms it already trusts, so a host cannot present a different
  key type and appear to be new.
- **Private key export is not implemented.** Keys can go in but not out. This is a
  deliberate limitation, not an oversight.
- **The app requests `INTERNET`** and connects only to hosts the user enters. There is
  no analytics, crash reporting, or update check.

## Supported versions

The project is pre-1.0; only the latest release and `main` receive fixes.
