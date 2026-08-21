package de.y4roc.sshconsole.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import de.y4roc.sshconsole.biometric.AndroidBiometricGate
import de.y4roc.sshconsole.core.data.crypto.BiometricGate
import de.y4roc.sshconsole.core.ssh.SshClient
import de.y4roc.sshconsole.core.ssh.SshjClient
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AppModule {
    @Binds
    @Singleton
    abstract fun bindSshClient(impl: SshjClient): SshClient

    @Binds
    @Singleton
    abstract fun bindBiometricGate(impl: AndroidBiometricGate): BiometricGate
}
