package com.rinplayer.app.ui.settings.page

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.rinplayer.app.ui.components.performHapticFeedback

private val SettingsItemShape = RoundedCornerShape(18.dp)

/** 设置项点击热区（照搬示例 settingsItemClickable，带触觉反馈） */
@Composable
fun Modifier.settingsItemClickable(
    enabled: Boolean = true,
    onClick: () -> Unit
): Modifier {
    val context = LocalContext.current
    return this
        .clip(SettingsItemShape)
        .clickable(enabled = enabled, onClick = {
            context.performHapticFeedback()
            onClick()
        })
}

/**
 * 通用设置项行：图标 + 标题 + 简介副标题 + 尾部控件。
 * 照搬示例 AutoSettingSpecListItem 结构。
 */
@Composable
fun SettingsListItem(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    leadingContent: (@Composable () -> Unit)? = null,
    supportingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null
) {
    val clickableModifier = if (onClick == null) {
        modifier
    } else {
        modifier.settingsItemClickable(enabled = enabled, onClick = onClick)
    }
    ListItem(
        modifier = clickableModifier,
        leadingContent = leadingContent,
        headlineContent = {
            Text(
                text = title,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        supportingContent = supportingContent ?: (subtitle?.let { s ->
            {
                Text(
                    text = s,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }),
        trailingContent = trailingContent,
        colors = ListItemDefaults.colors(containerColor = Color.Transparent)
    )
}

/** 设置项分区内标题 */
@Composable
fun SettingsSectionTitle(
    title: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier.padding(horizontal = 8.dp, vertical = 4.dp)
    )
}