package de.y4roc.sshconsole.core.data.repository

import de.y4roc.sshconsole.core.data.db.HostDao
import de.y4roc.sshconsole.core.data.db.HostEntity
import de.y4roc.sshconsole.core.model.Host
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HostRepository
    @Inject
    constructor(
        private val dao: HostDao,
    ) {
        fun observeHosts(): Flow<List<Host>> = dao.observeAll().map { entities -> entities.map(HostEntity::toModel) }

        suspend fun getHost(id: Long): Host? = dao.findById(id)?.toModel()

        /** Inserts a new host or updates an existing one, returning the persisted id. */
        suspend fun save(host: Host): Long {
            val entity = HostEntity.fromModel(host)
            return if (host.id == 0L) {
                dao.insert(entity)
            } else {
                dao.update(entity)
                host.id
            }
        }

        suspend fun delete(id: Long) = dao.delete(id)

        suspend fun setFavorite(
            id: Long,
            favorite: Boolean,
        ) = dao.setFavorite(id, favorite)

        suspend fun markConnected(
            id: Long,
            timestamp: Long,
        ) = dao.markConnected(id, timestamp)

        /** How many saved hosts authenticate with [keyId] — used to warn before deleting a key. */
        suspend fun countHostsUsingKey(keyId: Long): Int = dao.countUsingKey(keyId)
    }
