package de.y4roc.sshconsole.core.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SettingsRepository
    @Inject
    constructor(
        private val dataStore: DataStore<Preferences>,
    ) {
        val settings: Flow<AppSettings> =
            dataStore.data.map { prefs ->
                AppSettings(
                    theme =
                        prefs[KEY_THEME]?.let { runCatching { ThemePreference.valueOf(it) }.getOrNull() }
                            ?: ThemePreference.SYSTEM,
                    terminalFontSizeSp = prefs[KEY_FONT_SIZE] ?: AppSettings.DEFAULT_FONT_SIZE_SP,
                    keepAliveSeconds = prefs[KEY_KEEP_ALIVE] ?: AppSettings.DEFAULT_KEEP_ALIVE_SECONDS,
                    blockScreenshots = prefs[KEY_BLOCK_SCREENSHOTS] ?: false,
                    defaultUsername = prefs[KEY_DEFAULT_USERNAME].orEmpty(),
                )
            }

        suspend fun setTheme(theme: ThemePreference) = edit { it[KEY_THEME] = theme.name }

        suspend fun setTerminalFontSize(sizeSp: Int) =
            edit {
                it[KEY_FONT_SIZE] = sizeSp.coerceIn(AppSettings.MIN_FONT_SIZE_SP, AppSettings.MAX_FONT_SIZE_SP)
            }

        suspend fun setKeepAliveSeconds(seconds: Int) = edit { it[KEY_KEEP_ALIVE] = seconds.coerceAtLeast(0) }

        suspend fun setBlockScreenshots(enabled: Boolean) = edit { it[KEY_BLOCK_SCREENSHOTS] = enabled }

        suspend fun setDefaultUsername(username: String) = edit { it[KEY_DEFAULT_USERNAME] = username.trim() }

        private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
            dataStore.edit(block)
        }

        private companion object {
            val KEY_THEME = stringPreferencesKey("theme")
            val KEY_FONT_SIZE = intPreferencesKey("terminal_font_size_sp")
            val KEY_KEEP_ALIVE = intPreferencesKey("keep_alive_seconds")
            val KEY_BLOCK_SCREENSHOTS = booleanPreferencesKey("block_screenshots")
            val KEY_DEFAULT_USERNAME = stringPreferencesKey("default_username")
        }
    }
