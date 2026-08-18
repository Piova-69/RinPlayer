package com.rinplayer.app.ui.settings.page

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.rinplayer.app.AppContainer
import com.rinplayer.app.R
import com.rinplayer.app.ui.settings.components.SettingSwitch
import kotlinx.coroutines.launch

@Composable
fun ThemeSettingsPage(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val settings = AppContainer.settingsRepository
    val followSystemDark by settings.followSystemDarkFlow.collectAsState(initial = true)
    val forceDark by settings.forceDarkFlow.collectAsState(initial = false)
    val dynamicColor by settings.dynamicColorFlow.collectAsState(initial = true)
    val seedColor by settings.seedColorFlow.collectAsState(initial = "1B5E20")

    var showSeedDialog by remember { mutableStateOf(false) }
    var seedInput by remember { mutableStateOf(seedColor) }

    SettingsPageScaffold(title = stringResource(R.string.settings_theme), onBack = onBack) { modifier ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            SettingSwitch(
                title = stringResource(R.string.setting_follow_system_dark),
                checked = followSystemDark,
                onCheckedChange = { scope.launch { settings.setFollowSystemDark(it) } }
            )
            SettingSwitch(
                title = stringResource(R.string.setting_force_dark),
                checked = forceDark,
                onCheckedChange = { scope.launch { settings.setForceDark(it) } }
            )
            SettingSwitch(
                title = stringResource(R.string.setting_dynamic_color),
                checked = dynamicColor,
                onCheckedChange = { scope.launch { settings.setDynamicColor(it) } }
            )
            com.rinplayer.app.ui.settings.components.SettingRow(
                title = stringResource(R.string.setting_seed_color),
                subtitle = "#$seedColor",
                onClick = { seedInput = seedColor; showSeedDialog = true },
                trailing = {
                    Text(
                        text = "#$seedColor",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            )
        }
    }

    if (showSeedDialog) {
        AlertDialog(
            onDismissRequest = { showSeedDialog = false },
            title = { Text(stringResource(R.string.setting_seed_color)) },
            text = {
                OutlinedTextField(
                    value = seedInput,
                    onValueChange = { seedInput = it },
                    placeholder = { Text(stringResource(R.string.setting_seed_color_hint)) }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val cleaned = seedInput.removePrefix("#").trim()
                    if (cleaned.matches(Regex("^[0-9a-fA-F]{6}$"))) {
                        scope.launch { settings.setSeedColor(cleaned) }
                        showSeedDialog = false
                    }
                }) {
                    Text(stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSeedDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}