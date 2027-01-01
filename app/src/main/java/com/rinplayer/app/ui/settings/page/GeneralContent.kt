package com.rinplayer.app.ui.settings.page

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import com.rinplayer.app.AppContainer
import com.rinplayer.app.R
import com.rinplayer.app.ui.LocalFolderScan
import com.rinplayer.app.ui.initialScanLocation
import com.rinplayer.app.ui.settings.miuix.MiuixSettingsSectionCard

/** 通用设置内容 */
fun LazyListScope.generalSettingsContent() {
    item(key = "general") {
        GeneralSettingsSection()
    }
}

@Composable
private fun GeneralSettingsSection() {
    val scanner = LocalFolderScan.current
    val progress by scanner.progress.collectAsState()
    val scanning = progress != null
    val settings = AppContainer.settingsRepository

    val defaultScanUri by settings.defaultScanUriFlow.collectAsState(initial = "")
    val defaultScanUriName by settings.defaultScanUriNameFlow.collectAsState(initial = "")

    val folderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri -> if (uri != null) scanner.scan(uri, makeDefault = true) }

    MiuixSettingsSectionCard {
        SettingsListItem(
            title = stringResource(R.string.setting_default_scan_path),
            subtitle = defaultScanUriName.ifBlank { stringResource(R.string.setting_default_scan_path_hint) },
            onClick = { if (!scanning) folderPicker.launch(initialScanLocation(defaultScanUri)) },
            trailingContent = {
                Text(
                    text = when {
                        scanning -> stringResource(R.string.home_scanning)
                        defaultScanUri.isBlank() -> stringResource(R.string.action_add)
                        else -> "✓"
                    },
                    color = androidx.compose.material3.MaterialTheme.colorScheme.primary
                )
            }
        )
    }
}
