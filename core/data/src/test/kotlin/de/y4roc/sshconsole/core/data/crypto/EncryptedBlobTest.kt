package de.y4roc.sshconsole.core.data.crypto

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * The on-disk framing of sealed key material.
 *
 * This runs on the JVM without Android because the format has to be readable independently of the
 * Keystore — if it ever stopped round-tripping, every stored key would become unusable.
 */
class EncryptedBlobTest {
    @Test
    fun `round-trips through its byte form`() {
        val blob =
            EncryptedBlob(
                iv = ByteArray(12) { it.toByte() },
                ciphertext = ByteArray(64) { (it * 3).toByte() },
                biometricBound = false,
            )

        assertThat(EncryptedBlob.fromByteArray(blob.toByteArray())).isEqualTo(blob)
    }

    @Test
    fun `preserves the biometric flag`() {
        val blob = EncryptedBlob(ByteArray(12), ByteArray(16), biometricBound = true)

        assertThat(EncryptedBlob.fromByteArray(blob.toByteArray()).biometricBound).isTrue()
    }

    @Test
    fun `never puts secret material in toString`() {
        val blob = EncryptedBlob(ByteArray(12), "super secret".toByteArray(), biometricBound = false)

        assertThat(blob.toString()).doesNotContain("secret")
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects a truncated blob`() {
        EncryptedBlob.fromByteArray(byteArrayOf(1, 0, 12))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects an unknown version`() {
        val bytes = EncryptedBlob(ByteArray(12), ByteArray(16), false).toByteArray()
        bytes[0] = 99
        EncryptedBlob.fromByteArray(bytes)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects an IV length that runs past the end`() {
        val bytes = EncryptedBlob(ByteArray(12), ByteArray(4), false).toByteArray()
        bytes[2] = 120
        EncryptedBlob.fromByteArray(bytes)
    }
}
