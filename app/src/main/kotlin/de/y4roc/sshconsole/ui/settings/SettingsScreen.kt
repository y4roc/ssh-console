package de.y4roc.sshconsole.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.y4roc.sshconsole.R
import de.y4roc.sshconsole.core.data.settings.AppSettings
import de.y4roc.sshconsole.core.data.settings.ThemePreference

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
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
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SectionTitle(stringResource(R.string.settings_appearance))
            ThemePreference.entries.forEach { theme ->
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .selectable(selected = settings.theme == theme, onClick = { viewModel.setTheme(theme) }),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = settings.theme == theme, onClick = { viewModel.setTheme(theme) })
                    Text(stringResource(theme.labelRes()))
                }
            }

            Text(stringResource(R.string.settings_font_size, settings.terminalFontSizeSp))
            Slider(
                value = settings.terminalFontSizeSp.toFloat(),
                onValueChange = { viewModel.setFontSize(it.toInt()) },
                valueRange = AppSettings.MIN_FONT_SIZE_SP.toFloat()..AppSettings.MAX_FONT_SIZE_SP.toFloat(),
            )

            SectionTitle(stringResource(R.string.settings_connection))
            OutlinedTextField(
                value = settings.defaultUsername,
                onValueChange = viewModel::setDefaultUsername,
                label = { Text(stringResource(R.string.settings_default_username)) },
                supportingText = { Text(stringResource(R.string.settings_default_username_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Text(stringResource(R.string.settings_keep_alive, settings.keepAliveSeconds))
            Text(
                stringResource(R.string.settings_keep_alive_hint),
                style = MaterialTheme.typography.bodySmall,
            )
            Slider(
                value = settings.keepAliveSeconds.toFloat(),
                onValueChange = { viewModel.setKeepAlive(it.toInt()) },
                valueRange = 0f..MAX_KEEP_ALIVE_SECONDS,
            )

            SectionTitle(stringResource(R.string.settings_privacy))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.settings_block_screenshots))
                    Text(
                        stringResource(R.string.settings_block_screenshots_hint),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Switch(checked = settings.blockScreenshots, onCheckedChange = viewModel::setBlockScreenshots)
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
}

private fun ThemePreference.labelRes(): Int =
    when (this) {
        ThemePreference.SYSTEM -> R.string.settings_theme_system
        ThemePreference.LIGHT -> R.string.settings_theme_light
        ThemePreference.DARK -> R.string.settings_theme_dark
    }

private const val MAX_KEEP_ALIVE_SECONDS = 300f
