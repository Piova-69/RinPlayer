package com.rinplayer.app.ui.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MotionPhotosOn
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.ui.graphics.vector.ImageVector
import com.rinplayer.app.R

/** 设置页条目（照搬示例 SettingsPage：标题 + 简介 + 图标） */
enum class RinSettingsPage(
    val titleRes: Int,
    val descriptionRes: Int,
    val icon: ImageVector
) {
    General(R.string.settings_general, R.string.settings_general_desc, Icons.Outlined.Settings),
    Theme(R.string.settings_theme, R.string.settings_theme_desc, Icons.Outlined.Palette),
    Personalization(R.string.settings_personalization, R.string.settings_personalization_desc, Icons.Outlined.Tune),
    Motion(R.string.settings_motion, R.string.settings_motion_desc, Icons.Outlined.MotionPhotosOn),
    Subtitle(R.string.settings_subtitle, R.string.settings_subtitle_desc, Icons.Outlined.Subtitles),
    Playback(R.string.settings_playback, R.string.settings_playback_desc, Icons.Outlined.PlayCircle),
    Diagnostics(R.string.settings_diagnostics, R.string.settings_diagnostics_desc, Icons.Outlined.BugReport),
    About(R.string.settings_about, R.string.settings_about_desc, Icons.Outlined.Info)
}

/** 设置首页分组（照搬示例分组结构） */
val SettingsHomePageGroups: List<List<RinSettingsPage>> = listOf(
    listOf(RinSettingsPage.Playback, RinSettingsPage.Subtitle),
    listOf(
        RinSettingsPage.Theme,
        RinSettingsPage.General,
        RinSettingsPage.Personalization,
        RinSettingsPage.Motion
    ),
    listOf(RinSettingsPage.Diagnostics, RinSettingsPage.About)
)