package de.y4roc.sshconsole.core.data.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import de.y4roc.sshconsole.core.data.repository.KnownHostRepository
import de.y4roc.sshconsole.core.data.repository.SshKeyRepository
import de.y4roc.sshconsole.core.model.HostKeyStore
import de.y4roc.sshconsole.core.model.PrivateKeyStore
import javax.inject.Singleton

/** Binds the domain ports declared in `core:model` to their Room-backed implementations. */
@Module
@InstallIn(SingletonComponent::class)
abstract class PortsModule {

    @Binds
    @Singleton
    abstract fun bindHostKeyStore(impl: KnownHostRepository): HostKeyStore

    @Binds
    @Singleton
    abstract fun bindPrivateKeyStore(impl: SshKeyRepository): PrivateKeyStore
}
