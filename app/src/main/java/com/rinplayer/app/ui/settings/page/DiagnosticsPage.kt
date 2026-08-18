package com.rinplayer.app.ui.settings.page

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.rinplayer.app.R
import com.rinplayer.app.util.DiagLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 诊断页：查看/导出运行日志与崩溃日志，用于真机问题定位。
 */
@Composable
fun DiagnosticsPage(onBack: () -> Unit) {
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
                    content = "导出成功"
                }
            }
        }
    }

    SettingsPageScaffold(title = "诊断日志", onBack = onBack) { modifier ->
        Column(modifier = modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Column {
                    Button(
                        onClick = {
                            loading = true
                            showCrash = false
                            scope.launch {
                                content = withContext(Dispatchers.IO) { DiagLog.readAll(context) }
                                loading = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("查看运行日志")
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            loading = true
                            showCrash = true
                            scope.launch {
                                content = withContext(Dispatchers.IO) { DiagLog.readCrashes(context) }
                                loading = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("查看崩溃日志")
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            val name = if (showCrash) "rin_crash.txt" else "rin_diag.txt"
                            exportLauncher.launch(name)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("导出当前日志")
                    }
                }
            }
            if (loading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("加载中…")
                }
            } else {
                Text(
                    text = content,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp)
                )
            }
        }
    }
}