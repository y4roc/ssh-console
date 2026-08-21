package de.y4roc.sshconsole.core.model

/**
 * Parser for the quick-connect field on the host list.
 *
 * Accepts what people already have in their fingers: `host`, `user@host`, `user@host:port` and
 * `ssh://user@host:port`. IPv6 literals are accepted in brackets (`user@[::1]:22`).
 */
object QuickConnect {
    private const val SCHEME = "ssh://"

    /**
     * Parses [input] into an unsaved [Host], or returns `null` if it is not a usable target.
     *
     * @param defaultUsername used when the input carries no `user@` part.
     */
    fun parse(
        input: String,
        defaultUsername: String = "",
    ): Host? {
        var rest = input.trim()
        if (rest.isEmpty()) return null
        if (rest.startsWith(SCHEME, ignoreCase = true)) rest = rest.substring(SCHEME.length)
        if (rest.isEmpty()) return null

        val atIndex = rest.lastIndexOf('@')
        val username = if (atIndex >= 0) rest.substring(0, atIndex) else defaultUsername
        if (atIndex >= 0) rest = rest.substring(atIndex + 1)
        if (username.isBlank() || rest.isBlank()) return null

        val (hostname, port) = splitHostAndPort(rest) ?: return null
        if (hostname.isBlank()) return null

        return Host(hostname = hostname, port = port, username = username)
    }

    private fun splitHostAndPort(value: String): Pair<String, Int>? {
        if (value.startsWith('[')) {
            val closing = value.indexOf(']')
            if (closing < 0) return null
            val hostname = value.substring(1, closing)
            val remainder = value.substring(closing + 1)
            if (remainder.isEmpty()) return hostname to Host.DEFAULT_SSH_PORT
            if (!remainder.startsWith(':')) return null
            val port = parsePort(remainder.substring(1)) ?: return null
            return hostname to port
        }

        val colonIndex = value.indexOf(':')
        // A bare IPv6 literal has several colons and no port; treat it as a hostname.
        if (colonIndex < 0 || value.indexOf(':', colonIndex + 1) >= 0) {
            return value to Host.DEFAULT_SSH_PORT
        }
        val port = parsePort(value.substring(colonIndex + 1)) ?: return null
        return value.substring(0, colonIndex) to port
    }

    private fun parsePort(value: String): Int? = value.toIntOrNull()?.takeIf { it in 1..65535 }
}
