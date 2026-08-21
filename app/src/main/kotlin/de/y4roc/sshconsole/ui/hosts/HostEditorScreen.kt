package de.y4roc.sshconsole.ui.hosts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.y4roc.sshconsole.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HostEditorScreen(
    onDone: () -> Unit,
    viewModel: HostEditorViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val saved by viewModel.saved.collectAsStateWithLifecycle()

    LaunchedEffect(saved) {
        if (saved) onDone()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(
                            if (state.isNew) R.string.host_editor_title_new else R.string.host_editor_title_edit,
                        ),
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onDone) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = state.form.label,
                onValueChange = { value -> viewModel.update { it.copy(label = value) } },
                label = { Text(stringResource(R.string.host_editor_label)) },
                supportingText = { Text(stringResource(R.string.host_editor_label_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                OutlinedTextField(
                    value = state.form.hostname,
                    onValueChange = { value -> viewModel.update { it.copy(hostname = value) } },
                    label = { Text(stringResource(R.string.host_editor_hostname)) },
                    singleLine = true,
                    modifier = Modifier.weight(2f),
                )
                OutlinedTextField(
                    value = state.form.port,
                    onValueChange = { value -> viewModel.update { it.copy(port = value.filter(Char::isDigit)) } },
                    label = { Text(stringResource(R.string.host_editor_port)) },
                    isError = state.form.portError != null,
                    supportingText = state.form.portError?.let { error -> { Text(error) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }

            OutlinedTextField(
                value = state.form.username,
                onValueChange = { value -> viewModel.update { it.copy(username = value) } },
                label = { Text(stringResource(R.string.host_editor_username)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            AuthPicker(state, viewModel)

            OutlinedTextField(
                value = state.form.initialCommand,
                onValueChange = { value -> viewModel.update { it.copy(initialCommand = value) } },
                label = { Text(stringResource(R.string.host_editor_initial_command)) },
                supportingText = { Text(stringResource(R.string.host_editor_initial_command_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Button(
                onClick = viewModel::save,
                enabled = state.canSave,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.action_save))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthPicker(
    state: HostEditorUiState,
    viewModel: HostEditorViewModel,
) {
    var expanded by remember { mutableStateOf(false) }
    val passwordLabel = stringResource(R.string.host_editor_auth_password)
    val selectedLabel = state.keys.firstOrNull { it.id == state.form.authKeyId }?.label ?: passwordLabel

    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(R.string.host_editor_auth)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier =
                Modifier
                    .fillMaxWidth()
                    .menuAnchor(androidx.compose.material3.MenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(passwordLabel) },
                onClick = {
                    viewModel.update { it.copy(authKeyId = null) }
                    expanded = false
                },
            )
            state.keys.forEach { key ->
                DropdownMenuItem(
                    text = { Text("${key.label} · ${key.type.displayName}") },
                    onClick = {
                        viewModel.update { it.copy(authKeyId = key.id) }
                        expanded = false
                    },
                )
            }
        }
    }
}
