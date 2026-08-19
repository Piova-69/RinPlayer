package com.rinplayer.app.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.rinplayer.app.AppContainer
import com.rinplayer.app.R
import com.rinplayer.app.domain.model.Folder
import com.rinplayer.app.ui.settings.miuix.MiuixSettingsDialog
import com.rinplayer.app.ui.settings.miuix.MiuixSettingsTextButton
import com.rinplayer.app.ui.settings.miuix.MiuixSettingsTextField
import com.rinplayer.app.util.FolderCoverStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 文件夹操作三点菜单：重命名（仅应用内）+ 更换封面。
 */
@Composable
fun FolderMenu(
    folder: Folder,
    expanded: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showRename by remember { mutableStateOf(false) }
    var renameInput by remember { mutableStateOf(folder.displayTitle) }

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
}