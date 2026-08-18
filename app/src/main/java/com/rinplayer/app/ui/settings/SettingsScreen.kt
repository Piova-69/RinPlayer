package com.rinplayer.app.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.MotionPhotosOn
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen() {
    var currentPage by remember { mutableStateOf<SettingsPageEntry?>(null) }

    if (currentPage == null) {
        Scaffold(
            topBar = { TopAppBar(title = { Text(stringResource(R.string.settings_title)) }) }
        ) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                SettingsPageEntry.entries.forEach { entry ->
                    item(key = entry.name) {
                        SettingsRow(
                            title = stringResource(entry.titleRes),
                            icon = entry.icon,
                            onClick = { currentPage = entry }
                        )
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

@Composable
fun SettingsRow(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(16.dp))
        Text(text = title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
}