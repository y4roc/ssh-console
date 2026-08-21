package de.y4roc.sshconsole.core.data.crypto

import javax.crypto.Cipher

/**
 * Authorises a Keystore [Cipher] through the device's biometric / credential prompt.
 *
 * Declared here but implemented in the app module, because `BiometricPrompt` needs a
 * `FragmentActivity` and this module must stay free of UI.
 */
interface BiometricGate {
    /** Whether the device can prompt at all — a sensor or a screen lock is enrolled. */
    fun canAuthenticate(): Boolean

    /**
     * Shows the prompt and returns the same cipher, now authorised for one operation.
     *
     * @throws BiometricAuthenticationException if the user cancels or authentication fails.
     */
    suspend fun authorize(
        cipher: Cipher,
        reason: String,
    ): Cipher
}

/** Thrown when the user dismisses the biometric prompt or the device refuses to authenticate. */
class BiometricAuthenticationException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)
