package com.rinplayer.app.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import com.rinplayer.app.AppContainer
import com.rinplayer.app.R
import com.rinplayer.app.domain.model.Folder
import com.rinplayer.app.ui.LocalFolderScan
import com.rinplayer.app.ui.settings.miuix.MiuixSettingsDialog
import com.rinplayer.app.ui.settings.miuix.MiuixSettingsTextButton
import com.rinplayer.app.ui.settings.miuix.MiuixSettingsTextField
import com.rinplayer.app.util.FolderCoverStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 文件夹操作三点菜单：刷新、重命名（仅应用内）+ 更换封面 + 删除（仅应用内）。
 */
@Composable
fun FolderMenu(
    folder: Folder,
    expanded: Boolean,
    onDismiss: () -> Unit,
    onDeleted: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showRename by remember { mutableStateOf(false) }
    var renameInput by remember { mutableStateOf(folder.displayTitle) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val coverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                scope.launch {
                    val saved = withContext(Dispatchers.IO) {
                        FolderCoverStorage.importFromUri(context, uri, folder.id)
                    }
                    if (saved != null) {
                        AppContainer.folderRepository.setCoverUri(folder.id, saved.toString())
                    }
                }
            }
        }
    )

    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss
    ) {
        val scanner = LocalFolderScan.current
        val progress by scanner.progress.collectAsState()
        DropdownMenuItem(
            text = { Text(stringResource(R.string.action_refresh)) },
            enabled = progress == null,
            onClick = {
                onDismiss()
                scanner.refresh(folder.id)
            }
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.action_rename)) },
            onClick = {
                renameInput = folder.displayTitle
                showRename = true
                onDismiss()
            }
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.folder_change_cover)) },
            onClick = {
                onDismiss()
                coverPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            }
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.action_delete)) },
            onClick = {
                showDeleteConfirm = true
                onDismiss()
            }
        )
    }

    if (showRename) {
        MiuixSettingsDialog(
            onDismissRequest = { showRename = false },
            confirmButton = {
                MiuixSettingsTextButton(
                    onClick = {
                        val trimmed = renameInput.trim()
                        if (trimmed.isNotEmpty()) {
                            scope.launch {
                                AppContainer.folderRepository.setCustomName(folder.id, trimmed)
                            }
                        }
                        showRename = false
                    }
                ) {
                    Text(stringResource(R.string.action_confirm))
                }
            },
            title = { Text(stringResource(R.string.action_rename)) },
            text = {
                MiuixSettingsTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    singleLine = true
                )
            }
        )
    }

    if (showDeleteConfirm) {
        MiuixSettingsDialog(
            onDismissRequest = { showDeleteConfirm = false },
            confirmButton = {
                MiuixSettingsTextButton(
                    onClick = {
                        showDeleteConfirm = false
                        scope.launch {
                            val entity = com.rinplayer.app.data.db.entity.FolderEntity(
                                id = folder.id,
                                rootUri = folder.rootUri,
                                displayName = folder.displayName,
                                grantedAt = folder.grantedAt
                            )
                            AppContainer.folderRepository.removeFolder(entity)
                            onDeleted()
                        }
                    }
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                MiuixSettingsTextButton(
                    onClick = { showDeleteConfirm = false }
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
            title = { Text(stringResource(R.string.folder_delete_title)) },
            text = {
                Column {
                    Text(stringResource(R.string.folder_delete_confirm))
                    androidx.compose.foundation.layout.Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.folder_delete_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        )
    }
}
