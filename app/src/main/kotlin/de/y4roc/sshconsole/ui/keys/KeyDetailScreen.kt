package de.y4roc.sshconsole.ui.keys

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.y4roc.sshconsole.R
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KeyDetailScreen(
    onBack: () -> Unit,
    viewModel: KeyDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var confirmDelete by remember { mutableStateOf(false) }
    var label by remember(state.key?.id) { mutableStateOf(state.key?.label.orEmpty()) }

    LaunchedEffect(state.key?.label) {
        state.key?.label?.let { label = it }
    }

    val copiedMessage = stringResource(R.string.key_detail_copied)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.key_detail_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back))
                    }
                },
                actions = {
                    IconButton(onClick = { confirmDelete = true }) {
                        Icon(Icons.Filled.Delete, stringResource(R.string.action_delete))
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        val key = state.key
        if (key == null) {
            if (!state.loading) {
                Text(
                    text = stringResource(R.string.key_detail_missing),
                    modifier = Modifier.padding(padding).padding(24.dp),
                )
            }
            return@Scaffold
        }

        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            OutlinedTextField(
                value = label,
                onValueChange = {
                    label = it
                    viewModel.rename(it)
                },
                label = { Text(stringResource(R.string.keys_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            LabelledValue(stringResource(R.string.key_detail_algorithm), key.type.displayName)
            LabelledValue(stringResource(R.string.key_detail_fingerprint), key.fingerprintSha256)
            LabelledValue(
                stringResource(R.string.key_detail_protection),
                stringResource(
                    if (key.requiresBiometricUnlock) {
                        R.string.key_detail_protection_biometric
                    } else {
                        R.string.key_detail_protection_keystore
                    },
                ),
            )

            Text(stringResource(R.string.key_detail_public_key), style = MaterialTheme.typography.titleSmall)
            Text(
                text = stringResource(R.string.key_detail_public_key_hint),
                style = MaterialTheme.typography.bodySmall,
            )
            Card(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = key.publicKeyOpenSsh,
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(12.dp),
                )
            }

            OutlinedButton(
                onClick = {
                    clipboard.setText(AnnotatedString(key.publicKeyOpenSsh))
                    scope.launch { snackbarHostState.showSnackbar(copiedMessage) }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Filled.ContentCopy, contentDescription = null)
                Text(stringResource(R.string.key_detail_copy), modifier = Modifier.padding(start = 8.dp))
            }

            OutlinedButton(
                onClick = {
                    val share =
                        Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, key.publicKeyOpenSsh)
                        }
                    context.startActivity(Intent.createChooser(share, null))
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Filled.Share, contentDescription = null)
                Text(stringResource(R.string.key_detail_share), modifier = Modifier.padding(start = 8.dp))
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.key_detail_delete_title)) },
            text = {
                Text(
                    if (state.hostsUsingKey > 0) {
                        pluralStringResource(
                            R.plurals.key_detail_delete_in_use,
                            state.hostsUsingKey,
                            state.hostsUsingKey,
                        )
                    } else {
                        stringResource(R.string.key_detail_delete_body)
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = { viewModel.delete(onBack) }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

@Composable
private fun LabelledValue(
    label: String,
    value: String,
) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace)
    }
}
