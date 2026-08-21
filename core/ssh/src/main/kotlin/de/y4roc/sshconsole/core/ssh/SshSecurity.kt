package de.y4roc.sshconsole.core.ssh

import net.schmizz.sshj.common.SecurityUtils
import org.bouncycastle.jce.provider.BouncyCastleProvider
import java.security.Security

/**
 * Makes a full Bouncy Castle available to sshj.
 *
 * Android ships a stripped-down provider that also answers to the name `BC`, and it is missing
 * pieces sshj needs (Ed25519, ChaCha20-Poly1305, several key-exchange groups). Replacing that
 * registration with the bundled Bouncy Castle and pointing sshj at it by name is the standard fix.
 *
 * The provider is appended rather than inserted at position one, so nothing else on the device
 * silently changes which implementation it gets — in particular the `AndroidKeyStore` provider
 * that guards our private keys is selected by key, not by priority, and is unaffected.
 */
object SshSecurity {

    @Volatile
    private var installed = false

    @Synchronized
    fun install() {
        if (installed) return

        Security.removeProvider(BouncyCastleProvider.PROVIDER_NAME)
        Security.addProvider(BouncyCastleProvider())

        SecurityUtils.setRegisterBouncyCastle(true)
        SecurityUtils.setSecurityProvider(BouncyCastleProvider.PROVIDER_NAME)

        installed = true
    }
}
