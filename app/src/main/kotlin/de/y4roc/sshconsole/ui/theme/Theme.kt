package de.y4roc.sshconsole.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import de.y4roc.sshconsole.core.data.settings.ThemePreference

private val LightColors =
    lightColorScheme(
        primary = Color(0xFF00696D),
        onPrimary = Color.White,
        primaryContainer = Color(0xFF6FF6FC),
        onPrimaryContainer = Color(0xFF002021),
        secondary = Color(0xFF4A6365),
        tertiary = Color(0xFF4F5F7D),
        error = Color(0xFFBA1A1A),
    )

private val DarkColors =
    darkColorScheme(
        primary = Color(0xFF4CD9E0),
        onPrimary = Color(0xFF003739),
        primaryContainer = Color(0xFF004F52),
        onPrimaryContainer = Color(0xFF6FF6FC),
        secondary = Color(0xFFB1CBCD),
        tertiary = Color(0xFFB7C7E9),
        error = Color(0xFFFFB4AB),
    )

@Composable
fun SshConsoleTheme(
    preference: ThemePreference = ThemePreference.SYSTEM,
    content: @Composable () -> Unit,
) {
    val dark =
        when (preference) {
            ThemePreference.SYSTEM -> isSystemInDarkTheme()
            ThemePreference.LIGHT -> false
            ThemePreference.DARK -> true
        }

    val context = LocalContext.current
    val colorScheme =
        when {
            // Material You where the platform offers it; the hand-picked scheme otherwise.
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
                if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)

            dark -> DarkColors
            else -> LightColors
        }

    MaterialTheme(colorScheme = colorScheme, content = content)
}
