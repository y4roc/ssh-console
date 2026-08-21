package de.y4roc.sshconsole.session

import android.util.Log
import com.termux.terminal.TerminalSession
import com.termux.terminal.TerminalSessionClient

/**
 * The logging half of [TerminalSessionClient], which every implementation would otherwise repeat.
 *
 * Vendored Termux code logs freely, so these go to `Log` at their own level and nothing more —
 * in particular nothing here ever sees key material, which lives entirely in `core:data`.
 */
abstract class TerminalLogClient : TerminalSessionClient {
    override fun logError(
        tag: String?,
        message: String?,
    ) {
        Log.e(tag ?: TAG, message.orEmpty())
    }

    override fun logWarn(
        tag: String?,
        message: String?,
    ) {
        Log.w(tag ?: TAG, message.orEmpty())
    }

    override fun logInfo(
        tag: String?,
        message: String?,
    ) {
        Log.i(tag ?: TAG, message.orEmpty())
    }

    override fun logDebug(
        tag: String?,
        message: String?,
    ) {
        Log.d(tag ?: TAG, message.orEmpty())
    }

    override fun logVerbose(
        tag: String?,
        message: String?,
    ) {
        Log.v(tag ?: TAG, message.orEmpty())
    }

    override fun logStackTraceWithMessage(
        tag: String?,
        message: String?,
        e: Exception?,
    ) {
        Log.e(tag ?: TAG, message.orEmpty(), e)
    }

    override fun logStackTrace(
        tag: String?,
        e: Exception?,
    ) {
        Log.e(tag ?: TAG, "", e)
    }

    override fun onTerminalCursorStateChange(state: Boolean) = Unit

    override fun getTerminalCursorStyle(): Int? = null

    override fun onTitleChanged(changedSession: TerminalSession?) = Unit

    override fun onColorsChanged(changedSession: TerminalSession?) = Unit

    private companion object {
        const val TAG = "Terminal"
    }
}
