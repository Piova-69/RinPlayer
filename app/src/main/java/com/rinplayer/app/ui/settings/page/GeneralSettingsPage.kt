package com.rinplayer.app.ui.settings.page

import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.rinplayer.app.AppContainer
import com.rinplayer.app.R
import com.rinplayer.app.ui.settings.components.SettingRow
import com.rinplayer.app.ui.settings.components.SettingSwitch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun GeneralSettingsPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings = AppContainer.settingsRepository

    val defaultScanUri by settings.defaultScanUriFlow.collectAsState(initial = "")
    val defaultScanUriName by settings.defaultScanUriNameFlow.collectAsState(initial = "")
    val animationsEnabled by settings.animationsEnabledFlow.collectAsState(initial = true)

    val folderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val folder = withContext(Dispatchers.IO) {
                    AppContainer.folderRepository.grantFolder(uri)
                }
                if (folder != null) {
                    settings.setDefaultScanUri(folder.rootUri, folder.displayName)
                }
            }
        }
    }

    SettingsPageScaffold(title = stringResource(R.string.settings_general), onBack = onBack) { modifier ->
        Column(modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            SettingRow(
                title = stringResource(R.string.setting_default_scan_path),
                subtitle = defaultScanUriName.ifBlank { stringResource(R.string.setting_default_scan_path_hint) },
                onClick = { folderPicker.launch(null) },
                trailing = {
                    Text(
                        text = if (defaultScanUri.isBlank()) stringResource(R.string.action_add) else "✓",
                        color = androidx.compose.material3.MaterialTheme.colorScheme.primary
                    )
                }
            )
            SettingSwitch(
                title = stringResource(R.string.setting_animations),
                checked = animationsEnabled,
                onCheckedChange = { scope.launch { settings.setAnimationsEnabled(it) } }
            )
        }
    }
}