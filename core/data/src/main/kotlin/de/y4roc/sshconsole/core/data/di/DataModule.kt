package de.y4roc.sshconsole.core.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import de.y4roc.sshconsole.core.data.db.HostDao
import de.y4roc.sshconsole.core.data.db.KnownHostDao
import de.y4roc.sshconsole.core.data.db.SshConsoleDatabase
import de.y4roc.sshconsole.core.data.db.SshKeyDao
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataModule {
    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context,
    ): SshConsoleDatabase =
        Room.databaseBuilder(context, SshConsoleDatabase::class.java, SshConsoleDatabase.NAME).build()

    @Provides
    fun provideHostDao(database: SshConsoleDatabase): HostDao = database.hostDao()

    @Provides
    fun provideSshKeyDao(database: SshConsoleDatabase): SshKeyDao = database.sshKeyDao()

    @Provides
    fun provideKnownHostDao(database: SshConsoleDatabase): KnownHostDao = database.knownHostDao()

    @Provides
    @Singleton
    fun provideSettingsDataStore(
        @ApplicationContext context: Context,
    ): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(
            scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
            produceFile = { context.preferencesDataStoreFile("settings") },
        )
}
