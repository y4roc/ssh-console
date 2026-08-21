package de.y4roc.sshconsole.ui.navigation

/** Every destination in the app, in one place so route strings are never spelled out twice. */
object Routes {
    const val HOSTS = "hosts"
    const val KEYS = "keys"
    const val SETTINGS = "settings"

    const val ARG_HOST_ID = "hostId"
    const val ARG_KEY_ID = "keyId"
    const val ARG_SESSION_ID = "sessionId"

    const val HOST_EDITOR = "host/{$ARG_HOST_ID}"
    const val KEY_DETAIL = "key/{$ARG_KEY_ID}"
    const val TERMINAL = "terminal/{$ARG_SESSION_ID}"

    /** `id` of `0` opens the editor on a new host. */
    fun hostEditor(id: Long) = "host/$id"

    fun keyDetail(id: Long) = "key/$id"

    fun terminal(sessionId: String) = "terminal/$sessionId"
}
