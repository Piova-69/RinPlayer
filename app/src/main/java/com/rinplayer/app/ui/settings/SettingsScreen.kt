package com.rinplayer.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.MotionPhotosOn
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.rinplayer.app.R
import com.rinplayer.app.ui.settings.page.AboutPage
import com.rinplayer.app.ui.settings.page.DiagnosticsPage
import com.rinplayer.app.ui.settings.page.GeneralSettingsPage
import com.rinplayer.app.ui.settings.page.MotionSettingsPage
import com.rinplayer.app.ui.settings.page.PersonalizationPage
import com.rinplayer.app.ui.settings.page.PlaybackSettingsPage
import com.rinplayer.app.ui.settings.page.SubtitleSettingsPage
import com.rinplayer.app.ui.settings.page.ThemeSettingsPage

private enum class SettingsPageEntry(val titleRes: Int, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    General(R.string.settings_general, Icons.Outlined.Settings),
    Theme(R.string.settings_theme, Icons.Outlined.Palette),
    Personalization(R.string.settings_personalization, Icons.Outlined.Settings),
    Motion(R.string.settings_motion, Icons.Outlined.MotionPhotosOn),
    Subtitle(R.string.settings_subtitle, Icons.Outlined.Subtitles),
    Playback(R.string.settings_playback, Icons.Outlined.PlayCircle),
    Diagnostics(R.string.settings_diagnostics, Icons.Outlined.BugReport),
    About(R.string.settings_about, Icons.Outlined.Info)
}

/** 设置分组（照搬示例 Miuix 分组结构） */
private val settingsGroups: List<List<SettingsPageEntry>> = listOf(
    listOf(SettingsPageEntry.Playback, SettingsPageEntry.Subtitle),
    listOf(SettingsPageEntry.Theme, SettingsPageEntry.General, SettingsPageEntry.Personalization, SettingsPageEntry.Motion),
    listOf(SettingsPageEntry.Diagnostics, SettingsPageEntry.About)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen() {
    var currentPage by remember { mutableStateOf<SettingsPageEntry?>(null) }

    if (currentPage == null) {
        Scaffold(
            topBar = {
                LargeTopAppBar(
                    title = { Text(stringResource(R.string.settings_title)) },
                    colors = TopAppBarDefaults.largeTopAppBarColors(
                        containerColor = Color.Transparent
                    )
                )
            }
        ) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                settingsGroups.forEach { group ->
                    item(key = "group_${group.first().name}") {
                        ElevatedCard(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.elevatedCardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.58f)
                            ),
                            elevation = CardDefaults.elevatedCardElevation(defaultElevation = 0.dp)
                        ) {
                            Column {
                                group.forEachIndexed { index, entry ->
                                    SettingsPageRow(
                                        icon = entry.icon,
                                        title = stringResource(entry.titleRes),
                                        onClick = { currentPage = entry }
                                    )
                                    if (index < group.lastIndex) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(start = 72.dp, end = 16.dp),
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    } else {
        when (currentPage) {
            SettingsPageEntry.General -> GeneralSettingsPage(onBack = { currentPage = null })
            SettingsPageEntry.Theme -> ThemeSettingsPage(onBack = { currentPage = null })
            SettingsPageEntry.Personalization -> PersonalizationPage(onBack = { currentPage = null })
            SettingsPageEntry.Motion -> MotionSettingsPage(onBack = { currentPage = null })
            SettingsPageEntry.Subtitle -> SubtitleSettingsPage(onBack = { currentPage = null })
            SettingsPageEntry.Playback -> PlaybackSettingsPage(onBack = { currentPage = null })
            SettingsPageEntry.Diagnostics -> DiagnosticsPage(onBack = { currentPage = null })
            SettingsPageEntry.About -> AboutPage(onBack = { currentPage = null })
            null -> Unit
        }
    }
}

/** 设置分组页行（照搬示例 MiuixSettingsPageRow） */
@Composable
private fun SettingsPageRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 76.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.86f),
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.width(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.64f)
        )
    }
}