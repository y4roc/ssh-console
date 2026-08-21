package de.y4roc.sshconsole.core.data.repository

import de.y4roc.sshconsole.core.data.db.KnownHostDao
import de.y4roc.sshconsole.core.data.db.KnownHostEntity
import de.y4roc.sshconsole.core.model.HostKeyStore
import de.y4roc.sshconsole.core.model.KnownHost
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** The app's `known_hosts`, backed by Room. */
@Singleton
class KnownHostRepository
    @Inject
    constructor(
        private val dao: KnownHostDao,
    ) : HostKeyStore {
        fun observeKnownHosts(): Flow<List<KnownHost>> =
            dao.observeAll().map { entities -> entities.map(KnownHostEntity::toModel) }

        override suspend fun find(
            hostname: String,
            port: Int,
            keyType: String,
        ): KnownHost? = dao.find(hostname, port, keyType)?.toModel()

        override suspend fun findAll(
            hostname: String,
            port: Int,
        ): List<KnownHost> = dao.findAllForHost(hostname, port).map(KnownHostEntity::toModel)

        override suspend fun save(knownHost: KnownHost) = dao.upsert(KnownHostEntity.fromModel(knownHost))

        override suspend fun delete(
            hostname: String,
            port: Int,
            keyType: String,
        ) = dao.delete(hostname, port, keyType)

        suspend fun deleteById(id: Long) = dao.deleteById(id)
    }
