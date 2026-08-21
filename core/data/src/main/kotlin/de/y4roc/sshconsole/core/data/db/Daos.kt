package de.y4roc.sshconsole.core.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface HostDao {
    @Query("SELECT * FROM hosts ORDER BY isFavorite DESC, lastConnectedAt DESC, label COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<HostEntity>>

    @Query("SELECT * FROM hosts WHERE id = :id")
    suspend fun findById(id: Long): HostEntity?

    @Query("SELECT COUNT(*) FROM hosts WHERE authKeyId = :keyId")
    suspend fun countUsingKey(keyId: Long): Int

    @Insert
    suspend fun insert(host: HostEntity): Long

    @Update
    suspend fun update(host: HostEntity)

    @Query("DELETE FROM hosts WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("UPDATE hosts SET lastConnectedAt = :timestamp WHERE id = :id")
    suspend fun markConnected(
        id: Long,
        timestamp: Long,
    )

    @Query("UPDATE hosts SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(
        id: Long,
        favorite: Boolean,
    )

    /** Clears the key reference from hosts that pointed at a key the user deleted. */
    @Query(
        "UPDATE hosts SET authKeyId = NULL, authType = '${HostEntity.AUTH_PASSWORD}' " +
            "WHERE authKeyId = :keyId",
    )
    suspend fun detachKey(keyId: Long)
}

@Dao
interface SshKeyDao {
    @Query("SELECT * FROM ssh_keys ORDER BY label COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<SshKeyEntity>>

    @Query("SELECT * FROM ssh_keys WHERE id = :id")
    suspend fun findById(id: Long): SshKeyEntity?

    @Query("SELECT * FROM ssh_keys WHERE fingerprintSha256 = :fingerprint")
    suspend fun findByFingerprint(fingerprint: String): SshKeyEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(key: SshKeyEntity): Long

    @Query("UPDATE ssh_keys SET label = :label WHERE id = :id")
    suspend fun rename(
        id: Long,
        label: String,
    )

    @Query("DELETE FROM ssh_keys WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT COUNT(*) FROM ssh_keys WHERE requiresBiometricUnlock = 1")
    suspend fun countBiometricProtected(): Int
}

@Dao
interface KnownHostDao {
    @Query("SELECT * FROM known_hosts ORDER BY hostname COLLATE NOCASE ASC, port ASC")
    fun observeAll(): Flow<List<KnownHostEntity>>

    @Query("SELECT * FROM known_hosts WHERE hostname = :hostname AND port = :port AND keyType = :keyType")
    suspend fun find(
        hostname: String,
        port: Int,
        keyType: String,
    ): KnownHostEntity?

    @Query("SELECT * FROM known_hosts WHERE hostname = :hostname AND port = :port")
    suspend fun findAllForHost(
        hostname: String,
        port: Int,
    ): List<KnownHostEntity>

    @Upsert
    suspend fun upsert(knownHost: KnownHostEntity)

    @Query("DELETE FROM known_hosts WHERE hostname = :hostname AND port = :port AND keyType = :keyType")
    suspend fun delete(
        hostname: String,
        port: Int,
        keyType: String,
    )

    @Query("DELETE FROM known_hosts WHERE id = :id")
    suspend fun deleteById(id: Long)
}
