package com.rinplayer.app.ui.settings

import com.rinplayer.app.ui.LocalAnimationsEnabled
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.rinplayer.app.ui.settings.miuix.MiuixSettingsDetailScaffold
import com.rinplayer.app.ui.settings.miuix.MiuixSettingsHeader
import com.rinplayer.app.ui.settings.miuix.MiuixSettingsHomeScaffold
import com.rinplayer.app.ui.settings.miuix.MiuixSettingsPageGroupCard
import com.rinplayer.app.ui.settings.page.aboutSettingsContent
import com.rinplayer.app.ui.settings.page.diagnosticsSettingsContent
import com.rinplayer.app.ui.settings.page.generalSettingsContent
import com.rinplayer.app.ui.settings.page.motionSettingsContent
import com.rinplayer.app.ui.settings.page.personalizationSettingsContent
import com.rinplayer.app.ui.settings.page.playbackSettingsContent
import com.rinplayer.app.ui.settings.page.subtitleSettingsContent
import com.rinplayer.app.ui.settings.page.themeSettingsContent

/**
 * 设置页（照搬示例：首页分组卡片 + AnimatedContent 详情切换）。
 * 首页标题右侧为明暗一键切换按钮。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    isDarkTheme: Boolean = false,
    onThemeToggleRequest: (androidx.compose.ui.geometry.Offset, Float) -> Unit = { _, _ -> }
) {
    var activeSettingsPage by remember { mutableStateOf<RinSettingsPage?>(null) }
    val homeListState = rememberLazyListState()
    val homeTopAppBarState = rememberTopAppBarState()

    val animations = LocalAnimationsEnabled.current
    AnimatedContent(
        targetState = activeSettingsPage,
        transitionSpec = {
            if (animations) fadeIn(tween(200)) togetherWith fadeOut(tween(150))
            else EnterTransition.None togetherWith ExitTransition.None
        },
        label = "settings_page_transition"
    ) { page ->
        if (page == null) {
            MiuixSettingsHomeScaffold(
                listState = homeListState,
                topAppBarState = homeTopAppBarState,
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(stringResource(com.rinplayer.app.R.string.settings_title))
                        ThemeModeActionButton(
                            isDarkTheme = isDarkTheme,
                            onToggleRequest = onThemeToggleRequest
                        )
                    }
                }
            ) {
                SettingsHomePageGroups.forEachIndexed { groupIndex, pages ->
                    item(key = "settings_group_$groupIndex") {
                        MiuixSettingsPageGroupCard(
                            pages = pages,
                            onPageClick = { activeSettingsPage = it },
                            modifier = if (animations) Modifier.animateItem() else Modifier
                        )
                    }
                }
            }
        } else {
            val listState = rememberLazyListState()
            val topAppBarState = rememberTopAppBarState()
            MiuixSettingsDetailScaffold(
                title = stringResource(page.titleRes),
                onBack = { activeSettingsPage = null },
                listState = listState,
                topAppBarState = topAppBarState
            ) {
                item(key = "header") {
                    MiuixSettingsHeader(
                        icon = page.icon,
                        title = stringResource(page.titleRes),
                        description = stringResource(page.descriptionRes),
                        modifier = if (animations) Modifier.animateItem() else Modifier
                    )
                }
                when (page) {
                    RinSettingsPage.General -> generalSettingsContent()
                    RinSettingsPage.Theme -> themeSettingsContent()
                    RinSettingsPage.Personalization -> personalizationSettingsContent()
                    RinSettingsPage.Motion -> motionSettingsContent()
                    RinSettingsPage.Subtitle -> subtitleSettingsContent()
                    RinSettingsPage.Playback -> playbackSettingsContent()
                    RinSettingsPage.Diagnostics -> diagnosticsSettingsContent()
                    RinSettingsPage.About -> aboutSettingsContent()
                }
            }
        }
    }
}
