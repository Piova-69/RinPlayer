package com.rinplayer.app.ui.settings.page

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import com.rinplayer.app.ui.settings.miuix.MiuixSettingsChoiceRow
import com.rinplayer.app.ui.settings.miuix.MiuixSettingsDialog
import com.rinplayer.app.ui.settings.miuix.MiuixSettingsTextButton
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.rinplayer.app.R

/** 单选选择对话框（照搬示例 MiuixSettingsChoiceRow 用法） */
@Composable
fun ChoiceRowDialog(
    title: String,
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    MiuixSettingsDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            MiuixSettingsTextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        },
        title = { Text(title) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                options.forEach { (value, label) ->
                    MiuixSettingsChoiceRow(
                        title = label,
                        selected = selected == value,
                        onClick = {
                            onSelect(value)
                            onDismiss()
                        }
                    )
                }
            }
        }
    )
}