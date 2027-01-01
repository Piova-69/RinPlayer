package com.rinplayer.app.ui.components

import androidx.compose.ui.graphics.Color

internal fun subtitleColor(hex: String): Color {
    val rgb = hex.removePrefix("#").takeIf { it.length == 6 }?.toIntOrNull(16)
    return if (rgb != null) Color(0xFF000000.toInt() or rgb) else Color.White
}
