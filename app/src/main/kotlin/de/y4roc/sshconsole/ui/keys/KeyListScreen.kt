package de.y4roc.sshconsole.ui.keys

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.y4roc.sshconsole.R
import de.y4roc.sshconsole.core.model.SshKey

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KeyListScreen(
    onOpenKey: (Long) -> Unit,
    onBack: () -> Unit,
    viewModel: KeyListViewModel = hiltViewModel(),
) {
    val keys by viewModel.keys.collectAsStateWithLifecycle()
    val importState by viewModel.importState.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val clipboard = LocalClipboardManager.current

    var showAddSheet by remember { mutableStateOf(false) }
    var showGenerateDialog by remember { mutableStateOf(false) }

    // Any MIME type: OpenSSH key files usually have no extension, so restricting it would hide them.
    val filePicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let(viewModel::startImportFromFile)
        }

    LaunchedEffect(message) {
        message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.dismissMessage()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.keys_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back))
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddSheet = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.keys_add)) },
            )
        },
    ) { padding ->
        if (keys.isEmpty()) {
            EmptyKeys(Modifier.padding(padding))
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(padding)) {
                items(keys, key = { it.id }) { key ->
                    KeyRow(key = key, onOpen = { onOpenKey(key.id) }, onDelete = { viewModel.delete(key.id) })
                }
            }
        }
    }

    if (showAddSheet) {
        AddKeyDialog(
            onDismiss = { showAddSheet = false },
            onPickFile = {
                showAddSheet = false
                filePicker.launch(arrayOf("*/*"))
            },
            onPaste = {
                showAddSheet = false
                clipboard.getText()?.text?.let(viewModel::startImportFromText)
            },
            onGenerate = {
                showAddSheet = false
                showGenerateDialog = true
            },
        )
    }

    (importState as? KeyImportState.Collecting)?.let { collecting ->
        ImportKeyDialog(
            state = collecting,
            biometricsAvailable = viewModel.biometricsAvailable,
            onCancel = viewModel::cancelImport,
            onConfirm = viewModel::completeImport,
        )
    }

    if (showGenerateDialog) {
        GenerateKeyDialog(
            biometricsAvailable = viewModel.biometricsAvailable,
            onCancel = { showGenerateDialog = false },
            onConfirm = { type, label, biometric ->
                viewModel.generate(type, label, biometric)
                showGenerateDialog = false
            },
        )
    }
}

@Composable
private fun KeyRow(
    key: SshKey,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    ListItem(
        headlineContent = { Text(key.label) },
        supportingContent = {
            Text(key.fingerprintSha256, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        overlineContent = { Text(key.type.displayName) },
        leadingContent = {
            Icon(
                imageVector = if (key.requiresBiometricUnlock) Icons.Filled.Fingerprint else Icons.Outlined.VpnKey,
                contentDescription = null,
            )
        },
        trailingContent = {
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, stringResource(R.string.action_delete))
            }
        },
        modifier = Modifier.clickable(onClick = onOpen),
    )
}

@Composable
private fun EmptyKeys(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(R.string.keys_empty_title), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.keys_empty_body), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun AddKeyDialog(
    onDismiss: () -> Unit,
    onPickFile: () -> Unit,
    onPaste: () -> Unit,
    onGenerate: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.keys_add)) },
        text = {
            Column {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.keys_add_from_file)) },
                    supportingContent = { Text(stringResource(R.string.keys_add_from_file_hint)) },
                    leadingContent = { Icon(Icons.Filled.FileOpen, contentDescription = null) },
                    modifier = Modifier.clickable(onClick = onPickFile),
                )
                ListItem(
                    headlineContent = { Text(stringResource(R.string.keys_add_from_clipboard)) },
                    leadingContent = { Icon(Icons.Filled.ContentPaste, contentDescription = null) },
                    modifier = Modifier.clickable(onClick = onPaste),
                )
                ListItem(
                    headlineContent = { Text(stringResource(R.string.keys_add_generate)) },
                    supportingContent = { Text(stringResource(R.string.keys_add_generate_hint)) },
                    leadingContent = { Icon(Icons.Outlined.VpnKey, contentDescription = null) },
                    modifier = Modifier.clickable(onClick = onGenerate),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}
