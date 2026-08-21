package de.y4roc.sshconsole.core.data.repository

import de.y4roc.sshconsole.core.data.crypto.EncryptedBlob
import de.y4roc.sshconsole.core.data.crypto.SecretVault
import de.y4roc.sshconsole.core.data.crypto.useThenWipe
import de.y4roc.sshconsole.core.data.db.HostDao
import de.y4roc.sshconsole.core.data.db.SshKeyDao
import de.y4roc.sshconsole.core.data.db.SshKeyEntity
import de.y4roc.sshconsole.core.model.PrivateKeyStore
import de.y4roc.sshconsole.core.model.SshKey
import de.y4roc.sshconsole.core.model.SshKeyType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Stores key pairs with the private half sealed by the Android Keystore.
 *
 * The only way back to plaintext private key bytes is [withPrivateKey], which hands them to a
 * callback and wipes them afterwards — no getter returns them.
 */
@Singleton
class SshKeyRepository
    @Inject
    constructor(
        private val dao: SshKeyDao,
        private val hostDao: HostDao,
        private val vault: SecretVault,
    ) : PrivateKeyStore {
        fun observeKeys(): Flow<List<SshKey>> = dao.observeAll().map { entities -> entities.map(SshKeyEntity::toModel) }

        suspend fun getKey(id: Long): SshKey? = dao.findById(id)?.toModel()

        /** Whether the device has a usable biometric sensor or screen lock to bind keys to. */
        fun canUseBiometrics(): Boolean = vault.canUseBiometrics()

        /**
         * Seals [privateKeyBytes] and stores the pair.
         *
         * @param privateKeyBytes the key file exactly as it was imported or generated; wiped by
         *   the caller after this returns.
         * @return the id of the stored key.
         * @throws DuplicateKeyException if a key with the same fingerprint is already stored.
         */
        @Suppress("LongParameterList")
        suspend fun store(
            label: String,
            type: SshKeyType,
            publicKeyOpenSsh: String,
            fingerprintSha256: String,
            privateKeyBytes: ByteArray,
            hasPassphrase: Boolean,
            requireBiometricUnlock: Boolean,
            now: Long,
        ): Long {
            dao.findByFingerprint(fingerprintSha256)?.let { existing ->
                throw DuplicateKeyException(existing.label)
            }

            val sealed =
                vault.seal(
                    plaintext = privateKeyBytes,
                    requireBiometric = requireBiometricUnlock,
                    reason = "Protect the key \"$label\"",
                )

            return dao.insert(
                SshKeyEntity(
                    label = label,
                    algorithm = type.algorithmName,
                    publicKeyOpenSsh = publicKeyOpenSsh,
                    fingerprintSha256 = fingerprintSha256,
                    encryptedPrivateKey = sealed.toByteArray(),
                    requiresBiometricUnlock = requireBiometricUnlock,
                    hasPassphrase = hasPassphrase,
                    createdAt = now,
                ),
            )
        }

        suspend fun rename(
            id: Long,
            label: String,
        ) = dao.rename(id, label)

        /** Deletes a key and falls the hosts that used it back to password authentication. */
        suspend fun delete(id: Long) {
            hostDao.detachKey(id)
            dao.delete(id)
        }

        override suspend fun <T> withPrivateKey(
            keyId: Long,
            reason: String,
            block: (ByteArray) -> T,
        ): T {
            val entity = dao.findById(keyId) ?: throw NoSuchKeyException(keyId)
            val blob = EncryptedBlob.fromByteArray(entity.encryptedPrivateKey)
            return vault.open(blob, reason).useThenWipe(block)
        }
    }

/** Thrown when importing a key the app already holds — the fingerprint is the identity. */
class DuplicateKeyException(
    val existingLabel: String,
) : Exception("This key is already stored as \"$existingLabel\"")

/** Thrown when a host references a key that has since been deleted. */
class NoSuchKeyException(
    keyId: Long,
) : Exception("No stored key with id $keyId")
