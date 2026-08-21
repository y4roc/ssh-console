package de.y4roc.sshconsole.ui.terminal

import android.view.KeyEvent
import android.view.MotionEvent
import android.view.inputmethod.InputMethodManager
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.getSystemService
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.termux.terminal.KeyHandler
import com.termux.terminal.TerminalSession
import com.termux.view.TerminalView
import com.termux.view.TerminalViewClient
import de.y4roc.sshconsole.R
import de.y4roc.sshconsole.core.data.settings.AppSettings
import de.y4roc.sshconsole.session.SessionState
import de.y4roc.sshconsole.session.TerminalSessionHandle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TerminalScreen(
    onBack: () -> Unit,
    viewModel: TerminalViewModel = hiltViewModel(),
) {
    val handle = viewModel.handle
    if (handle == null) {
        MissingSession(onBack)
        return
    }

    val state by viewModel.state.collectAsStateWithLifecycle()
    val title by viewModel.title.collectAsStateWithLifecycle()
    val fontSize by viewModel.fontSizeSp.collectAsStateWithLifecycle()

    var ctrlActive by remember { mutableStateOf(false) }
    var altActive by remember { mutableStateOf(false) }
    var terminalView by remember { mutableStateOf<TerminalView?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back))
                    }
                },
                actions = {
                    if (state is SessionState.Failed || state is SessionState.Disconnected) {
                        IconButton(onClick = viewModel::retry) {
                            Icon(Icons.Filled.Refresh, stringResource(R.string.terminal_reconnect))
                        }
                    }
                    IconButton(onClick = { terminalView?.showKeyboard() }) {
                        Icon(Icons.Filled.Keyboard, stringResource(R.string.terminal_show_keyboard))
                    }
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).imePadding()) {
            TerminalSurface(
                handle = handle,
                fontSizeSp = fontSize,
                ctrlActive = { ctrlActive },
                altActive = { altActive },
                onConsumeModifiers = {
                    ctrlActive = false
                    altActive = false
                },
                onFontSizeChange = viewModel::setFontSize,
                onViewCreated = { terminalView = it },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )

            ExtraKeysRow(
                ctrlActive = ctrlActive,
                altActive = altActive,
                onToggleCtrl = { ctrlActive = !ctrlActive },
                onToggleAlt = { altActive = !altActive },
                onKey = { keyCode ->
                    sendKeyCode(handle.terminal, keyCode, ctrlActive, altActive)
                    ctrlActive = false
                    altActive = false
                },
                onText = { text -> handle.send(text) },
            )
        }
    }

    SessionPrompts(state = state, viewModel = viewModel, onDismissed = onBack)
}

/**
 * Hosts the vendored [TerminalView].
 *
 * The view is a classic Android widget with its own IME, selection and scrolling behaviour, and
 * reusing it is exactly why the terminal handles `vim` and `htop` correctly — see THIRD_PARTY.md.
 */
@Composable
private fun TerminalSurface(
    handle: TerminalSessionHandle,
    fontSizeSp: Int,
    ctrlActive: () -> Boolean,
    altActive: () -> Boolean,
    onConsumeModifiers: () -> Unit,
    onFontSizeChange: (Int) -> Unit,
    onViewCreated: (TerminalView) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    val view =
        remember(handle.id) {
            TerminalView(context, null).apply {
                keepScreenOn = true
                setTerminalViewClient(
                    TerminalClient(
                        view = this,
                        ctrlActive = ctrlActive,
                        altActive = altActive,
                        onConsumeModifiers = onConsumeModifiers,
                        onFontSizeChange = onFontSizeChange,
                    ),
                )
                attachSession(handle.terminal)
            }
        }

    DisposableEffect(view) {
        handle.onScreenUpdated = { view.onScreenUpdated() }
        onViewCreated(view)
        onDispose { handle.onScreenUpdated = null }
    }

    AndroidView(
        factory = { view },
        update = { it.setTextSize(fontSizeSp) },
        modifier = modifier,
    )
}

/** Translates a special key into the escape sequence the remote terminal expects. */
private fun sendKeyCode(
    session: TerminalSession,
    keyCode: Int,
    ctrl: Boolean,
    alt: Boolean,
) {
    val emulator = session.emulator ?: return
    var mod = 0
    if (ctrl) mod = mod or KeyHandler.KEYMOD_CTRL
    if (alt) mod = mod or KeyHandler.KEYMOD_ALT
    val code =
        KeyHandler.getCode(
            keyCode,
            mod,
            emulator.isCursorKeysApplicationMode,
            emulator.isKeypadApplicationMode,
        ) ?: return
    session.write(code)
}

/**
 * Bridges the terminal view's input callbacks.
 *
 * The sticky Ctrl/Alt state lives in the composable and is read here through the lambdas, then
 * cleared once a character has consumed it — the same one-shot behaviour a hardware modifier has.
 */
private class TerminalClient(
    private val view: TerminalView,
    private val ctrlActive: () -> Boolean,
    private val altActive: () -> Boolean,
    private val onConsumeModifiers: () -> Unit,
    private val onFontSizeChange: (Int) -> Unit,
) : TerminalViewClient {
    private var fontSizeSp = AppSettings.DEFAULT_FONT_SIZE_SP

    override fun onScale(scale: Float): Float {
        if (scale < MIN_SCALE || scale > MAX_SCALE) {
            val changed = if (scale > 1f) fontSizeSp + 1 else fontSizeSp - 1
            fontSizeSp = changed.coerceIn(AppSettings.MIN_FONT_SIZE_SP, AppSettings.MAX_FONT_SIZE_SP)
            view.setTextSize(fontSizeSp)
            onFontSizeChange(fontSizeSp)
        }
        return 1f
    }

    override fun onSingleTapUp(e: MotionEvent?) {
        view.showKeyboard()
    }

    override fun shouldBackButtonBeMappedToEscape(): Boolean = false

    override fun shouldEnforceCharBasedInput(): Boolean = true

    override fun shouldUseCtrlSpaceWorkaround(): Boolean = false

    override fun isTerminalViewSelected(): Boolean = true

    override fun copyModeChanged(copyMode: Boolean) = Unit

    override fun onKeyDown(
        keyCode: Int,
        e: KeyEvent?,
        session: TerminalSession?,
    ): Boolean = false

    override fun onKeyUp(
        keyCode: Int,
        e: KeyEvent?,
    ): Boolean = false

    override fun onLongPress(event: MotionEvent?): Boolean = false

    override fun readControlKey(): Boolean = ctrlActive()

    override fun readAltKey(): Boolean = altActive()

    override fun readShiftKey(): Boolean = false

    override fun readFnKey(): Boolean = false

    override fun onCodePoint(
        codePoint: Int,
        ctrlDown: Boolean,
        session: TerminalSession?,
    ): Boolean {
        if (ctrlActive() || altActive()) onConsumeModifiers()
        return false
    }

    override fun onEmulatorSet() = Unit

    override fun logError(
        tag: String?,
        message: String?,
    ) = Unit

    override fun logWarn(
        tag: String?,
        message: String?,
    ) = Unit

    override fun logInfo(
        tag: String?,
        message: String?,
    ) = Unit

    override fun logDebug(
        tag: String?,
        message: String?,
    ) = Unit

    override fun logVerbose(
        tag: String?,
        message: String?,
    ) = Unit

    override fun logStackTraceWithMessage(
        tag: String?,
        message: String?,
        e: Exception?,
    ) = Unit

    override fun logStackTrace(
        tag: String?,
        e: Exception?,
    ) = Unit

    private companion object {
        const val MIN_SCALE = 0.9f
        const val MAX_SCALE = 1.1f
    }
}

@Composable
private fun MissingSession(onBack: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().padding(24.dp)) {
        Text(stringResource(R.string.terminal_session_gone))
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back))
        }
    }
}

/**
 * Brings the soft keyboard up.
 *
 * The vendored view has no helper for this — it only shows the keyboard on its own tap handling —
 * so the toolbar button and the tap-to-type behaviour both go through here.
 */
private fun TerminalView.showKeyboard() {
    requestFocus()
    context.getSystemService<InputMethodManager>()?.showSoftInput(this, InputMethodManager.SHOW_IMPLICIT)
}
