package de.y4roc.sshconsole

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import de.y4roc.sshconsole.core.ssh.SshSecurity

@HiltAndroidApp
class SshConsoleApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // Swap Android's cut-down Bouncy Castle for the bundled one before any connection starts,
        // so the first connect is not slower than the rest.
        SshSecurity.install()
    }
}
