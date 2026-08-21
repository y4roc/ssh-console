package de.y4roc.sshconsole.core.ssh

/**
 * Key files under `src/test/resources/keys`, produced by real `ssh-keygen` (OpenSSH 9.6) so the
 * parser is tested against what users will actually hand it rather than against our own writer.
 *
 * `fingerprints.txt` records what `ssh-keygen -lf` printed for each public key, which makes the
 * fingerprint assertions a comparison with OpenSSH itself.
 */
object KeyFixtures {
    const val ENCRYPTED_PASSPHRASE = "correct horse"

    fun privateKey(name: String): String = read("keys/$name")

    fun publicKey(name: String): String = read("keys/$name.pub").trim()

    /** The fingerprint `ssh-keygen -lf` printed for [name], e.g. `SHA256:XdQ/…`. */
    fun expectedFingerprint(name: String): String =
        read("keys/fingerprints.txt")
            .lineSequence()
            .mapNotNull { line -> line.split('|', limit = 2).takeIf { it.size == 2 } }
            .first { (key, _) -> key == name }[1]

    private fun read(path: String): String =
        checkNotNull(javaClass.classLoader?.getResourceAsStream(path)) { "Missing test resource: $path" }
            .use { it.readBytes().decodeToString() }
}
