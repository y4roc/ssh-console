package de.y4roc.sshconsole.ui.hosts

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.y4roc.sshconsole.R
import de.y4roc.sshconsole.core.model.Host
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HostListScreen(
    onOpenSession: (String) -> Unit,
    onEditHost: (Long) -> Unit,
    onOpenKeys: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: HostListViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = onOpenKeys) {
                        Icon(Icons.Outlined.VpnKey, stringResource(R.string.keys_title))
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Filled.Settings, stringResource(R.string.settings_title))
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { onEditHost(0L) },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.hosts_add)) },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(bottom = 88.dp),
        ) {
            item {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = viewModel::onQueryChange,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    label = { Text(stringResource(R.string.hosts_quick_connect_label)) },
                    placeholder = { Text(stringResource(R.string.hosts_quick_connect_placeholder)) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                )
            }

            state.quickConnectTarget?.let { target ->
                item {
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.hosts_quick_connect_action, target.address)) },
                        leadingContent = { Icon(Icons.Filled.Terminal, contentDescription = null) },
                        modifier = Modifier.clickableItem { onOpenSession(viewModel.connect(target)) },
                    )
                    HorizontalDivider()
                }
            }

            if (state.openSessions.isNotEmpty()) {
                item { SectionHeader(stringResource(R.string.hosts_open_sessions)) }
                items(state.openSessions, key = { it.id }) { session ->
                    ListItem(
                        headlineContent = { Text(session.title) },
                        leadingContent = { Icon(Icons.Filled.Terminal, contentDescription = null) },
                        modifier = Modifier.clickableItem { onOpenSession(session.id) },
                    )
                }
                item { HorizontalDivider() }
            }

            if (state.hosts.isEmpty() && state.quickConnectTarget == null) {
                item { EmptyHosts() }
            }

            items(state.hosts, key = { it.id }) { host ->
                HostRow(
                    host = host,
                    onConnect = { scope.launch { viewModel.connect(host.id)?.let(onOpenSession) } },
                    onEdit = { onEditHost(host.id) },
                    onToggleFavorite = { viewModel.setFavorite(host.id, !host.isFavorite) },
                    onDelete = { viewModel.delete(host.id) },
                )
            }
        }
    }
}

@Composable
private fun HostRow(
    host: Host,
    onConnect: () -> Unit,
    onEdit: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit,
) {
    ListItem(
        headlineContent = { Text(host.displayName) },
        supportingContent = { Text(host.address) },
        leadingContent = {
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (host.isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                    contentDescription = stringResource(R.string.hosts_favorite),
                )
            }
        },
        trailingContent = {
            Column {
                IconButton(onClick = onEdit) {
                    Icon(Icons.Filled.Edit, stringResource(R.string.action_edit))
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, stringResource(R.string.action_delete))
                }
            }
        },
        modifier = Modifier.clickableItem(onConnect),
    )
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp),
    )
}

@Composable
private fun EmptyHosts() {
    Column(
        modifier = Modifier.fillMaxWidth().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(R.string.hosts_empty_title), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.hosts_empty_body), style = MaterialTheme.typography.bodyMedium)
    }
}

private fun Modifier.clickableItem(onClick: () -> Unit): Modifier = this.clickable(onClick = onClick)
