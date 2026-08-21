package de.y4roc.sshconsole.core.data.settings

/** User-visible preferences. Defaults here are what a fresh install gets. */
data class AppSettings(
    val theme: ThemePreference = ThemePreference.SYSTEM,
    val terminalFontSizeSp: Int = DEFAULT_FONT_SIZE_SP,
    /** Seconds between SSH keep-alive messages; `0` disables them. */
    val keepAliveSeconds: Int = DEFAULT_KEEP_ALIVE_SECONDS,
    /** Blocks screenshots and hides the app from the recents preview. */
    val blockScreenshots: Boolean = false,
    /** Pre-filled in the quick-connect field when the user types a bare hostname. */
    val defaultUsername: String = "",
) {
    companion object {
        const val DEFAULT_FONT_SIZE_SP = 13
        const val MIN_FONT_SIZE_SP = 6
        const val MAX_FONT_SIZE_SP = 36
        const val DEFAULT_KEEP_ALIVE_SECONDS = 60
    }
}

enum class ThemePreference { SYSTEM, LIGHT, DARK }
