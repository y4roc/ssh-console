package de.y4roc.sshconsole.core.model

/**
 * A saved connection target.
 *
 * @property id `0` for a host that has not been persisted yet.
 * @property label What the user sees in the list. Falls back to `user@hostname` when blank.
 * @property initialCommand Optional command sent to the shell right after login, e.g. `tmux attach`.
 */
data class Host(
    val id: Long = 0,
    val label: String = "",
    val hostname: String,
    val port: Int = DEFAULT_SSH_PORT,
    val username: String,
    val auth: AuthMethod = AuthMethod.Password,
    val initialCommand: String? = null,
    val isFavorite: Boolean = false,
    val lastConnectedAt: Long? = null,
) {
    /** The name to show in the UI: the user's label if they set one, otherwise the address. */
    val displayName: String
        get() = label.ifBlank { address }

    /** `user@hostname`, with `:port` appended when it is not the default. */
    val address: String
        get() =
            buildString {
                append(username)
                append('@')
                append(hostname)
                if (port != DEFAULT_SSH_PORT) {
                    append(':')
                    append(port)
                }
            }

    companion object {
        const val DEFAULT_SSH_PORT = 22
    }
}
