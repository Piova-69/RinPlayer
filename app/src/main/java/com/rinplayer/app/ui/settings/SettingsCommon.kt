package com.rinplayer.app.ui.settings

import com.rinplayer.app.ui.LocalAnimationsEnabled
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.rinplayer.app.R
import com.rinplayer.app.ui.components.HapticIconButton
import kotlin.math.max

/** 明暗一键切换按钮（照搬示例 ThemeModeActionButton） */
@Composable
internal fun ThemeModeActionButton(
    isDarkTheme: Boolean,
    onToggleRequest: (Offset, Float) -> Unit
) {
    var centerInWindow by remember { mutableStateOf<Offset?>(null) }
    var revealStartRadiusPx by remember { mutableFloatStateOf(18f) }
    val contentDescription = if (isDarkTheme) {
        stringResource(R.string.settings_theme_toggle_light)
    } else {
        stringResource(R.string.settings_theme_toggle_dark)
    }
    val iconProgress by animateFloatAsState(
        targetValue = if (isDarkTheme) 1f else 0f,
        animationSpec = tween(durationMillis = if (LocalAnimationsEnabled.current) 620 else 0, easing = FastOutSlowInEasing),
        label = "theme_toggle_icon_progress"
    )
    val containerColor by animateColorAsState(
        targetValue = if (isDarkTheme) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.8f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f)
        },
        animationSpec = tween(durationMillis = if (LocalAnimationsEnabled.current) 420 else 0, easing = FastOutSlowInEasing),
        label = "theme_toggle_container_color"
    )

    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(containerColor)
    ) {
        HapticIconButton(
            onClick = { centerInWindow?.let { onToggleRequest(it, revealStartRadiusPx) } },
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { coordinates ->
                    revealStartRadiusPx = max(coordinates.size.width, coordinates.size.height) / 2f
                    centerInWindow = coordinates.positionInWindow() + Offset(
                        x = coordinates.size.width / 2f,
                        y = coordinates.size.height / 2f
                    )
                }
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.DarkMode,
                    contentDescription = contentDescription,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer {
                            alpha = 1f - iconProgress
                            val scale = 0.56f + (1f - iconProgress) * 0.44f
                            scaleX = scale
                            scaleY = scale
                            rotationZ = -56f * iconProgress
                        }
                )
                Icon(
                    imageVector = Icons.Outlined.LightMode,
                    contentDescription = contentDescription,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer {
                            alpha = iconProgress
                            val scale = 0.56f + iconProgress * 0.44f
                            scaleX = scale
                            scaleY = scale
                            rotationZ = 56f * (1f - iconProgress)
                        }
                )
            }
        }
    }
}
