package de.y4roc.sshconsole.core.data.crypto

/**
 * A piece of secret material encrypted with a key held in the Android Keystore.
 *
 * @property biometricBound whether opening it needs a biometric / device-credential prompt.
 */
data class EncryptedBlob(
    val iv: ByteArray,
    val ciphertext: ByteArray,
    val biometricBound: Boolean,
) {
    /**
     * Serialises to a single byte array for storage:
     * `[version][flags][ivLength][iv…][ciphertext…]`.
     *
     * Framed explicitly rather than by concatenation so the format can change without guessing.
     */
    fun toByteArray(): ByteArray {
        val out = ByteArray(HEADER_SIZE + iv.size + ciphertext.size)
        out[0] = VERSION
        out[1] = if (biometricBound) FLAG_BIOMETRIC else 0
        out[2] = iv.size.toByte()
        iv.copyInto(out, HEADER_SIZE)
        ciphertext.copyInto(out, HEADER_SIZE + iv.size)
        return out
    }

    // Data classes compare ByteArray by identity, which would silently break equality checks.
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is EncryptedBlob) return false
        return biometricBound == other.biometricBound &&
            iv.contentEquals(other.iv) &&
            ciphertext.contentEquals(other.ciphertext)
    }

    override fun hashCode(): Int {
        var result = iv.contentHashCode()
        result = 31 * result + ciphertext.contentHashCode()
        result = 31 * result + biometricBound.hashCode()
        return result
    }

    /** Never let secret material reach a log or a crash report through [toString]. */
    override fun toString(): String = "EncryptedBlob(${ciphertext.size} bytes, biometricBound=$biometricBound)"

    companion object {
        private const val VERSION: Byte = 1
        private const val FLAG_BIOMETRIC: Byte = 1
        private const val HEADER_SIZE = 3

        fun fromByteArray(bytes: ByteArray): EncryptedBlob {
            require(bytes.size > HEADER_SIZE) { "Encrypted blob is truncated" }
            require(bytes[0] == VERSION) { "Unsupported encrypted blob version ${bytes[0]}" }
            val ivLength = bytes[2].toInt()
            require(ivLength in 1..(bytes.size - HEADER_SIZE)) { "Encrypted blob has an invalid IV length" }
            return EncryptedBlob(
                iv = bytes.copyOfRange(HEADER_SIZE, HEADER_SIZE + ivLength),
                ciphertext = bytes.copyOfRange(HEADER_SIZE + ivLength, bytes.size),
                biometricBound = bytes[1] and FLAG_BIOMETRIC == FLAG_BIOMETRIC,
            )
        }

        private infix fun Byte.and(other: Byte): Byte = (toInt() and other.toInt()).toByte()
    }
}
