package de.y4roc.sshconsole.ui.terminal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import de.y4roc.sshconsole.R
import de.y4roc.sshconsole.core.model.HostKeyPrompt
import de.y4roc.sshconsole.session.SessionState

/** The dialogs a connection can raise: password, key passphrase, and the host key decision. */
@Composable
fun SessionPrompts(
    state: SessionState,
    viewModel: TerminalViewModel,
    onDismissed: () -> Unit,
) {
    when (state) {
        is SessionState.NeedsPassword ->
            SecretPrompt(
                title = stringResource(R.string.terminal_password_title),
                label = stringResource(R.string.terminal_password_label),
                error = if (state.retry) stringResource(R.string.terminal_password_retry) else null,
                onConfirm = viewModel::answerPassword,
                onCancel = {
                    viewModel.answerPassword(null)
                    onDismissed()
                },
            )

        is SessionState.NeedsPassphrase ->
            SecretPrompt(
                title = stringResource(R.string.terminal_passphrase_title, state.keyLabel),
                label = stringResource(R.string.keys_passphrase),
                error = if (state.retry) stringResource(R.string.terminal_passphrase_retry) else null,
                onConfirm = viewModel::answerPassphrase,
                onCancel = {
                    viewModel.answerPassphrase(null)
                    onDismissed()
                },
            )

        is SessionState.NeedsHostKeyDecision ->
            HostKeyDialog(
                prompt = state.prompt,
                onAccept = { viewModel.answerHostKey(true) },
                onReject = {
                    viewModel.answerHostKey(false)
                    onDismissed()
                },
            )

        else -> Unit
    }
}

@Composable
private fun SecretPrompt(
    title: String,
    label: String,
    error: String?,
    onConfirm: (CharArray) -> Unit,
    onCancel: () -> Unit,
) {
    var value by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    label = { Text(label) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(value.toCharArray()) }) {
                Text(stringResource(R.string.action_connect))
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

/**
 * Asks the user to vouch for a host key.
 *
 * A changed key is presented as a warning rather than a question: it is indistinguishable from an
 * interception, so both fingerprints are shown and accepting is worded as replacing what is stored.
 */
@Composable
private fun HostKeyDialog(
    prompt: HostKeyPrompt,
    onAccept: () -> Unit,
    onReject: () -> Unit,
) {
    val changed = prompt is HostKeyPrompt.Changed

    AlertDialog(
        onDismissRequest = onReject,
        title = {
            Text(
                stringResource(
                    if (changed) R.string.host_key_changed_title else R.string.host_key_unknown_title,
                ),
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    stringResource(
                        if (changed) R.string.host_key_changed_body else R.string.host_key_unknown_body,
                        "${prompt.hostname}:${prompt.port}",
                    ),
                )

                Column {
                    Text(
                        stringResource(R.string.host_key_offered, prompt.keyType),
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Text(
                        prompt.fingerprintSha256,
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }

                (prompt as? HostKeyPrompt.Changed)?.let { changedPrompt ->
                    Column {
                        Text(
                            stringResource(R.string.host_key_stored),
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Text(
                            changedPrompt.storedFingerprintSha256,
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Text(
                        stringResource(R.string.host_key_changed_warning),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onAccept) {
                Text(
                    stringResource(
                        if (changed) R.string.host_key_replace else R.string.host_key_trust,
                    ),
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onReject) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}
