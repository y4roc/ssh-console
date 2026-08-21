package de.y4roc.sshconsole.core.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [HostEntity::class, SshKeyEntity::class, KnownHostEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class SshConsoleDatabase : RoomDatabase() {

    abstract fun hostDao(): HostDao

    abstract fun sshKeyDao(): SshKeyDao

    abstract fun knownHostDao(): KnownHostDao

    companion object {
        const val NAME = "ssh-console.db"
    }
}
