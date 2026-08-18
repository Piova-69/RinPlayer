package com.rinplayer.app.ui.settings.page

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.rinplayer.app.AppContainer
import com.rinplayer.app.R
import com.rinplayer.app.ui.settings.miuix.MiuixSettingsSectionCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 通用设置内容 */
fun LazyListScope.generalSettingsContent() {
    item(key = "general") {
        GeneralSettingsSection()
    }
}

@Composable
private fun GeneralSettingsSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings = AppContainer.settingsRepository

    val defaultScanUri by settings.defaultScanUriFlow.collectAsState(initial = "")
    val defaultScanUriName by settings.defaultScanUriNameFlow.collectAsState(initial = "")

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

    MiuixSettingsSectionCard {
        SettingsListItem(
            title = stringResource(R.string.setting_default_scan_path),
            subtitle = defaultScanUriName.ifBlank { stringResource(R.string.setting_default_scan_path_hint) },
            onClick = { folderPicker.launch(null) },
            trailingContent = {
                Text(
                    text = if (defaultScanUri.isBlank()) stringResource(R.string.action_add) else "✓",
                    color = androidx.compose.material3.MaterialTheme.colorScheme.primary
                )
            }
        )
    }
}