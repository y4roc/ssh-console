package de.y4roc.sshconsole.session

import de.y4roc.sshconsole.core.model.HostKeyPrompt
import kotlinx.coroutines.CompletableDeferred

/**
 * Where a session is in its life.
 *
 * The three `Needs…` states are how the connection asks the UI a question: each carries the
 * `CompletableDeferred` the connection is parked on, so answering it is a single `complete()`
 * call and nothing has to poll.
 */
sealed interface SessionState {
    data object Connecting : SessionState

    /** The host uses password authentication and none has been entered yet. */
    data class NeedsPassword(
        val answer: CompletableDeferred<CharArray?>,
        val retry: Boolean = false,
    ) : SessionState

    /** The stored key is passphrase-protected. */
    data class NeedsPassphrase(
        val keyLabel: String,
        val answer: CompletableDeferred<CharArray?>,
        val retry: Boolean = false,
    ) : SessionState

    /** The host key is unknown or has changed; the user has to decide before the handshake continues. */
    data class NeedsHostKeyDecision(
        val prompt: HostKeyPrompt,
        val answer: CompletableDeferred<Boolean>,
    ) : SessionState

    data object Connected : SessionState

    /** The connection ended — cleanly or not. [message] is `null` for a normal logout. */
    data class Disconnected(
        val message: String?,
    ) : SessionState

    /** The connection never came up. */
    data class Failed(
        val message: String,
    ) : SessionState
}
