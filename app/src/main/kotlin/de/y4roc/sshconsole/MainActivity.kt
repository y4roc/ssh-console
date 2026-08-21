package de.y4roc.sshconsole

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import de.y4roc.sshconsole.biometric.AndroidBiometricGate
import de.y4roc.sshconsole.core.data.settings.AppSettings
import de.y4roc.sshconsole.core.data.settings.SettingsRepository
import de.y4roc.sshconsole.ui.navigation.SshConsoleNavHost
import de.y4roc.sshconsole.ui.theme.SshConsoleTheme
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * The single activity.
 *
 * It is a [FragmentActivity] rather than a bare `ComponentActivity` because `BiometricPrompt`
 * requires one; [AndroidBiometricGate] borrows it for as long as the activity is alive.
 */
@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    @Inject
    lateinit var biometricGate: AndroidBiometricGate

    @Inject
    lateinit var settingsRepository: SettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        biometricGate.bind(this)

        val settingsFlow =
            settingsRepository.settings.stateIn(
                scope = lifecycleScope,
                started = SharingStarted.Eagerly,
                initialValue = AppSettings(),
            )

        lifecycleScope.launch {
            settingsRepository.settings.collect { applyScreenshotPolicy(it.blockScreenshots) }
        }

        setContent {
            val settings by settingsFlow.collectAsStateWithLifecycle()
            SshConsoleTheme(preference = settings.theme) {
                SshConsoleNavHost()
            }
        }
    }

    override fun onDestroy() {
        biometricGate.unbind(this)
        super.onDestroy()
    }

    /** Keeps terminal contents out of screenshots and the recents preview when the user asks for it. */
    private fun applyScreenshotPolicy(blocked: Boolean) {
        if (blocked) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }
}
