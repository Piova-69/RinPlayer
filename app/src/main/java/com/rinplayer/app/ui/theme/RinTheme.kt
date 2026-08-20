package com.rinplayer.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.toColorInt
import com.materialkolor.PaletteStyle
import com.materialkolor.rememberDynamicColorScheme

private val RinTypography = Typography()

/**
 * 主题系统（照搬示例 NeriTheme）：
 * - 动态取色（跟随封面）开启且系统支持时使用系统动态色，否则用种子色 + 色彩风格生成。
 */
@Composable
fun RinTheme(
    followSystemDark: Boolean,
    forceDark: Boolean,
    dynamicColor: Boolean,
    seedColorHex: String,
    paletteStyle: PaletteStyle = PaletteStyle.TonalSpot,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current

    val isDark = when {
        forceDark -> true
        followSystemDark -> isSystemInDarkTheme()
        else -> false
    }

    val colorScheme: ColorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        else -> {
            val seed = runCatching { Color(("#$seedColorHex").toColorInt()) }
                .getOrDefault(Color(0xFF1B5E20))
            rememberDynamicColorScheme(
                seedColor = seed,
                isDark = isDark,
                style = paletteStyle
            )
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = RinTypography,
        content = content
    )
}
