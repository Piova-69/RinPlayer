package com.rinplayer.app.data.repository

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore("settings")

private object Keys {
    // 主题
    val FOLLOW_SYSTEM_DARK = booleanPreferencesKey("follow_system_dark")
    val FORCE_DARK = booleanPreferencesKey("force_dark")
    val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
    val SEED_COLOR = stringPreferencesKey("seed_color")
    val PALETTE_STYLE = stringPreferencesKey("palette_style")

    // 字幕
    val SUBTITLE_ENABLED = booleanPreferencesKey("subtitle_enabled")
    val FLOATING_SUBTITLE_ENABLED = booleanPreferencesKey("floating_subtitle_enabled")
    val SUBTITLE_FONT_SCALE = floatPreferencesKey("subtitle_font_scale")
    val SUBTITLE_TEXT_COLOR = stringPreferencesKey("subtitle_text_color")
    val SUBTITLE_BG_ALPHA = floatPreferencesKey("subtitle_bg_alpha")
    val SUBTITLE_POSITION = stringPreferencesKey("subtitle_position")
    val SUBTITLE_SCAN_PATTERNS = stringSetPreferencesKey("subtitle_scan_patterns")
    val SUBTITLE_DEFAULT_OFFSET_MS = floatPreferencesKey("subtitle_default_offset_ms")
    val SUBTITLE_TXT_MODE = stringPreferencesKey("subtitle_txt_mode")
    val SUBTITLE_TXT_FIXED_SECONDS = floatPreferencesKey("subtitle_txt_fixed_seconds")

    // 播放
    val SEEK_STEP_SECONDS = intPreferencesKey("seek_step_seconds")
    val DEFAULT_REPEAT_MODE = stringPreferencesKey("default_repeat_mode")
    val DEFAULT_PLAYBACK_SPEED = floatPreferencesKey("default_playback_speed")
    val REMEMBER_POSITION = booleanPreferencesKey("remember_position")
    val SLEEP_TIMER_MINUTES = intPreferencesKey("sleep_timer_minutes")
    val SKIP_INTRO_MS = longPreferencesKey("skip_intro_ms")
    val SKIP_OUTRO_MS = longPreferencesKey("skip_outro_ms")

    // 通用
    val DEFAULT_SCAN_URI = stringPreferencesKey("default_scan_uri")
    val DEFAULT_SCAN_URI_NAME = stringPreferencesKey("default_scan_uri_name")

    // 动效
    val ANIMATIONS_ENABLED = booleanPreferencesKey("animations_enabled")

    // 个性化
    val SHOW_COVER_ART = booleanPreferencesKey("show_cover_art")

    // 自定义背景
    val BACKGROUND_IMAGE_URI = stringPreferencesKey("background_image_uri")
    val BACKGROUND_IMAGE_BLUR = floatPreferencesKey("background_image_blur")
    val BACKGROUND_IMAGE_ALPHA = floatPreferencesKey("background_image_alpha")

    // 引导
    val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    val STORAGE_PERMISSION_REQUESTED = booleanPreferencesKey("storage_permission_requested")

    // 最近一次播放（用于主页“继续播放”卡片）
    val LAST_PLAYED_URI = stringPreferencesKey("last_played_uri")
    val LAST_PLAYED_POSITION = longPreferencesKey("last_played_position")
    val LAST_PLAYED_DURATION = longPreferencesKey("last_played_duration")
}

class SettingsRepository(private val context: Context) {

    val followSystemDarkFlow: Flow<Boolean> =
        context.dataStore.data.map { it[Keys.FOLLOW_SYSTEM_DARK] ?: true }
    val forceDarkFlow: Flow<Boolean> =
        context.dataStore.data.map { it[Keys.FORCE_DARK] ?: false }
    val dynamicColorFlow: Flow<Boolean> =
        context.dataStore.data.map { it[Keys.DYNAMIC_COLOR] ?: true }
    val seedColorFlow: Flow<String> =
        context.dataStore.data.map { it[Keys.SEED_COLOR] ?: DEFAULT_SEED_COLOR }
    val paletteStyleFlow: Flow<String> =
        context.dataStore.data.map { it[Keys.PALETTE_STYLE] ?: DEFAULT_PALETTE_STYLE }

    val subtitleEnabledFlow: Flow<Boolean> =
        context.dataStore.data.map { it[Keys.SUBTITLE_ENABLED] ?: true }
    val floatingSubtitleEnabledFlow: Flow<Boolean> =
        context.dataStore.data.map { it[Keys.FLOATING_SUBTITLE_ENABLED] ?: false }
    val subtitleFontScaleFlow: Flow<Float> =
        context.dataStore.data.map { it[Keys.SUBTITLE_FONT_SCALE] ?: 1f }
    val subtitleTextColorFlow: Flow<String> =
        context.dataStore.data.map { it[Keys.SUBTITLE_TEXT_COLOR] ?: DEFAULT_SUBTITLE_COLOR }
    val subtitleBgAlphaFlow: Flow<Float> =
        context.dataStore.data.map { (it[Keys.SUBTITLE_BG_ALPHA] ?: 0f).coerceIn(0f, 1f) }
    val subtitlePositionFlow: Flow<String> =
        context.dataStore.data.map { it[Keys.SUBTITLE_POSITION] ?: "bottom" }
    val subtitleScanPatternsFlow: Flow<Set<String>> =
        context.dataStore.data.map { it[Keys.SUBTITLE_SCAN_PATTERNS] ?: DEFAULT_SCAN_PATTERNS }
    val subtitleDefaultOffsetMsFlow: Flow<Long> =
        context.dataStore.data.map { (it[Keys.SUBTITLE_DEFAULT_OFFSET_MS] ?: 0f).let { f -> (f * 100).toLong() * 10 } }
    val subtitleTxtModeFlow: Flow<String> =
        context.dataStore.data.map { it[Keys.SUBTITLE_TXT_MODE] ?: "uniform" }
    val subtitleTxtFixedSecondsFlow: Flow<Float> =
        context.dataStore.data.map { it[Keys.SUBTITLE_TXT_FIXED_SECONDS] ?: 5f }

    val seekStepSecondsFlow: Flow<Int> =
        context.dataStore.data.map { it[Keys.SEEK_STEP_SECONDS] ?: 10 }
    val defaultRepeatModeFlow: Flow<String> =
        context.dataStore.data.map { it[Keys.DEFAULT_REPEAT_MODE] ?: "repeat_all" }
    val defaultPlaybackSpeedFlow: Flow<Float> =
        context.dataStore.data.map { it[Keys.DEFAULT_PLAYBACK_SPEED] ?: 1f }
    val rememberPositionFlow: Flow<Boolean> =
        context.dataStore.data.map { it[Keys.REMEMBER_POSITION] ?: true }
    val sleepTimerMinutesFlow: Flow<Int> =
        context.dataStore.data.map { it[Keys.SLEEP_TIMER_MINUTES] ?: 0 }
    val skipIntroMsFlow: Flow<Long> =
        context.dataStore.data.map { it[Keys.SKIP_INTRO_MS] ?: 0L }
    val skipOutroMsFlow: Flow<Long> =
        context.dataStore.data.map { it[Keys.SKIP_OUTRO_MS] ?: 0L }

    val defaultScanUriFlow: Flow<String> =
        context.dataStore.data.map { it[Keys.DEFAULT_SCAN_URI] ?: "" }
    val defaultScanUriNameFlow: Flow<String> =
        context.dataStore.data.map { it[Keys.DEFAULT_SCAN_URI_NAME] ?: "" }

    val animationsEnabledFlow: Flow<Boolean> =
        context.dataStore.data.map { it[Keys.ANIMATIONS_ENABLED] ?: true }
    val showCoverArtFlow: Flow<Boolean> =
        context.dataStore.data.map { it[Keys.SHOW_COVER_ART] ?: true }

    val backgroundImageUriFlow: Flow<String?> =
        context.dataStore.data.map { it[Keys.BACKGROUND_IMAGE_URI] }
    val backgroundImageBlurFlow: Flow<Float> =
        context.dataStore.data.map { it[Keys.BACKGROUND_IMAGE_BLUR] ?: 0f }
    val backgroundImageAlphaFlow: Flow<Float> =
        context.dataStore.data.map { it[Keys.BACKGROUND_IMAGE_ALPHA] ?: 0.3f }

    val onboardingCompletedFlow: Flow<Boolean> =
        context.dataStore.data.map { it[Keys.ONBOARDING_COMPLETED] ?: false }
    val storagePermissionRequestedFlow: Flow<Boolean> =
        context.dataStore.data.map { it[Keys.STORAGE_PERMISSION_REQUESTED] ?: false }

    // 最近播放（继续播放卡片）
    val lastPlayedUriFlow: Flow<String> =
        context.dataStore.data.map { it[Keys.LAST_PLAYED_URI] ?: "" }
    val lastPlayedPositionFlow: Flow<Long> =
        context.dataStore.data.map { it[Keys.LAST_PLAYED_POSITION] ?: 0L }
    val lastPlayedDurationFlow: Flow<Long> =
        context.dataStore.data.map { it[Keys.LAST_PLAYED_DURATION] ?: 0L }

    // ---- setters ----
    suspend fun setFollowSystemDark(v: Boolean) = context.dataStore.edit { it[Keys.FOLLOW_SYSTEM_DARK] = v }
    suspend fun setForceDark(v: Boolean) = context.dataStore.edit { it[Keys.FORCE_DARK] = v }
    suspend fun setDynamicColor(v: Boolean) = context.dataStore.edit { it[Keys.DYNAMIC_COLOR] = v }
    suspend fun setSeedColor(v: String) = context.dataStore.edit { it[Keys.SEED_COLOR] = v }
    suspend fun setPaletteStyle(v: String) = context.dataStore.edit { it[Keys.PALETTE_STYLE] = v }
    suspend fun setSubtitleEnabled(v: Boolean) = context.dataStore.edit { it[Keys.SUBTITLE_ENABLED] = v }
    suspend fun setFloatingSubtitleEnabled(v: Boolean) = context.dataStore.edit { it[Keys.FLOATING_SUBTITLE_ENABLED] = v }
    suspend fun setSubtitleFontScale(v: Float) = context.dataStore.edit { it[Keys.SUBTITLE_FONT_SCALE] = v }
    suspend fun setSubtitleTextColor(v: String) = context.dataStore.edit { it[Keys.SUBTITLE_TEXT_COLOR] = v }
    suspend fun setSubtitleBgAlpha(v: Float) = context.dataStore.edit { it[Keys.SUBTITLE_BG_ALPHA] = v.coerceIn(0f, 1f) }
    suspend fun setSubtitlePosition(v: String) = context.dataStore.edit { it[Keys.SUBTITLE_POSITION] = v }
    suspend fun setSubtitleScanPatterns(v: Set<String>) = context.dataStore.edit { it[Keys.SUBTITLE_SCAN_PATTERNS] = v }
    suspend fun setSubtitleDefaultOffsetMs(v: Long) = context.dataStore.edit {
        it[Keys.SUBTITLE_DEFAULT_OFFSET_MS] = v / 1000f
    }
    suspend fun setSubtitleTxtMode(v: String) = context.dataStore.edit { it[Keys.SUBTITLE_TXT_MODE] = v }
    suspend fun setSubtitleTxtFixedSeconds(v: Float) = context.dataStore.edit { it[Keys.SUBTITLE_TXT_FIXED_SECONDS] = v }

    suspend fun setSeekStepSeconds(v: Int) = context.dataStore.edit { it[Keys.SEEK_STEP_SECONDS] = v }
    suspend fun setDefaultRepeatMode(v: String) = context.dataStore.edit { it[Keys.DEFAULT_REPEAT_MODE] = v }
    suspend fun setDefaultPlaybackSpeed(v: Float) = context.dataStore.edit { it[Keys.DEFAULT_PLAYBACK_SPEED] = v }
    suspend fun setRememberPosition(v: Boolean) = context.dataStore.edit { it[Keys.REMEMBER_POSITION] = v }
    suspend fun setSleepTimerMinutes(v: Int) = context.dataStore.edit { it[Keys.SLEEP_TIMER_MINUTES] = v }
    suspend fun setSkipIntroMs(v: Long) = context.dataStore.edit { it[Keys.SKIP_INTRO_MS] = v }
    suspend fun setSkipOutroMs(v: Long) = context.dataStore.edit { it[Keys.SKIP_OUTRO_MS] = v }

    suspend fun setDefaultScanUri(uri: String, name: String) = context.dataStore.edit {
        it[Keys.DEFAULT_SCAN_URI] = uri
        it[Keys.DEFAULT_SCAN_URI_NAME] = name
    }
    suspend fun setAnimationsEnabled(v: Boolean) = context.dataStore.edit { it[Keys.ANIMATIONS_ENABLED] = v }
    suspend fun setShowCoverArt(v: Boolean) = context.dataStore.edit { it[Keys.SHOW_COVER_ART] = v }

    suspend fun setBackgroundImageUri(uri: String?) = context.dataStore.edit {
        if (uri == null) it.remove(Keys.BACKGROUND_IMAGE_URI) else it[Keys.BACKGROUND_IMAGE_URI] = uri
    }
    suspend fun setBackgroundImageBlur(v: Float) = context.dataStore.edit { it[Keys.BACKGROUND_IMAGE_BLUR] = v }
    suspend fun setBackgroundImageAlpha(v: Float) = context.dataStore.edit { it[Keys.BACKGROUND_IMAGE_ALPHA] = v }
    suspend fun setOnboardingCompleted(v: Boolean) = context.dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = v }
    suspend fun setStoragePermissionRequested(v: Boolean) = context.dataStore.edit { it[Keys.STORAGE_PERMISSION_REQUESTED] = v }

    suspend fun setLastPlayed(uri: String, positionMs: Long, durationMs: Long) = context.dataStore.edit {
        it[Keys.LAST_PLAYED_URI] = uri
        it[Keys.LAST_PLAYED_POSITION] = positionMs
        it[Keys.LAST_PLAYED_DURATION] = durationMs
    }

    suspend fun prefsSnapshot(): Preferences = context.dataStore.data.first()

    companion object {
        const val DEFAULT_SEED_COLOR = "1B5E20"
        const val DEFAULT_PALETTE_STYLE = "TonalSpot"
        const val DEFAULT_SUBTITLE_COLOR = "#FFFFFF"
        val DEFAULT_SCAN_PATTERNS = setOf("{name}.lrc", "{name}.vtt", "{name}.txt", "{name}.wav.lrc", "{name}.zh.lrc")
    }
}