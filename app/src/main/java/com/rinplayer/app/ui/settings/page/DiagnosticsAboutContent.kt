package com.rinplayer.app.ui.settings.page

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.rinplayer.app.BuildConfig
import com.rinplayer.app.R
import com.rinplayer.app.ui.settings.miuix.MiuixSettingsSectionCard
import com.rinplayer.app.util.DiagLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 诊断日志内容 */
fun LazyListScope.diagnosticsSettingsContent() {
    item(key = "diagnostics") {
        DiagnosticsSection()
    }
}

@Composable
private fun DiagnosticsSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var content by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var showCrash by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val text = if (showCrash) {
                    withContext(Dispatchers.IO) { DiagLog.readCrashes(context) }
                } else {
                    withContext(Dispatchers.IO) { DiagLog.readAll(context) }
                }
                val ok = withContext(Dispatchers.IO) { DiagLog.export(context, uri, text) }
                if (ok) {
                    content = text
                }
            }
        }
    }

    MiuixSettingsSectionCard {
        Column(modifier = Modifier.fillMaxWidth()) {
            SettingsListItem(
                title = stringResource(R.string.diag_view_runtime),
                subtitle = stringResource(R.string.diag_view_runtime_desc),
                onClick = {
                    loading = true
                    showCrash = false
                    scope.launch {
                        content = withContext(Dispatchers.IO) { DiagLog.readAll(context) }
                        loading = false
                    }
                }
            )
            SettingsListItem(
                title = stringResource(R.string.diag_view_crash),
                subtitle = stringResource(R.string.diag_view_crash_desc),
                onClick = {
                    loading = true
                    showCrash = true
                    scope.launch {
                        content = withContext(Dispatchers.IO) { DiagLog.readCrashes(context) }
                        loading = false
                    }
                }
            )
            SettingsListItem(
                title = stringResource(R.string.diag_export),
                subtitle = stringResource(R.string.diag_export_desc),
                onClick = {
                    val name = if (showCrash) "rin_crash.txt" else "rin_diag.txt"
                    exportLauncher.launch(name)
                }
            )
            if (loading) {
                Text(
                    text = stringResource(R.string.loading),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            } else if (content.isNotBlank()) {
                Text(
                    text = content,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }
    }
}

/** 关于内容 */
fun LazyListScope.aboutSettingsContent() {
    item(key = "about") {
        AboutSection()
    }
}

@Composable
private fun AboutSection() {
    MiuixSettingsSectionCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineMedium
            )
            androidx.compose.foundation.layout.Spacer(Modifier.padding(8.dp))
            Text(
                text = stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            androidx.compose.foundation.layout.Spacer(Modifier.padding(16.dp))
            Text(
                text = stringResource(R.string.about_description),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}