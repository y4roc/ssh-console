package de.y4roc.sshconsole.ui.terminal

import android.view.KeyEvent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * The row of keys a phone keyboard does not have.
 *
 * Without `Esc`, `Ctrl` and the arrows within reach a terminal on a phone is close to unusable, so
 * this sits directly above the soft keyboard. `Ctrl` and `Alt` are sticky toggles rather than
 * chords — the terminal view reads them when the next character is typed, which is the only
 * workable way to produce `Ctrl+C` on a touch keyboard.
 */
@Composable
fun ExtraKeysRow(
    ctrlActive: Boolean,
    altActive: Boolean,
    onToggleCtrl: () -> Unit,
    onToggleAlt: () -> Unit,
    onKey: (keyCode: Int) -> Unit,
    onText: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showSecondRow by remember { mutableStateOf(false) }

    Surface(modifier = modifier.fillMaxWidth(), tonalElevation = 3.dp) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                KeyButton("ESC") { onKey(KeyEvent.KEYCODE_ESCAPE) }
                ToggleKey("CTRL", ctrlActive, onToggleCtrl)
                ToggleKey("ALT", altActive, onToggleAlt)
                KeyButton("TAB") { onKey(KeyEvent.KEYCODE_TAB) }
                KeyButton("←") { onKey(KeyEvent.KEYCODE_DPAD_LEFT) }
                KeyButton("↓") { onKey(KeyEvent.KEYCODE_DPAD_DOWN) }
                KeyButton("↑") { onKey(KeyEvent.KEYCODE_DPAD_UP) }
                KeyButton("→") { onKey(KeyEvent.KEYCODE_DPAD_RIGHT) }
                KeyButton("/") { onText("/") }
                KeyButton("|") { onText("|") }
                KeyButton("-") { onText("-") }
                KeyButton(if (showSecondRow) "▲" else "▼") { showSecondRow = !showSecondRow }
            }

            if (showSecondRow) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    KeyButton("HOME") { onKey(KeyEvent.KEYCODE_MOVE_HOME) }
                    KeyButton("END") { onKey(KeyEvent.KEYCODE_MOVE_END) }
                    KeyButton("PGUP") { onKey(KeyEvent.KEYCODE_PAGE_UP) }
                    KeyButton("PGDN") { onKey(KeyEvent.KEYCODE_PAGE_DOWN) }
                    KeyButton("DEL") { onKey(KeyEvent.KEYCODE_FORWARD_DEL) }
                    KeyButton("~") { onText("~") }
                    KeyButton("*") { onText("*") }
                    KeyButton("$") { onText("$") }
                    KeyButton("F1") { onKey(KeyEvent.KEYCODE_F1) }
                    KeyButton("F2") { onKey(KeyEvent.KEYCODE_F2) }
                    KeyButton("F3") { onKey(KeyEvent.KEYCODE_F3) }
                    KeyButton("F4") { onKey(KeyEvent.KEYCODE_F4) }
                    KeyButton("F5") { onKey(KeyEvent.KEYCODE_F5) }
                    KeyButton("F6") { onKey(KeyEvent.KEYCODE_F6) }
                    KeyButton("F7") { onKey(KeyEvent.KEYCODE_F7) }
                    KeyButton("F8") { onKey(KeyEvent.KEYCODE_F8) }
                    KeyButton("F9") { onKey(KeyEvent.KEYCODE_F9) }
                    KeyButton("F10") { onKey(KeyEvent.KEYCODE_F10) }
                    KeyButton("F11") { onKey(KeyEvent.KEYCODE_F11) }
                    KeyButton("F12") { onKey(KeyEvent.KEYCODE_F12) }
                }
            }
        }
    }
}

@Composable
private fun KeyButton(
    label: String,
    onClick: () -> Unit,
) {
    TextButton(onClick = onClick) {
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun ToggleKey(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = active,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelLarge) },
    )
}
