package de.y4roc.sshconsole.ui.keys

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import de.y4roc.sshconsole.R
import de.y4roc.sshconsole.core.ssh.SupportedGeneratedType

/** Collects the label, passphrase and biometric choice for a key that is being imported. */
@Composable
fun ImportKeyDialog(
    state: KeyImportState.Collecting,
    biometricsAvailable: Boolean,
    onCancel: () -> Unit,
    onConfirm: (label: String, passphrase: CharArray?, requireBiometric: Boolean) -> Unit,
) {
    var label by remember { mutableStateOf(state.label) }
    var passphrase by remember { mutableStateOf("") }
    var requireBiometric by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.keys_import_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text(stringResource(R.string.keys_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (state.needsPassphrase) {
                    OutlinedTextField(
                        value = passphrase,
                        onValueChange = { passphrase = it },
                        label = { Text(stringResource(R.string.keys_passphrase)) },
                        supportingText = { Text(stringResource(R.string.keys_passphrase_hint)) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                BiometricToggle(
                    checked = requireBiometric,
                    available = biometricsAvailable,
                    onCheckedChange = { requireBiometric = it },
                )

                state.error?.let { error ->
                    Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !state.working,
                onClick = {
                    onConfirm(label, passphrase.takeIf { it.isNotEmpty() }?.toCharArray(), requireBiometric)
                },
            ) {
                Text(stringResource(R.string.keys_import_action))
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

/** Collects the algorithm, label and biometric choice for a key generated on the device. */
@Composable
fun GenerateKeyDialog(
    biometricsAvailable: Boolean,
    onCancel: () -> Unit,
    onConfirm: (SupportedGeneratedType, String, Boolean) -> Unit,
) {
    var label by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(SupportedGeneratedType.ED25519) }
    var requireBiometric by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.keys_generate_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text(stringResource(R.string.keys_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                AlgorithmOption(
                    selected = type == SupportedGeneratedType.ED25519,
                    title = stringResource(R.string.keys_generate_ed25519),
                    subtitle = stringResource(R.string.keys_generate_ed25519_hint),
                    onSelect = { type = SupportedGeneratedType.ED25519 },
                )
                AlgorithmOption(
                    selected = type == SupportedGeneratedType.RSA_4096,
                    title = stringResource(R.string.keys_generate_rsa),
                    subtitle = stringResource(R.string.keys_generate_rsa_hint),
                    onSelect = { type = SupportedGeneratedType.RSA_4096 },
                )

                BiometricToggle(
                    checked = requireBiometric,
                    available = biometricsAvailable,
                    onCheckedChange = { requireBiometric = it },
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(type, label, requireBiometric) }) {
                Text(stringResource(R.string.keys_generate_action))
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@Composable
private fun AlgorithmOption(
    selected: Boolean,
    title: String,
    subtitle: String,
    onSelect: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().selectable(selected = selected, onClick = onSelect),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RadioButton(selected = selected, onClick = onSelect)
        Column {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun BiometricToggle(
    checked: Boolean,
    available: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.keys_biometric_toggle), style = MaterialTheme.typography.bodyLarge)
            Text(
                text =
                    stringResource(
                        if (available) R.string.keys_biometric_hint else R.string.keys_biometric_unavailable,
                    ),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Switch(checked = checked && available, enabled = available, onCheckedChange = onCheckedChange)
    }
}
