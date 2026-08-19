package com.rinplayer.app.ui.settings.page

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.rinplayer.app.R
import com.rinplayer.app.ui.components.HsvPicker
import com.rinplayer.app.ui.settings.miuix.MiuixSettingsButton
import com.rinplayer.app.ui.settings.miuix.MiuixSettingsDialog
import com.rinplayer.app.ui.settings.miuix.MiuixSettingsOutlinedButton
import java.util.Locale

/** 颜色取色器对话框（照搬示例 ColorPickerDialog 核心：HSV 滑杆 + 预览） */
@Composable
fun ColorPickerDialog(
    currentHex: String,
    onDismiss: () -> Unit,
    onColorSelected: (String) -> Unit
) {
    var pickedHex by remember(currentHex) { mutableStateOf(currentHex) }

    MiuixSettingsDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            MiuixSettingsButton(
                onClick = {
                    onColorSelected(pickedHex.uppercase(Locale.ROOT))
                    onDismiss()
                }
            ) {
                Text(stringResource(R.string.color_apply))
            }
        },
        dismissButton = {
            MiuixSettingsOutlinedButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
        title = { Text(stringResource(R.string.color_picker_title)) },
        text = {
            HsvPicker(
                initialHex = currentHex,
                onColorChanged = { pickedHex = it }
            )
        }
    )
}