package de.y4roc.sshconsole.core.data.crypto

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * AES-256-GCM encryption with keys that live in the Android Keystore.
 *
 * Two keys are managed:
 *
 * * [ALIAS_DEFAULT] — usable whenever the app runs, so a session can reconnect in the background.
 * * [ALIAS_BIOMETRIC] — created with `setUserAuthenticationRequired(true)`, so every single use
 *   has to be authorised through a [Cipher] carried by a `BiometricPrompt.CryptoObject`.
 *
 * Neither key can be exported: the raw bytes stay inside the TEE (or StrongBox where the device
 * offers it), so a stolen database file is useless without the device.
 *
 * The [Cipher] is handed out rather than kept internal precisely because of the biometric case —
 * the prompt has to see the exact cipher instance that will do the work.
 */
@Singleton
class KeystoreCrypto
    @Inject
    constructor() {
        private val keyStore: KeyStore by lazy {
            KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        }

        /** A cipher ready to encrypt. Pass it through a biometric prompt first if [biometricBound]. */
        fun encryptCipher(biometricBound: Boolean): Cipher =
            Cipher.getInstance(TRANSFORMATION).apply {
                init(Cipher.ENCRYPT_MODE, secretKey(biometricBound))
            }

        /** A cipher ready to decrypt [blob]. Pass it through a biometric prompt first if the blob is bound. */
        fun decryptCipher(blob: EncryptedBlob): Cipher =
            Cipher.getInstance(TRANSFORMATION).apply {
                init(Cipher.DECRYPT_MODE, secretKey(blob.biometricBound), GCMParameterSpec(GCM_TAG_BITS, blob.iv))
            }

        fun encrypt(
            cipher: Cipher,
            plaintext: ByteArray,
            biometricBound: Boolean,
        ): EncryptedBlob =
            EncryptedBlob(iv = cipher.iv, ciphertext = cipher.doFinal(plaintext), biometricBound = biometricBound)

        fun decrypt(
            cipher: Cipher,
            blob: EncryptedBlob,
        ): ByteArray = cipher.doFinal(blob.ciphertext)

        /** True once the biometric-bound key exists, i.e. at least one key is protected by it. */
        fun hasBiometricKey(): Boolean = keyStore.containsAlias(ALIAS_BIOMETRIC)

        /**
         * Drops the biometric-bound Keystore key.
         *
         * Android invalidates this key by itself when the user enrols a new fingerprint or removes
         * their screen lock; call this to clear it out after everything it protected is gone.
         */
        fun deleteBiometricKey() {
            if (keyStore.containsAlias(ALIAS_BIOMETRIC)) keyStore.deleteEntry(ALIAS_BIOMETRIC)
        }

        private fun secretKey(biometricBound: Boolean): SecretKey {
            val alias = if (biometricBound) ALIAS_BIOMETRIC else ALIAS_DEFAULT
            val existing = keyStore.getKey(alias, null) as SecretKey?
            return existing ?: generateKey(alias, biometricBound)
        }

        private fun generateKey(
            alias: String,
            biometricBound: Boolean,
        ): SecretKey {
            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val spec =
                KeyGenParameterSpec
                    .Builder(
                        alias,
                        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                    ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(KEY_SIZE_BITS)
                    .apply {
                        if (biometricBound) {
                            setUserAuthenticationRequired(true)
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                // Timeout 0 means "authenticate for every single use", which is what a
                                // per-connection unlock needs. Device credential is allowed alongside
                                // biometrics so the app stays usable on devices without a sensor.
                                setUserAuthenticationParameters(
                                    0,
                                    KeyProperties.AUTH_BIOMETRIC_STRONG or KeyProperties.AUTH_DEVICE_CREDENTIAL,
                                )
                            } else {
                                // Pre-API-30 equivalent of "every use": a negative validity duration
                                // requires a fresh biometric authentication per operation.
                                @Suppress("DEPRECATION")
                                setUserAuthenticationValidityDurationSeconds(-1)
                            }
                            // A new fingerprint enrolment must not silently gain access to old keys.
                            setInvalidatedByBiometricEnrollment(true)
                        }
                    }.build()
            generator.init(spec)
            return generator.generateKey()
        }

        companion object {
            private const val ANDROID_KEYSTORE = "AndroidKeyStore"
            private const val TRANSFORMATION = "AES/GCM/NoPadding"
            private const val KEY_SIZE_BITS = 256
            private const val GCM_TAG_BITS = 128

            const val ALIAS_DEFAULT = "ssh_console_master"
            const val ALIAS_BIOMETRIC = "ssh_console_master_biometric"
        }
    }
